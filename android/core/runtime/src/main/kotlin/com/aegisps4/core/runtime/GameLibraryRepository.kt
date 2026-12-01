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
 * app storage and user-configured external directories (e.g. AYN Thor Pro microSD / shared storage).
 */
class GameLibraryRepository(private val storage: RuntimeStorage) {

    private val extraRootsFile: File = File(storage.storageRoot, "game_roots.txt")

    fun getSearchRoots(): List<File> {
        storage.ensureDirectories()
        val roots = linkedSetOf(
            storage.gamesDir,
            File("/storage/emulated/0/AegisPS4/games"),
        )
        if (extraRootsFile.isFile) {
            extraRootsFile.readLines()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .forEach { roots.add(File(it)) }
        }
        return roots.toList()
    }

    fun addSearchRoot(path: String) {
        storage.ensureDirectories()
        val trimmed = path.trim()
        if (trimmed.isEmpty()) return
        val existing = if (extraRootsFile.isFile) extraRootsFile.readLines().toMutableSet() else mutableSetOf()
        if (existing.add(trimmed)) {
            extraRootsFile.writeText(existing.joinToString("\n") + "\n")
        }
    }

    fun scanGames(): List<InstalledPs4Game> {
        val seenEboots = mutableSetOf<String>()
        val results = mutableListOf<InstalledPs4Game>()

        for (root in getSearchRoots()) {
            if (!root.isDirectory || !root.canRead()) continue
            val children = root.listFiles()?.filter { it.isDirectory } ?: continue

            for (dir in children) {
                val eboot = File(dir, "eboot.bin")
                if (!eboot.isFile) continue
                val canonical = runCatching { eboot.canonicalPath }.getOrDefault(eboot.absolutePath)
                if (!seenEboots.add(canonical)) continue

                val sfo = File(dir, "sce_sys/param.sfo")
                val parsed = if (sfo.isFile) {
                    ParamSfoParser.parse(sfo.readBytes()).getOrNull()
                } else {
                    null
                }

                val icon = File(dir, "sce_sys/icon0.png").takeIf { it.isFile }
                results.add(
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
        }
        return results.sortedBy { it.title.lowercase() }
    }
}
