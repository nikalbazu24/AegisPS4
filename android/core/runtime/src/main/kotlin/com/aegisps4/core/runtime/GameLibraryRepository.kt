// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project
// SPDX-License-Identifier: GPL-2.0-or-later

package com.aegisps4.core.runtime

import com.aegisps4.core.protocol.ParamSfoParser
import java.io.File

data class InstalledPs4Game(
    val titleId: String,
    val title: String,
    val appVersion: String,
    val gameDir: File,
    val ebootFile: File,
    val iconFile: File?,
)

/**
 * Scans legally dumped PS4 title folders (`eboot.bin` + `sce_sys/param.sfo`) inside
 * app storage and user-configured external directories (e.g. AYN Thor Pro internal storage & microSD).
 */
class GameLibraryRepository(private val storage: RuntimeStorage) {

    private val extraRootsFile: File = File(storage.storageRoot, "game_roots.txt")

    fun getDefaultSearchRoots(): List<File> {
        storage.ensureDirectories()
        return listOf(
            storage.gamesDir,
            File("/storage/emulated/0/AegisPS4/games"),
        )
    }

    fun getCustomSearchRoots(): List<String> {
        storage.ensureDirectories()
        if (!extraRootsFile.isFile) return emptyList()
        return extraRootsFile.readLines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }

    fun getSearchRoots(): List<File> {
        val roots = linkedSetOf<File>()
        roots.addAll(getDefaultSearchRoots())
        getCustomSearchRoots().forEach { roots.add(File(it)) }
        return roots.toList()
    }

    fun addSearchRoot(path: String): Boolean {
        storage.ensureDirectories()
        val trimmed = path.trim().trimEnd('/').ifEmpty { "/" }
        if (trimmed.isBlank()) return false
        val existing = getCustomSearchRoots().toMutableList()
        if (existing.contains(trimmed)) return false
        existing.add(trimmed)
        extraRootsFile.writeText(existing.joinToString("\n") + "\n")
        return true
    }

    fun removeSearchRoot(path: String): Boolean {
        storage.ensureDirectories()
        val trimmed = path.trim().trimEnd('/').ifEmpty { "/" }
        val existing = getCustomSearchRoots().toMutableList()
        val removed = existing.removeAll { it.trimEnd('/').ifEmpty { "/" } == trimmed }
        if (removed) {
            if (existing.isEmpty()) {
                extraRootsFile.delete()
            } else {
                extraRootsFile.writeText(existing.joinToString("\n") + "\n")
            }
        }
        return removed
    }

    fun scanGames(): List<InstalledPs4Game> {
        val seenEboots = mutableSetOf<String>()
        val results = mutableListOf<InstalledPs4Game>()

        for (root in getSearchRoots()) {
            if (!root.isDirectory || !root.canRead()) continue
            scanDirectory(root, maxDepth = 2, seenEboots = seenEboots, out = results)
        }
        return results.sortedBy { it.title.lowercase() }
    }

    private fun scanDirectory(
        dir: File,
        maxDepth: Int,
        seenEboots: MutableSet<String>,
        out: MutableList<InstalledPs4Game>,
    ) {
        val eboot = File(dir, "eboot.bin")
        if (eboot.isFile) {
            val canonical = runCatching { eboot.canonicalPath }.getOrDefault(eboot.absolutePath)
            if (seenEboots.add(canonical)) {
                val sfo = File(dir, "sce_sys/param.sfo")
                val parsed = if (sfo.isFile) {
                    ParamSfoParser.parse(sfo.readBytes()).getOrNull()
                } else {
                    null
                }
                val icon = File(dir, "sce_sys/icon0.png").takeIf { it.isFile }
                out.add(
                    InstalledPs4Game(
                        titleId = parsed?.titleId ?: dir.name.uppercase(),
                        title = parsed?.title ?: dir.name,
                        appVersion = parsed?.appVersion ?: "01.00",
                        gameDir = dir,
                        ebootFile = eboot,
                        iconFile = icon,
                    ),
                )
            }
            return
        }

        if (maxDepth <= 0) return
        val children = dir.listFiles()?.filter { it.isDirectory && !it.name.startsWith(".") } ?: return
        for (child in children) {
            scanDirectory(child, maxDepth = maxDepth - 1, seenEboots = seenEboots, out = out)
        }
    }

    companion object {
        /**
         * Resolves an Android SAF tree document ID (from `DocumentsContract.getTreeDocumentId`)
         * into a direct POSIX filesystem path readable by `shadps4-arm64-fex`.
         *
         * Examples:
         * - `primary:Games/PS4` -> `/storage/emulated/0/Games/PS4`
         * - `primary:` -> `/storage/emulated/0`
         * - `1234-5678:PS4` -> `/storage/1234-5678/PS4` (microSD)
         * - `home:PS4` -> `/storage/emulated/0/Documents/PS4`
         * - `raw:/storage/emulated/0/PS4` -> `/storage/emulated/0/PS4`
         */
        fun resolveTreeDocumentIdToPath(treeDocumentId: String?): String? {
            if (treeDocumentId.isNullOrBlank()) return null
            val trimmed = treeDocumentId.trim()
            if (trimmed.startsWith("raw:")) {
                return trimmed.removePrefix("raw:").trimEnd('/').ifEmpty { "/" }
            }
            val colonIdx = trimmed.indexOf(':')
            if (colonIdx < 0) return null
            val volume = trimmed.substring(0, colonIdx)
            val relPath = trimmed.substring(colonIdx + 1).trimStart('/').trimEnd('/')

            val base = when {
                volume.equals("primary", ignoreCase = true) -> "/storage/emulated/0"
                volume.equals("home", ignoreCase = true) -> "/storage/emulated/0/Documents"
                volume.isNotBlank() -> "/storage/$volume"
                else -> return null
            }
            return if (relPath.isEmpty()) base else "$base/$relPath"
        }
    }
}
