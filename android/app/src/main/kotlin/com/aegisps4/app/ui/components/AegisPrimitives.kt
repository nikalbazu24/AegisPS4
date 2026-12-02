// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project
// SPDX-License-Identifier: GPL-2.0-or-later

package com.aegisps4.app.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aegisps4.app.ui.theme.AegisColors
import com.aegisps4.app.ui.theme.AegisEasing
import com.aegisps4.app.ui.theme.AegisTextStyles
import com.aegisps4.app.ui.theme.CompatLevel
import com.aegisps4.app.ui.theme.InterFamily
import com.aegisps4.app.ui.theme.JetBrainsMonoFamily
import com.aegisps4.app.ui.theme.RubikFamily
import kotlin.math.abs
import kotlin.math.tan

// Exact 50° inclination from horizontal => skewX(-40°) => -tan(40°)
private const val SLASH_SKEW_X = -0.83909965f // -tan(40 deg)

/**
 * Draws a single signature 50° Aegis slash ("el corte").
 * Never any other angle (per DESIGN_SYSTEM.md).
 */
fun DrawScope.drawAegisSlash(
    centerX: Float,
    centerY: Float,
    barWidth: Float,
    barHeight: Float,
    color: Color,
    lit: Boolean,
    glowColor: Color = AegisColors.CorteBorde,
    alpha: Float = 1f,
) {
    val corner = (barWidth * 0.4f).coerceAtLeast(2f)
    if (lit) {
        // Multi-pass soft cyan glow (8–20 dp visual bloom)
        for (layer in 3 downTo 1) {
            val spread = layer * barWidth * 0.85f
            val layerAlpha = (0.14f / layer) * alpha
            withTransform({
                translate(left = centerX, top = centerY)
                transform(
                    androidx.compose.ui.graphics.Matrix().apply {
                        this[0, 1] = SLASH_SKEW_X
                    },
                )
            }) {
                drawRoundRect(
                    color = glowColor.copy(alpha = layerAlpha),
                    topLeft = Offset(-barWidth / 2f - spread, -barHeight / 2f - spread * 0.5f),
                    size = Size(barWidth + spread * 2f, barHeight + spread),
                    cornerRadius = CornerRadius(corner + spread * 0.5f),
                )
            }
        }
    }

    withTransform({
        translate(left = centerX, top = centerY)
        transform(
            androidx.compose.ui.graphics.Matrix().apply {
                this[0, 1] = SLASH_SKEW_X
            },
        )
    }) {
        drawRoundRect(
            color = if (lit) color.copy(alpha = alpha) else AegisColors.CorteApagado.copy(alpha = alpha),
            topLeft = Offset(-barWidth / 2f, -barHeight / 2f),
            size = Size(barWidth, barHeight),
            cornerRadius = CornerRadius(corner),
        )
    }
}

/**
 * Single 50° cyan slash indicator for active menu/list items.
 */
@Composable
fun AegisSlash(
    modifier: Modifier = Modifier,
    width: Dp = 5.dp,
    height: Dp = 18.dp,
    lit: Boolean = true,
    color: Color = AegisColors.Corte,
    glowColor: Color = AegisColors.CorteBorde,
) {
    val canvasW = width + height * 0.9f
    Canvas(modifier = modifier.size(width = canvasW, height = height + 6.dp)) {
        drawAegisSlash(
            centerX = size.width / 2f,
            centerY = size.height / 2f,
            barWidth = width.toPx(),
            barHeight = height.toPx(),
            color = color,
            lit = lit,
            glowColor = glowColor,
        )
    }
}

/**
 * 5-slash compatibility rating meter + optional uppercase label.
 */
@Composable
fun AegisCompatSlashes(
    compat: CompatLevel,
    modifier: Modifier = Modifier,
    showLabel: Boolean = true,
    barWidth: Dp = 5.dp,
    barHeight: Dp = 16.dp,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Canvas(modifier = Modifier.size(width = 76.dp, height = barHeight + 8.dp)) {
            val bw = barWidth.toPx()
            val bh = barHeight.toPx()
            val step = (size.width - bh * 0.9f) / 5f
            val startX = bh * 0.45f + step * 0.5f
            for (i in 0 until 5) {
                drawAegisSlash(
                    centerX = startX + i * step,
                    centerY = size.height / 2f,
                    barWidth = bw,
                    barHeight = bh,
                    color = compat.color,
                    lit = i < compat.level,
                    glowColor = compat.color,
                )
            }
        }
        if (showLabel) {
            Text(
                text = compat.label,
                style = AegisTextStyles.MonoLabel.copy(color = compat.color),
            )
        }
    }
}

