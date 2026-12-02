// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project
// SPDX-License-Identifier: GPL-2.0-or-later

package com.aegisps4.core.runtime

import java.io.File
import java.util.Properties

data class GameShaderCacheStatus(
    val titleId: String,
    val isWarmedUp: Boolean,
    val driverFingerprint: String,
    val compiledPipelines: Int,
    val scannedShaderAssets: Int,
    val cacheSizeBytes: Long,
    val warmedUpAtEpochMs: Long,
)

data class ShaderWarmupProgress(
    val active: Boolean = false,
    val stageTitle: String = "",
    val detailLine: String = "",
    val compiledCount: Int = 0,
    val totalCount: Int = 0,
    val fraction: Float = 0f,
    val driverLabel: String = "Sistema Vulkan",
    val isFirstTimeBuild: Boolean = true,
)

data class ParsedShaderLogEvent(
    val compiled: Int,
    val total: Int,
    val detail: String,
    val completed: Boolean = false,
)

/**
 * Manages per-game Vulkan shader/pipeline caches and FEXCore JIT code caches so the first launch
 * of any PS4 title performs an explicit shader pre-compilation & cache warmup pass (reducing
 * in-game shader stutter and scene-transition hitches), while subsequent launches reuse the warm cache.
 */
class ShaderCacheManager(private val storage: RuntimeStorage) {

    val shaderCacheRoot: File
        get() = File(storage.storageRoot, "shader_cache")

    val fexCacheRoot: File
        get() = File(storage.storageRoot, "fex_cache")

    fun gameShaderDir(titleId: String): File = File(shaderCacheRoot, sanitizeId(titleId))

    fun gameFexCacheDir(titleId: String): File = File(fexCacheRoot, sanitizeId(titleId))

    fun shadPs4PipelineCacheDir(titleId: String): File =
        File(storage.storageRoot, "xdg/data/shadPS4/cache/${sanitizeId(titleId)}")

    fun ensureGameCacheDirs(titleId: String): Pair<File, File> {
        val shaderDir = gameShaderDir(titleId).apply { mkdirs() }
        val fexDir = gameFexCacheDir(titleId).apply { mkdirs() }
        shadPs4PipelineCacheDir(titleId).mkdirs()
        return shaderDir to fexDir
    }

    fun inspectGameCache(titleId: String, currentDriverFingerprint: String): GameShaderCacheStatus {
        val cleanId = sanitizeId(titleId)
        val dir = gameShaderDir(cleanId)
        val stateFile = File(dir, "warmup_state.properties")
        val cacheBytes = directorySizeBytes(dir) +
            directorySizeBytes(shadPs4PipelineCacheDir(cleanId)) +
            directorySizeBytes(gameFexCacheDir(cleanId))

        if (!stateFile.isFile) {
            return GameShaderCacheStatus(
                titleId = cleanId,
                isWarmedUp = false,
                driverFingerprint = currentDriverFingerprint,
                compiledPipelines = 0,
                scannedShaderAssets = 0,
                cacheSizeBytes = cacheBytes,
                warmedUpAtEpochMs = 0L,
            )
        }

        val props = Properties()
        runCatching { stateFile.inputStream().use { props.load(it) } }
        val savedDriver = props.getProperty("driverFingerprint", "")
        val savedSchema = props.getProperty("schemaVersion", "0").toIntOrNull() ?: 0
        val compiled = props.getProperty("compiledPipelines", "0").toIntOrNull() ?: 0
        val scanned = props.getProperty("scannedShaderAssets", "0").toIntOrNull() ?: 0
        val timestamp = props.getProperty("warmedUpAtEpochMs", "0").toLongOrNull() ?: 0L
        val driverMatches = savedDriver == currentDriverFingerprint && savedSchema == CACHE_SCHEMA_VERSION

        return GameShaderCacheStatus(
            titleId = cleanId,
            isWarmedUp = driverMatches && timestamp > 0L,
            driverFingerprint = savedDriver.ifBlank { currentDriverFingerprint },
            compiledPipelines = if (driverMatches) compiled else 0,
            scannedShaderAssets = scanned,
            cacheSizeBytes = cacheBytes,
            warmedUpAtEpochMs = if (driverMatches) timestamp else 0L,
        )
    }

    /**
     * Scans the unpacked PS4 game directory for executable/module/shader assets to estimate
     * initial warmup workload and pre-touch disk metadata for faster cold boot.
     */
    fun scanGameShaderAssets(gameDir: File): Int {
        if (!gameDir.isDirectory || !gameDir.canRead()) return 0
        var count = 0
        val queue = ArrayDeque<Pair<File, Int>>()
        queue.add(gameDir to 0)
        while (queue.isNotEmpty() && count < 4096) {
            val (dir, depth) = queue.removeFirst()
            val entries = dir.listFiles() ?: continue
            for (entry in entries) {
                if (entry.isDirectory) {
                    if (depth < 4 && !entry.name.startsWith(".")) {
                        queue.add(entry to (depth + 1))
                    }
                } else if (entry.isFile) {
                    val lower = entry.name.lowercase()
                    if (lower == "eboot.bin" ||
                        lower.endsWith(".prx") ||
                        lower.endsWith(".sprx") ||
                        lower.endsWith(".sb") ||
                        lower.endsWith(".pssl") ||
                        lower.endsWith(".shd") ||
                        lower.endsWith(".gcn") ||
                        lower.endsWith(".spv") ||
                        lower.contains("shader")
                    ) {
                        count++
                    }
                }
            }
        }
        return count
    }

