// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project
// SPDX-License-Identifier: GPL-2.0-or-later

package com.aegisps4.core.runtime

import android.net.LocalServerSocket
import android.os.ParcelFileDescriptor
import com.aegisps4.core.protocol.SessionCoordinator
import java.io.Closeable
import java.io.File
import kotlin.concurrent.thread

/**
 * Android 12/13+ filesystem AF_UNIX server socket hosting the BACHATA/1 control/input channel
 * consumed by `shadps4-arm64 --bachata-socket <path>`.
 */
class AegisUnixServerSocket(
    private val socketFile: File,
    private val coordinator: SessionCoordinator,
) : Closeable {

    companion object {
        val isNativeBridgeLoaded: Boolean = runCatching {
            System.loadLibrary("aegis_bridge")
            true
        }.getOrDefault(false)

        @JvmStatic
        private external fun nativeBindAndListen(socketPath: String): Int
    }

    @Volatile
    private var running = false
    private var serverPfd: ParcelFileDescriptor? = null
    private var serverSocket: LocalServerSocket? = null
    private var acceptThread: Thread? = null

    fun start(): Result<Unit> = runCatching {
        check(isNativeBridgeLoaded) {
            "libaegis_bridge.so is not bundled in this Phase-0 APK; run the NDK Phase-1 build to enable AF_UNIX socket binding."
        }
        socketFile.parentFile?.mkdirs()
        val fd = nativeBindAndListen(socketFile.absolutePath)
        require(fd >= 0) { "nativeBindAndListen(${socketFile.absolutePath}) failed with errno=${-fd}" }

        val pfd = ParcelFileDescriptor.adoptFd(fd)
        val server = LocalServerSocket(pfd.fileDescriptor)
        serverPfd = pfd
        serverSocket = server
        running = true
        coordinator.markWaitingForCore()

        acceptThread = thread(name = "aegis-bachata-ipc", isDaemon = true) {
            while (running) {
                val client = runCatching { server.accept() }.getOrNull() ?: break
                runCatching {
                    client.use { sock ->
                        coordinator.serveConnection(sock.inputStream, sock.outputStream)
                    }
                }
            }
        }
    }

    override fun close() {
        running = false
        runCatching { serverSocket?.close() }
        runCatching { serverPfd?.close() }
        serverSocket = null
        serverPfd = null
        runCatching { socketFile.delete() }
    }
}
