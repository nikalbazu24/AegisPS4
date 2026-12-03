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
 * Refined PlayStation 4 Obsidian & Lightbar Cobalt design tokens (v0.4.0):
 * Neutral matte-black/graphite console base with restrained PS4 Cobalt (#0070D1)
 * and crisp Lightbar Cyan (#56CCF2) reserved strictly for focus and the 50° slash.
 */
object AegisColors {
    val Abismo = Color(0xFF080B11)       // Matte PS4 obsidian black base
    val Marino = Color(0xFF10141D)       // Smoked charcoal panel surface
    val Indigo = Color(0xFF0E254D)       // Subtle PS4 Cobalt Wave corner ambiance
    val Panel = Color(0xFF182030)        // Elevated active list/card surface
    val Superficie = Color(0xFF131823)   // Neutral graphite controls & cards
    val LineaSuave = Color(0xFF212938)   // Crisp subtle dividers
    val CorteApagado = Color(0xFF263042) // Unlit 50° slash segments
    val Linea = Color(0xFF303D52)        // Clean metallic slate borders
    val Blanco = Color(0xFFF4F6FA)       // Pure PS4 silver-white text & primary CTA
    val Niebla = Color(0xFFA5B1C2)       // Cool platinum secondary text
    val Acero = Color(0xFF728096)        // Muted graphite labels & metadata
    val Corte = Color(0xFF56CCF2)        // Refined PS4 Lightbar Cyan for 50° slash & focus
    val CorteBorde = Color(0xFF0070D1)   // Authentic PlayStation 4 Lightbar Cobalt Blue
    val Peligro = Color(0xFFF87171)      // Clean coral-red for destructive actions

    // Telemetry meters (harmonized on dark graphite)
    val MeterGpu = Color(0xFF56CCF2)
    val MeterCpu = Color(0xFFA5B4FC)
    val MeterTemp = Color(0xFFFBBF24)

    // Compatibility palette
    val CompatPerfecto = Color(0xFF34D399)
    val CompatJugable = Color(0xFF56CCF2)
    val CompatConFallos = Color(0xFFFBBF24)
    val CompatSoloArranca = Color(0xFFC084FC)
    val CompatNoArranca = Color(0xFF728096)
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
 * Base motion curve: cubic-bezier(.2, .7, .1, 1). Crisp deceleration, no bounce.
 */
val AegisEasing = CubicBezierEasing(0.2f, 0.7f, 0.1f, 1f)

/**
 * Clean neo-grotesque console typography inspired by real PS4 SST (Light / Regular / Medium / SemiBold / Bold).
 */
@OptIn(ExperimentalTextApi::class)
val InterFamily = FontFamily(
    Font(
        resId = R.font.inter,
        weight = FontWeight.Light,
        variationSettings = FontVariation.Settings(FontVariation.weight(300)),
    ),
    Font(
        resId = R.font.inter,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400)),
    ),
    Font(
        resId = R.font.inter,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500)),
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

// Kept as alias to InterFamily so all existing screen references adopt the cleaner PS4 SST-like typography
val RubikFamily: FontFamily = InterFamily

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
        fontFamily = InterFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 30.sp,
        lineHeight = 35.sp,
        letterSpacing = (-0.6).sp,
        color = AegisColors.Blanco,
        shadow = Shadow(
            color = AegisColors.Blanco.copy(alpha = 0.16f),
            offset = Offset.Zero,
            blurRadius = 18f,
        ),
    )

    val SectionTitle = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 23.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.4).sp,
        color = AegisColors.Blanco,
        shadow = Shadow(
            color = AegisColors.Blanco.copy(alpha = 0.12f),
            offset = Offset.Zero,
            blurRadius = 12f,
        ),
    )

    val GiantFps = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Light,
        fontSize = 64.sp,
        lineHeight = 68.sp,
        letterSpacing = (-1.5).sp,
        color = AegisColors.Blanco,
        shadow = Shadow(
            color = AegisColors.CorteBorde.copy(alpha = 0.30f),
            offset = Offset.Zero,
            blurRadius = 22f,
        ),
    )

    val MonoLabel = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.5.sp,
        letterSpacing = 1.4.sp,
        color = AegisColors.Acero,
    )

    val MonoData = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        letterSpacing = 1.1.sp,
        color = AegisColors.Niebla,
    )

    val Body = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
        color = AegisColors.Niebla,
    )
}

private val AegisDarkColorScheme = darkColorScheme(
    primary = AegisColors.Corte,
    onPrimary = AegisColors.Abismo,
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
 * Authentic PS4 Obsidian backdrop with a restrained Cobalt Wave atmospheric sheen:
 * matte charcoal-black base (#080B11) with a soft PlayStation Cobalt highlight in the
 * upper-left corner and a subtle silver-graphite horizon lift on the opposite corner.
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
                val radius = maxOf(size.width, size.height) * 0.95f
                drawRect(
                    brush = Brush.radialGradient(
                        0.0f to AegisColors.Indigo.copy(alpha = 0.62f),
                        0.34f to AegisColors.Marino.copy(alpha = 0.85f),
                        0.72f to AegisColors.Abismo,
                        1.0f to AegisColors.Abismo,
                        center = Offset(size.width * 0.12f, size.height * 0.04f),
                        radius = radius,
                    ),
                )
                // Subtle PS4 Pro brushed-silver bottom-right atmospheric lift
                drawRect(
                    brush = Brush.radialGradient(
                        0.0f to Color(0xFF1A2233).copy(alpha = 0.32f),
                        0.55f to Color.Transparent,
                        center = Offset(size.width * 0.92f, size.height * 0.96f),
                        radius = maxOf(size.width, size.height) * 0.65f,
                    ),
                )
            },
        content = content,
    )
}
