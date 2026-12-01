// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project
// SPDX-License-Identifier: GPL-2.0-or-later

package com.aegisps4.core.runtime

import android.app.ActivityManager
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import kotlin.math.roundToInt

enum class VulkanDriverRecommendation(val displayName: String) {
    MESA_TURNIP("Mesa Turnip (Adreno)"),
    SYSTEM_VULKAN("System Vulkan Driver"),
    PANVK_EXPERIMENTAL("PanVK Experimental (Mali)"),
}

enum class PerformanceTier(
    val label: String,
    val defaultResolutionHeight: Int,
    val maxShaderCacheMb: Int,
    val oomWarningPercent: Int,
    val description: String,
) {
    SAFE_8GB(
        label = "Safe 8 GB (Indies / 2D)",
        defaultResolutionHeight = 360,
        maxShaderCacheMb = 256,
        oomWarningPercent = 78,
        description = "Presupuesto estricto de memoria para equipos de 8 GB RAM.",
    ),
    THOR_PRO_12GB(
        label = "Thor Pro 12 GB Balanced",
        defaultResolutionHeight = 540,
        maxShaderCacheMb = 512,
        oomWarningPercent = 84,
        description = "Optimizado para AYN Thor Pro (SD 8 Gen 2 · 12 GB RAM · Adreno 740).",
    ),
    HIGH_16GB(
        label = "Flagship 16 GB+ Performance",
        defaultResolutionHeight = 720,
        maxShaderCacheMb = 1024,
        oomWarningPercent = 88,
        description = "Para AYN Thor Max (16 GB), Odin 2/3 Max y Snapdragon 8 Elite.",
    ),
    MALI_EXPERIMENTAL(
        label = "Mali Experimental (PanVK)",
        defaultResolutionHeight = 480,
        maxShaderCacheMb = 384,
        oomWarningPercent = 82,
        description = "Ruta experimental con PanVK para SoCs MediaTek/Mali.",
    ),
}

data class DeviceHardwareProfile(
    val manufacturer: String,
    val model: String,
    val socModel: String,
    val totalRamGb: Int,
    val cpuCores: Int,
    val displayCount: Int,
    val recommendedTier: PerformanceTier,
    val recommendedDriver: VulkanDriverRecommendation,
    val isLikelyAynThor: Boolean,
)

data class LiveMemorySnapshot(
    val totalMb: Long,
    val usedMb: Long,
    val availableMb: Long,
    val lowMemory: Boolean,
) {
    val usagePercent: Int
        get() = if (totalMb <= 0L) 0 else ((usedMb * 100L) / totalMb).toInt().coerceIn(0, 100)
}

object HardwareProfiler {

    /**
     * Pure classification function (unit-testable without Android Context).
     */
    fun classify(
        manufacturer: String,
        model: String,
        socModel: String,
        totalRamBytes: Long,
        cpuCores: Int,
        displayCount: Int,
    ): DeviceHardwareProfile {
        val totalRamGb = (totalRamBytes.toDouble() / (1024.0 * 1024.0 * 1024.0)).roundToInt().coerceAtLeast(1)
        val socUpper = socModel.uppercase()
        val modelUpper = model.uppercase()
        val mfgUpper = manufacturer.uppercase()

        val isQualcomm = socUpper.contains("SM8") ||
            socUpper.contains("QCS") ||
            socUpper.contains("SNAPDRAGON") ||
            socUpper.contains("KALA") ||
            socUpper.contains("PINEAPPLE") ||
            socUpper.contains("SUN")

        val isMaliOrTensor = socUpper.contains("MT6") ||
            socUpper.contains("DIMENSITY") ||
            socUpper.contains("EXYNOS") ||
            socUpper.contains("TENSOR") ||
            socUpper.contains("GS")

        val isLikelyThor = (mfgUpper.contains("AYN") || modelUpper.contains("THOR")) &&
            (displayCount >= 2 || modelUpper.contains("THOR"))

        val driver = when {
            isQualcomm -> VulkanDriverRecommendation.MESA_TURNIP
            isMaliOrTensor -> VulkanDriverRecommendation.PANVK_EXPERIMENTAL
            else -> VulkanDriverRecommendation.SYSTEM_VULKAN
        }

        val tier = when {
            isMaliOrTensor && totalRamGb >= 10 -> PerformanceTier.MALI_EXPERIMENTAL
            totalRamGb <= 9 -> PerformanceTier.SAFE_8GB
            totalRamGb <= 13 -> PerformanceTier.THOR_PRO_12GB
            else -> PerformanceTier.HIGH_16GB
        }

        return DeviceHardwareProfile(
            manufacturer = manufacturer,
            model = model,
            socModel = socModel.ifBlank { "Unknown ARM64 SoC" },
            totalRamGb = totalRamGb,
            cpuCores = cpuCores,
            displayCount = displayCount,
            recommendedTier = tier,
            recommendedDriver = driver,
            isLikelyAynThor = isLikelyThor,
        )
    }

    fun inspect(context: Context): DeviceHardwareProfile {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)

        val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val displayCount = displayManager.displays.size

        val socModel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MODEL
        } else {
            Build.HARDWARE
        }

        return classify(
            manufacturer = Build.MANUFACTURER,
            model = Build.MODEL,
            socModel = socModel,
            totalRamBytes = memInfo.totalMem,
            cpuCores = Runtime.getRuntime().availableProcessors(),
            displayCount = displayCount,
        )
    }

    fun readLiveMemory(context: Context): LiveMemorySnapshot {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)

        val totalMb = memInfo.totalMem / (1024L * 1024L)
        val availMb = memInfo.availMem / (1024L * 1024L)
        val usedMb = (totalMb - availMb).coerceAtLeast(0L)
        return LiveMemorySnapshot(
            totalMb = totalMb,
            usedMb = usedMb,
            availableMb = availMb,
            lowMemory = memInfo.lowMemory,
        )
    }
}
