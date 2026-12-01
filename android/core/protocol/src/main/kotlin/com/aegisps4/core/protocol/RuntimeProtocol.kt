// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project
// SPDX-License-Identifier: GPL-2.0-or-later

package com.aegisps4.core.protocol

import kotlin.math.roundToInt

/**
 * Standard DualShock 4 / OrbisPad button bitmask flags compatible with shadPS4.
 */
object Ds4Buttons {
    const val L3: Long = 1L shl 1
    const val R3: Long = 1L shl 2
    const val OPTIONS: Long = 1L shl 3
    const val UP: Long = 1L shl 4
    const val RIGHT: Long = 1L shl 5
    const val DOWN: Long = 1L shl 6
    const val LEFT: Long = 1L shl 7
    const val L2: Long = 1L shl 8
    const val R2: Long = 1L shl 9
    const val L1: Long = 1L shl 10
    const val R1: Long = 1L shl 11
    const val TRIANGLE: Long = 1L shl 12
    const val CIRCLE: Long = 1L shl 13
    const val CROSS: Long = 1L shl 14
    const val SQUARE: Long = 1L shl 15
    const val TOUCHPAD_CLICK: Long = 1L shl 20
}

/**
 * Optional DualShock 4 motion telemetry (rad/s for gyro, m/s^2 for accel).
 */
data class MotionSample(
    val gyroX: Float,
    val gyroY: Float,
    val gyroZ: Float,
    val accelX: Float,
    val accelY: Float,
    val accelZ: Float,
)

/**
 * Full DualShock 4 controller state snapshot sent from Android to shadps4-arm64
 * over the BACHATA/1 Unix control socket.
 */
data class ControllerSnapshot(
    val slot: Int = 0,
    val sequence: Long = 0L,
    val buttons: Long = 0L,
    val leftX: Int = 128,
    val leftY: Int = 128,
    val rightX: Int = 128,
    val rightY: Int = 128,
    val leftTrigger: Int = 0,
    val rightTrigger: Int = 0,
    val touchDown: Boolean = false,
    val touchX: Int = 0,
    val touchY: Int = 0,
    val motion: MotionSample? = null,
) {
    companion object {
        const val TOUCHPAD_MAX_X = 1919
        const val TOUCHPAD_MAX_Y = 1079

        /**
         * Maps normalized [0f..1f] coordinates (e.g. from the AYN Thor secondary display)
         * into exact PS4 DualShock 4 touchpad coordinates (0..1919 x 0..1079).
         */
        fun normalizeTouch(normX: Float, normY: Float): Pair<Int, Int> {
            val clampedX = normX.coerceIn(0f, 1f)
            val clampedY = normY.coerceIn(0f, 1f)
            return Pair(
                (clampedX * TOUCHPAD_MAX_X).roundToInt(),
                (clampedY * TOUCHPAD_MAX_Y).roundToInt(),
            )
        }
    }

    /**
     * Serializes to the exact BACHATA/1 INPUT wire line parsed by
     * `Platform::Bachata::ParseControllerSnapshot` in shadps4-arm64.
     */
    fun toWireLine(): String {
        val s = slot.coerceIn(0, 3)
        val seq = sequence.coerceAtLeast(0L)
        val lx = leftX.coerceIn(0, 255)
        val ly = leftY.coerceIn(0, 255)
        val rx = rightX.coerceIn(0, 255)
        val ry = rightY.coerceIn(0, 255)
        val l2 = leftTrigger.coerceIn(0, 255)
        val r2 = rightTrigger.coerceIn(0, 255)
        val touch = if (touchDown) 1 else 0
        val tx = touchX.coerceIn(0, TOUCHPAD_MAX_X)
        val ty = touchY.coerceIn(0, TOUCHPAD_MAX_Y)
        val buttonsHex = java.lang.Long.toHexString(buttons)

        val sb = StringBuilder(160)
        sb.append("BACHATA/1 INPUT ")
        sb.append("slot=").append(s)
        sb.append(" seq=").append(seq)
        sb.append(" buttons=0x").append(buttonsHex)
        sb.append(" lx=").append(lx)
        sb.append(" ly=").append(ly)
        sb.append(" rx=").append(rx)
        sb.append(" ry=").append(ry)
        sb.append(" l2=").append(l2)
        sb.append(" r2=").append(r2)
        sb.append(" touch=").append(touch)
        sb.append(" tx=").append(tx)
        sb.append(" ty=").append(ty)

        motion?.let { m ->
            sb.append(" gx=").append(toMilli(m.gyroX))
            sb.append(" gy=").append(toMilli(m.gyroY))
            sb.append(" gz=").append(toMilli(m.gyroZ))
            sb.append(" ax=").append(toMilli(m.accelX))
            sb.append(" ay=").append(toMilli(m.accelY))
            sb.append(" az=").append(toMilli(m.accelZ))
        }

        sb.append('\n')
        return sb.toString()
    }

    private fun toMilli(value: Float): Int =
        (value * 1000f).roundToInt().coerceIn(-1_000_000, 1_000_000)
}

/**
 * Inbound lifecycle and telemetry frames sent by shadps4-arm64 to Android.
 */
sealed interface RuntimeEvent {
    data class Hello(val version: Int) : RuntimeEvent
    data object Starting : RuntimeEvent
    data object Running : RuntimeEvent
    data object FramePresented : RuntimeEvent
    data class Stopped(val exitCode: Int) : RuntimeEvent
    data class Error(val code: String) : RuntimeEvent
}

object RuntimeProtocol {
    const val PROTOCOL_VERSION = 1
    private const val PREFIX = "BACHATA/1 "

    /**
     * Parses a single line emitted by `Platform::Bachata::RuntimeClient`.
     */
    fun parseEventLine(rawLine: String): RuntimeEvent? {
        val line = rawLine.trimEnd('\r', '\n')
        if (!line.startsWith(PREFIX)) return null

        val parts = line.removePrefix(PREFIX).split(' ').filter { it.isNotEmpty() }
        if (parts.size < 2) return null

        return when (parts[0]) {
            "HELLO" -> {
                val versionToken = parts[1]
                if (!versionToken.startsWith("version=")) return null
                val version = versionToken.removePrefix("version=").toIntOrNull() ?: return null
                if (version != PROTOCOL_VERSION) return null
                RuntimeEvent.Hello(version)
            }

            "EVENT" -> when (parts[1]) {
                "Starting" -> RuntimeEvent.Starting
                "Running" -> RuntimeEvent.Running
                "Frame" -> RuntimeEvent.FramePresented
                "Stopped" -> {
                    val codeToken = parts.getOrNull(2) ?: return null
                    if (!codeToken.startsWith("exit_code=")) return null
                    val exitCode = codeToken.removePrefix("exit_code=").toIntOrNull() ?: return null
                    RuntimeEvent.Stopped(exitCode)
                }
                else -> null
            }

            "ERROR" -> {
                val codeToken = parts[1]
                if (!codeToken.startsWith("code=")) return null
                val code = codeToken.removePrefix("code=")
                if (code.isEmpty()) return null
                RuntimeEvent.Error(code)
            }

            else -> null
        }
    }
}
