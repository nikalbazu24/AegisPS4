// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project
// SPDX-License-Identifier: GPL-2.0-or-later

package com.aegisps4.app.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aegisps4.app.ui.components.AegisIconKind
import com.aegisps4.app.ui.components.AegisPillChip
import com.aegisps4.app.ui.components.AegisPrimaryButton
import com.aegisps4.app.ui.components.AegisProceduralCover
import com.aegisps4.app.ui.components.AegisSecondaryButton
import com.aegisps4.app.ui.components.AegisSlash
import com.aegisps4.app.ui.components.AegisToggleSwitch
import com.aegisps4.app.ui.theme.AegisColors
import com.aegisps4.app.ui.theme.AegisScreenBackground
import com.aegisps4.app.ui.theme.AegisTextStyles
import com.aegisps4.app.ui.theme.CompatLevel
import com.aegisps4.app.ui.theme.InterFamily
import com.aegisps4.core.runtime.FirmwareValidationReport
import com.aegisps4.core.runtime.GameRuntimeProfile
import com.aegisps4.core.runtime.GameShaderCacheStatus
import com.aegisps4.core.runtime.InstalledPs4Game
import com.aegisps4.core.runtime.InstalledVulkanDriver

/**
 * Screen 3 — Detalles del juego:
 * - Left 330 dp full-bleed cover column with code, glowing title, version & session info
 * - Right column: 5-bar inclined compatibility scale with active level lit, OK / AVISO notes,
 *   organized per-game settings (resolution 480p-1080p, FPS cap, per-game Vulkan driver,
 *   Vortek VRAM, Motion Blur), shader cache status, and primary Play CTA.
 */
