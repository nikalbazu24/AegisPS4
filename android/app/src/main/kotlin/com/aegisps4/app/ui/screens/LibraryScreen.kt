// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project
// SPDX-License-Identifier: GPL-2.0-or-later

package com.aegisps4.app.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aegisps4.app.R
import com.aegisps4.app.ui.components.AegisCompatSlashes
import com.aegisps4.app.ui.components.AegisIconKind
import com.aegisps4.app.ui.components.AegisPillChip
import com.aegisps4.app.ui.components.AegisPrimaryButton
import com.aegisps4.app.ui.components.AegisProceduralCover
import com.aegisps4.app.ui.components.AegisSecondaryButton
import com.aegisps4.app.ui.components.AegisSlash
import com.aegisps4.app.ui.components.AegisStrokeIcon
import com.aegisps4.app.ui.components.aegisFocusable
import com.aegisps4.app.ui.theme.AegisColors
import com.aegisps4.app.ui.theme.AegisEasing
import com.aegisps4.app.ui.theme.AegisScreenBackground
import com.aegisps4.app.ui.theme.AegisTextStyles
import com.aegisps4.app.ui.theme.CompatLevel
import com.aegisps4.app.ui.theme.InterFamily
import com.aegisps4.app.ui.theme.RubikFamily
import com.aegisps4.core.dualscreen.SecondaryDisplayInfo
import com.aegisps4.core.runtime.DeviceHardwareProfile
import com.aegisps4.core.runtime.GameRuntimeProfile
import com.aegisps4.core.runtime.InstalledPs4Game
import com.aegisps4.core.runtime.LiveMemorySnapshot
import com.aegisps4.core.runtime.PerformanceTier
import com.aegisps4.core.runtime.RuntimeStatus
import java.io.File
import java.util.Locale

enum class SidebarDestination(val label: String, val icon: AegisIconKind) {
    LIBRARY("Biblioteca", AegisIconKind.LIBRARY),
    INSTALL("Instalar", AegisIconKind.INSTALL),
    SETTINGS("Ajustes", AegisIconKind.SETTINGS),
    PROFILE("Perfil", AegisIconKind.PROFILE),
}

private enum class LibraryFilter(val label: String) {
    ALL("Todos"),
    PERFECT("Perfectos"),
    PLAYABLE("Jugables"),
    TESTING("En pruebas"),
}

/**
 * Screen 2 — Biblioteca (Library):
 * - 76 dp sidebar with A4 icon, Biblioteca, Instalar, Ajustes, Perfil
 * - Header: "BIBLIOTECA · N JUEGOS", glowing "Tus juegos", filter chips
 * - Featured Hero: 300 dp cover, 5 compatibility slashes, glowing title, single white "Jugar" + "Detalles"
 * - Horizontal rail of 108x120 dp covers (selected gets 2 dp cyan border, glow, lifts 4 dp in 200 ms)
 * - Technical footer strip
 */
