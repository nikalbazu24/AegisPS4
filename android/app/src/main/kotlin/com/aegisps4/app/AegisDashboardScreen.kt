// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project
// SPDX-License-Identifier: GPL-2.0-or-later

package com.aegisps4.app

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.aegisps4.app.ui.screens.BootSplashScreen
import com.aegisps4.app.ui.screens.GameDetailsScreen
import com.aegisps4.app.ui.screens.LibraryScreen
import com.aegisps4.app.ui.screens.SettingsCategory
import com.aegisps4.app.ui.screens.SettingsScreen
import com.aegisps4.app.ui.screens.SidebarDestination
import com.aegisps4.app.ui.theme.AegisTheme
import com.aegisps4.core.dualscreen.SecondaryDisplayInfo
import com.aegisps4.core.runtime.AegisAppSettings
import com.aegisps4.core.runtime.DeviceHardwareProfile
import com.aegisps4.core.runtime.FirmwareValidationReport
import com.aegisps4.core.runtime.GameRuntimeProfile
import com.aegisps4.core.runtime.GameShaderCacheStatus
import com.aegisps4.core.runtime.InstalledPs4Game
import com.aegisps4.core.runtime.InstalledVulkanDriver
import com.aegisps4.core.runtime.LiveMemorySnapshot
import com.aegisps4.core.runtime.NativeHostStackStatus
import com.aegisps4.core.runtime.PerformanceTier
import com.aegisps4.core.runtime.RuntimeStatus

private sealed interface AegisRoute {
    data object Boot : AegisRoute
    data object Library : AegisRoute
    data class Details(val game: InstalledPs4Game) : AegisRoute
    data class Settings(
        val category: SettingsCategory,
        val sidebar: SidebarDestination = SidebarDestination.SETTINGS,
    ) : AegisRoute
}

