// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project
// SPDX-License-Identifier: GPL-2.0-or-later

package com.winlator.xenvironment.components;

/**
 * JNI host bridge matching the exact symbol contract exported by libvortekrenderer.so
 * (JICA98/vortek @ bachata-server).
 */
public class VortekRendererComponent {

    public static final int VK_API_VERSION_1_3 = (1 << 22) | (3 << 12);

    public static class Options {
        // null tells vortek-server (vulkan_helper.c:305) to expose ALL hardware Vulkan extensions
        // (including VK_KHR_push_descriptor, VK_EXT_robustness2, VK_EXT_vertex_attribute_divisor).
        public String[] exposedDeviceExtensions = null;
        public int vkMaxVersion = VK_API_VERSION_1_3;
        public short maxDeviceMemory = 4096;
        public short imageCacheSize = 256;
        public byte resourceMemoryType = 0;
    }

    public interface WindowSurfaceBridge {
        int getWindowWidth(int windowId);
        int getWindowHeight(int windowId);
        long getWindowHardwareBuffer(int windowId, boolean useHALPixelFormatBGRA8888);
        void updateWindowContent(int windowId);
    }

    private static final boolean NATIVE_LOADED;

    static {
        boolean loaded;
        try {
            System.loadLibrary("bachata_xserver");
            System.loadLibrary("adrenotools");
            System.loadLibrary("vortekrenderer");
            loaded = true;
        } catch (Throwable ignored) {
            loaded = false;
        }
        NATIVE_LOADED = loaded;
    }

    private final WindowSurfaceBridge windowBridge;

    public VortekRendererComponent(WindowSurfaceBridge windowBridge) {
        this.windowBridge = windowBridge;
    }

    public static boolean isNativeLoaded() {
        return NATIVE_LOADED;
    }

    public void initializeVulkanDriver(String nativeLibraryDir, String customLibVulkanPath) {
        if (!NATIVE_LOADED) {
            throw new IllegalStateException("libvortekrenderer.so is not loaded");
        }
        initVulkanWrapper(nativeLibraryDir, customLibVulkanPath);
    }

    public long createContext(int clientFd, Options options) {
        if (!NATIVE_LOADED) return 0L;
        return createVkContext(clientFd, options);
    }

    public void destroyContext(long contextPtr) {
        if (NATIVE_LOADED && contextPtr != 0L) {
            destroyVkContext(contextPtr);
        }
    }

    public boolean handleExtraData(long contextPtr, int requestId, int requestLength) {
        if (!NATIVE_LOADED || contextPtr == 0L) return false;
        return handleExtraDataRequest(contextPtr, requestId, requestLength);
    }

    // ---- Callbacks invoked from native vk_context.c via JNI ----
    @SuppressWarnings("unused")
    public int getWindowWidth(int windowId) {
        return windowBridge != null ? windowBridge.getWindowWidth(windowId) : 0;
    }

    @SuppressWarnings("unused")
    public int getWindowHeight(int windowId) {
        return windowBridge != null ? windowBridge.getWindowHeight(windowId) : 0;
    }

    @SuppressWarnings("unused")
    public long getWindowHardwareBuffer(int windowId, boolean forceCreate) {
        return windowBridge != null ? windowBridge.getWindowHardwareBuffer(windowId, forceCreate) : 0L;
    }

    @SuppressWarnings("unused")
    public void updateWindowContent(int windowId) {
        if (windowBridge != null) {
            windowBridge.updateWindowContent(windowId);
        }
    }

    private native void initVulkanWrapper(String nativeLibraryDir, String libvulkanPath);
    private native long createVkContext(int clientFd, Options options);
    private native void destroyVkContext(long contextPtr);
    private native boolean handleExtraDataRequest(long contextPtr, int requestId, int requestLength);
}
