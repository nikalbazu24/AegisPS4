// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project
// SPDX-License-Identifier: GPL-2.0-or-later

package com.aegisps4.core.protocol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RuntimeProtocolTest {

    @Test
    fun `parses valid lifecycle and frame events`() {
        assertEquals(RuntimeEvent.Hello(1), RuntimeProtocol.parseEventLine("BACHATA/1 HELLO version=1\n"))
        assertEquals(RuntimeEvent.Starting, RuntimeProtocol.parseEventLine("BACHATA/1 EVENT Starting\n"))
        assertEquals(RuntimeEvent.Running, RuntimeProtocol.parseEventLine("BACHATA/1 EVENT Running\n"))
        assertEquals(RuntimeEvent.FramePresented, RuntimeProtocol.parseEventLine("BACHATA/1 EVENT Frame\n"))
        assertEquals(RuntimeEvent.Stopped(0), RuntimeProtocol.parseEventLine("BACHATA/1 EVENT Stopped exit_code=0\n"))
        assertEquals(RuntimeEvent.Stopped(139), RuntimeProtocol.parseEventLine("BACHATA/1 EVENT Stopped exit_code=139"))
        assertEquals(RuntimeEvent.Error("VULKAN_INIT_FAILED"), RuntimeProtocol.parseEventLine("BACHATA/1 ERROR code=VULKAN_INIT_FAILED\n"))
    }

    @Test
    fun `rejects malformed or unsupported protocol lines`() {
        assertNull(RuntimeProtocol.parseEventLine(""))
        assertNull(RuntimeProtocol.parseEventLine("BACHATA/2 HELLO version=2\n"))
        assertNull(RuntimeProtocol.parseEventLine("BACHATA/1 HELLO version=99\n"))
        assertNull(RuntimeProtocol.parseEventLine("BACHATA/1 ERROR code=\n"))
        assertNull(RuntimeProtocol.parseEventLine("BACHATA/1 EVENT Stopped\n"))
        assertNull(RuntimeProtocol.parseEventLine("BACHATA/1 EVENT Unknown\n"))
    }

    @Test
    fun `serializes controller snapshot with touchpad in exact BACHATA 1 format`() {
        val (tx, ty) = ControllerSnapshot.normalizeTouch(0.5f, 0.25f)
        val snapshot = ControllerSnapshot(
            slot = 0,
            sequence = 42,
            buttons = Ds4Buttons.CROSS or Ds4Buttons.TOUCHPAD_CLICK,
            leftX = 200,
            leftY = 64,
            rightX = 128,
            rightY = 128,
            leftTrigger = 10,
            rightTrigger = 255,
            touchDown = true,
            touchX = tx,
            touchY = ty,
        )

        val expectedButtons = java.lang.Long.toHexString(Ds4Buttons.CROSS or Ds4Buttons.TOUCHPAD_CLICK)
        assertEquals(
            "BACHATA/1 INPUT slot=0 seq=42 buttons=0x$expectedButtons lx=200 ly=64 rx=128 ry=128 l2=10 r2=255 touch=1 tx=960 ty=270\n",
            snapshot.toWireLine(),
        )
    }

    @Test
    fun `serializes motion payload in milli units and clamps out of bounds values`() {
        val snapshot = ControllerSnapshot(
            slot = 99,
            sequence = 7,
            leftX = -50,
            rightTrigger = 999,
            touchDown = true,
            touchX = 5000,
            touchY = -10,
            motion = MotionSample(
                gyroX = 1.25f,
                gyroY = -0.5f,
                gyroZ = 0.0f,
                accelX = 0.0f,
                accelY = 9.81f,
                accelZ = -0.125f,
            ),
        )

        assertEquals(
            "BACHATA/1 INPUT slot=3 seq=7 buttons=0x0 lx=0 ly=128 rx=128 ry=128 l2=0 r2=255 touch=1 tx=1919 ty=0 gx=1250 gy=-500 gz=0 ax=0 ay=9810 az=-125\n",
            snapshot.toWireLine(),
        )
    }
}