@Composable
fun GameDetailsScreen(
    game: InstalledPs4Game,
    profile: GameRuntimeProfile,
    installedDrivers: List<InstalledVulkanDriver> = emptyList(),
    shaderCacheStatus: GameShaderCacheStatus?,
    firmwareReport: FirmwareValidationReport?,
    onClearShaderCache: () -> Unit,
    onSaveProfile: (GameRuntimeProfile) -> Unit,
    onPlay: (InstalledPs4Game) -> Unit,
    onBack: () -> Unit,
) {
    val compat = remember(game.titleId) { CompatLevel.inferForTitle(game.titleId) }
    val coverBitmap = remember(game.iconFile?.absolutePath) {
        game.iconFile?.let { f -> runCatching { BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() }.getOrNull() }
    }

    var resolutionHeight by remember(profile) { mutableIntStateOf(profile.resolutionHeight) }
    var targetFps by remember(profile) { mutableIntStateOf(profile.targetFps) }
    var vortekMemMb by remember(profile) { mutableIntStateOf(profile.vortekMaxMemoryMb) }
    var disableMotionBlur by remember(profile) { mutableStateOf(profile.disableMotionBlur) }
    var driverIdOverride by remember(profile) { mutableStateOf(profile.driverIdOverride) }
    var savedNotice by remember { mutableStateOf<String?>(null) }

    fun persist(
        res: Int = resolutionHeight,
        fps: Int = targetFps,
        vram: Int = vortekMemMb,
        noBlur: Boolean = disableMotionBlur,
        driverOverride: String? = driverIdOverride,
    ) {
        resolutionHeight = res
        targetFps = fps
        vortekMemMb = vram
        disableMotionBlur = noBlur
        driverIdOverride = driverOverride
        onSaveProfile(
            profile.copy(
                resolutionHeight = res,
                targetFps = fps,
                vortekMaxMemoryMb = vram,
                disableMotionBlur = noBlur,
                driverIdOverride = driverOverride,
            ),
        )
        savedNotice = "Ajuste guardado para ${game.titleId}"
    }

    AegisScreenBackground {
        Row(modifier = Modifier.fillMaxSize()) {
            // Left 330 dp full-bleed cover column
            Box(
                modifier = Modifier
                    .width(330.dp)
                    .fillMaxHeight(),
            ) {
                if (coverBitmap != null) {
                    Image(
                        bitmap = coverBitmap,
                        contentDescription = game.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    AegisProceduralCover(
                        title = game.title,
                        titleId = game.titleId,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                // Smooth dark gradient for readability at bottom & right edge
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to AegisColors.Abismo.copy(alpha = 0.25f),
                                0.50f to Color.Transparent,
                                1.0f to AegisColors.Abismo.copy(alpha = 0.94f),
                            ),
                        ),
                )

                // Back pill at top-left
                AegisSecondaryButton(
                    text = "Biblioteca",
                    icon = AegisIconKind.BACK,
                    onClick = onBack,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(16.dp),
                )

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "${game.titleId} · V${game.appVersion}",
                        style = AegisTextStyles.MonoLabel.copy(color = AegisColors.Corte),
                    )
                    Text(
                        text = game.title,
                        style = AegisTextStyles.HeroTitle.copy(fontSize = 26.sp, lineHeight = 30.sp),
                        maxLines = 3,
                    )
                    Text(
                        text = "SESIÓN LISTA · PERFIL PROPIO ACTIVO",
                        style = AegisTextStyles.MonoData,
                    )
                }
            }

            // Right details & per-game configuration column
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 28.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                // 5-bar inclined compatibility scale
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(AegisColors.Marino.copy(alpha = 0.78f))
                        .border(1.dp, AegisColors.LineaSuave, RoundedCornerShape(18.dp))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(text = "COMPATIBILIDAD", style = AegisTextStyles.MonoLabel)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CompatLevel.entries.reversed().forEach { lvl ->
                            val isCurrent = lvl == compat
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isCurrent) AegisColors.Panel else AegisColors.Superficie.copy(alpha = 0.5f))
                                    .border(
                                        width = if (isCurrent) 1.5.dp else 1.dp,
                                        color = if (isCurrent) lvl.color else AegisColors.LineaSuave,
                                        shape = RoundedCornerShape(12.dp),
                                    )
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                AegisSlash(
                                    width = 4.dp,
                                    height = 16.dp,
                                    lit = isCurrent,
                                    color = lvl.color,
                                    glowColor = lvl.color,
                                )
                                Text(
                                    text = lvl.label,
                                    style = AegisTextStyles.MonoLabel.copy(
                                        fontSize = 9.sp,
                                        letterSpacing = 0.9.sp,
                                        color = if (isCurrent) lvl.color else AegisColors.Acero,
                                    ),
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                    Text(
                        text = "${compat.label}: ${compat.description}.",
                        style = AegisTextStyles.Body,
                    )
                }

                // OK / AVISO notes
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(text = "NOTAS DEL TÍTULO", style = AegisTextStyles.MonoLabel)
                    NoteRow(
                        tag = "OK",
                        tagColor = AegisColors.CompatPerfecto,
                        text = profile.notes.ifBlank {
                            "Configuración adaptada para AYN Thor Pro 12 GB con Vulkan Vortek + FEXCore."
                        },
                    )
                    if (shaderCacheStatus?.isWarmedUp == true) {
                        NoteRow(
                            tag = "OK",
                            tagColor = AegisColors.CompatPerfecto,
                            text = "Caché de sombreadores lista (${shaderCacheStatus.compiledPipelines} pipelines) · arranque rápido sin recompilar.",
                        )
                    } else {
                        NoteRow(
                            tag = "INFO",
                            tagColor = AegisColors.Corte,
                            text = "Primera ejecución: AegisPS4 pre-compilará los sombreadores Vulkan y caché JIT FEXCore al abrir este juego.",
                        )
                    }
                    if (firmwareReport?.hasCoreMinimum == true) {
                        NoteRow(
                            tag = "OK",
                            tagColor = AegisColors.CompatPerfecto,
                            text = "Módulos .sprx base presentes (${firmwareReport.totalSprxFound} cargados).",
                        )
                    } else {
                        NoteRow(
                            tag = "AVISO",
                            tagColor = AegisColors.CompatConFallos,
                            text = "Faltan ${firmwareReport?.missingCoreModules?.size ?: 0} módulos .sprx recomendados en Ajustes → Archivos.",
                        )
                    }
                }

                // Per-game settings panel (organized & breathable for 6" handhelds)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(AegisColors.Marino.copy(alpha = 0.82f))
                        .border(1.dp, AegisColors.LineaSuave, RoundedCornerShape(18.dp))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(text = "AJUSTES SOLO PARA ESTE JUEGO", style = AegisTextStyles.MonoLabel)
                        AegisPillChip(
                            text = "Restablecer",
                            selected = false,
                            onClick = {
                                persist(res = 720, fps = 60, vram = 4096, noBlur = true, driverOverride = null)
                            },
                        )
                    }

                    // 1. Resolution
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Resolución interna · ${resolutionHeight}p",
                            fontFamily = InterFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.5.sp,
                            color = AegisColors.Blanco,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(480 to "480p", 540 to "540p", 720 to "720p", 1080 to "1080p").forEach { (res, label) ->
                                AegisPillChip(
                                    text = label,
                                    selected = resolutionHeight == res,
                                    onClick = { persist(res = res) },
                                )
                            }
                        }
                    }

                    // 2. FPS cap
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Límite de cuadros · ${if (targetFps >= 120) "Libre" else "$targetFps FPS"}",
                            fontFamily = InterFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.5.sp,
                            color = AegisColors.Blanco,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(30 to "30 FPS", 60 to "60 FPS", 120 to "Libre").forEach { (fps, label) ->
                                AegisPillChip(
                                    text = label,
                                    selected = targetFps == fps,
                                    onClick = { persist(fps = fps) },
                                )
                            }
                        }
                    }

                    // 3. Per-game Vulkan driver override
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val activeDriverLabel = installedDrivers.firstOrNull { it.id == driverIdOverride }?.name
                            ?: "Global (Ajustes)"
                        Text(
                            "Driver Vulkan · $activeDriverLabel",
                            fontFamily = InterFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.5.sp,
                            color = AegisColors.Blanco,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AegisPillChip(
                                text = "Global",
                                selected = driverIdOverride == null,
                                onClick = { persist(driverOverride = null) },
                            )
                            installedDrivers.take(3).forEach { driver ->
                                AegisPillChip(
                                    text = driver.name.take(18),
                                    selected = driverIdOverride == driver.id,
                                    onClick = { persist(driverOverride = driver.id) },
                                )
                            }
                        }
                    }

                    // 4. Vortek VRAM budget
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Presupuesto VRAM (Vortek) · $vortekMemMb MB",
                            fontFamily = InterFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.5.sp,
                            color = AegisColors.Blanco,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(2560 to "2,5 GB", 4096 to "4 GB", 5120 to "5 GB", 6144 to "6 GB").forEach { (mb, label) ->
                                AegisPillChip(
                                    text = label,
                                    selected = vortekMemMb == mb,
                                    onClick = { persist(vram = mb) },
                                )
                            }
                        }
                    }

                    // 5. Motion Blur toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text("Desactivar desenfoque de movimiento", fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, color = AegisColors.Blanco)
                            Text("Mejora nitidez y libera memoria GPU", style = AegisTextStyles.MonoData)
                        }
                        AegisToggleSwitch(
                            checked = disableMotionBlur,
                            onCheckedChange = { persist(noBlur = it) },
                        )
                    }
                }

                savedNotice?.let { notice ->
                    Text(text = notice, style = AegisTextStyles.MonoData.copy(color = AegisColors.Corte))
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Bottom action row: ONE luminous white "Jugar" + "Partidas guardadas" + "Limpiar shaders"
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AegisPrimaryButton(
                        text = "Jugar",
                        icon = AegisIconKind.PLAY,
                        onClick = { onPlay(game) },
                    )
                    AegisSecondaryButton(
                        text = "Partidas guardadas",
                        icon = AegisIconKind.SAVE,
                        onClick = {
                            savedNotice = "Directorio de partidas: aegis_storage/saves/${game.titleId}/"
                        },
                    )
                    if (shaderCacheStatus?.isWarmedUp == true) {
                        AegisSecondaryButton(
                            text = "Recompilar shaders",
                            cyanBorder = true,
                            onClick = {
                                onClearShaderCache()
                                savedNotice = "Caché limpiada · se recompilarán los sombreadores al abrir."
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NoteRow(
    tag: String,
    tagColor: Color,
    text: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(AegisColors.Superficie.copy(alpha = 0.65f))
            .border(1.dp, AegisColors.LineaSuave, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = tag,
            style = AegisTextStyles.MonoLabel.copy(color = tagColor),
        )
        Text(
            text = text,
            style = AegisTextStyles.Body.copy(fontSize = 13.sp),
            modifier = Modifier.weight(1f),
        )
    }
}
