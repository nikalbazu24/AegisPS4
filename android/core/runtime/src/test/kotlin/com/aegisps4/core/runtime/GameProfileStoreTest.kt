// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project
// SPDX-License-Identifier: GPL-2.0-or-later

package com.aegisps4.core.runtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class GameProfileStoreTest {

    @Test
    fun `provides curated AYN Thor Pro 12GB defaults for Bloodborne and GoW3`() {
        val bb = GameProfileStore.smartDefaultFor("CUSA00900", PerformanceTier.THOR_PRO_12GB)
        assertEquals(480, bb.resolutionHeight)
        assertEquals(30, bb.targetFps)
        assertEquals(4096, bb.vortekMaxMemoryMb)
        assertTrue(bb.disableMotionBlur)

        val gow3 = GameProfileStore.smartDefaultFor("CUSA01623", PerformanceTier.THOR_PRO_12GB)
        assertEquals(540, gow3.resolutionHeight)
        assertEquals(60, gow3.targetFps)
    }

    @Test
    fun `persists and reloads custom per-game overrides`() {
        val tmpDir = Files.createTempDirectory("aegis-profiles-test").toFile()
        try {
            val store = GameProfileStore(tmpDir)
            val custom = GameRuntimeProfile(
                titleId = "CUSA01623",
                resolutionHeight = 720,
                targetFps = 60,
                vortekMaxMemoryMb = 5120,
                disableMotionBlur = false,
                disableChromaticAberration = true,
                driverIdOverride = "turnip_26_1",
                notes = "Custom Thor test",
            )
            store.save(custom)

            val loaded = store.loadOrDefault("CUSA01623", PerformanceTier.THOR_PRO_12GB)
            assertEquals(720, loaded.resolutionHeight)
            assertEquals(5120, loaded.vortekMaxMemoryMb)
            assertEquals("turnip_26_1", loaded.driverIdOverride)
        } finally {
            tmpDir.deleteRecursively()
        }
    }
}