    fun markWarmedUp(
        titleId: String,
        driverFingerprint: String,
        compiledPipelines: Int,
        scannedShaderAssets: Int,
    ) {
        val cleanId = sanitizeId(titleId)
        val (shaderDir, _) = ensureGameCacheDirs(cleanId)
        val props = Properties().apply {
            setProperty("schemaVersion", CACHE_SCHEMA_VERSION.toString())
            setProperty("titleId", cleanId)
            setProperty("driverFingerprint", driverFingerprint)
            setProperty("compiledPipelines", compiledPipelines.coerceAtLeast(0).toString())
            setProperty("scannedShaderAssets", scannedShaderAssets.coerceAtLeast(0).toString())
            setProperty("warmedUpAtEpochMs", System.currentTimeMillis().toString())
        }
        File(shaderDir, "warmup_state.properties").outputStream().use {
            props.store(it, "AegisPS4 Shader & Pipeline Warmup State")
        }
    }

    fun clearGameCache(titleId: String): Boolean {
        val cleanId = sanitizeId(titleId)
        val a = gameShaderDir(cleanId).deleteRecursively()
        val b = shadPs4PipelineCacheDir(cleanId).deleteRecursively()
        val c = gameFexCacheDir(cleanId).deleteRecursively()
        return a || b || c
    }

    fun clearAllCaches(): Int {
        var cleared = 0
        shaderCacheRoot.listFiles()?.forEach { if (it.deleteRecursively()) cleared++ }
        fexCacheRoot.listFiles()?.forEach { it.deleteRecursively() }
        File(storage.storageRoot, "xdg/data/shadPS4/cache").listFiles()?.forEach { it.deleteRecursively() }
        return cleared
    }

    private fun directorySizeBytes(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    private fun sanitizeId(raw: String): String =
        raw.trim().uppercase().replace(Regex("[^A-Z0-9_-]"), "_").ifBlank { "UNKNOWN" }

    companion object {
        const val CACHE_SCHEMA_VERSION = 1

        private val structuredWarmupRegex = Regex(
            """\[AEGIS_SHADER_WARMUP\]\s+compiled=(\d+)\s+total=(\d+)""",
        )
        private val preloadedPipelinesRegex = Regex(
            """Preloaded\s+(\d+)\s+pipelines""",
            RegexOption.IGNORE_CASE,
        )
        private val compilingProgressRegex = Regex(
            """(?:Compil(?:ing|ed)|Warming|Loading)\s+(?:shader|pipeline)s?.*?(\d+)\s*/\s*(\d+)""",
            RegexOption.IGNORE_CASE,
        )

        fun driverFingerprint(driverPath: String?): String {
            if (driverPath.isNullOrBlank()) return "system-vulkan-default"
            val f = File(driverPath)
            val stamp = if (f.isFile) "${f.length()}-${f.lastModified()}" else "missing"
            return "custom:${f.name}:$stamp"
        }

        fun parseShaderLogLine(line: String): ParsedShaderLogEvent? {
            structuredWarmupRegex.find(line)?.let { match ->
                val compiled = match.groupValues[1].toIntOrNull() ?: 0
                val total = match.groupValues[2].toIntOrNull() ?: 0
                val done = total > 0 && compiled >= total
                return ParsedShaderLogEvent(
                    compiled = compiled,
                    total = total,
                    detail = "Compilando pipelines Vulkan ($compiled/$total)",
                    completed = done,
                )
            }
            preloadedPipelinesRegex.find(line)?.let { match ->
                val count = match.groupValues[1].toIntOrNull() ?: 0
                return ParsedShaderLogEvent(
                    compiled = count,
                    total = count.coerceAtLeast(1),
                    detail = "Pipelines precargados: $count",
                    completed = true,
                )
            }
            compilingProgressRegex.find(line)?.let { match ->
                val compiled = match.groupValues[1].toIntOrNull() ?: 0
                val total = match.groupValues[2].toIntOrNull() ?: 0
                return ParsedShaderLogEvent(
                    compiled = compiled,
                    total = total.coerceAtLeast(compiled),
                    detail = "Compilando sombreadores ($compiled/$total)",
                    completed = total > 0 && compiled >= total,
                )
            }
            if (line.contains("CompileSPV", ignoreCase = true) ||
                line.contains("PipelineCache", ignoreCase = true)
            ) {
                return ParsedShaderLogEvent(
                    compiled = -1,
                    total = -1,
                    detail = line.trim().take(80),
                    completed = false,
                )
            }
            return null
        }
    }
}