@Composable
fun LibraryScreen(
    hardwareProfile: DeviceHardwareProfile?,
    selectedTier: PerformanceTier,
    runtimeStatus: RuntimeStatus?,
    installedGames: List<InstalledPs4Game>,
    gameProfiles: Map<String, GameRuntimeProfile>,
    activeDriverName: String,
    liveMemory: LiveMemorySnapshot?,
    secondaryDisplayInfo: SecondaryDisplayInfo?,
    statusBannerMessage: String?,
    onNavigateSidebar: (SidebarDestination) -> Unit,
    onLaunchGame: (InstalledPs4Game) -> Unit,
    onOpenDetails: (InstalledPs4Game) -> Unit,
    onLaunchSandboxSession: () -> Unit,
    onPickGameFolder: () -> Unit,
    onOpenInstallFiles: () -> Unit,
) {
    var activeFilter by remember { mutableStateOf(LibraryFilter.ALL) }
    val filteredGames = remember(installedGames, activeFilter) {
        when (activeFilter) {
            LibraryFilter.ALL -> installedGames
            LibraryFilter.PERFECT -> installedGames.filter { CompatLevel.inferForTitle(it.titleId) == CompatLevel.PERFECTO }
            LibraryFilter.PLAYABLE -> installedGames.filter { CompatLevel.inferForTitle(it.titleId).level >= 4 }
            LibraryFilter.TESTING -> installedGames.filter { CompatLevel.inferForTitle(it.titleId).level <= 3 }
        }
    }
    var selectedIndex by remember(filteredGames) { mutableIntStateOf(0) }
    val selectedGame = filteredGames.getOrNull(selectedIndex.coerceIn(0, (filteredGames.size - 1).coerceAtLeast(0)))

    AegisScreenBackground {
        Row(modifier = Modifier.fillMaxSize()) {
            // Left 76 dp sidebar
            AegisSidebarRail(
                active = SidebarDestination.LIBRARY,
                onSelect = onNavigateSidebar,
            )

            // Main content area
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Header row: mono subtitle + title + filter chips + quick folder picker
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = "BIBLIOTECA · ${installedGames.size} ${if (installedGames.size == 1) "JUEGO" else "JUEGOS"}",
                            style = AegisTextStyles.MonoLabel,
                        )
                        Text(
                            text = "Tus juegos",
                            style = AegisTextStyles.SectionTitle.copy(fontSize = 22.sp, lineHeight = 25.sp),
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LibraryFilter.entries.forEach { filter ->
                            AegisPillChip(
                                text = filter.label,
                                selected = activeFilter == filter,
                                onClick = {
                                    activeFilter = filter
                                    selectedIndex = 0
                                },
                            )
                        }
                        AegisPillChip(
                            text = "+ Carpeta",
                            selected = false,
                            onClick = onPickGameFolder,
                        )
                    }
                }

                // Featured hero area
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    if (selectedGame != null) {
                        FeaturedGameHero(
                            game = selectedGame,
                            profile = gameProfiles[selectedGame.titleId],
                            selectedTier = selectedTier,
                            onPlay = { onLaunchGame(selectedGame) },
                            onDetails = { onOpenDetails(selectedGame) },
                        )
                    } else {
                        EmptyLibraryHero(
                            runtimeReady = runtimeStatus?.isReadyToLaunch == true,
                            hasFilterActive = installedGames.isNotEmpty() && filteredGames.isEmpty(),
                            statusBannerMessage = statusBannerMessage,
                            onPickGameFolder = onPickGameFolder,
                            onLaunchSandbox = onLaunchSandboxSession,
                            onOpenInstall = onOpenInstallFiles,
                            onResetFilter = { activeFilter = LibraryFilter.ALL },
                        )
                    }
                }

                // Horizontal cover rail (compact 92x96 dp tiles for 6-inch handhelds)
                if (filteredGames.isNotEmpty()) {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(104.dp),
                        contentPadding = PaddingValues(top = 6.dp, bottom = 2.dp, end = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        itemsIndexed(filteredGames, key = { _, g -> g.titleId }) { index, game ->
                            LibraryCoverTile(
                                game = game,
                                selected = index == selectedIndex,
                                onSelect = { selectedIndex = index },
                            )
                        }
                    }
                }

                // Technical footer
                TechnicalFooterBar(
                    hardwareProfile = hardwareProfile,
                    selectedTier = selectedTier,
                    activeDriverName = activeDriverName,
                    liveMemory = liveMemory,
                    secondaryDisplayInfo = secondaryDisplayInfo,
                    runtimeReady = runtimeStatus?.isReadyToLaunch == true,
                )
            }
        }
    }
}

@Composable
fun AegisSidebarRail(
    active: SidebarDestination,
    onSelect: (SidebarDestination) -> Unit,
) {
    Column(
        modifier = Modifier
            .width(76.dp)
            .fillMaxHeight()
            .background(AegisColors.Marino.copy(alpha = 0.88f))
            .drawBehind {
                drawLine(
                    color = AegisColors.LineaSuave,
                    start = Offset(size.width, 0f),
                    end = Offset(size.width, size.height),
                    strokeWidth = 1.dp.toPx(),
                )
            }
            .padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Existing A4 app icon — untouched
        Image(
            painter = painterResource(id = R.drawable.ic_launcher_foreground),
            contentDescription = "AegisPS4",
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable { onSelect(SidebarDestination.LIBRARY) },
            contentScale = ContentScale.Crop,
        )

        Spacer(modifier = Modifier.height(10.dp))

        SidebarDestination.entries.forEach { dest ->
            val isSelected = dest == active
            if (dest == SidebarDestination.PROFILE) {
                Spacer(modifier = Modifier.weight(1f))
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .aegisFocusable(cornerRadius = 12.dp)
                    .clickable { onSelect(dest) },
                contentAlignment = Alignment.Center,
            ) {
                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 4.dp),
                    ) {
                        AegisSlash(width = 4.dp, height = 18.dp, lit = true)
                    }
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) AegisColors.Panel else Color.Transparent),
                    contentAlignment = Alignment.Center,
                ) {
                    AegisStrokeIcon(
                        kind = dest.icon,
                        color = if (isSelected) AegisColors.Corte else AegisColors.Acero,
                        size = 22.dp,
                    )
                }
            }
        }
    }
}

