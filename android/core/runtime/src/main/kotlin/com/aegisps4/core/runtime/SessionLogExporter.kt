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
        val outFile = File(storage.logsDir, "aegis_report_${safeId}_$stamp.txt")
        val ansiRegex = Regex("\u001B\\[[;\\d]*m")

        val shadUserDir = File(storage.storageRoot, "xdg/data/shadPS4")
        val shadLogFile = File(shadUserDir, "log/shadps4.log")
        val shadConfigFile = File(shadUserDir, "config.json")
        val sysModulesDir = File(shadUserDir, "sys_modules")

        val sprxList = sysModulesDir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".sprx", ignoreCase = true) }
            ?.map { "${it.name} (${it.length()} B)" }
            ?.sorted()
            .orEmpty()

        val logcatTail = runCatching {
            val pid = android.os.Process.myPid()
            val proc = ProcessBuilder("logcat", "-d", "-t", "250", "--pid=$pid")
                .redirectErrorStream(true)
                .start()
            val text = proc.inputStream.bufferedReader().use { it.readText() }
            proc.waitFor()
            text.trim()
        }.getOrDefault("(logcat no disponible)")

        val body = buildString {
            appendLine("====================================================")
            appendLine("         AEGISPS4 FULL DIAGNOSTIC REPORT            ")
            appendLine("====================================================")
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
            appendLine("Installed .sprx (${sprxList.size}): ${if (sprxList.isEmpty()) "NINGUNO" else sprxList.joinToString(", ")}")
            appendLine()
            appendLine("--- 1. shadPS4 config.json ---")
            if (shadConfigFile.isFile) {
                appendLine(runCatching { shadConfigFile.readText().trim() }.getOrDefault("(error leyendo config.json)"))
            } else {
                appendLine("(config.json no existe)")
            }
            appendLine()
            appendLine("--- 2. Session Console Output (${logs.size} lines) ---")
            logs.forEach { appendLine(it.replace(ansiRegex, "")) }
            appendLine()
            appendLine("--- 3. shadps4.log (last 600 lines) ---")
            if (shadLogFile.isFile) {
                val coreLines = runCatching { shadLogFile.readLines().takeLast(600) }.getOrDefault(emptyList())
                if (coreLines.isEmpty()) {
                    appendLine("(shadps4.log vacío)")
                } else {
                    coreLines.forEach { appendLine(it.replace(ansiRegex, "")) }
                }
            } else {
                appendLine("(shadps4.log no encontrado en ${shadLogFile.absolutePath})")
            }
            appendLine()
            appendLine("--- 4. Android Logcat (Vortek / XServer / AdrenoTools / JNI) ---")
            appendLine(logcatTail)
        }
        outFile.writeText(body)
        outFile
    }
}
