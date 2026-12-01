// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project
// SPDX-License-Identifier: GPL-2.0-or-later

package com.aegisps4.core.runtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HardwareProfilerTest {

    private fun gb(amount: Long): Long = amount * 1024L * 1024L * 1024L

    @Test
    fun `detects AYN Thor Pro 12GB and applies balanced Turnip preset`() {
        val profile = HardwareProfiler.classify(
            manufacturer = "AYN",
            model = "Thor",
            socModel = "SM8550",
            totalRamBytes = gb(12),
            cpuCores = 8,
            displayCount = 2,
        )

        assertTrue(profile.isLikelyAynThor)
        assertEquals(PerformanceTier.THOR_PRO_12GB, profile.recommendedTier)
        assertEquals(VulkanDriverRecommendation.MESA_TURNIP, profile.recommendedDriver)
        assertEquals(540, profile.recommendedTier.defaultResolutionHeight)
    }

    @Test
    fun `detects AYN Thor Max 16GB and upgrades to flagship preset`() {
        val profile = HardwareProfiler.classify(
            manufacturer = "AYN",
            model = "Thor Max",
            socModel = "SM8550",
            totalRamBytes = gb(16),
            cpuCores = 8,
            displayCount = 2,
        )

        assertEquals(PerformanceTier.HIGH_16GB, profile.recommendedTier)
        assertEquals(VulkanDriverRecommendation.MESA_TURNIP, profile.recommendedDriver)
    }

    @Test
    fun `detects 8GB devices and selects strict memory safe preset`() {
        val profile = HardwareProfiler.classify(
            manufacturer = "AYN",
            model = "Thor Base",
            socModel = "SM8550",
            totalRamBytes = gb(8),
            cpuCores = 8,
            displayCount = 2,
        )

        assertEquals(PerformanceTier.SAFE_8GB, profile.recommendedTier)
        assertEquals(360, profile.recommendedTier.defaultResolutionHeight)
    }

    @Test
    fun `detects MediaTek Mali device and recommends PanVK experimental`() {
        val profile = HardwareProfiler.classify(
            manufacturer = "Xiaomi",
            model = "Dimensity Test",
            socModel = "MT6897",
            totalRamBytes = gb(12),
            cpuCores = 8,
            displayCount = 1,
        )

        assertEquals(PerformanceTier.MALI_EXPERIMENTAL, profile.recommendedTier)
        assertEquals(VulkanDriverRecommendation.PANVK_EXPERIMENTAL, profile.recommendedDriver)
    }
}
