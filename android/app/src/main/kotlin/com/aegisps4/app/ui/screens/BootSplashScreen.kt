// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project
// SPDX-License-Identifier: GPL-2.0-or-later

package com.aegisps4.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aegisps4.app.R
import com.aegisps4.app.ui.components.AegisLoadingSlashes
import com.aegisps4.app.ui.components.AegisWordmark
import com.aegisps4.app.ui.components.drawAegisSlash
import com.aegisps4.app.ui.theme.AegisColors
import com.aegisps4.app.ui.theme.AegisEasing
import com.aegisps4.app.ui.theme.AegisScreenBackground
import com.aegisps4.app.ui.theme.AegisTextStyles
import com.aegisps4.app.ui.theme.InterFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Screen 1 — Arranque (Boot Splash):
 * - 1.4 s diagonal cyan slash (50°) sweeps across the screen
 * - Existing A4 icon (180 dp, 40 dp corners, blue glow) scales 92% -> 100% over 1.0 s
 * - Wordmark "AegisPS4" + tagline rise 10 dp over 0.8 s
 * - Bottom: 5 sequential pulsing slashes + "COMPILANDO SOMBREADORES · ..."
 */
@Composable
fun BootSplashScreen(
    statusLabel: String,
    onFinished: () -> Unit,
) {
    val sweepProgress = remember { Animatable(0f) }
    val iconScale = remember { Animatable(0.92f) }
    val iconAlpha = remember { Animatable(0f) }
    val textAlpha = remember { Animatable(0f) }
    val textOffsetY = remember { Animatable(10f) }

    LaunchedEffect(Unit) {
        launch {
            sweepProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1400, easing = AegisEasing),
            )
        }
        delay(260L)
        launch {
            iconAlpha.animateTo(1f, tween(durationMillis = 900, easing = AegisEasing))
        }
        launch {
            iconScale.animateTo(1f, tween(durationMillis = 1000, easing = AegisEasing))
        }
        delay(240L)
        launch {
            textAlpha.animateTo(1f, tween(durationMillis = 800, easing = AegisEasing))
        }
        launch {
            textOffsetY.animateTo(0f, tween(durationMillis = 800, easing = AegisEasing))
        }
        delay(1750L)
        onFinished()
    }

    AegisScreenBackground(
        modifier = Modifier.clickable(
            indication = null,
            interactionSource = remember { MutableInteractionSource() },
            onClick = onFinished,
        ),
    ) {
        // 1.4 s diagonal cyan slash sweeping across the full screen at 50°
        val sweep = sweepProgress.value
        if (sweep > 0f && sweep < 1f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val x = -size.width * 0.25f + size.width * 1.50f * sweep
                val beamAlpha = (1f - kotlin.math.abs(sweep - 0.5f) * 2f).coerceIn(0f, 1f)
                drawAegisSlash(
                    centerX = x,
                    centerY = size.height * 0.5f,
                    barWidth = 10.dp.toPx(),
                    barHeight = size.height * 1.8f,
                    color = AegisColors.Corte,
                    lit = true,
                    glowColor = AegisColors.CorteBorde,
                    alpha = beamAlpha * 0.92f,
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Spacer(modifier = Modifier.weight(1f))

            // Existing A4 icon: 180 dp, 40 dp corners, soft blue halo, 92% -> 100%
            Box(
                modifier = Modifier
                    .scale(iconScale.value)
                    .alpha(iconAlpha.value)
                    .size(180.dp)
                    .drawBehind {
                        drawCircle(
                            brush = Brush.radialGradient(
                                0.0f to AegisColors.CorteBorde.copy(alpha = 0.42f),
                                0.55f to AegisColors.Corte.copy(alpha = 0.16f),
                                1.0f to Color.Transparent,
                                center = Offset(size.width / 2f, size.height / 2f),
                                radius = size.width * 0.88f,
                            ),
                        )
                        drawRoundRect(
                            color = AegisColors.CorteBorde.copy(alpha = 0.26f),
                            topLeft = Offset(-6.dp.toPx(), -6.dp.toPx()),
                            size = Size(size.width + 12.dp.toPx(), size.height + 12.dp.toPx()),
                            cornerRadius = CornerRadius(44.dp.toPx()),
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_launcher_foreground),
                    contentDescription = "AegisPS4 Icon",
                    modifier = Modifier
                        .size(180.dp)
                        .clip(RoundedCornerShape(40.dp)),
                    contentScale = ContentScale.Crop,
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            Column(
                modifier = Modifier
                    .alpha(textAlpha.value)
                    .offset(y = textOffsetY.value.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AegisWordmark(fontSize = 36.sp)
                Text(
                    text = "Tus juegos de PS4, en la palma de tu mano.",
                    fontFamily = InterFamily,
                    fontSize = 15.sp,
                    color = AegisColors.Niebla,
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AegisLoadingSlashes()
                Text(
                    text = statusLabel.uppercase(),
                    style = AegisTextStyles.MonoLabel.copy(color = AegisColors.Corte),
                )
            }
        }
    }
}