/**
 * 20-segment 50° slash telemetry bar for GPU / CPU / Temperature.
 */
@Composable
fun AegisTelemetrySlashBar(
    label: String,
    valueText: String,
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier,
    segments: Int = 20,
) {
    val clamped = fraction.coerceIn(0f, 1f)
    val litCount = (clamped * segments).toInt().coerceIn(0, segments)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = label.uppercase(), style = AegisTextStyles.MonoLabel)
            Text(
                text = valueText,
                style = AegisTextStyles.MonoLabel.copy(color = color),
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp),
        ) {
            val bh = 14.dp.toPx()
            val padX = bh * 0.45f
            val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
            val step = usableW / segments
            val bw = (step * 0.56f).coerceIn(3.dp.toPx(), 6.dp.toPx())
            for (i in 0 until segments) {
                drawAegisSlash(
                    centerX = padX + step * (i + 0.5f),
                    centerY = size.height / 2f,
                    barWidth = bw,
                    barHeight = bh,
                    color = color,
                    lit = i < litCount,
                    glowColor = color,
                )
            }
        }
    }
}

/**
 * 5 sequential pulsing slashes (25% -> 100% opacity, 1.2s period, 150ms stagger).
 */
@Composable
fun AegisLoadingSlashes(
    modifier: Modifier = Modifier,
    barWidth: Dp = 5.dp,
    barHeight: Dp = 18.dp,
) {
    val infinite = rememberInfiniteTransition(label = "aegis_loading_slashes")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = AegisEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "slash_phase",
    )

    Canvas(modifier = modifier.size(width = 86.dp, height = barHeight + 10.dp)) {
        val bw = barWidth.toPx()
        val bh = barHeight.toPx()
        val step = (size.width - bh * 0.9f) / 5f
        val startX = bh * 0.45f + step * 0.5f
        for (i in 0 until 5) {
            // 150ms stagger out of 1200ms = 0.125 phase offset per slash
            val shifted = ((phase - i * 0.125f) % 1f + 1f) % 1f
            val wave = if (shifted < 0.5f) shifted * 2f else (1f - shifted) * 2f
            val alpha = 0.25f + 0.75f * wave
            drawAegisSlash(
                centerX = startX + i * step,
                centerY = size.height / 2f,
                barWidth = bw,
                barHeight = bh,
                color = AegisColors.Corte,
                lit = true,
                glowColor = AegisColors.CorteBorde,
                alpha = alpha,
            )
        }
    }
}

/**
 * Gamepad focus outline: 2 dp cyan contour separated 3 dp from the element.
 */
fun Modifier.aegisFocusable(
    cornerRadius: Dp = 999.dp,
    onFocused: (() -> Unit)? = null,
): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    this
        .onFocusChanged { state ->
            focused = state.isFocused
            if (state.isFocused) onFocused?.invoke()
        }
        .drawBehind {
            if (focused) {
                val gap = 3.dp.toPx()
                val stroke = 2.dp.toPx()
                val cr = if (cornerRadius >= 500.dp) size.height / 2f + gap else cornerRadius.toPx() + gap
                drawRoundRect(
                    color = AegisColors.Corte,
                    topLeft = Offset(-gap, -gap),
                    size = Size(size.width + gap * 2f, size.height + gap * 2f),
                    cornerRadius = CornerRadius(cr, cr),
                    style = Stroke(width = stroke),
                )
            }
        }
        .focusable()
}

/**
 * Single luminous white primary CTA button per screen (48–52 dp tall, 0 0 26 dp white glow @ 30%).
 */
