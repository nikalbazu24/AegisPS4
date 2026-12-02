// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project
// SPDX-License-Identifier: GPL-2.0-or-later

package com.aegisps4.core.runtime

import android.content.Context
import com.winlator.xenvironment.components.VortekRendererComponent
import org.bachatas4.xserver.alsaserver.ALSAClient
import org.bachatas4.xserver.alsaserver.ALSAClientConnectionHandler
import org.bachatas4.xserver.alsaserver.ALSARequestHandler
import org.bachatas4.xserver.renderer.GPUImage
import org.bachatas4.xserver.sysvshm.SysVSHMConnectionHandler
import org.bachatas4.xserver.sysvshm.SysVSHMRequestHandler
import org.bachatas4.xserver.sysvshm.SysVSharedMemory
import org.bachatas4.xserver.xconnector.ConnectedClient
import org.bachatas4.xserver.xconnector.ConnectionHandler
import org.bachatas4.xserver.xconnector.RequestHandler
import org.bachatas4.xserver.xconnector.UnixSocketConfig
import org.bachatas4.xserver.xconnector.XConnectorEpoll
import org.bachatas4.xserver.xserver.SHMSegmentManager
import org.bachatas4.xserver.xserver.ScreenInfo
import org.bachatas4.xserver.xserver.XClientConnectionHandler
import org.bachatas4.xserver.xserver.XClientRequestHandler
import org.bachatas4.xserver.xserver.XServer
import java.io.Closeable
import java.io.File

/**
 * Orchestrates the 4 live Android host services required by `shadps4-arm64`:
 * 1. Embedded X11 server (`DISPLAY=:0` via abstract Unix socket)
 * 2. SysVSHM-over-ashmem server
 * 3. ALSA audio server (`BACHATA_ALSA_SOCKET`)
 * 4. Vortek Vulkan IPC server (`BACHATA_VORTEK_SOCKET`) loaded with Mesa Turnip via `libadrenotools`
 */
