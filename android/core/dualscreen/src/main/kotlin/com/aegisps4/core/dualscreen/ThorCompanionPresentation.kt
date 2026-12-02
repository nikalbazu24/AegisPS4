// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project
// SPDX-License-Identifier: GPL-2.0-or-later

package com.aegisps4.core.dualscreen

import android.app.Presentation
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.aegisps4.core.protocol.ControllerSnapshot
import com.aegisps4.core.runtime.LiveMemorySnapshot

data class CompanionTelemetry(
    val gameTitle: String = "AegisPS4",
    val fps: Int = 0,
    val gpuPercent: Int = 0,
    val cpuPercent: Int = 0,
    val tempCelsius: Int = 40,
    val sessionTimeFormatted: String = "00:00",
    val latestNotice: String = "Doble pantalla AYN Thor activa · Touchpad 1920×1080 listo",
    val memory: LiveMemorySnapshot? = null,
    val activePresetLabel: String = "Thor Pro 12 GB",
    val sessionState: String = "STANDBY",
)

// Exact AegisPS4 Design System tokens (docs/DESIGN_SYSTEM.md)
private object DualPalette {
    val abismo = Color.parseColor("#020A2E")
    val marino = Color.parseColor("#07114A")
    val indigo = Color.parseColor("#1F2688")
    val panel = Color.parseColor("#0E1A66")
    val superficie = Color.parseColor("#0A1452")
    val lineaSuave = Color.parseColor("#1A2470")
    val corteApagado = Color.parseColor("#22306E")
    val linea = Color.parseColor("#2A3A9A")
    val blanco = Color.parseColor("#F4F7FF")
    val niebla = Color.parseColor("#B4BEE8")
    val acero = Color.parseColor("#8590C8")
    val corte = Color.parseColor("#7DE8FA")
    val corteBorde = Color.parseColor("#1D88E8")
    val gpu = Color.parseColor("#7DE8FA")
    val cpu = Color.parseColor("#9FA9FF")
    val temp = Color.parseColor("#FFC24D")
}

// 50° inclination from horizontal => skewX(-40°) = -tan(40°)
private const val DUAL_SLASH_SKEW_X = -0.83909965f

/**
 * Custom View drawing a 20-segment 50° Aegis slash telemetry bar (GPU / CPU / Temp).
 */
private class SlashMeterView(
    context: Context,
    private val label: String,
    private val activeColor: Int,
) : View(context) {

    private var valueText = "0%"
    private var fraction = 0f

    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = DualPalette.acero
        textSize = 24f
        typeface = Typeface.MONOSPACE
    }
    private val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = activeColor
        textSize = 24f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.RIGHT
    }
    private val litPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = activeColor
        style = Paint.Style.FILL
    }
    private val offPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = DualPalette.corteApagado
        style = Paint.Style.FILL
    }
    private val rect = RectF()

    fun update(value: String, frac: Float) {
        valueText = value
        fraction = frac.coerceIn(0f, 1f)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat().coerceAtLeast(1f)
        canvas.drawText(label, 0f, 26f, labelPaint)
        canvas.drawText(valueText, w, 26f, valuePaint)

        val segments = 20
        val litCount = (fraction * segments).toInt().coerceIn(0, segments)
        val barTop = 38f
        val barH = (height - barTop - 6f).coerceAtLeast(18f)
        val padX = barH * 0.48f
        val step = ((w - padX * 2f) / segments).coerceAtLeast(4f)
        val barW = (step * 0.54f).coerceIn(5f, 12f)
        val centerY = barTop + barH / 2f

        for (i in 0 until segments) {
            val cx = padX + step * (i + 0.5f)
            canvas.save()
            canvas.translate(cx, centerY)
            canvas.skew(DUAL_SLASH_SKEW_X, 0f)
            rect.set(-barW / 2f, -barH / 2f, barW / 2f, barH / 2f)
            canvas.drawRoundRect(rect, 3f, 3f, if (i < litCount) litPaint else offPaint)
            canvas.restore()
        }
    }
}

/**
 * Low-latency custom View acting as a full 1920x1080 DualShock 4 Touchpad
 * styled with the AegisPS4 Design System tokens.
 */