@Composable
private fun FeaturedGameHero(
    game: InstalledPs4Game,
    profile: GameRuntimeProfile?,
    selectedTier: PerformanceTier,
    onPlay: () -> Unit,
    onDetails: () -> Unit,
) {
    val compat = remember(game.titleId) { CompatLevel.inferForTitle(game.titleId) }
    val coverBitmap = remember(game.iconFile?.absolutePath) {
        game.iconFile?.let { f -> runCatching { BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() }.getOrNull() }
    }
    val sizeText = remember(game.gameDir.absolutePath) { formatDirSizeApprox(game.gameDir) }
    val resH = profile?.resolutionHeight ?: selectedTier.defaultResolutionHeight
    val fps = profile?.targetFps ?: 30
    val noteText = profile?.notes?.ifBlank { null }
        ?: "Preset ${selectedTier.label} · ${resH}p · objetivo $fps FPS · ${profile?.vortekMaxMemoryMb ?: 4096} MB VRAM."

    Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        // Responsive featured cover: fills available hero height cleanly without overflowing
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(220.dp)
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, AegisColors.Linea, RoundedCornerShape(16.dp)),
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
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AegisCompatSlashes(compat = compat, barWidth = 4.dp, barHeight = 14.dp)

            Text(
                text = game.title,
                style = AegisTextStyles.HeroTitle.copy(fontSize = 24.sp, lineHeight = 28.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Text(
                text = noteText,
                style = AegisTextStyles.Body.copy(fontSize = 12.5.sp, lineHeight = 16.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            // Single luminous white primary CTA + secondary Details button (never vertically clipped)
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AegisPrimaryButton(
                    text = "Jugar",
                    icon = AegisIconKind.PLAY,
                    onClick = onPlay,
                )
                AegisSecondaryButton(
                    text = "Detalles",
                    icon = AegisIconKind.INFO,
                    onClick = onDetails,
                )
            }

            // Size & metadata row
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    text = "${game.titleId} · V${game.appVersion}",
                    style = AegisTextStyles.MonoData,
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    text = "TAMAÑO $sizeText",
                    style = AegisTextStyles.MonoData,
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    text = "${resH}P · $fps FPS",
                    style = AegisTextStyles.MonoData.copy(color = AegisColors.Corte),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun EmptyLibraryHero(
    runtimeReady: Boolean,
    hasFilterActive: Boolean,
    statusBannerMessage: String?,
    onPickGameFolder: () -> Unit,
    onLaunchSandbox: () -> Unit,
    onOpenInstall: () -> Unit,
    onResetFilter: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(18.dp))
            .background(AegisColors.Marino.copy(alpha = 0.72f))
            .border(1.dp, AegisColors.LineaSuave, RoundedCornerShape(18.dp))
            .padding(24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        AegisProceduralCover(
            title = if (hasFilterActive) "Sin coincidencias" else "AegisPS4 Core",
            titleId = if (runtimeReady) "ARM64 READY" else "SETUP",
            modifier = Modifier
                .size(width = 210.dp, height = 210.dp)
                .clip(RoundedCornerShape(18.dp))
                .border(1.dp, AegisColors.Linea, RoundedCornerShape(18.dp)),
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AegisCompatSlashes(
                compat = if (runtimeReady) CompatLevel.PERFECTO else CompatLevel.JUGABLE,
            )
            Text(
                text = if (hasFilterActive) {
                    "Ningún juego coincide con este filtro"
                } else if (runtimeReady) {
                    "Runtime ARM64 listo para tus juegos"
                } else {
                    "Elige tu carpeta de juegos PS4"
                },
                style = AegisTextStyles.HeroTitle.copy(fontSize = 28.sp, lineHeight = 32.sp),
            )
            Text(
                text = statusBannerMessage
                    ?: "Selecciona directamente tu carpeta de juegos (memoria interna o microSD) con juegos descomprimidos (eboot.bin + sce_sys/param.sfo), sin mover archivos.",
                style = AegisTextStyles.Body,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (hasFilterActive) {
                    AegisPrimaryButton(text = "Ver todos", onClick = onResetFilter)
                } else {
                    AegisPrimaryButton(
                        text = "Elegir carpeta de juegos",
                        icon = AegisIconKind.FILES,
                        onClick = onPickGameFolder,
                    )
                    AegisSecondaryButton(
                        text = "Runtime y archivos",
                        icon = AegisIconKind.INSTALL,
                        cyanBorder = !runtimeReady,
                        onClick = onOpenInstall,
                    )
                    AegisSecondaryButton(
                        text = "Sandbox",
                        icon = AegisIconKind.PLAY,
                        onClick = onLaunchSandbox,
                    )
                }
            }
        }
    }
}

@Composable
private fun LibraryCoverTile(
    game: InstalledPs4Game,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    val lift by animateDpAsState(
        targetValue = if (selected) (-4).dp else 0.dp,
        animationSpec = tween(durationMillis = 200, easing = AegisEasing),
        label = "cover_lift",
    )
    val coverBitmap = remember(game.iconFile?.absolutePath) {
        game.iconFile?.let { f -> runCatching { BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() }.getOrNull() }
    }

    Box(
        modifier = Modifier
            .offset(y = lift)
            .size(width = 92.dp, height = 94.dp)
            .drawBehind {
                if (selected) {
                    val glow = 5.dp.toPx()
                    drawRoundRect(
                        color = AegisColors.CorteBorde.copy(alpha = 0.42f),
                        topLeft = Offset(-glow, -glow),
                        size = Size(size.width + glow * 2f, size.height + glow * 2f),
                        cornerRadius = CornerRadius(16.dp.toPx()),
                    )
                }
            }
            .aegisFocusable(cornerRadius = 12.dp, onFocused = onSelect)
            .clip(RoundedCornerShape(12.dp))
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) AegisColors.Corte else AegisColors.LineaSuave,
                shape = RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onSelect),
    ) {
        if (coverBitmap != null) {
            Image(
                bitmap = coverBitmap,
                contentDescription = game.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, AegisColors.Abismo.copy(alpha = 0.88f)),
                        ),
                    )
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            ) {
                Text(
                    text = game.title,
                    fontFamily = InterFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 10.sp,
                    color = AegisColors.Blanco,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            AegisProceduralCover(
                title = game.title,
                titleId = game.titleId,
                compact = true,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun TechnicalFooterBar(
    hardwareProfile: DeviceHardwareProfile?,
    selectedTier: PerformanceTier,
    activeDriverName: String,
    liveMemory: LiveMemorySnapshot?,
    secondaryDisplayInfo: SecondaryDisplayInfo?,
    runtimeReady: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                drawLine(
                    color = AegisColors.LineaSuave,
                    start = Offset(0f, 0f),
                    end = Offset(size.width, 0f),
                    strokeWidth = 1.dp.toPx(),
                )
            }
            .padding(top = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val deviceText = hardwareProfile?.let {
            "${it.model.uppercase()} · ${it.socModel.uppercase()} · ${it.totalRamGb} GB"
        } ?: "ARM64 HANDHELD"
        Text(
            text = deviceText,
            style = AegisTextStyles.MonoLabel.copy(fontSize = 10.sp),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false).padding(end = 12.dp),
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "GPU ${activeDriverName.uppercase()}",
                style = AegisTextStyles.MonoLabel.copy(fontSize = 10.sp, color = AegisColors.Niebla),
                maxLines = 1,
                softWrap = false,
            )
            liveMemory?.let { mem ->
                Text(
                    text = "RAM ${mem.usedMb}/${mem.totalMb} MB (${mem.usagePercent}%)",
                    style = AegisTextStyles.MonoLabel.copy(
                        fontSize = 10.sp,
                        color = if (mem.usagePercent >= selectedTier.oomWarningPercent) AegisColors.Peligro else AegisColors.Corte,
                    ),
                    maxLines = 1,
                    softWrap = false,
                )
            }
            Text(
                text = if (secondaryDisplayInfo != null) "DOBLE PANTALLA" else if (runtimeReady) "CORE OK" else "CORE AUTO",
                style = AegisTextStyles.MonoLabel.copy(
                    fontSize = 10.sp,
                    color = if (secondaryDisplayInfo != null || runtimeReady) AegisColors.CompatPerfecto else AegisColors.Acero,
                ),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

private fun formatDirSizeApprox(dir: File): String {
    val bytes = runCatching {
        dir.listFiles()?.sumOf { child -> if (child.isFile) child.length() else 0L } ?: 0L
    }.getOrDefault(0L)
    if (bytes <= 0L) return "VOLCADO LOCAL"
    val gb = bytes / (1024.0 * 1024.0 * 1024.0)
    return if (gb >= 0.1) String.format(Locale.US, "%.1f GB", gb) else "${bytes / (1024 * 1024)} MB"
}