class AegisHostServices(
    private val context: Context,
    private val storage: RuntimeStorage,
    private val width: Int,
    private val height: Int,
    private val tier: PerformanceTier,
    private val customVulkanDriver: File?,
    private val onWindowContentUpdated: (windowId: Int) -> Unit = {},
) : Closeable {

    private var xServer: XServer? = null
    val activeXServer: XServer?
        get() = xServer
    private var sysVSharedMemory: SysVSharedMemory? = null
    private var x11Connector: XConnectorEpoll? = null
    private var shmConnector: XConnectorEpoll? = null
    private var alsaConnector: XConnectorEpoll? = null
    private var vortekConnector: XConnectorEpoll? = null
    private var vortekComponent: VortekRendererComponent? = null

    fun start(): Result<Unit> = runCatching {
        val stack = NativeHostStack.inspect()
        check(stack.isFullRenderStackReady) {
            "Native Phase 1b stack incomplete: $stack"
        }

        storage.ensureDirectories()
        val rootPath = storage.storageRoot.absolutePath

        storage.alsaSocketFile.parentFile?.mkdirs()
        storage.vortekSocketFile.parentFile?.mkdirs()
        storage.sysvshmSocketFile.parentFile?.mkdirs()

        // 1. Embedded X11 server on abstract @/tmp/.X11-unix/X0 (DISPLAY=:0)
        val server = XServer(ScreenInfo(width.coerceAtLeast(320), height.coerceAtLeast(240)))
        xServer = server

        val shm = SysVSharedMemory()
        sysVSharedMemory = shm
        server.setSHMSegmentManager(SHMSegmentManager(shm))

        val x11 = XConnectorEpoll(
            UnixSocketConfig.createAbstract(UnixSocketConfig.XSERVER_PATH),
            XClientConnectionHandler(server),
            XClientRequestHandler(),
        ).apply {
            setInitialInputBufferCapacity(262144)
            setCanReceiveAncillaryMessages(true)
            start()
        }
        x11Connector = x11

        // 2. SysVSHM server
        val shmConn = XConnectorEpoll(
            UnixSocketConfig.create(rootPath, UnixSocketConfig.SYSVSHM_SERVER_PATH),
            SysVSHMConnectionHandler(shm),
            SysVSHMRequestHandler(),
        ).apply {
            start()
        }
        shmConnector = shmConn

        // 3. ALSA audio server
        val alsaOptions = ALSAClient.Options()
        val alsa = XConnectorEpoll(
            UnixSocketConfig.create(rootPath, UnixSocketConfig.ALSA_SERVER_PATH),
            ALSAClientConnectionHandler(alsaOptions),
            ALSARequestHandler(),
        ).apply {
            setMultithreadedClients(true)
            start()
        }
        alsaConnector = alsa

        // 4. Vortek Vulkan IPC server + Adrenotools (Mesa Turnip / system Vulkan)
        val vortekOptions = NativeHostStack.buildVortekOptions(tier)
        val windowBridge = object : VortekRendererComponent.WindowSurfaceBridge {
            override fun getWindowWidth(windowId: Int): Int {
                val win = server.windowManager.getWindow(windowId)
                return win?.width?.toInt() ?: width
            }

            override fun getWindowHeight(windowId: Int): Int {
                val win = server.windowManager.getWindow(windowId)
                return win?.height?.toInt() ?: height
            }

            override fun getWindowHardwareBuffer(windowId: Int, forceCreate: Boolean): Long {
                val win = server.windowManager.getWindow(windowId) ?: return 0L
                val drawable = win.content ?: return 0L
                val existing = drawable.texture as? GPUImage
                if (existing != null) return existing.hardwareBufferPtr
                if (!forceCreate) return 0L
                val created = GPUImage(drawable, false)
                drawable.setTexture(created)
                return created.hardwareBufferPtr
            }

            override fun updateWindowContent(windowId: Int) {
                onWindowContentUpdated(windowId)
            }
        }

        val vortek = VortekRendererComponent(windowBridge).apply {
            initializeVulkanDriver(
                context.applicationInfo.nativeLibraryDir,
                customVulkanDriver?.absolutePath,
            )
        }
        vortekComponent = vortek

        val vortekConn = XConnectorEpoll(
            UnixSocketConfig.create(rootPath, UnixSocketConfig.VORTEK_SERVER_PATH),
            object : ConnectionHandler {
                override fun handleNewConnection(client: ConnectedClient) {
                    // Context is created lazily when client sends REQUEST_CODE_CREATE_CONTEXT (1).
                    client.tag = 0L
                }

                override fun handleConnectionShutdown(client: ConnectedClient) {
                    val ctxPtr = (client.tag as? Long) ?: 0L
                    if (ctxPtr != 0L) {
                        vortek.destroyContext(ctxPtr)
                        client.tag = 0L
                    }
                }
            },
            object : RequestHandler {
                override fun handleRequest(client: ConnectedClient): Boolean {
                    val input = client.getInputStream() ?: return false
                    if (input.available() < 8) return false

                    val firstWord = input.readInt()
                    val requestLength = input.readInt()
                    val packedCode = firstWord ushr 16
                    val packedId = firstWord and 0xFFFF

                    return when {
                        firstWord == 1 -> {
                            // REQUEST_CODE_CREATE_CONTEXT
                            val existing = (client.tag as? Long) ?: 0L
                            if (existing != 0L) {
                                true
                            } else {
                                val ctxPtr = vortek.createContext(client.fd, vortekOptions)
                                client.tag = ctxPtr
                                ctxPtr != 0L
                            }
                        }
                        packedCode == 2 -> {
                            // PACK16(REQUEST_CODE_SEND_EXTRA_DATA=2, requestId)
                            val ctxPtr = (client.tag as? Long) ?: 0L
                            if (ctxPtr == 0L) false
                            else vortek.handleExtraData(ctxPtr, packedId, requestLength)
                        }
                        else -> false
                    }
                }
            },
        ).apply {
            // Must be exactly HEADER_SIZE (8 bytes) so extra-data payload bytes stay in client.fd
            // for native sock_read() inside handleExtraDataRequest().
            setInitialInputBufferCapacity(8)
            setInitialOutputBufferCapacity(0)
            setMultithreadedClients(true)
            start()
        }
        vortekConnector = vortekConn
    }

    override fun close() {
        runCatching { vortekConnector?.destroy() }
        runCatching { alsaConnector?.destroy() }
        runCatching { shmConnector?.destroy() }
        runCatching { x11Connector?.destroy() }
        runCatching { sysVSharedMemory?.deleteAll() }
        vortekConnector = null
        alsaConnector = null
        shmConnector = null
        x11Connector = null
        vortekComponent = null
        sysVSharedMemory = null
        xServer = null
    }
}
