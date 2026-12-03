// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project
// SPDX-License-Identifier: GPL-2.0-or-later

package com.aegisps4.core.runtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShaderCacheManagerTest {

    @Test
    fun parsesStructuredAegisShaderWarmupTelemetry() {
        val mid = ShaderCacheManager.parseShaderLogLine(
            "[Render] [AEGIS_SHADER_WARMUP] compiled=42 total=120",
        )
        assertNotNull(mid)
        assertEquals(42, mid!!.compiled)
        assertEquals(120, mid.total)
        assertFalse(mid.completed)

        val done = ShaderCacheManager.parseShaderLogLine(
            "[Render] [AEGIS_SHADER_WARMUP] compiled=120 total=120",
        )
        assertNotNull(done)
        assertTrue(done!!.completed)
    }

    @Test
    fun parsesUpstreamPreloadedPipelinesLog() {
        val ev = ShaderCacheManager.parseShaderLogLine(
            "[Render] <Info> vk_pipeline_serialization.cpp:376 WarmUp: Preloaded 318 pipelines",
        )
        assertNotNull(ev)
        assertEquals(318, ev!!.compiled)
        assertTrue(ev.completed)
    }

    @Test
    fun ignoresUnrelatedRuntimeLogLines() {
        assertNull(ShaderCacheManager.parseShaderLogLine("AudioOut opened port 1"))
    }

    @Test
    fun producesStableDefaultDriverFingerprint() {
        assertEquals("system-vulkan-default", ShaderCacheManager.driverFingerprint(null))
        assertEquals("system-vulkan-default", ShaderCacheManager.driverFingerprint(""))
    }
}
