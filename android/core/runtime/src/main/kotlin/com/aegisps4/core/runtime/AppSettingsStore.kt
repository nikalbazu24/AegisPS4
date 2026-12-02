// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project
// SPDX-License-Identifier: GPL-2.0-or-later

package com.aegisps4.core.runtime

import java.io.File
import java.util.Properties

data class AegisAppSettings(
    val vsyncEnabled: Boolean = true,
    val shaderPrecompileFirstBoot: Boolean = true,
    val backgroundShaderCompile: Boolean = true,
    val internalResolutionHeight: Int = 540,
    val audioBackendIndex: Int = 0, // 0=Bachata PCM, 1=OpenAL Soft, 2=SDL3
    val lowLatencyAudio: Boolean = true,
    val dualScreenEnabled: Boolean = true,
    val selectedDriverId: String? = null,
)

/**
 * Persists global emulator settings in `aegis_settings.properties` under app storage.
 */
class AppSettingsStore(private val storage: RuntimeStorage) {

    private val settingsFile: File
        get() = File(storage.storageRoot, "aegis_settings.properties")

    fun load(defaultTier: PerformanceTier = PerformanceTier.THOR_PRO_12GB): AegisAppSettings {
        storage.ensureDirectories()
        val defaults = recommendedFor(defaultTier)
        if (!settingsFile.isFile) return defaults
        val props = Properties()
        runCatching { settingsFile.inputStream().use { props.load(it) } }
        return AegisAppSettings(
            vsyncEnabled = props.getProperty("vsyncEnabled")?.toBooleanStrictOrNull() ?: defaults.vsyncEnabled,
            shaderPrecompileFirstBoot = props.getProperty("shaderPrecompileFirstBoot")?.toBooleanStrictOrNull()
                ?: defaults.shaderPrecompileFirstBoot,
            backgroundShaderCompile = props.getProperty("backgroundShaderCompile")?.toBooleanStrictOrNull()
                ?: defaults.backgroundShaderCompile,
            internalResolutionHeight = props.getProperty("internalResolutionHeight")?.toIntOrNull()
                ?: defaults.internalResolutionHeight,
            audioBackendIndex = props.getProperty("audioBackendIndex")?.toIntOrNull()
                ?: defaults.audioBackendIndex,
            lowLatencyAudio = props.getProperty("lowLatencyAudio")?.toBooleanStrictOrNull()
                ?: defaults.lowLatencyAudio,
            dualScreenEnabled = props.getProperty("dualScreenEnabled")?.toBooleanStrictOrNull()
                ?: defaults.dualScreenEnabled,
            selectedDriverId = props.getProperty("selectedDriverId")?.takeIf { it.isNotBlank() },
        )
    }

    fun save(settings: AegisAppSettings) {
        storage.ensureDirectories()
        val props = Properties().apply {
            setProperty("vsyncEnabled", settings.vsyncEnabled.toString())
            setProperty("shaderPrecompileFirstBoot", settings.shaderPrecompileFirstBoot.toString())
            setProperty("backgroundShaderCompile", settings.backgroundShaderCompile.toString())
            setProperty("internalResolutionHeight", settings.internalResolutionHeight.toString())
            setProperty("audioBackendIndex", settings.audioBackendIndex.toString())
            setProperty("lowLatencyAudio", settings.lowLatencyAudio.toString())
            setProperty("dualScreenEnabled", settings.dualScreenEnabled.toString())
            setProperty("selectedDriverId", settings.selectedDriverId.orEmpty())
        }
        settingsFile.outputStream().use {
            props.store(it, "AegisPS4 Global Settings")
        }
    }

    companion object {
        fun recommendedFor(tier: PerformanceTier): AegisAppSettings = AegisAppSettings(
            vsyncEnabled = true,
            shaderPrecompileFirstBoot = true,
            backgroundShaderCompile = true,
            internalResolutionHeight = tier.defaultResolutionHeight,
            audioBackendIndex = 0,
            lowLatencyAudio = true,
            dualScreenEnabled = true,
            selectedDriverId = null,
        )
    }
}