@Composable
fun AegisDashboardScreen(
    hardwareProfile: DeviceHardwareProfile?,
    selectedTier: PerformanceTier,
    onSelectTier: (PerformanceTier) -> Unit,
    appSettings: AegisAppSettings,
    onUpdateSettings: (AegisAppSettings) -> Unit,
    runtimeStatus: RuntimeStatus?,
    nativeStackStatus: NativeHostStackStatus,
    installedGames: List<InstalledPs4Game>,
    defaultGameRoots: List<String>,
    customGameRoots: List<String>,
    hasAllFilesPermission: Boolean,
    onPickGameFolder: () -> Unit,
    onRemoveGameFolder: (String) -> Unit,
    onRequestAllFilesPermission: () -> Unit,
    gameProfiles: Map<String, GameRuntimeProfile>,
    shaderCacheStatuses: Map<String, GameShaderCacheStatus>,
    onClearGameShaderCache: (String) -> Unit,
    onClearAllShaderCaches: () -> Unit,
    onSaveGameProfile: (GameRuntimeProfile) -> Unit,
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
    onLaunchGame: (InstalledPs4Game) -> Unit,
    onLaunchSandboxSession: () -> Unit,
) {
    var route by remember { mutableStateOf<AegisRoute>(AegisRoute.Boot) }

    val activeDriverName = remember(installedDrivers, selectedDriverId) {
        installedDrivers.firstOrNull { it.id == selectedDriverId }?.name ?: "Sistema Vulkan"
    }

    fun navigateSidebar(dest: SidebarDestination) {
        route = when (dest) {
            SidebarDestination.LIBRARY -> AegisRoute.Library
            SidebarDestination.INSTALL -> AegisRoute.Settings(
                category = SettingsCategory.FILES,
                sidebar = SidebarDestination.INSTALL,
            )
            SidebarDestination.SETTINGS -> AegisRoute.Settings(
                category = SettingsCategory.GRAPHICS,
                sidebar = SidebarDestination.SETTINGS,
            )
            SidebarDestination.PROFILE -> AegisRoute.Settings(
                category = SettingsCategory.CPU,
                sidebar = SidebarDestination.PROFILE,
            )
        }
    }

    BackHandler(enabled = route !is AegisRoute.Library && route !is AegisRoute.Boot) {
        route = AegisRoute.Library
    }

    AegisTheme {
        when (val current = route) {
            is AegisRoute.Boot -> {
                val bootStatus = when {
                    isExtracting -> "EXTRAYENDO RUNTIME ARM64..."
                    runtimeStatus?.isReadyToLaunch == true -> "COMPILANDO SOMBREADORES · 100%"
                    else -> "INICIALIZANDO AEGISPS4 CORE · 92%"
                }
                BootSplashScreen(
                    statusLabel = bootStatus,
                    onFinished = { route = AegisRoute.Library },
                )
            }

            is AegisRoute.Library -> {
                LibraryScreen(
                    hardwareProfile = hardwareProfile,
                    selectedTier = selectedTier,
                    runtimeStatus = runtimeStatus,
                    installedGames = installedGames,
                    gameProfiles = gameProfiles,
                    activeDriverName = activeDriverName,
                    liveMemory = liveMemory,
                    secondaryDisplayInfo = secondaryDisplayInfo,
                    statusBannerMessage = statusBannerMessage,
                    onNavigateSidebar = ::navigateSidebar,
                    onLaunchGame = onLaunchGame,
                    onOpenDetails = { game -> route = AegisRoute.Details(game) },
                    onLaunchSandboxSession = onLaunchSandboxSession,
                    onPickGameFolder = onPickGameFolder,
                    onOpenInstallFiles = {
                        route = AegisRoute.Settings(
                            category = SettingsCategory.FILES,
                            sidebar = SidebarDestination.INSTALL,
                        )
                    },
                )
            }

            is AegisRoute.Details -> {
                val profile = gameProfiles[current.game.titleId]
                    ?: GameRuntimeProfile(titleId = current.game.titleId)
                GameDetailsScreen(
                    game = current.game,
                    profile = profile,
                    installedDrivers = installedDrivers,
                    shaderCacheStatus = shaderCacheStatuses[current.game.titleId],
                    firmwareReport = firmwareReport,
                    onClearShaderCache = { onClearGameShaderCache(current.game.titleId) },
                    onSaveProfile = onSaveGameProfile,
                    onPlay = onLaunchGame,
                    onBack = { route = AegisRoute.Library },
                )
            }

            is AegisRoute.Settings -> {
                SettingsScreen(
                    initialCategory = current.category,
                    activeSidebar = current.sidebar,
                    hardwareProfile = hardwareProfile,
                    selectedTier = selectedTier,
                    onSelectTier = onSelectTier,
                    appSettings = appSettings,
                    onUpdateSettings = onUpdateSettings,
                    onClearAllShaderCaches = onClearAllShaderCaches,
                    runtimeStatus = runtimeStatus,
                    nativeStackStatus = nativeStackStatus,
                    defaultGameRoots = defaultGameRoots,
                    customGameRoots = customGameRoots,
                    hasAllFilesPermission = hasAllFilesPermission,
                    onPickGameFolder = onPickGameFolder,
                    onRemoveGameFolder = onRemoveGameFolder,
                    onRequestAllFilesPermission = onRequestAllFilesPermission,
                    installedDrivers = installedDrivers,
                    selectedDriverId = selectedDriverId,
                    onSelectDriver = onSelectDriver,
                    onImportDriverZip = onImportDriverZip,
                    onImportSprxFiles = onImportSprxFiles,
                    firmwareReport = firmwareReport,
                    liveMemory = liveMemory,
                    secondaryDisplayInfo = secondaryDisplayInfo,
                    dualScreenEnabled = dualScreenEnabled,
                    onToggleDualScreen = onToggleDualScreen,
                    lastTouchpadWireLine = lastTouchpadWireLine,
                    statusBannerMessage = statusBannerMessage,
                    isExtracting = isExtracting,
                    onExtractRuntime = onExtractRuntime,
                    onRefreshStatus = onRefreshStatus,
                    onLaunchSandboxSession = onLaunchSandboxSession,
                    onNavigateSidebar = ::navigateSidebar,
                )
            }
        }
    }
}
