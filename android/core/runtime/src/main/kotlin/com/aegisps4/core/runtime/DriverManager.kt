// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project
// SPDX-License-Identifier: GPL-2.0-or-later

package com.aegisps4.core.runtime

import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.zip.ZipInputStream

data class InstalledVulkanDriver(
    val id: String,
    val name: String,
    val version: String,
    val libraryFile: File,
)

/**
 * Imports and lists custom Adrenotools Vulkan driver packages (e.g. Mesa Turnip `.zip`
 * for the AYN Thor Pro's Adreno 740, or PanVK for Mali).
 */
class DriverManager(private val storage: RuntimeStorage) {

    fun listDrivers(): List<InstalledVulkanDriver> {
        storage.ensureDirectories()
        val dirs = storage.driversDir.listFiles()?.filter { it.isDirectory } ?: return emptyList()
        return dirs.mapNotNull { dir -> parseDriverDir(dir) }
            .sortedBy { it.name.lowercase() }
    }

    /**
     * Safely imports an Adrenotools `.zip` archive containing `meta.json` and a `.so` Vulkan ICD.
     */
    fun importDriverZip(zipInput: InputStream, fallbackName: String = "custom-driver"): Result<InstalledVulkanDriver> =
        runCatching {
            storage.ensureDirectories()
            val safeId = fallbackName
                .lowercase()
                .replace(Regex("[^a-z0-9._-]"), "_")
                .ifBlank { "driver_${System.currentTimeMillis()}" }
            val targetDir = File(storage.driversDir, safeId)
            if (targetDir.exists()) {
                targetDir.deleteRecursively()
            }
            targetDir.mkdirs()

            val canonicalRoot = targetDir.canonicalFile
            ZipInputStream(BufferedInputStream(zipInput)).use { zip ->
                val buffer = ByteArray(32 * 1024)
                while (true) {
                    val entry = zip.nextEntry ?: break
                    val dest = File(canonicalRoot, entry.name).canonicalFile
                    require(dest.path.startsWith(canonicalRoot.path + File.separator)) {
                        "Unsafe driver zip entry rejected: ${entry.name}"
                    }
                    if (entry.isDirectory) {
                        dest.mkdirs()
                    } else {
                        dest.parentFile?.mkdirs()
                        FileOutputStream(dest).use { out ->
                            while (true) {
                                val read = zip.read(buffer)
                                if (read <= 0) break
                                out.write(buffer, 0, read)
                            }
                        }
                    }
                    zip.closeEntry()
                }
            }

            parseDriverDir(targetDir)
                ?: error("Driver archive does not contain a valid Vulkan .so library")
        }

    private fun parseDriverDir(dir: File): InstalledVulkanDriver? {
        val metaFile = File(dir, "meta.json")
        var name = dir.name
        var version = "unknown"
        var libraryName: String? = null

        if (metaFile.isFile) {
            runCatching {
                val json = JSONObject(metaFile.readText())
                name = json.optString("name", name).ifBlank { name }
                version = json.optString("driverVersion", version).ifBlank { version }
                libraryName = json.optString("libraryName", "").ifBlank { null }
            }
        }

        val soFile = libraryName?.let { File(dir, it) }?.takeIf { it.isFile }
            ?: dir.walkTopDown().firstOrNull { it.isFile && it.name.endsWith(".so") }
            ?: return null

        return InstalledVulkanDriver(
            id = dir.name,
            name = name,
            version = version,
            libraryFile = soFile,
        )
    }
}
