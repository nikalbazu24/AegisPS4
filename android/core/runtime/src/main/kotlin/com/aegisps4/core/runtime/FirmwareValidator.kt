// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project
// SPDX-License-Identifier: GPL-2.0-or-later

package com.aegisps4.core.runtime

data class FirmwareValidationReport(
    val totalSprxFound: Int,
    val presentCoreModules: List<String>,
    val missingCoreModules: List<String>,
) {
    val hasCoreMinimum: Boolean
        get() = missingCoreModules.isEmpty()
}

/**
 * Validates user-supplied PS4 firmware `.sprx` modules dumped legally from the user's console.
 * AegisPS4 never bundles or distributes any Sony firmware files.
 */
class FirmwareValidator(private val storage: RuntimeStorage) {

    companion object {
        val RECOMMENDED_CORE_MODULES = listOf(
            "libSceLibcInternal.sprx",
            "libSceFios2.sprx",
            "libSceFont.sprx",
            "libSceFontFt.sprx",
            "libSceFreeTypeOt.sprx",
            "libSceSysmodule.sprx",
            "libSceNgs2.sprx",
        )
    }

    fun inspect(): FirmwareValidationReport {
        storage.ensureDirectories()
        val foundNames = storage.firmwareDir
            .listFiles()
            ?.filter { it.isFile && it.name.endsWith(".sprx", ignoreCase = true) }
            ?.map { it.name }
            ?.toSet()
            ?: emptySet()

        val foundLower = foundNames.map { it.lowercase() }.toSet()
        val present = RECOMMENDED_CORE_MODULES.filter { it.lowercase() in foundLower }
        val missing = RECOMMENDED_CORE_MODULES.filterNot { it.lowercase() in foundLower }

        return FirmwareValidationReport(
            totalSprxFound = foundNames.size,
            presentCoreModules = present,
            missingCoreModules = missing,
        )
    }
}