class Ds4TouchpadView(
    context: Context,
    private val onTouchUpdate: (down: Boolean, tx: Int, ty: Int) -> Unit,
) : View(context) {

    private var touchDown = false
    private var lastNormX = 0.5f
    private var lastNormY = 0.5f
    private var lastTx = 960
    private var lastTy = 540

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = DualPalette.superficie
        style = Paint.Style.FILL
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = DualPalette.linea
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = DualPalette.lineaSuave
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = DualPalette.corte
        style = Paint.Style.FILL
    }
    private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(80, 29, 136, 232)
        style = Paint.Style.FILL
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = DualPalette.acero
        textSize = 24f
        typeface = Typeface.MONOSPACE
        textAlign = Paint.Align.CENTER
    }
    private val bounds = RectF()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val pad = 6f
        bounds.set(pad, pad, width - pad, height - pad)
        canvas.drawRoundRect(bounds, 24f, 24f, bgPaint)
        canvas.drawRoundRect(bounds, 24f, 24f, borderPaint)

        val cols = 5
        val rows = 3
        for (i in 1 until cols) {
            val x = pad + (bounds.width() * i / cols)
            canvas.drawLine(x, pad + 12f, x, height - pad - 12f, gridPaint)
        }
        for (j in 1 until rows) {
            val y = pad + (bounds.height() * j / rows)
            canvas.drawLine(pad + 12f, y, width - pad - 12f, y, gridPaint)
        }

        val statusText = if (touchDown) {
            "PANEL TÁCTIL · ($lastTx, $lastTy)"
        } else {
            "PANEL TÁCTIL 1920×1080"
        }
        canvas.drawText(statusText, width / 2f, height / 2f + 8f, labelPaint)

        if (touchDown) {
            val cx = pad + lastNormX * bounds.width()
            val cy = pad + lastNormY * bounds.height()
            canvas.drawCircle(cx, cy, 42f, haloPaint)
            canvas.drawCircle(cx, cy, 14f, dotPaint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val w = width.coerceAtLeast(1).toFloat()
        val h = height.coerceAtLeast(1).toFloat()
        val normX = (event.x / w).coerceIn(0f, 1f)
        val normY = (event.y / h).coerceIn(0f, 1f)
        val (tx, ty) = ControllerSnapshot.normalizeTouch(normX, normY)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                touchDown = true
                lastNormX = normX
                lastNormY = normY
                lastTx = tx
                lastTy = ty
                onTouchUpdate(true, tx, ty)
                invalidate()
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                touchDown = false
                onTouchUpdate(false, tx, ty)
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}

/**
 * Screen 6 — Doble pantalla (AYN Thor 3.92" bottom AMOLED):
 * - Top bar: game name + session timer
 * - Middle: Giant glowing FPS + 20-slash GPU/CPU/Temp bars + DS4 Touchpad
 * - Bottom: 4 large touch buttons (Guardar, Cargar, Captura, Pausa) + latest notice line.
 */
class ThorCompanionPresentation(
    outerContext: Context,
    display: Display,
    private val onTouchpadChanged: (down: Boolean, tx: Int, ty: Int, buttonMask: Long) -> Unit,
    private val onQuickMenuPressed: () -> Unit,
    private val onSaveStatePressed: () -> Unit = {},
    private val onLoadStatePressed: () -> Unit = {},
    private val onCapturePressed: () -> Unit = {},
) : Presentation(outerContext, display) {

    private var gameTitleView: TextView? = null
    private var timerView: TextView? = null
    private var fpsBigView: TextView? = null
    private var gpuMeter: SlashMeterView? = null
    private var cpuMeter: SlashMeterView? = null
    private var tempMeter: SlashMeterView? = null
    private var noticeView: TextView? = null
    private var currentButtonMask: Long = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = object : LinearLayout(context) {
            private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
                super.onSizeChanged(w, h, oldw, oldh)
                val r = maxOf(w, h).coerceAtLeast(1) * 1.1f
                bgPaint.shader = RadialGradient(
                    w * 0.08f,
                    h * 0.06f,
                    r,
                    intArrayOf(DualPalette.indigo, DualPalette.marino, DualPalette.abismo),
                    floatArrayOf(0f, 0.38f, 0.78f),
                    Shader.TileMode.CLAMP,
                )
            }

            override fun dispatchDraw(canvas: Canvas) {
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)
                super.dispatchDraw(canvas)
            }
        }.apply {
            orientation = LinearLayout.VERTICAL
            setWillNotDraw(false)
            setPadding(24, 18, 24, 16)
        }

        // Top header: A4 mark + game name + session timer
        val headerRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, 12)
        }

        val brandPill = TextView(context).apply {
            text = "A4"
            setTextColor(DualPalette.corte)
            textSize = 15f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setPadding(14, 6, 14, 6)
            background = GradientDrawable().apply {
                setColor(DualPalette.panel)
                cornerRadius = 14f
                setStroke(2, DualPalette.linea)
            }
        }
        val titleTv = TextView(context).apply {
            text = "AegisPS4"
            setTextColor(DualPalette.blanco)
            textSize = 16f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setPadding(14, 0, 12, 0)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        gameTitleView = titleTv

        val timerTv = TextView(context).apply {
            text = "SESIÓN 00:00"
            setTextColor(DualPalette.corte)
            textSize = 13f
            typeface = Typeface.MONOSPACE
        }
        timerView = timerTv

        headerRow.addView(brandPill)
        headerRow.addView(titleTv)
        headerRow.addView(timerTv)
        root.addView(headerRow)

        // Middle split: Left = Giant FPS + 20-slash GPU/CPU/Temp bars | Right = DS4 Touchpad
        val middleRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f,
            )
        }

        val telemetryCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1.15f).apply {
                marginEnd = 18
            }
        }

        val fpsRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.BOTTOM
        }
        val fpsTv = TextView(context).apply {
            text = "0"
            setTextColor(DualPalette.blanco)
            textSize = 44f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setShadowLayer(22f, 0f, 0f, Color.argb(90, 244, 247, 255))
        }
        fpsBigView = fpsTv
        val fpsUnit = TextView(context).apply {
            text = " CUADROS/S"
            setTextColor(DualPalette.corte)
            textSize = 12f
            typeface = Typeface.MONOSPACE
            setPadding(4, 0, 0, 10)
        }
        fpsRow.addView(fpsTv)
        fpsRow.addView(fpsUnit)
        telemetryCol.addView(fpsRow)

        val gpuBar = SlashMeterView(context, "GPU", DualPalette.gpu).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val cpuBar = SlashMeterView(context, "CPU", DualPalette.cpu).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val tempBar = SlashMeterView(context, "TEMP", DualPalette.temp).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        gpuMeter = gpuBar
        cpuMeter = cpuBar
        tempMeter = tempBar

        telemetryCol.addView(gpuBar)
        telemetryCol.addView(cpuBar)
        telemetryCol.addView(tempBar)
        middleRow.addView(telemetryCol)

        val touchpad = Ds4TouchpadView(context) { down, tx, ty ->
            onTouchpadChanged(down, tx, ty, currentButtonMask)
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
        }
        middleRow.addView(touchpad)
        root.addView(middleRow)

        // 4 large buttons: Guardar, Cargar, Captura, Pausa
        val buttonRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, 14, 0, 10)
        }
        buttonRow.addView(createActionButton("Guardar", highlight = false) { onSaveStatePressed() })
        buttonRow.addView(createActionButton("Cargar", highlight = false) { onLoadStatePressed() })
        buttonRow.addView(createActionButton("Captura", highlight = false) { onCapturePressed() })
        buttonRow.addView(createActionButton("Pausa", highlight = true) { onQuickMenuPressed() })
        root.addView(buttonRow)

        // Single status notice line
        val noticeTv = TextView(context).apply {
            text = "DOBLE PANTALLA AYN THOR ACTIVA"
            setTextColor(DualPalette.acero)
            textSize = 11f
            typeface = Typeface.MONOSPACE
            maxLines = 1
        }
        noticeView = noticeTv
        root.addView(noticeTv)

        setContentView(root)
    }

    fun updateTelemetry(telemetry: CompanionTelemetry) {
        gameTitleView?.text = telemetry.gameTitle
        timerView?.text = "SESIÓN ${telemetry.sessionTimeFormatted}"
        fpsBigView?.text = telemetry.fps.toString()
        gpuMeter?.update("${telemetry.gpuPercent}%", telemetry.gpuPercent / 100f)
        val memLabel = telemetry.memory?.let { "${it.usagePercent}% (${it.usedMb} MB)" } ?: "${telemetry.cpuPercent}%"
        cpuMeter?.update(memLabel, telemetry.cpuPercent / 100f)
        val tempFrac = ((telemetry.tempCelsius - 20f) / 65f).coerceIn(0.08f, 1f)
        tempMeter?.update("${telemetry.tempCelsius}°C", tempFrac)
        noticeView?.text = telemetry.latestNotice.uppercase()
    }

    private fun createActionButton(
        label: String,
        highlight: Boolean,
        onClick: () -> Unit,
    ): Button =
        Button(context).apply {
            text = label
            isAllCaps = false
            setTextColor(if (highlight) DualPalette.marino else DualPalette.blanco)
            textSize = 14f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            background = GradientDrawable().apply {
                setColor(if (highlight) DualPalette.blanco else DualPalette.superficie)
                cornerRadius = 999f
                setStroke(2, if (highlight) DualPalette.blanco else DualPalette.linea)
            }
            layoutParams = LinearLayout.LayoutParams(0, 108, 1f).apply {
                marginEnd = 10
            }
            setOnClickListener { onClick() }
        }
}
