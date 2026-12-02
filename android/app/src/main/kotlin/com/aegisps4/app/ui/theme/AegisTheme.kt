// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project
// SPDX-License-Identifier: GPL-2.0-or-later

package com.aegisps4.app.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.aegisps4.app.R

/**
 * Official AegisPS4 design tokens (see docs/DESIGN_SYSTEM.md).
 */
object AegisColors {
    val Abismo = Color(0xFF020A2E)
    val Marino = Color(0xFF07114A)
    val Indigo = Color(0xFF1F2688)
    val Panel = Color(0xFF0E1A66)
    val Superficie = Color(0xFF0A1452)
    val LineaSuave = Color(0xFF1A2470)
    val CorteApagado = Color(0xFF22306E)
    val Linea = Color(0xFF2A3A9A)
    val Blanco = Color(0xFFF4F7FF)
    val Niebla = Color(0xFFB4BEE8)
    val Acero = Color(0xFF8590C8)
    val Corte = Color(0xFF7DE8FA)
    val CorteBorde = Color(0xFF1D88E8)
    val Peligro = Color(0xFFFF9A8F)

    // Telemetry meters
    val MeterGpu = Color(0xFF7DE8FA)
    val MeterCpu = Color(0xFF9FA9FF)
    val MeterTemp = Color(0xFFFFC24D)

    // Compatibility palette
    val CompatPerfecto = Color(0xFF6CF0C2)
    val CompatJugable = Color(0xFF7DE8FA)
    val CompatConFallos = Color(0xFFFFC24D)
    val CompatSoloArranca = Color(0xFFC9A2FF)
    val CompatNoArranca = Color(0xFF8590C8)
}

enum class CompatLevel(
    val level: Int,
    val label: String,
    val color: Color,
    val description: String,
) {
    PERFECTO(5, "PERFECTO", AegisColors.CompatPerfecto, "De principio a fin, sin fallos"),
    JUGABLE(4, "JUGABLE", AegisColors.CompatJugable, "Detalles menores"),
    CON_FALLOS(3, "CON FALLOS", AegisColors.CompatConFallos, "Se termina con problemas"),
    SOLO_ARRANCA(2, "SOLO ARRANCA", AegisColors.CompatSoloArranca, "Llega al menú, pero no se puede jugar"),
    NO_ARRANCA(1, "NO ARRANCA", AegisColors.CompatNoArranca, "No inicia o sin probar"),
    ;

    companion object {
        fun inferForTitle(titleId: String): CompatLevel = when (titleId.uppercase()) {
            "CUSA08692", "CUSA08495", "CUSA08526" -> PERFECTO // Dark Souls Remastered
            "CUSA01623", "CUSA01715", "CUSA01624" -> JUGABLE  // God of War III Remastered
            "CUSA00900", "CUSA00207", "CUSA03173", "CUSA00208" -> JUGABLE // Bloodborne
            else -> CON_FALLOS
        }
    }
}

/**
 * Base motion curve from spec: cubic-bezier(.2, .7, .1, 1). Nothing bounces.
 */
val AegisEasing = CubicBezierEasing(0.2f, 0.7f, 0.1f, 1f)

@OptIn(ExperimentalTextApi::class)
val RubikFamily = FontFamily(
    Font(
        resId = R.font.rubik,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700)),
    ),
    Font(
        resId = R.font.rubik,
        weight = FontWeight.ExtraBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(800)),
    ),
)

@OptIn(ExperimentalTextApi::class)
val InterFamily = FontFamily(
    Font(
        resId = R.font.inter,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400)),
    ),
    Font(
        resId = R.font.inter,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600)),
    ),
    Font(
        resId = R.font.inter,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700)),
    ),
)

@OptIn(ExperimentalTextApi::class)
val JetBrainsMonoFamily = FontFamily(
    Font(
        resId = R.font.jetbrains_mono,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400)),
    ),
    Font(
        resId = R.font.jetbrains_mono,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600)),
    ),
)

object AegisTextStyles {
    val HeroTitle = TextStyle(
        fontFamily = RubikFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 34.sp,
        lineHeight = 38.sp,
        color = AegisColors.Blanco,
        shadow = Shadow(
            color = AegisColors.Blanco.copy(alpha = 0.33f),
            offset = Offset.Zero,
            blurRadius = 36f,
        ),
    )

    val SectionTitle = TextStyle(
        fontFamily = RubikFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 28.sp,
        color = AegisColors.Blanco,
        shadow = Shadow(
            color = AegisColors.Blanco.copy(alpha = 0.25f),
            offset = Offset.Zero,
            blurRadius = 24f,
        ),
    )

    val GiantFps = TextStyle(
        fontFamily = RubikFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 68.sp,
        lineHeight = 72.sp,
        color = AegisColors.Blanco,
        shadow = Shadow(
            color = AegisColors.Blanco.copy(alpha = 0.33f),
            offset = Offset.Zero,
            blurRadius = 40f,
        ),
    )

    val MonoLabel = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        letterSpacing = 1.7.sp, // ~+15% tracking
        color = AegisColors.Acero,
    )

    val MonoData = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        letterSpacing = 1.5.sp,
        color = AegisColors.Niebla,
    )

    val Body = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = AegisColors.Niebla,
    )
}

private val AegisDarkColorScheme = darkColorScheme(
    primary = AegisColors.Corte,
    onPrimary = AegisColors.Marino,
    secondary = AegisColors.CorteBorde,
    onSecondary = AegisColors.Blanco,
    background = AegisColors.Abismo,
    onBackground = AegisColors.Blanco,
    surface = AegisColors.Marino,
    onSurface = AegisColors.Blanco,
    surfaceVariant = AegisColors.Superficie,
    onSurfaceVariant = AegisColors.Niebla,
    outline = AegisColors.Linea,
    error = AegisColors.Peligro,
)

private val AegisTypography = Typography(
    displayLarge = AegisTextStyles.HeroTitle,
    headlineMedium = AegisTextStyles.SectionTitle,
    bodyMedium = AegisTextStyles.Body,
    labelSmall = AegisTextStyles.MonoLabel,
)

@Composable
fun AegisTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AegisDarkColorScheme,
        typography = AegisTypography,
        content = content,
    )
}

/**
 * Signature radial gradient background:
 * Indigo 0% -> Marino 38% -> Abismo 78% from top-left corner.
 */
@Composable
fun AegisScreenBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AegisColors.Abismo)
            .drawBehind {
                val radius = maxOf(size.width, size.height) * 1.12f
                drawRect(
                    brush = Brush.radialGradient(
                        0.0f to AegisColors.Indigo,
                        0.38f to AegisColors.Marino,
                        0.78f to AegisColors.Abismo,
                        1.0f to AegisColors.Abismo,
                        center = Offset(size.width * 0.08f, size.height * 0.06f),
                        radius = radius,
                    ),
                )
            },
        content = content,
    )
}
