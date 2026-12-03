// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project
// SPDX-License-Identifier: GPL-2.0-or-later

package com.aegisps4.app.ui.screens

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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aegisps4.app.ui.components.AegisIconKind
import com.aegisps4.app.ui.components.AegisPillChip
import com.aegisps4.app.ui.components.AegisPrimaryButton
import com.aegisps4.app.ui.components.AegisSecondaryButton
import com.aegisps4.app.ui.components.AegisSlash
import com.aegisps4.app.ui.components.AegisStrokeIcon
import com.aegisps4.app.ui.components.AegisTelemetrySlashBar
import com.aegisps4.app.ui.components.AegisToggleSwitch
import com.aegisps4.app.ui.components.aegisFocusable
import com.aegisps4.app.ui.theme.AegisColors
import com.aegisps4.app.ui.theme.AegisScreenBackground
import com.aegisps4.app.ui.theme.AegisTextStyles
import com.aegisps4.app.ui.theme.InterFamily
import com.aegisps4.core.dualscreen.SecondaryDisplayInfo
import com.aegisps4.core.runtime.AegisAppSettings
import com.aegisps4.core.runtime.AppSettingsStore
import com.aegisps4.core.runtime.DeviceHardwareProfile
import com.aegisps4.core.runtime.FirmwareValidationReport
import com.aegisps4.core.runtime.InstalledVulkanDriver
import com.aegisps4.core.runtime.LiveMemorySnapshot
import com.aegisps4.core.runtime.NativeHostStackStatus
import com.aegisps4.core.runtime.PerformanceTier
import com.aegisps4.core.runtime.RuntimeStatus

enum class SettingsCategory(val title: String, val icon: AegisIconKind) {
    GRAPHICS("Gráficos", AegisIconKind.GRAPHICS),
    CPU("CPU", AegisIconKind.CPU),
    AUDIO("Sonido", AegisIconKind.AUDIO),
    CONTROLS("Controles", AegisIconKind.CONTROLS),
    FILES("Archivos", AegisIconKind.FILES),
    DUAL_SCREEN("Doble pantalla", AegisIconKind.DUAL_SCREEN),
}

/**
 * Screen 5 — Ajustes (Settings):
 * - 76 dp sidebar rail + 280 dp category list (Gráficos, CPU, Sonido, Controles, Archivos, Doble pantalla)
 * - Active category has Panel background + 50° cyan slash
 * - Full persistent wiring to GPU drivers, shader pre-compilation, PerformanceTier, Runtime extraction, .sprx firmware, and AYN Thor dual screen.
 */
