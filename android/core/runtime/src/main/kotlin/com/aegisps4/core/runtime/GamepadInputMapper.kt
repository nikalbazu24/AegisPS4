// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project
// SPDX-License-Identifier: GPL-2.0-or-later

package com.aegisps4.core.runtime

import android.view.KeyEvent
import android.view.MotionEvent
import com.aegisps4.core.protocol.ControllerSnapshot
import com.aegisps4.core.protocol.Ds4Buttons
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Merges physical handheld gamepad controls (e.g. AYN Thor Pro Hall-effect sticks,
 * analog triggers, ABXY/shoulders) with the secondary AMOLED DualShock 4 Touchpad.
 */
class GamepadInputMapper(
    private val stickDeadzone: Float = 0.08f,
    private val digitalTriggerThreshold: Float = 0.25f,
) {
    private var physicalButtons: Long = 0L
    private var hatButtons: Long = 0L
    private var triggerButtons: Long = 0L
    private var companionButtons: Long = 0L

    private var leftX: Int = 128
    private var leftY: Int = 128
    private var rightX: Int = 128
    private var rightY: Int = 128
    private var leftTrigger: Int = 0
    private var rightTrigger: Int = 0

    private var touchDown: Boolean = false
    private var touchX: Int = 0
    private var touchY: Int = 0
    private var sequence: Long = 0L

    fun onKeyEvent(keyCode: Int, isDown: Boolean): Boolean {
        val flag = mapKeyCodeToDs4(keyCode) ?: return false
        physicalButtons = if (isDown) {
            physicalButtons or flag
        } else {
            physicalButtons and flag.inv()
        }
        return true
    }

    fun onGenericMotionEvent(event: MotionEvent): Boolean {
        val lx = event.getAxisValue(MotionEvent.AXIS_X)
        val ly = event.getAxisValue(MotionEvent.AXIS_Y)
        val rx = event.getAxisValue(MotionEvent.AXIS_Z)
        val ry = event.getAxisValue(MotionEvent.AXIS_RZ)
        val l2 = maxOf(
            event.getAxisValue(MotionEvent.AXIS_LTRIGGER),
            event.getAxisValue(MotionEvent.AXIS_BRAKE),
        )
        val r2 = maxOf(
            event.getAxisValue(MotionEvent.AXIS_RTRIGGER),
            event.getAxisValue(MotionEvent.AXIS_GAS),
        )
        val hatX = event.getAxisValue(MotionEvent.AXIS_HAT_X)
        val hatY = event.getAxisValue(MotionEvent.AXIS_HAT_Y)

        applyAxes(lx, ly, rx, ry, l2, r2, hatX, hatY)
        return true
    }

    /**
     * Pure axis update entrypoint (directly unit-testable without MotionEvent).
     */
    fun applyAxes(
        lx: Float,
        ly: Float,
        rx: Float,
        ry: Float,
        l2: Float,
        r2: Float,
        hatX: Float = 0f,
        hatY: Float = 0f,
    ) {
        leftX = axisToByte(lx)
        leftY = axisToByte(ly)
        rightX = axisToByte(rx)
        rightY = axisToByte(ry)

        val clampedL2 = l2.coerceIn(0f, 1f)
        val clampedR2 = r2.coerceIn(0f, 1f)
        leftTrigger = (clampedL2 * 255f).roundToInt()
        rightTrigger = (clampedR2 * 255f).roundToInt()

        var tFlags = 0L
        if (clampedL2 >= digitalTriggerThreshold) tFlags = tFlags or Ds4Buttons.L2
        if (clampedR2 >= digitalTriggerThreshold) tFlags = tFlags or Ds4Buttons.R2
        triggerButtons = tFlags

        var hFlags = 0L
        if (hatX <= -0.5f) hFlags = hFlags or Ds4Buttons.LEFT
        if (hatX >= 0.5f) hFlags = hFlags or Ds4Buttons.RIGHT
        if (hatY <= -0.5f) hFlags = hFlags or Ds4Buttons.UP
        if (hatY >= 0.5f) hFlags = hFlags or Ds4Buttons.DOWN
        hatButtons = hFlags
    }

    fun updateCompanionTouchpad(down: Boolean, tx: Int, ty: Int, extraButtons: Long) {
        touchDown = down
        touchX = tx
        touchY = ty
        companionButtons = extraButtons
    }

    fun buildSnapshot(slot: Int = 0): ControllerSnapshot {
        sequence += 1L
        return ControllerSnapshot(
            slot = slot,
            sequence = sequence,
            buttons = physicalButtons or hatButtons or triggerButtons or companionButtons,
            leftX = leftX,
            leftY = leftY,
            rightX = rightX,
            rightY = rightY,
            leftTrigger = leftTrigger,
            rightTrigger = rightTrigger,
            touchDown = touchDown,
            touchX = touchX,
            touchY = touchY,
        )
    }

    private fun axisToByte(raw: Float): Int {
        val value = if (abs(raw) < stickDeadzone) 0f else raw.coerceIn(-1f, 1f)
        return ((value + 1f) * 127.5f).roundToInt().coerceIn(0, 255)
    }

    companion object {
        /**
         * Maps standard Android Xbox/Switch-layout handheld keys to DualShock 4 buttons.
         */
        fun mapKeyCodeToDs4(keyCode: Int): Long? = when (keyCode) {
            KeyEvent.KEYCODE_BUTTON_A -> Ds4Buttons.CROSS
            KeyEvent.KEYCODE_BUTTON_B -> Ds4Buttons.CIRCLE
            KeyEvent.KEYCODE_BUTTON_X -> Ds4Buttons.SQUARE
            KeyEvent.KEYCODE_BUTTON_Y -> Ds4Buttons.TRIANGLE
            KeyEvent.KEYCODE_BUTTON_L1 -> Ds4Buttons.L1
            KeyEvent.KEYCODE_BUTTON_R1 -> Ds4Buttons.R1
            KeyEvent.KEYCODE_BUTTON_L2 -> Ds4Buttons.L2
            KeyEvent.KEYCODE_BUTTON_R2 -> Ds4Buttons.R2
            KeyEvent.KEYCODE_BUTTON_THUMBL -> Ds4Buttons.L3
            KeyEvent.KEYCODE_BUTTON_THUMBR -> Ds4Buttons.R3
            KeyEvent.KEYCODE_BUTTON_START -> Ds4Buttons.OPTIONS
            KeyEvent.KEYCODE_BUTTON_SELECT -> Ds4Buttons.TOUCHPAD_CLICK
            KeyEvent.KEYCODE_DPAD_UP -> Ds4Buttons.UP
            KeyEvent.KEYCODE_DPAD_DOWN -> Ds4Buttons.DOWN
            KeyEvent.KEYCODE_DPAD_LEFT -> Ds4Buttons.LEFT
            KeyEvent.KEYCODE_DPAD_RIGHT -> Ds4Buttons.RIGHT
            else -> null
        }
    }
}
