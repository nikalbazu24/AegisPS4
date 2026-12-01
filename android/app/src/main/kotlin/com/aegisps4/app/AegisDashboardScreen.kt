// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project
// SPDX-License-Identifier: GPL-2.0-or-later

package com.aegisps4.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aegisps4.core.dualscreen.SecondaryDisplayInfo
import com.aegisps4.core.runtime.DeviceHardwareProfile
import com.aegisps4.core.runtime.FirmwareValidationReport
import com.aegisps4.core.runtime.InstalledPs4Game
import com.aegisps4.core.runtime.InstalledVulkanDriver
import com.aegisps4.core.runtime.LiveMemorySnapshot
import com.aegisps4.core.runtime.PerformanceTier
import com.aegisps4.core.runtime.RuntimeStatus

private enum class AegisTab(val title: String) {
    LIBRARY("Biblioteca"),
    DUAL_SCREEN("AYN Thor Dual"),
    RUNTIME("Runtime & Drivers"),
    PRESETS("Perfiles RAM"),
}

private val AegisColorScheme = darkColorScheme(
    primary = Color(0xFF38BDF8),
    secondary = Color(0xFF818CF8),
    background = Color(0xFF0A0E17),
    surface = Color(0xFF121A2A),
    surfaceVariant = Color(0xFF1B263B),
    onBackground = Color(0xFFE2E8F0),
    onSurface = Color(0xFFE2E8F0),
)