@Composable
fun SettingsScreen(
    initialCategory: SettingsCategory = SettingsCategory.GRAPHICS,
    activeSidebar: SidebarDestination = SidebarDestination.SETTINGS,
    hardwareProfile: DeviceHardwareProfile?,
    selectedTier: PerformanceTier,
    onSelectTier: (PerformanceTier) -> Unit,
    appSettings: AegisAppSettings,
    onUpdateSettings: (AegisAppSettings) -> Unit,
    onClearAllShaderCaches: () -> Unit,
    runtimeStatus: RuntimeStatus?,
    nativeStackStatus: NativeHostStackStatus,
    defaultGameRoots: List<String>,
    customGameRoots: List<String>,
    hasAllFilesPermission: Boolean,
    onPickGameFolder: () -> Unit,
    onRemoveGameFolder: (String) -> Unit,
    onRequestAllFilesPermission: () -> Unit,
    installedDrivers: List<InstalledVulkanDriver>,
    selectedDriverId: String?,
    onSelectDriver: (String?) -> Unit,
    onImportDriverZip: () -> Unit,
    onImportSprxFiles: () -> Unit,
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
    onLaunchSandboxSession: () -> Unit,
    onNavigateSidebar: (SidebarDestination) -> Unit,
) {
    var category by remember(initialCategory) { mutableStateOf(initialCategory) }
    var localFeedback by remember { mutableStateOf<String?>(null) }

    AegisScreenBackground {
        Row(modifier = Modifier.fillMaxSize()) {
            AegisSidebarRail(
                active = activeSidebar,
                onSelect = onNavigateSidebar,
            )

            // 280 dp category panel
            Column(
                modifier = Modifier
                    .width(280.dp)
                    .fillMaxHeight()
                    .background(AegisColors.Marino.copy(alpha = 0.72f))
                    .drawBehind {
                        drawLine(
                            color = AegisColors.LineaSuave,
                            start = Offset(size.width, 0f),
                            end = Offset(size.width, size.height),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }
                    .padding(horizontal = 16.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(text = "CONFIGURACIÓN", style = AegisTextStyles.MonoLabel)
                Text(
                    text = "Ajustes",
                    style = AegisTextStyles.SectionTitle,
                    modifier = Modifier.padding(bottom = 8.dp),
                )

                SettingsCategory.entries.forEach { item ->
                    val selected = item == category
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .aegisFocusable(cornerRadius = 14.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) AegisColors.Panel else Color.Transparent)
                            .border(
                                width = if (selected) 1.dp else 0.dp,
                                color = if (selected) AegisColors.Linea else Color.Transparent,
                                shape = RoundedCornerShape(14.dp),
                            )
                            .clickable {
                                category = item
                                localFeedback = null
                            }
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (selected) {
                            AegisSlash(width = 4.dp, height = 16.dp, lit = true)
                        } else {
                            Spacer(modifier = Modifier.width(18.dp))
                        }
                        AegisStrokeIcon(
                            kind = item.icon,
                            color = if (selected) AegisColors.Corte else AegisColors.Acero,
                            size = 20.dp,
                        )
                        Text(
                            text = item.title,
                            fontFamily = InterFamily,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            fontSize = 14.sp,
                            color = if (selected) AegisColors.Blanco else AegisColors.Niebla,
                        )
                    }
                }
            }

            // Right detail content
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 28.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(text = "AJUSTES · ${category.title.uppercase()}", style = AegisTextStyles.MonoLabel)
                Text(text = category.title, style = AegisTextStyles.SectionTitle)

                (localFeedback ?: statusBannerMessage)?.let { msg ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(AegisColors.Panel.copy(alpha = 0.85f))
                            .border(1.dp, AegisColors.Corte.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Text(text = msg, style = AegisTextStyles.MonoData.copy(color = AegisColors.Corte))
                    }
                }

                when (category) {
                    SettingsCategory.GRAPHICS -> {
                        SettingsSectionCard("Controlador de GPU (Vulkan / Adrenotools)") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Motor Vulkan activo",
                                        fontFamily = InterFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        color = AegisColors.Blanco,
                                        fontSize = 14.sp,
                                    )
                                    Text(
                                        text = "Recomendado: ${hardwareProfile?.recommendedDriver?.displayName ?: "Mesa Turnip"}",
                                        style = AegisTextStyles.MonoData,
                                    )
                                }
                                AegisPrimaryButton(
                                    text = "Importar Turnip .zip",
                                    icon = AegisIconKind.INSTALL,
                                    onClick = onImportDriverZip,
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AegisPillChip(
                                    text = "Sistema",
                                    selected = selectedDriverId == null,
                                    onClick = { onSelectDriver(null) },
                                )
                                installedDrivers.forEach { driver ->
                                    AegisPillChip(
                                        text = "${driver.name} (${driver.version})",
                                        selected = driver.id == selectedDriverId,
                                        onClick = { onSelectDriver(driver.id) },
                                    )
                                }
                            }
                        }

                        SettingsSectionCard("Renderizado y sombreadores") {
                            SettingsRowControl(
                                title = "Resolución interna global",
                                subtitle = "Escala base para títulos sin perfil propio",
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(480 to "0,75× (480p)", 540 to "1× (540p)", 720 to "1,5× (720p)").forEach { (resH, label) ->
                                        AegisPillChip(
                                            text = label,
                                            selected = appSettings.internalResolutionHeight == resH,
                                            onClick = {
                                                onUpdateSettings(appSettings.copy(internalResolutionHeight = resH))
                                                localFeedback = "Resolución base guardada: ${resH}p"
                                            },
                                        )
                                    }
                                }
                            }

                            SettingsRowControl(
                                title = "Pre-compilar sombreadores al primer inicio",
                                subtitle = "Genera la caché Vulkan + JIT FEXCore la 1ª vez que abres un juego para evitar tirones y pausas al cambiar de escena",
                            ) {
                                AegisToggleSwitch(
                                    checked = appSettings.shaderPrecompileFirstBoot,
                                    onCheckedChange = { enabled ->
                                        onUpdateSettings(appSettings.copy(shaderPrecompileFirstBoot = enabled))
                                    },
                                )
                            }

                            SettingsRowControl(
                                title = "Sincronía vertical (V-Sync)",
                                subtitle = "Evita rasgado de imagen en pantalla AMOLED 120 Hz",
                            ) {
                                AegisToggleSwitch(
                                    checked = appSettings.vsyncEnabled,
                                    onCheckedChange = { enabled ->
                                        onUpdateSettings(appSettings.copy(vsyncEnabled = enabled))
                                    },
                                )
                            }

                            SettingsRowControl(
                                title = "Compilar sombreadores en segundo plano",
                                subtitle = "Reduce tirones durante el juego en Adreno 740",
                            ) {
                                AegisToggleSwitch(
                                    checked = appSettings.backgroundShaderCompile,
                                    onCheckedChange = { enabled ->
                                        onUpdateSettings(appSettings.copy(backgroundShaderCompile = enabled))
                                    },
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                AegisSecondaryButton(
                                    text = "Recompilar sombreadores",
                                    cyanBorder = true,
                                    onClick = {
                                        onClearAllShaderCaches()
                                        localFeedback = "Caché de sombreadores limpiada. Se recompilará automáticamente al abrir cada juego."
                                    },
                                )
                                AegisSecondaryButton(
                                    text = "Valores recomendados",
                                    onClick = {
                                        onUpdateSettings(
                                            AppSettingsStore.recommendedFor(selectedTier)
                                                .copy(selectedDriverId = selectedDriverId),
                                        )
                                        localFeedback = "Valores recomendados guardados para ${selectedTier.label}."
                                    },
                                )
                            }
                        }
                    }

                    SettingsCategory.CPU -> {
                        liveMemory?.let { mem ->
                            SettingsSectionCard("Memoria RAM en vivo") {
                                AegisTelemetrySlashBar(
                                    label = "USO DE MEMORIA (${mem.usedMb} / ${mem.totalMb} MB)",
                                    valueText = "${mem.usagePercent}%",
                                    fraction = mem.usagePercent / 100f,
                                    color = if (mem.usagePercent >= selectedTier.oomWarningPercent) AegisColors.Peligro else AegisColors.MeterCpu,
                                )
                            }
                        }

                        SettingsSectionCard("Perfil de rendimiento y presupuesto RAM") {
                            PerformanceTier.entries.forEach { tier ->
                                val selected = tier == selectedTier
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aegisFocusable(cornerRadius = 14.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (selected) AegisColors.Panel else AegisColors.Superficie.copy(alpha = 0.65f))
                                        .border(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) AegisColors.Corte else AegisColors.LineaSuave,
                                            shape = RoundedCornerShape(14.dp),
                                        )
                                        .clickable { onSelectTier(tier) }
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    AegisSlash(width = 4.dp, height = 18.dp, lit = selected)
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "${tier.label} · ${tier.defaultResolutionHeight}p · Caché ${tier.maxShaderCacheMb} MB",
                                            fontFamily = InterFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.sp,
                                            color = AegisColors.Blanco,
                                        )
                                        Text(text = tier.description, style = AegisTextStyles.Body.copy(fontSize = 12.sp))
                                    }
                                    Text(
                                        text = "OOM >${tier.oomWarningPercent}%",
                                        style = AegisTextStyles.MonoLabel.copy(
                                            color = if (selected) AegisColors.Corte else AegisColors.Acero,
                                        ),
                                    )
                                }
                            }
                        }
                    }

                    SettingsCategory.AUDIO -> {
                        SettingsSectionCard("Salida de audio (Bachata AudioOut / AAudio)") {
                            SettingsRowControl(
                                title = "Motor de salida",
                                subtitle = "Streaming PCM directo por AF_UNIX sin latencia extra",
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("Bachata PCM", "OpenAL Soft", "SDL3").forEachIndexed { idx, name ->
                                        AegisPillChip(
                                            text = name,
                                            selected = appSettings.audioBackendIndex == idx,
                                            onClick = {
                                                onUpdateSettings(appSettings.copy(audioBackendIndex = idx))
                                            },
                                        )
                                    }
                                }
                            }
                            SettingsRowControl(
                                title = "Modo baja latencia (48 kHz estéreo)",
                                subtitle = "Ideal para altavoces integrados y auriculares Bluetooth aptX",
                            ) {
                                AegisToggleSwitch(
                                    checked = appSettings.lowLatencyAudio,
                                    onCheckedChange = { enabled ->
                                        onUpdateSettings(appSettings.copy(lowLatencyAudio = enabled))
                                    },
                                )
                            }
                        }
                    }

                    SettingsCategory.CONTROLS -> {
                        SettingsSectionCard("Mando integrado (AYN Thor) y navegación") {
                            Text(
                                text = "Toda la interfaz de AegisPS4 es navegable con cruceta y botones A/B. Durante la partida, los sticks, gatillos analógicos y el panel táctil inferior se combinan en tiempo real sobre BACHATA/1 INPUT.",
                                style = AegisTextStyles.Body,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                AegisPrimaryButton(
                                    text = "Probar mando en Sandbox",
                                    icon = AegisIconKind.CONTROLS,
                                    onClick = onLaunchSandboxSession,
                                )
                            }
                        }
                    }

                    SettingsCategory.FILES -> {
                        val runtimeReady = runtimeStatus?.isReadyToLaunch == true
                        SettingsSectionCard("Carpetas de juegos (Memoria interna y microSD)") {
                            StatusCheckRow(
                                label = "Acceso completo a almacenamiento (Android)",
                                ok = hasAllFilesPermission,
                            )

                            Text(
                                text = "Agrega cualquier carpeta de tu memoria interna o microSD que contenga juegos descomprimidos (eboot.bin + sce_sys/param.sfo), sin mover ni copiar gigas.",
                                style = AegisTextStyles.Body,
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                defaultGameRoots.forEach { path ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(AegisColors.Superficie)
                                            .border(1.dp, AegisColors.LineaSuave, RoundedCornerShape(12.dp))
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = path,
                                            style = AegisTextStyles.MonoData,
                                            modifier = Modifier.weight(1f).padding(end = 12.dp),
                                        )
                                        Text(
                                            text = "BASE",
                                            style = AegisTextStyles.MonoLabel,
                                        )
                                    }
                                }
                                customGameRoots.forEach { path ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(AegisColors.Panel)
                                            .border(1.dp, AegisColors.CorteBorde.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f).padding(end = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            AegisSlash(width = 4.dp, height = 14.dp, lit = true)
                                            Text(
                                                text = path,
                                                style = AegisTextStyles.MonoData.copy(color = AegisColors.Blanco),
                                            )
                                        }
                                        Text(
                                            text = "QUITAR",
                                            style = AegisTextStyles.MonoLabel.copy(color = AegisColors.Peligro),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { onRemoveGameFolder(path) }
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                if (runtimeReady) {
                                    AegisPrimaryButton(
                                        text = "Agregar carpeta de juegos",
                                        icon = AegisIconKind.FILES,
                                        onClick = onPickGameFolder,
                                    )
                                } else {
                                    AegisSecondaryButton(
                                        text = "Agregar carpeta de juegos",
                                        icon = AegisIconKind.FILES,
                                        cyanBorder = true,
                                        onClick = onPickGameFolder,
                                    )
                                }
                                if (!hasAllFilesPermission) {
                                    AegisSecondaryButton(
                                        text = "Conceder permiso",
                                        cyanBorder = true,
                                        onClick = onRequestAllFilesPermission,
                                    )
                                }
                            }
                        }

                        SettingsSectionCard("Runtime ARM64 (AegisPS4-Core + FEXCore)") {
                            StatusCheckRow("NDK · Puente AF_UNIX (libaegis_bridge.so)", nativeStackStatus.afUnixBridgeLoaded)
                            StatusCheckRow("NDK · X11 / ALSA / SysVSHM (libbachata_xserver.so)", nativeStackStatus.xServerNativeLoaded)
                            StatusCheckRow("NDK · Cargador Turnip (libadrenotools.so)", nativeStackStatus.adrenotoolsLoaded)
                            StatusCheckRow("NDK · Servidor Vulkan Vortek (libvortekrenderer.so)", nativeStackStatus.vortekRendererLoaded)
                            StatusCheckRow("Host Loader (libaegis_host_loader.so)", runtimeStatus?.hostLoaderPresent == true)
                            StatusCheckRow("Paquete runtime.zip embebido", runtimeStatus?.bundledRuntimeAssetPresent == true)
                            StatusCheckRow("Rootfs Debian/glibc extraído", runtimeStatus?.rootfsExtracted == true)
                            StatusCheckRow("Binario shadps4-arm64-fex", runtimeStatus?.emulatorBinaryPresent == true)

                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                if (!runtimeReady) {
                                    AegisPrimaryButton(
                                        text = if (isExtracting) "Extrayendo..." else "Extraer Runtime Embebido",
                                        icon = AegisIconKind.INSTALL,
                                        enabled = !isExtracting && runtimeStatus?.bundledRuntimeAssetPresent == true,
                                        onClick = onExtractRuntime,
                                    )
                                } else {
                                    AegisSecondaryButton(
                                        text = if (isExtracting) "Extrayendo..." else "Re-extraer Runtime",
                                        icon = AegisIconKind.INSTALL,
                                        enabled = !isExtracting && runtimeStatus?.bundledRuntimeAssetPresent == true,
                                        onClick = onExtractRuntime,
                                    )
                                }
                                AegisSecondaryButton(
                                    text = "Refrescar estado",
                                    onClick = onRefreshStatus,
                                )
                            }
                        }

                        SettingsSectionCard("Módulos de firmware PS4 (.sprx)") {
                            val found = firmwareReport?.totalSprxFound ?: 0
                            Text(
                                text = if (firmwareReport?.hasCoreMinimum == true) {
                                    "Módulos base completos ($found archivos .sprx detectados)."
                                } else {
                                    "Encontrados: $found · Faltan ${firmwareReport?.missingCoreModules?.size ?: 0} módulos recomendados (${firmwareReport?.missingCoreModules?.take(3)?.joinToString(", ") ?: ""})."
                                },
                                style = AegisTextStyles.Body,
                            )
                            AegisSecondaryButton(
                                text = "Importar módulos .sprx",
                                icon = AegisIconKind.FILES,
                                cyanBorder = firmwareReport?.hasCoreMinimum != true,
                                onClick = onImportSprxFiles,
                            )
                        }
                    }

                    SettingsCategory.DUAL_SCREEN -> {
                        SettingsSectionCard("Pantalla inferior AYN Thor (3,92\" AMOLED)") {
                            SettingsRowControl(
                                title = if (secondaryDisplayInfo != null) {
                                    "Conectada: ${secondaryDisplayInfo.name}"
                                } else {
                                    "Doble pantalla automática"
                                },
                                subtitle = secondaryDisplayInfo?.let {
                                    "ID ${it.displayId} · ${it.widthPx}×${it.heightPx} @ ${it.refreshRateHz.toInt()} Hz · Pantalla superior limpia + telemetría inferior"
                                } ?: "En la AYN Thor, la pantalla superior queda solo con el juego y la inferior muestra FPS, cortes GPU/CPU/Temp, touchpad y accesos rápidos.",
                            ) {
                                AegisToggleSwitch(checked = dualScreenEnabled, onCheckedChange = onToggleDualScreen)
                            }
                        }

                        SettingsSectionCard("Monitor en vivo · BACHATA/1 INPUT") {
                            Text(
                                text = lastTouchpadWireLine,
                                style = AegisTextStyles.MonoData.copy(color = AegisColors.Corte),
                            )
                            AegisPrimaryButton(
                                text = "Abrir sesión de prueba",
                                icon = AegisIconKind.DUAL_SCREEN,
                                onClick = onLaunchSandboxSession,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(AegisColors.Marino.copy(alpha = 0.78f))
            .border(1.dp, AegisColors.LineaSuave, RoundedCornerShape(18.dp))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(text = title.uppercase(), style = AegisTextStyles.MonoLabel)
        content()
    }
}

@Composable
private fun SettingsRowControl(
    title: String,
    subtitle: String,
    control: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                fontFamily = InterFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = AegisColors.Blanco,
            )
            Text(text = subtitle, style = AegisTextStyles.Body.copy(fontSize = 12.sp))
        }
        control()
    }
}

@Composable
private fun StatusCheckRow(label: String, ok: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = AegisTextStyles.Body.copy(color = AegisColors.Blanco, fontSize = 13.sp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AegisSlash(
                width = 4.dp,
                height = 14.dp,
                lit = ok,
                color = AegisColors.CompatPerfecto,
                glowColor = AegisColors.CompatPerfecto,
            )
            Text(
                text = if (ok) "OK" else "PENDIENTE",
                style = AegisTextStyles.MonoLabel.copy(
                    color = if (ok) AegisColors.CompatPerfecto else AegisColors.CompatConFallos,
                ),
            )
        }
    }
}
