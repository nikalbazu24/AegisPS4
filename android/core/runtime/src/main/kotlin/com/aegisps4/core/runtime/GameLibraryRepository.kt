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
 * Scans legally dumped PS4 title folders (`eboot.bin` + `sce_sys/param.sfo`) inside app storage.
 */
class GameLibraryRepository(private val storage: RuntimeStorage) {

    fun scanGames(): List<InstalledPs4Game> {
        storage.ensureDirectories()
        val children = storage.gamesDir.listFiles()?.filter { it.isDirectory } ?: return emptyList()

        return children.mapNotNull { dir ->
            val eboot = File(dir, "eboot.bin")
            if (!eboot.isFile) return@mapNotNull null

            val sfo = File(dir, "sce_sys/param.sfo")
            val parsed = if (sfo.isFile) {
                ParamSfoParser.parse(sfo.readBytes()).getOrNull()
            } else {
                null
            }

            val icon = File(dir, "sce_sys/icon0.png").takeIf { it.isFile }
            InstalledPs4Game(
                titleId = parsed?.titleId ?: dir.name.uppercase(),
                title = parsed?.title ?: dir.name,
                appVersion = parsed?.appVersion ?: "01.00",
                gameDir = dir,
                ebootFile = eboot,
                iconFile = icon,
            )
        }.sortedBy { it.title.lowercase() }
    }
}