@Composable
fun AegisDashboardScreen(
    hardwareProfile: DeviceHardwareProfile?,
    selectedTier: PerformanceTier,
    onSelectTier: (PerformanceTier) -> Unit,
    runtimeStatus: RuntimeStatus?,
    nativeStackStatus: com.aegisps4.core.runtime.NativeHostStackStatus,
    installedGames: List<InstalledPs4Game>,
    installedDrivers: List<InstalledVulkanDriver>,
    selectedDriverId: String?,
    onSelectDriver: (String?) -> Unit,
    onImportDriverZip: () -> Unit,
    firmwareReport: FirmwareValidationReport?,
    liveMemory: LiveMemorySnapshot?,
    secondaryDisplayInfo: SecondaryDisplayInfo?,
    dualScreenEnabled: Boolean,
    onToggleDualScreen: (Boolean) -> Unit,
    lastTouchpadWireLine: String,
    statusBannerMessage: String?,
    isExtracting: Boolean,
    onExtractRuntime: () -> Unit,
    onRefreshStatus: () -> Unit,
    onLaunchGame: (InstalledPs4Game) -> Unit,
    onLaunchSandboxSession: () -> Unit,
) {
    var activeTab by remember { mutableStateOf(AegisTab.LIBRARY) }

    MaterialTheme(colorScheme = AegisColorScheme) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Row(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .width(210.dp)
                        .fillMaxHeight()
                        .background(Color(0xFF0E1422))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "AEGIS PS4",
                        color = Color(0xFF38BDF8),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                    )
                    Text(
                        text = "v0.1.1 · Phase 1",
                        color = Color(0xFF94A3B8),
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    AegisTab.entries.forEach { tab ->
                        val selected = tab == activeTab
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) Color(0xFF1E3A5F) else Color.Transparent,
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (selected) Color(0xFF38BDF8) else Color(0xFF1E293B),
                                    shape = RoundedCornerShape(10.dp),
                                )
                                .clickable { activeTab = tab }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            Text(
                                text = tab.title,
                                color = if (selected) Color.White else Color(0xFF94A3B8),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 14.sp,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    liveMemory?.let { mem ->
                        val ramColor = when {
                            mem.usagePercent >= selectedTier.oomWarningPercent -> Color(0xFFF87171)
                            mem.usagePercent >= 74 -> Color(0xFFFBBF24)
                            else -> Color(0xFF34D399)
                        }
                        Text(
                            text = "RAM ${mem.usedMb}/${mem.totalMb} MB",
                            color = ramColor,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                        LinearProgressIndicator(
                            progress = { mem.usagePercent / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = ramColor,
                            trackColor = Color(0xFF1E293B),
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    when (activeTab) {
                        AegisTab.LIBRARY -> LibraryTabContent(
                            hardwareProfile = hardwareProfile,
                            selectedTier = selectedTier,
                            runtimeStatus = runtimeStatus,
                            installedGames = installedGames,
                            onLaunchGame = onLaunchGame,
                            onLaunchSandboxSession = onLaunchSandboxSession,
                            onGoToRuntime = { activeTab = AegisTab.RUNTIME },
                        )

                        AegisTab.DUAL_SCREEN -> DualScreenTabContent(
                            secondaryDisplayInfo = secondaryDisplayInfo,
                            dualScreenEnabled = dualScreenEnabled,
                            onToggleDualScreen = onToggleDualScreen,
                            lastTouchpadWireLine = lastTouchpadWireLine,
                            onLaunchSandboxSession = onLaunchSandboxSession,
                        )

                        AegisTab.RUNTIME -> RuntimeTabContent(
                            hardwareProfile = hardwareProfile,
                            runtimeStatus = runtimeStatus,
                            nativeStackStatus = nativeStackStatus,
                            installedDrivers = installedDrivers,
                            selectedDriverId = selectedDriverId,
                            onSelectDriver = onSelectDriver,
                            onImportDriverZip = onImportDriverZip,
                            firmwareReport = firmwareReport,
                            statusBannerMessage = statusBannerMessage,
                            isExtracting = isExtracting,
                            onExtractRuntime = onExtractRuntime,
                            onRefreshStatus = onRefreshStatus,
                        )

                        AegisTab.PRESETS -> PresetsTabContent(
                            selectedTier = selectedTier,
                            onSelectTier = onSelectTier,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryTabContent(
    hardwareProfile: DeviceHardwareProfile?,
    selectedTier: PerformanceTier,
    runtimeStatus: RuntimeStatus?,
    installedGames: List<InstalledPs4Game>,
    onLaunchGame: (InstalledPs4Game) -> Unit,
    onLaunchSandboxSession: () -> Unit,
    onGoToRuntime: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Biblioteca PS4 (${installedGames.size})",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
        )
        Button(
            onClick = onLaunchSandboxSession,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
        ) {
            Text("Probar Sesión Sandbox")
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val deviceBanner = hardwareProfile?.let {
                "${it.manufacturer} ${it.model} · ${it.socModel} · ${it.totalRamGb} GB RAM · ${it.displayCount} pantalla(s)"
            } ?: "Detectando hardware..."
            Text(text = deviceBanner, color = Color(0xFF38BDF8), fontFamily = FontFamily.Monospace, fontSize = 13.sp)
            Text(
                text = "Perfil activo: ${selectedTier.label} (${selectedTier.defaultResolutionHeight}p) · Driver: ${hardwareProfile?.recommendedDriver?.displayName ?: "Mesa Turnip"}",
                color = Color(0xFFCBD5E1),
                fontSize = 14.sp,
            )
        }
    }

    if (installedGames.isEmpty()) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (runtimeStatus?.isReadyToLaunch == true) {
                        "Runtime ARM64 listo — agrega tus volcados legales de PS4"
                    } else {
                        "Aún no hay juegos en la carpeta privada de AegisPS4"
                    },
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = Color.White,
                )
                Text(
                    text = "Coloca carpetas descomprimidas con eboot.bin y sce_sys/param.sfo en aegis_storage/games/. Mientras tanto, pulsa 'Probar Sesión Sandbox' para validar los controles físicos de tu AYN Thor Pro y el Touchpad DS4 en la pantalla inferior.",
                    color = Color(0xFF94A3B8),
                    fontSize = 13.sp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = onGoToRuntime) {
                        Text("Revisar Runtime & Drivers")
                    }
                }
            }
        }
    } else {
        installedGames.forEach { game ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(text = game.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text(
                            text = "${game.titleId} · v${game.appVersion}",
                            color = Color(0xFF38BDF8),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                        )
                    }
                    Button(
                        onClick = { onLaunchGame(game) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                    ) {
                        Text("Jugar")
                    }
                }
            }
        }
    }
}

