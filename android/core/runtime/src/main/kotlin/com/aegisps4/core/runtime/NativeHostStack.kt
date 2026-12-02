// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project
// SPDX-License-Identifier: GPL-2.0-or-later

package com.aegisps4.core.runtime

import com.winlator.xenvironment.components.VortekRendererComponent

data class NativeHostStackStatus(
    val afUnixBridgeLoaded: Boolean,
    val xServerNativeLoaded: Boolean,
    val adrenotoolsLoaded: Boolean,
    val vortekRendererLoaded: Boolean,
) {
    val isFullRenderStackReady: Boolean
        get() = afUnixBridgeLoaded && xServerNativeLoaded && adrenotoolsLoaded && vortekRendererLoaded
}

/**
 * Inspects loaded Phase 1b native host libraries and produces device-tuned Vortek Vulkan options.
 */
object NativeHostStack {

    private fun tryLoad(libName: String): Boolean =
        runCatching {
            System.loadLibrary(libName)
            true
        }.getOrDefault(false)

    fun inspect(): NativeHostStackStatus = NativeHostStackStatus(
        afUnixBridgeLoaded = AegisUnixServerSocket.isNativeBridgeLoaded,
        xServerNativeLoaded = tryLoad("bachata_xserver"),
        adrenotoolsLoaded = tryLoad("adrenotools"),
        vortekRendererLoaded = VortekRendererComponent.isNativeLoaded(),
    )

    /**
     * Builds memory-safe Vortek Vulkan server options tuned to the selected device tier
     * (prevents Android LMK/OOM kills on 12 GB AYN Thor Pro while maximizing 16 GB Max).
     */
    fun buildVortekOptions(tier: PerformanceTier): VortekRendererComponent.Options =
        VortekRendererComponent.Options().apply {
            exposedDeviceExtensions = null
            vkMaxVersion = VortekRendererComponent.VK_API_VERSION_1_3
            when (tier) {
                PerformanceTier.SAFE_8GB -> {
                    maxDeviceMemory = 2560
                    imageCacheSize = 128
                }
                PerformanceTier.THOR_PRO_12GB -> {
                    maxDeviceMemory = 4096
                    imageCacheSize = 256
                }
                PerformanceTier.HIGH_16GB -> {
                    maxDeviceMemory = 6144
                    imageCacheSize = 512
                }
                PerformanceTier.MALI_EXPERIMENTAL -> {
                    maxDeviceMemory = 3584
                    imageCacheSize = 192
                }
            }
            resourceMemoryType = 0
        }
}