@Composable
fun AegisPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: AegisIconKind? = null,
) {
    val bgColor = if (enabled) AegisColors.Blanco else AegisColors.Acero.copy(alpha = 0.35f)
    val fgColor = if (enabled) AegisColors.Abismo else AegisColors.Niebla

    Box(
        modifier = modifier
            .height(44.dp)
            .drawBehind {
                if (enabled) {
                    val glowLayers = listOf(12.dp to 0.12f, 20.dp to 0.08f)
                    for ((spreadDp, a) in glowLayers) {
                        val s = spreadDp.toPx() * 0.40f
                        drawRoundRect(
                            color = AegisColors.Blanco.copy(alpha = a),
                            topLeft = Offset(-s, -s),
                            size = Size(size.width + s * 2f, size.height + s * 2f),
                            cornerRadius = CornerRadius((size.height + s * 2f) / 2f),
                        )
                    }
                }
            }
            .aegisFocusable(cornerRadius = 999.dp)
            .clip(CircleShape)
            .background(bgColor)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 22.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (icon != null) {
                AegisStrokeIcon(kind = icon, color = fgColor, size = 16.dp)
            }
            Text(
                text = text,
                fontFamily = InterFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = fgColor,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/**
 * Secondary pill button (`Superficie` background + `Linea` border, fixed 42 dp height).
 */
@Composable
fun AegisSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cyanBorder: Boolean = false,
    enabled: Boolean = true,
    icon: AegisIconKind? = null,
) {
    val borderColor = if (cyanBorder) AegisColors.Corte else AegisColors.Linea
    val textColor = when {
        !enabled -> AegisColors.Acero
        cyanBorder -> AegisColors.Corte
        else -> AegisColors.Blanco
    }

    Box(
        modifier = modifier
            .height(42.dp)
            .aegisFocusable(cornerRadius = 999.dp)
            .clip(CircleShape)
            .background(AegisColors.Superficie)
            .border(1.5.dp, borderColor, CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (icon != null) {
                AegisStrokeIcon(kind = icon, color = textColor, size = 15.dp)
            }
            Text(
                text = text,
                fontFamily = InterFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 13.5.sp,
                color = textColor,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/**
 * Filter / option pill chip (active: Panel + cyan border + cyan text).
 */
@Composable
fun AegisPillChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 40.dp)
            .aegisFocusable(cornerRadius = 999.dp)
            .clip(CircleShape)
            .background(if (selected) AegisColors.Panel else AegisColors.Superficie.copy(alpha = 0.7f))
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) AegisColors.Corte else AegisColors.LineaSuave,
                shape = CircleShape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontFamily = InterFamily,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            fontSize = 13.sp,
            color = if (selected) AegisColors.Corte else AegisColors.Niebla,
        )
    }
}

/**
 * Custom Aegis toggle switch: Superficie when off, CorteBorde glow when on.
 */
@Composable
fun AegisToggleSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(width = 52.dp, height = 30.dp)
            .aegisFocusable(cornerRadius = 999.dp)
            .clip(CircleShape)
            .background(if (checked) AegisColors.CorteBorde else AegisColors.Superficie)
            .border(1.dp, if (checked) AegisColors.Corte else AegisColors.Linea, CircleShape)
            .clickable { onCheckedChange(!checked) }
            .padding(4.dp),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(if (checked) AegisColors.Blanco else AegisColors.Acero),
        )
    }
}

/**
 * Text logo: "Aegis" in crisp silver-white SemiBold + "PS4" in Lightbar Cyan Light/Medium.
 */
@Composable
fun AegisWordmark(
    fontSize: TextUnit = 28.sp,
    modifier: Modifier = Modifier,
) {
    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(color = AegisColors.Blanco, fontWeight = FontWeight.SemiBold)) { append("Aegis") }
            withStyle(SpanStyle(color = AegisColors.Corte, fontWeight = FontWeight.Light)) { append("PS4") }
        },
        style = TextStyle(
            fontFamily = InterFamily,
            fontSize = fontSize,
            letterSpacing = (-0.6).sp,
            shadow = Shadow(
                color = AegisColors.CorteBorde.copy(alpha = 0.28f),
                offset = Offset.Zero,
                blurRadius = 18f,
            ),
        ),
        modifier = modifier,
    )
}

/**
 * Fallback procedural cover art for games without icon0.png:
 * dark rich gradient background + glowing 50° angled color band.
 */
