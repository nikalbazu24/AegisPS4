// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project
// SPDX-License-Identifier: GPL-2.0-or-later

package com.aegisps4.core.runtime

import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Exports structured per-session diagnostic reports to `aegis_storage/logs/`
 * so crashes, driver issues, and FPS/RAM telemetry can be inspected or shared easily.
 */
class SessionLogExporter(private val storage: RuntimeStorage) {

    fun export(
        titleId: String,
        gameTitle: String,
        profile: DeviceHardwareProfile?,
        runtimeProfile: GameRuntimeProfile?,
        driverPath: String?,
        logs: List<String>,
    ): Result<File> = runCatching {
        storage.ensureDirectories()
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val safeId = titleId.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val outFile = File(storage.logsDir, "session_${safeId}_$stamp.log")

        val body = buildString {
            appendLine("=== AegisPS4 Session Diagnostic Log ===")
            appendLine("Timestamp: $stamp")
            appendLine("Game: $gameTitle [$titleId]")
            profile?.let {
                appendLine("Device: ${it.manufacturer} ${it.model} | SoC: ${it.socModel} | RAM: ${it.totalRamGb} GB | Displays: ${it.displayCount}")
                appendLine("Recommended Tier: ${it.recommendedTier.label} | Driver Rec: ${it.recommendedDriver.displayName}")
            }
            runtimeProfile?.let {
                appendLine("Game Profile: ${it.resolutionHeight}p | Target FPS: ${it.targetFps} | Vortek VRAM: ${it.vortekMaxMemoryMb} MB | NoMotionBlur=${it.disableMotionBlur}")
            }
            appendLine("Active Vulkan Driver: ${driverPath ?: "System Vulkan"}")
            appendLine("--- Session Output (${logs.size} lines) ---")
            logs.forEach { appendLine(it) }
        }
        outFile.writeText(body)
        outFile
    }
}