@Composable
private fun DualScreenTabContent(
    secondaryDisplayInfo: SecondaryDisplayInfo?,
    dualScreenEnabled: Boolean,
    onToggleDualScreen: (Boolean) -> Unit,
    lastTouchpadWireLine: String,
    onLaunchSandboxSession: () -> Unit,
) {
    Text(
        text = "AYN Thor · Dual-Screen Companion",
        fontSize = 24.sp,
        fontWeight = FontWeight.Bold,
        color = Color.White,
    )

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (secondaryDisplayInfo != null) {
                        "Pantalla secundaria detectada: ${secondaryDisplayInfo.name}"
                    } else {
                        "No se detectó una segunda pantalla conectada"
                    },
                    color = if (secondaryDisplayInfo != null) Color(0xFF34D399) else Color(0xFFFBBF24),
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                )
                Text(
                    text = secondaryDisplayInfo?.let {
                        "ID=${it.displayId} · ${it.widthPx}x${it.heightPx} @ ${it.refreshRateHz.toInt()} Hz · Touchpad DS4 + Telemetría"
                    } ?: "En la AYN Thor Pro, la pantalla inferior AMOLED de 3.92\" se activará automáticamente aquí.",
                    color = Color(0xFF94A3B8),
                    fontSize = 13.sp,
                )
            }
            Switch(checked = dualScreenEnabled, onCheckedChange = onToggleDualScreen)
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0B1220)),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color(0xFF1E3A5F), RoundedCornerShape(12.dp)),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Monitor en vivo · Protocolo BACHATA/1 INPUT",
                color = Color(0xFF38BDF8),
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                fontFamily = FontFamily.Monospace,
            )
            Text(
                text = lastTouchpadWireLine,
                color = Color(0xFFE2E8F0),
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
            )
            Button(onClick = onLaunchSandboxSession) {
                Text("Abrir Sesión Completa (Gamepad + Pantalla Inferior)")
            }
        }
    }
}

