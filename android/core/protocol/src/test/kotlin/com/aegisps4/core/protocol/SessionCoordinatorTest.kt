// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project
// SPDX-License-Identifier: GPL-2.0-or-later

package com.aegisps4.core.protocol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.PipedInputStream
import java.io.PipedOutputStream
import java.nio.charset.StandardCharsets
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

class SessionCoordinatorTest {

    @Test
    fun `handles full BACHATA 1 lifecycle, FPS counting, and bidirectional DS4 input`() {
        var fakeClock = 1_000_000_000L
        val runningLatch = CountDownLatch(1)
        val stoppedLatch = CountDownLatch(1)

        val coordinator = SessionCoordinator(
            clockNanos = { fakeClock },
            onStateChanged = { state ->
                if (state.lifecycle == SessionLifecycleState.RUNNING && state.totalFrames == 30L) {
                    runningLatch.countDown()
                }
                if (state.lifecycle == SessionLifecycleState.STOPPED) {
                    stoppedLatch.countDown()
                }
            },
        )

        val coreToAndroidIn = PipedInputStream()
        val coreToAndroidOut = PipedOutputStream(coreToAndroidIn)
        val androidToCoreIn = PipedInputStream()
        val androidToCoreOut = PipedOutputStream(androidToCoreIn)

        val serverThread = thread(start = true) {
            coordinator.serveConnection(coreToAndroidIn, androidToCoreOut)
        }

        coreToAndroidOut.write("BACHATA/1 HELLO version=1\n".toByteArray(StandardCharsets.UTF_8))
        coreToAndroidOut.write("BACHATA/1 EVENT Starting\n".toByteArray(StandardCharsets.UTF_8))
        coreToAndroidOut.write("BACHATA/1 EVENT Running\n".toByteArray(StandardCharsets.UTF_8))

        // Emit 30 frames spaced 16ms apart inside a 1-second window
        repeat(30) {
            fakeClock += 16_000_000L
            coreToAndroidOut.write("BACHATA/1 EVENT Frame\n".toByteArray(StandardCharsets.UTF_8))
        }
        coreToAndroidOut.flush()

        assertTrue(runningLatch.await(3, TimeUnit.SECONDS))
        assertEquals(30, coordinator.currentState.fps)
        assertEquals(30L, coordinator.currentState.totalFrames)
        assertEquals(1, coordinator.currentState.protocolVersion)

        // Send a DualShock 4 Touchpad snapshot from Android -> Core
        val sent = coordinator.sendControllerSnapshot(
            ControllerSnapshot(
                buttons = Ds4Buttons.CROSS,
                touchDown = true,
                touchX = 960,
                touchY = 540,
            ),
        )
        assertTrue(sent)

        val receivedLine = androidToCoreIn.bufferedReader().readLine()
        assertTrue(receivedLine.startsWith("BACHATA/1 INPUT slot=0 seq=1 buttons=0x4000 "))
        assertTrue(receivedLine.contains("touch=1 tx=960 ty=540"))

        coreToAndroidOut.write("BACHATA/1 EVENT Stopped exit_code=0\n".toByteArray(StandardCharsets.UTF_8))
        coreToAndroidOut.flush()
        coreToAndroidOut.close()

        assertTrue(stoppedLatch.await(3, TimeUnit.SECONDS))
        assertEquals(0, coordinator.currentState.exitCode)
        assertEquals(0, coordinator.currentState.fps)
        serverThread.join(2000)
    }
}
