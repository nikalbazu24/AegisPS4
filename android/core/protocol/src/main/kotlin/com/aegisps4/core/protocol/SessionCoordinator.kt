// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project
// SPDX-License-Identifier: GPL-2.0-or-later

package com.aegisps4.core.protocol

import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets
import java.util.ArrayDeque
import java.util.concurrent.atomic.AtomicLong

enum class SessionLifecycleState {
    IDLE,
    WAITING_FOR_CORE,
    STARTING,
    RUNNING,
    STOPPED,
    ERROR,
}

data class SessionStateSnapshot(
    val lifecycle: SessionLifecycleState = SessionLifecycleState.IDLE,
    val protocolVersion: Int? = null,
    val fps: Int = 0,
    val totalFrames: Long = 0L,
    val lastErrorCode: String? = null,
    val exitCode: Int? = null,
)

/**
 * Stateful BACHATA/1 session engine handling bidirectional communication over any
 * Unix socket / stream pair (Android AF_UNIX LocalSocket or JVM UnixDomainSocket).
 */
class SessionCoordinator(
    private val clockNanos: () -> Long = System::nanoTime,
    private val onStateChanged: (SessionStateSnapshot) -> Unit = {},
) {
    private val sequence = AtomicLong(0L)
    private val frameTimestamps = ArrayDeque<Long>()
    private val writeLock = Any()

    @Volatile
    private var writer: BufferedWriter? = null

    @Volatile
    var currentState: SessionStateSnapshot = SessionStateSnapshot()
        private set

    fun markWaitingForCore() {
        updateState(
            SessionStateSnapshot(
                lifecycle = SessionLifecycleState.WAITING_FOR_CORE,
            ),
        )
    }

    /**
     * Attaches to a connected client stream and blocks reading BACHATA/1 events until EOF.
     */
    fun serveConnection(input: InputStream, output: OutputStream) {
        val bufferedWriter = BufferedWriter(OutputStreamWriter(output, StandardCharsets.UTF_8))
        synchronized(writeLock) {
            writer = bufferedWriter
        }

        try {
            BufferedReader(InputStreamReader(input, StandardCharsets.UTF_8)).use { reader ->
                while (true) {
                    val line = reader.readLine() ?: break
                    val event = RuntimeProtocol.parseEventLine(line) ?: continue
                    handleEvent(event)
                }
            }
        } finally {
            synchronized(writeLock) {
                if (writer === bufferedWriter) {
                    writer = null
                }
            }
        }
    }

    /**
     * Sends a DualShock 4 ControllerSnapshot to the connected shadps4-arm64 core.
     * Returns true if written and flushed cleanly.
     */
    fun sendControllerSnapshot(snapshot: ControllerSnapshot): Boolean {
        val nextSeq = if (snapshot.sequence > 0L) snapshot.sequence else sequence.incrementAndGet()
        val wire = snapshot.copy(sequence = nextSeq).toWireLine()
        synchronized(writeLock) {
            val activeWriter = writer ?: return false
            return runCatching {
                activeWriter.write(wire)
                activeWriter.flush()
                true
            }.getOrDefault(false)
        }
    }

    internal fun handleEvent(event: RuntimeEvent) {
        val prev = currentState
        val next = when (event) {
            is RuntimeEvent.Hello -> prev.copy(
                protocolVersion = event.version,
            )

            RuntimeEvent.Starting -> prev.copy(
                lifecycle = SessionLifecycleState.STARTING,
            )

            RuntimeEvent.Running -> prev.copy(
                lifecycle = SessionLifecycleState.RUNNING,
            )

            RuntimeEvent.FramePresented -> {
                val now = clockNanos()
                val fps = recordFrameAndComputeFps(now)
                prev.copy(
                    lifecycle = SessionLifecycleState.RUNNING,
                    fps = fps,
                    totalFrames = prev.totalFrames + 1L,
                )
            }

            is RuntimeEvent.Stopped -> prev.copy(
                lifecycle = SessionLifecycleState.STOPPED,
                fps = 0,
                exitCode = event.exitCode,
            )

            is RuntimeEvent.Error -> prev.copy(
                lifecycle = SessionLifecycleState.ERROR,
                lastErrorCode = event.code,
            )
        }
        updateState(next)
    }

    private fun recordFrameAndComputeFps(nowNanos: Long): Int {
        synchronized(frameTimestamps) {
            frameTimestamps.addLast(nowNanos)
            val cutoff = nowNanos - 1_000_000_000L
            while (frameTimestamps.isNotEmpty() && frameTimestamps.first() < cutoff) {
                frameTimestamps.removeFirst()
            }
            return frameTimestamps.size
        }
    }

    private fun updateState(next: SessionStateSnapshot) {
        currentState = next
        onStateChanged(next)
    }
}
