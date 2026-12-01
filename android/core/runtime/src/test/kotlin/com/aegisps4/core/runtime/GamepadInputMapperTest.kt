// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project
// SPDX-License-Identifier: GPL-2.0-or-later

package com.aegisps4.core.runtime

import android.view.KeyEvent
import com.aegisps4.core.protocol.Ds4Buttons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GamepadInputMapperTest {

    @Test
    fun `maps physical buttons, analog sticks, triggers, and merges bottom screen touchpad`() {
        val mapper = GamepadInputMapper()

        assertTrue(mapper.onKeyEvent(KeyEvent.KEYCODE_BUTTON_A, true))
        assertTrue(mapper.onKeyEvent(KeyEvent.KEYCODE_BUTTON_R1, true))
        mapper.applyAxes(
            lx = 1.0f,
            ly = -1.0f,
            rx = 0.02f, // Inside deadzone -> centered 128
            ry = 0.0f,
            l2 = 0.0f,
            r2 = 0.8f,
            hatX = -1.0f,
            hatY = 0.0f,
        )
        mapper.updateCompanionTouchpad(
            down = true,
            tx = 1200,
            ty = 400,
            extraButtons = Ds4Buttons.TOUCHPAD_CLICK,
        )

        val snap = mapper.buildSnapshot()
        val expectedMask = Ds4Buttons.CROSS or
            Ds4Buttons.R1 or
            Ds4Buttons.R2 or
            Ds4Buttons.LEFT or
            Ds4Buttons.TOUCHPAD_CLICK

        assertEquals(expectedMask, snap.buttons)
        assertEquals(255, snap.leftX)
        assertEquals(0, snap.leftY)
        assertEquals(128, snap.rightX)
        assertEquals(204, snap.rightTrigger)
        assertTrue(snap.touchDown)
        assertEquals(1200, snap.touchX)
        assertEquals(400, snap.touchY)
    }

    @Test
    fun `releases buttons cleanly on key up`() {
        val mapper = GamepadInputMapper()
        mapper.onKeyEvent(KeyEvent.KEYCODE_BUTTON_X, true)
        assertEquals(Ds4Buttons.SQUARE, mapper.buildSnapshot().buttons)

        mapper.onKeyEvent(KeyEvent.KEYCODE_BUTTON_X, false)
        assertEquals(0L, mapper.buildSnapshot().buttons)
    }
}