@Composable
fun AegisProceduralCover(
    title: String,
    titleId: String,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val palettes = remember {
        listOf(
            Triple(Color(0xFF0A1242), Color(0xFF050A24), AegisColors.Corte),
            Triple(Color(0xFF1A1044), Color(0xFF080820), Color(0xFFC9A2FF)),
            Triple(Color(0xFF0A2438), Color(0xFF040D1E), AegisColors.CompatPerfecto),
            Triple(Color(0xFF28142E), Color(0xFF0E081A), Color(0xFFFFC24D)),
        )
    }
    val idx = abs(titleId.hashCode()) % palettes.size
    val (bgTop, bgBottom, accent) = palettes[idx]

    Box(
        modifier = modifier
            .background(Brush.linearGradient(listOf(bgTop, bgBottom)))
            .drawBehind {
                // Signature glowing 50° diagonal band
                val cx = size.width * 0.56f
                val cy = size.height * 0.48f
                drawAegisSlash(
                    centerX = cx,
                    centerY = cy,
                    barWidth = size.width * 0.16f,
                    barHeight = size.height * 1.45f,
                    color = accent,
                    lit = true,
                    glowColor = accent,
                    alpha = 0.85f,
                )
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.55f to Color.Transparent,
                        1.0f to AegisColors.Abismo.copy(alpha = 0.92f),
                    ),
                )
                .padding(if (compact) 10.dp else 18.dp),
            verticalArrangement = Arrangement.Bottom,
        ) {
            Text(
                text = titleId,
                style = AegisTextStyles.MonoLabel.copy(
                    color = accent,
                    fontSize = if (compact) 9.sp else 11.sp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = title,
                fontFamily = RubikFamily,
                fontWeight = FontWeight.Bold,
                fontSize = if (compact) 12.sp else 20.sp,
                lineHeight = if (compact) 15.sp else 24.sp,
                color = AegisColors.Blanco,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

enum class AegisIconKind {
    LIBRARY,
    INSTALL,
    SETTINGS,
    PROFILE,
    PLAY,
    BACK,
    GRAPHICS,
    CPU,
    AUDIO,
    CONTROLS,
    FILES,
    DUAL_SCREEN,
    SAVE,
    LOAD,
    CAPTURE,
    PAUSE,
    EXIT,
    INFO,
}

/**
 * Crisp 1.7 dp stroke-only custom icons (no fills, no emojis, no Sony symbols).
 */
@Composable
fun AegisStrokeIcon(
    kind: AegisIconKind,
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val sw = 1.7.dp.toPx()
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = this.size.width
        val h = this.size.height

        when (kind) {
            AegisIconKind.LIBRARY -> {
                val gap = w * 0.14f
                val cell = (w - gap * 3f) / 2f
                val cr = CornerRadius(cell * 0.25f)
                drawRoundRect(color, Offset(gap, gap), Size(cell, cell), cr, style = stroke)
                drawRoundRect(color, Offset(gap * 2f + cell, gap), Size(cell, cell), cr, style = stroke)
                drawRoundRect(color, Offset(gap, gap * 2f + cell), Size(cell, cell), cr, style = stroke)
                drawRoundRect(color, Offset(gap * 2f + cell, gap * 2f + cell), Size(cell, cell), cr, style = stroke)
            }

            AegisIconKind.INSTALL -> {
                drawLine(color, Offset(w * 0.5f, h * 0.16f), Offset(w * 0.5f, h * 0.66f), sw, StrokeCap.Round)
                val arrow = Path().apply {
                    moveTo(w * 0.30f, h * 0.48f)
                    lineTo(w * 0.50f, h * 0.68f)
                    lineTo(w * 0.70f, h * 0.48f)
                }
                drawPath(arrow, color, style = stroke)
                val tray = Path().apply {
                    moveTo(w * 0.18f, h * 0.68f)
                    lineTo(w * 0.18f, h * 0.84f)
                    lineTo(w * 0.82f, h * 0.84f)
                    lineTo(w * 0.82f, h * 0.68f)
                }
                drawPath(tray, color, style = stroke)
            }

            AegisIconKind.SETTINGS -> {
                drawCircle(color, radius = w * 0.18f, center = Offset(w * 0.5f, h * 0.5f), style = stroke)
                drawCircle(color, radius = w * 0.36f, center = Offset(w * 0.5f, h * 0.5f), style = stroke)
                drawLine(color, Offset(w * 0.5f, h * 0.08f), Offset(w * 0.5f, h * 0.18f), sw, StrokeCap.Round)
                drawLine(color, Offset(w * 0.5f, h * 0.82f), Offset(w * 0.5f, h * 0.92f), sw, StrokeCap.Round)
                drawLine(color, Offset(w * 0.08f, h * 0.5f), Offset(w * 0.18f, h * 0.5f), sw, StrokeCap.Round)
                drawLine(color, Offset(w * 0.82f, h * 0.5f), Offset(w * 0.92f, h * 0.5f), sw, StrokeCap.Round)
            }

            AegisIconKind.PROFILE -> {
                drawCircle(color, radius = w * 0.18f, center = Offset(w * 0.5f, h * 0.32f), style = stroke)
                val arc = Path().apply {
                    moveTo(w * 0.20f, h * 0.84f)
                    cubicTo(w * 0.20f, h * 0.58f, w * 0.80f, h * 0.58f, w * 0.80f, h * 0.84f)
                }
                drawPath(arc, color, style = stroke)
            }

            AegisIconKind.PLAY -> {
                val tri = Path().apply {
                    moveTo(w * 0.26f, h * 0.18f)
                    lineTo(w * 0.82f, h * 0.50f)
                    lineTo(w * 0.26f, h * 0.82f)
                    close()
                }
                drawPath(tri, color, style = stroke)
            }

            AegisIconKind.BACK -> {
                val p = Path().apply {
                    moveTo(w * 0.62f, h * 0.20f)
                    lineTo(w * 0.30f, h * 0.50f)
                    lineTo(w * 0.62f, h * 0.80f)
                }
                drawPath(p, color, style = stroke)
            }

            AegisIconKind.GRAPHICS -> {
                drawRoundRect(color, Offset(w * 0.12f, h * 0.18f), Size(w * 0.76f, h * 0.52f), CornerRadius(w * 0.1f), style = stroke)
                drawLine(color, Offset(w * 0.34f, h * 0.84f), Offset(w * 0.66f, h * 0.84f), sw, StrokeCap.Round)
                drawLine(color, Offset(w * 0.50f, h * 0.70f), Offset(w * 0.50f, h * 0.84f), sw, StrokeCap.Round)
            }

            AegisIconKind.CPU -> {
                drawRoundRect(color, Offset(w * 0.24f, h * 0.24f), Size(w * 0.52f, h * 0.52f), CornerRadius(w * 0.08f), style = stroke)
                for (pos in listOf(0.38f, 0.62f)) {
                    drawLine(color, Offset(w * pos, h * 0.10f), Offset(w * pos, h * 0.24f), sw, StrokeCap.Round)
                    drawLine(color, Offset(w * pos, h * 0.76f), Offset(w * pos, h * 0.90f), sw, StrokeCap.Round)
                    drawLine(color, Offset(w * 0.10f, h * pos), Offset(w * 0.24f, h * pos), sw, StrokeCap.Round)
                    drawLine(color, Offset(w * 0.76f, h * pos), Offset(w * 0.90f, h * pos), sw, StrokeCap.Round)
                }
            }

            AegisIconKind.AUDIO -> {
                val speaker = Path().apply {
                    moveTo(w * 0.18f, h * 0.38f)
                    lineTo(w * 0.36f, h * 0.38f)
                    lineTo(w * 0.58f, h * 0.20f)
                    lineTo(w * 0.58f, h * 0.80f)
                    lineTo(w * 0.36f, h * 0.62f)
                    lineTo(w * 0.18f, h * 0.62f)
                    close()
                }
                drawPath(speaker, color, style = stroke)
                drawLine(color, Offset(w * 0.74f, h * 0.36f), Offset(w * 0.74f, h * 0.64f), sw, StrokeCap.Round)
                drawLine(color, Offset(w * 0.86f, h * 0.26f), Offset(w * 0.86f, h * 0.74f), sw, StrokeCap.Round)
            }

            AegisIconKind.CONTROLS -> {
                drawRoundRect(color, Offset(w * 0.12f, h * 0.26f), Size(w * 0.76f, h * 0.48f), CornerRadius(w * 0.22f), style = stroke)
                drawLine(color, Offset(w * 0.26f, h * 0.50f), Offset(w * 0.42f, h * 0.50f), sw, StrokeCap.Round)
                drawLine(color, Offset(w * 0.34f, h * 0.42f), Offset(w * 0.34f, h * 0.58f), sw, StrokeCap.Round)
                drawCircle(color, radius = w * 0.05f, center = Offset(w * 0.66f, h * 0.44f), style = stroke)
                drawCircle(color, radius = w * 0.05f, center = Offset(w * 0.74f, h * 0.56f), style = stroke)
            }

            AegisIconKind.FILES -> {
                val folder = Path().apply {
                    moveTo(w * 0.14f, h * 0.24f)
                    lineTo(w * 0.44f, h * 0.24f)
                    lineTo(w * 0.52f, h * 0.34f)
                    lineTo(w * 0.86f, h * 0.34f)
                    lineTo(w * 0.86f, h * 0.78f)
                    lineTo(w * 0.14f, h * 0.78f)
                    close()
                }
                drawPath(folder, color, style = stroke)
            }

            AegisIconKind.DUAL_SCREEN -> {
                drawRoundRect(color, Offset(w * 0.14f, h * 0.14f), Size(w * 0.72f, h * 0.34f), CornerRadius(w * 0.08f), style = stroke)
                drawRoundRect(color, Offset(w * 0.22f, h * 0.58f), Size(w * 0.56f, h * 0.28f), CornerRadius(w * 0.08f), style = stroke)
            }

            AegisIconKind.SAVE -> {
                drawRoundRect(color, Offset(w * 0.18f, h * 0.16f), Size(w * 0.64f, h * 0.68f), CornerRadius(w * 0.08f), style = stroke)
                drawRect(color, Offset(w * 0.32f, h * 0.16f), Size(w * 0.36f, h * 0.22f), style = stroke)
                drawRect(color, Offset(w * 0.30f, h * 0.54f), Size(w * 0.40f, h * 0.30f), style = stroke)
            }

            AegisIconKind.LOAD -> {
                val p = Path().apply {
                    moveTo(w * 0.22f, h * 0.42f)
                    lineTo(w * 0.50f, h * 0.16f)
                    lineTo(w * 0.78f, h * 0.42f)
                }
                drawPath(p, color, style = stroke)
                drawLine(color, Offset(w * 0.50f, h * 0.18f), Offset(w * 0.50f, h * 0.72f), sw, StrokeCap.Round)
                drawLine(color, Offset(w * 0.20f, h * 0.84f), Offset(w * 0.80f, h * 0.84f), sw, StrokeCap.Round)
            }

            AegisIconKind.CAPTURE -> {
                drawRoundRect(color, Offset(w * 0.14f, h * 0.26f), Size(w * 0.72f, h * 0.52f), CornerRadius(w * 0.10f), style = stroke)
                drawCircle(color, radius = w * 0.16f, center = Offset(w * 0.50f, h * 0.52f), style = stroke)
                drawLine(color, Offset(w * 0.34f, h * 0.26f), Offset(w * 0.42f, h * 0.16f), sw, StrokeCap.Round)
                drawLine(color, Offset(w * 0.42f, h * 0.16f), Offset(w * 0.58f, h * 0.16f), sw, StrokeCap.Round)
                drawLine(color, Offset(w * 0.58f, h * 0.16f), Offset(w * 0.66f, h * 0.26f), sw, StrokeCap.Round)
            }

            AegisIconKind.PAUSE -> {
                drawLine(color, Offset(w * 0.36f, h * 0.20f), Offset(w * 0.36f, h * 0.80f), sw, StrokeCap.Round)
                drawLine(color, Offset(w * 0.64f, h * 0.20f), Offset(w * 0.64f, h * 0.80f), sw, StrokeCap.Round)
            }

            AegisIconKind.EXIT -> {
                val frame = Path().apply {
                    moveTo(w * 0.54f, h * 0.18f)
                    lineTo(w * 0.20f, h * 0.18f)
                    lineTo(w * 0.20f, h * 0.82f)
                    lineTo(w * 0.54f, h * 0.82f)
                }
                drawPath(frame, color, style = stroke)
                drawLine(color, Offset(w * 0.42f, h * 0.50f), Offset(w * 0.84f, h * 0.50f), sw, StrokeCap.Round)
                val head = Path().apply {
                    moveTo(w * 0.68f, h * 0.34f)
                    lineTo(w * 0.84f, h * 0.50f)
                    lineTo(w * 0.68f, h * 0.66f)
                }
                drawPath(head, color, style = stroke)
            }

            AegisIconKind.INFO -> {
                drawCircle(color, radius = w * 0.38f, center = Offset(w * 0.50f, h * 0.50f), style = stroke)
                drawLine(color, Offset(w * 0.50f, h * 0.46f), Offset(w * 0.50f, h * 0.70f), sw, StrokeCap.Round)
                drawCircle(color, radius = w * 0.03f, center = Offset(w * 0.50f, h * 0.32f), style = stroke)
            }
        }
    }
}
