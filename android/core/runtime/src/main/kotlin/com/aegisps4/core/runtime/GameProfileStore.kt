// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project
// SPDX-License-Identifier: GPL-2.0-or-later

package com.aegisps4.core.runtime

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Properties

/**
 * Per-game runtime tuning profile (stored under `aegis_storage/profiles/<TITLE_ID>.properties`).
 * Includes smart AYN Thor Pro 12 GB defaults for well-known PS4 titles.
 */
data class GameRuntimeProfile(
    val titleId: String,
    val resolutionHeight: Int = 540,
    val targetFps: Int = 30,
    val vortekMaxMemoryMb: Int = 4096,
    val disableMotionBlur: Boolean = true,
    val disableChromaticAberration: Boolean = true,
    val driverIdOverride: String? = null,
    val notes: String = "",
)

class GameProfileStore(private val profilesDir: File) {

    companion object {
        /**
         * Curated starting recommendations for AYN Thor Pro (Snapdragon 8 Gen 2 · 12 GB RAM · Adreno 740).
         */
        fun smartDefaultFor(
            titleId: String,
            tier: PerformanceTier,
            gameTitle: String = "",
        ): GameRuntimeProfile {
            val upper = titleId.uppercase()
            val titleLower = gameTitle.lowercase()
            val baseMem = when (tier) {
                PerformanceTier.SAFE_8GB -> 2560
                PerformanceTier.THOR_PRO_12GB -> 4096
                PerformanceTier.HIGH_16GB -> 6144
                PerformanceTier.MALI_EXPERIMENTAL -> 3584
            }

            if (titleLower.contains("sons of sparta")) {
                return GameRuntimeProfile(
                    titleId = upper,
                    resolutionHeight = if (tier == PerformanceTier.SAFE_8GB) 540 else 720,
                    targetFps = 60,
                    vortekMaxMemoryMb = baseMem,
                    disableMotionBlur = true,
                    disableChromaticAberration = false,
                    notes = "Perfil Piloto AYN Thor Pro: 720p · objetivo 60 FPS estables · Vortek $baseMem MB.",
                )
            }

            return when (upper) {
                // Bloodborne (US / EU / GOTY) — very RAM-hungry; 480p + 30 FPS keeps 12 GB stable
                "CUSA00900", "CUSA00207", "CUSA03173", "CUSA00208" -> GameRuntimeProfile(
                    titleId = upper,
                    resolutionHeight = if (tier == PerformanceTier.HIGH_16GB) 540 else 480,
                    targetFps = 30,
                    vortekMaxMemoryMb = baseMem,
                    disableMotionBlur = true,
                    disableChromaticAberration = true,
                    notes = "Preset Thor Pro 12 GB: 480p + 30 FPS + sin Motion Blur/CA para evitar OOM.",
                )

                // God of War III Remastered (US / EU) — runs great on Adreno 740 Turnip
                "CUSA01623", "CUSA01715", "CUSA01624" -> GameRuntimeProfile(
                    titleId = upper,
                    resolutionHeight = if (tier == PerformanceTier.SAFE_8GB) 480 else 540,
                    targetFps = 60,
                    vortekMaxMemoryMb = baseMem,
                    disableMotionBlur = true,
                    disableChromaticAberration = false,
                    notes = "Preset Thor Pro 12 GB: 540p objetivo 60 FPS con Mesa Turnip.",
                )

                // Dark Souls Remastered
                "CUSA08692", "CUSA08495", "CUSA08526" -> GameRuntimeProfile(
                    titleId = upper,
                    resolutionHeight = if (tier == PerformanceTier.SAFE_8GB) 480 else 720,
                    targetFps = 60,
                    vortekMaxMemoryMb = baseMem,
                    disableMotionBlur = false,
                    disableChromaticAberration = false,
                    notes = "Preset Thor Pro 12 GB: 720p objetivo 60 FPS.",
                )

                else -> GameRuntimeProfile(
                    titleId = upper,
                    resolutionHeight = tier.defaultResolutionHeight,
                    targetFps = 30,
                    vortekMaxMemoryMb = baseMem,
                    disableMotionBlur = true,
                    disableChromaticAberration = true,
                )
            }
        }
    }

    fun loadOrDefault(
        titleId: String,
        tier: PerformanceTier,
        gameTitle: String = "",
    ): GameRuntimeProfile {
        val file = profileFile(titleId)
        if (!file.isFile) {
            return smartDefaultFor(titleId, tier, gameTitle)
        }
        return runCatching {
            val props = Properties()
            FileInputStream(file).use { props.load(it) }
            val fallback = smartDefaultFor(titleId, tier, gameTitle)
            GameRuntimeProfile(
                titleId = titleId.uppercase(),
                resolutionHeight = props.getProperty("resolutionHeight")?.toIntOrNull() ?: fallback.resolutionHeight,
                targetFps = props.getProperty("targetFps")?.toIntOrNull() ?: fallback.targetFps,
                vortekMaxMemoryMb = props.getProperty("vortekMaxMemoryMb")?.toIntOrNull() ?: fallback.vortekMaxMemoryMb,
                disableMotionBlur = props.getProperty("disableMotionBlur")?.toBooleanStrictOrNull()
                    ?: fallback.disableMotionBlur,
                disableChromaticAberration = props.getProperty("disableChromaticAberration")?.toBooleanStrictOrNull()
                    ?: fallback.disableChromaticAberration,
                driverIdOverride = props.getProperty("driverIdOverride")?.ifBlank { null },
                notes = props.getProperty("notes") ?: fallback.notes,
            )
        }.getOrElse { smartDefaultFor(titleId, tier) }
    }

    fun save(profile: GameRuntimeProfile) {
        profilesDir.mkdirs()
        val props = Properties().apply {
            setProperty("titleId", profile.titleId.uppercase())
            setProperty("resolutionHeight", profile.resolutionHeight.toString())
            setProperty("targetFps", profile.targetFps.toString())
            setProperty("vortekMaxMemoryMb", profile.vortekMaxMemoryMb.toString())
            setProperty("disableMotionBlur", profile.disableMotionBlur.toString())
            setProperty("disableChromaticAberration", profile.disableChromaticAberration.toString())
            setProperty("driverIdOverride", profile.driverIdOverride ?: "")
            setProperty("notes", profile.notes)
        }
        FileOutputStream(profileFile(profile.titleId)).use { out ->
            props.store(out, "AegisPS4 Per-Game Runtime Profile")
        }
    }

    private fun profileFile(titleId: String): File {
        val safe = titleId.uppercase().replace(Regex("[^A-Z0-9_-]"), "_")
        return File(profilesDir, "$safe.properties")
    }
}