@Composable
private fun RuntimeTabContent(
    hardwareProfile: DeviceHardwareProfile?,
    runtimeStatus: RuntimeStatus?,
    nativeStackStatus: com.aegisps4.core.runtime.NativeHostStackStatus,
    installedDrivers: List<InstalledVulkanDriver>,
    selectedDriverId: String?,
    onSelectDriver: (String?) -> Unit,
    onImportDriverZip: () -> Unit,
    firmwareReport: FirmwareValidationReport?,
    statusBannerMessage: String?,
    isExtracting: Boolean,
    onExtractRuntime: () -> Unit,
    onRefreshStatus: () -> Unit,
) {
    Text(
        text = "Runtime ARM64, Drivers & Firmware",
        fontSize = 24.sp,
        fontWeight = FontWeight.Bold,
        color = Color.White,
    )

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            StatusRow("NDK · AF_UNIX Bridge (libaegis_bridge.so)", nativeStackStatus.afUnixBridgeLoaded)
            StatusRow("NDK · X11 / ALSA / SysVSHM (libbachata_xserver.so)", nativeStackStatus.xServerNativeLoaded)
            StatusRow("NDK · Mesa Turnip Loader (libadrenotools.so)", nativeStackStatus.adrenotoolsLoaded)
            StatusRow("NDK · Vortek Vulkan Server (libvortekrenderer.so)", nativeStackStatus.vortekRendererLoaded)
            StatusRow("Host Loader (libaegis_host_loader.so)", runtimeStatus?.hostLoaderPresent == true)
            StatusRow("Archivo runtime.zip en assets", runtimeStatus?.bundledRuntimeAssetPresent == true)
            StatusRow("Rootfs Debian/glibc extraído", runtimeStatus?.rootfsExtracted == true)
            StatusRow("Binario shadps4-arm64-fex", runtimeStatus?.emulatorBinaryPresent == true)
            statusBannerMessage?.let {
                Text(text = it, color = Color(0xFFFBBF24), fontSize = 13.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onExtractRuntime,
                    enabled = !isExtracting && runtimeStatus?.bundledRuntimeAssetPresent == true,
                ) {
                    Text(if (isExtracting) "Extrayendo..." else "Extraer Runtime Embebido")
                }
                OutlinedButton(onClick = onRefreshStatus) {
                    Text("Refrescar")
                }
            }
        }
    }

    // Mesa Turnip / Custom Vulkan Driver Manager
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Drivers Vulkan (Mesa Turnip / Adrenotools)", color = Color.White, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Recomendado: ${hardwareProfile?.recommendedDriver?.displayName ?: "Mesa Turnip"}",
                        color = Color(0xFF38BDF8),
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }
                Button(onClick = onImportDriverZip) {
                    Text("Importar .zip")
                }
            }

            if (installedDrivers.isEmpty()) {
                Text(
                    text = "Usando driver Vulkan del sistema. Importa un paquete Mesa Turnip (.zip de Adrenotools) para Adreno 740.",
                    color = Color(0xFF94A3B8),
                    fontSize = 13.sp,
                )
            } else {
                installedDrivers.forEach { driver ->
                    val isSelected = driver.id == selectedDriverId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) Color(0xFF1E3A5F) else Color(0xFF0E1422))
                            .clickable { onSelectDriver(driver.id) }
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "${driver.name} (${driver.version})",
                            color = Color.White,
                            fontSize = 13.sp,
                        )
                        Text(
                            text = if (isSelected) "ACTIVO" else "Seleccionar",
                            color = if (isSelected) Color(0xFF34D399) else Color(0xFF94A3B8),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        }
    }

    // Legal user-dumped PS4 .sprx firmware module checklist
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val found = firmwareReport?.totalSprxFound ?: 0
            Text(
                text = "Módulos de Firmware PS4 (.sprx) — $found encontrados",
                color = Color.White,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = if (firmwareReport?.hasCoreMinimum == true) {
                    "Todos los módulos base recomendados están presentes."
                } else {
                    "Faltan módulos base (${firmwareReport?.missingCoreModules?.size ?: 0}): colócalos desde el dump legal de tu PS4 en aegis_storage/firmware/."
                },
                color = if (firmwareReport?.hasCoreMinimum == true) Color(0xFF34D399) else Color(0xFF94A3B8),
                fontSize = 13.sp,
            )
        }
    }
}

@Composable
private fun StatusRow(label: String, ok: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, color = Color(0xFFCBD5E1), fontSize = 14.sp)
        Text(
            text = if (ok) "OK" else "PENDIENTE",
            color = if (ok) Color(0xFF34D399) else Color(0xFFFBBF24),
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
        )
    }
}

@Composable
private fun PresetsTabContent(
    selectedTier: PerformanceTier,
    onSelectTier: (PerformanceTier) -> Unit,
) {
    Text(
        text = "Perfiles de Memoria y Rendimiento",
        fontSize = 24.sp,
        fontWeight = FontWeight.Bold,
        color = Color.White,
    )

    PerformanceTier.entries.forEach { tier ->
        val selected = tier == selectedTier
        Card(
            colors = CardDefaults.cardColors(
                containerColor = if (selected) Color(0xFF172B47) else MaterialTheme.colorScheme.surface,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) Color(0xFF38BDF8) else Color(0xFF1E293B),
                    shape = RoundedCornerShape(12.dp),
                )
                .clickable { onSelectTier(tier) },
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "${tier.label} · ${tier.defaultResolutionHeight}p · Caché ${tier.maxShaderCacheMb} MB",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                )
                Text(text = tier.description, color = Color(0xFF94A3B8), fontSize = 13.sp)
                Text(
                    text = "Alerta OOM: >${tier.oomWarningPercent}% RAM",
                    color = Color(0xFF38BDF8),
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }
    }
}
