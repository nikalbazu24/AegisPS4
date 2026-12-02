// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project
// SPDX-License-Identifier: GPL-2.0-or-later

package com.aegisps4.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.provider.Settings
import android.view.Display
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.aegisps4.core.dualscreen.CompanionTelemetry
import com.aegisps4.core.dualscreen.SecondaryDisplayInfo
import com.aegisps4.core.dualscreen.SecondaryDisplayManager
import com.aegisps4.core.dualscreen.ThorCompanionPresentation
import com.aegisps4.core.protocol.ControllerSnapshot
import com.aegisps4.core.runtime.AegisAppSettings
import com.aegisps4.core.runtime.AppSettingsStore
import com.aegisps4.core.runtime.DeviceHardwareProfile
import com.aegisps4.core.runtime.DriverManager
import com.aegisps4.core.runtime.FirmwareValidationReport
import com.aegisps4.core.runtime.FirmwareValidator
import com.aegisps4.core.runtime.GameLibraryRepository
import com.aegisps4.core.runtime.GameProfileStore
import com.aegisps4.core.runtime.GameRuntimeProfile
import com.aegisps4.core.runtime.GameShaderCacheStatus
import com.aegisps4.core.runtime.HardwareProfiler
import com.aegisps4.core.runtime.InstalledPs4Game
import com.aegisps4.core.runtime.InstalledVulkanDriver
import com.aegisps4.core.runtime.LiveMemorySnapshot
import com.aegisps4.core.runtime.NativeHostStack
import com.aegisps4.core.runtime.PerformanceTier
import com.aegisps4.core.runtime.RuntimeStatus
import com.aegisps4.core.runtime.RuntimeStorage
import com.aegisps4.core.runtime.ShaderCacheManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private lateinit var runtimeStorage: RuntimeStorage
    private lateinit var appSettingsStore: AppSettingsStore
    private lateinit var shaderCacheManager: ShaderCacheManager
    private lateinit var gameLibrary: GameLibraryRepository
    private lateinit var gameProfileStore: GameProfileStore
    private lateinit var driverManager: DriverManager
    private lateinit var firmwareValidator: FirmwareValidator
    private lateinit var secondaryDisplayManager: SecondaryDisplayManager
    private var companionPresentation: ThorCompanionPresentation? = null

    private var hardwareProfile by mutableStateOf<DeviceHardwareProfile?>(null)
    private var selectedTier by mutableStateOf(PerformanceTier.THOR_PRO_12GB)
    private var appSettings by mutableStateOf(AegisAppSettings())
    private var runtimeStatus by mutableStateOf<RuntimeStatus?>(null)
    private var liveMemory by mutableStateOf<LiveMemorySnapshot?>(null)
    private var installedGames by mutableStateOf<List<InstalledPs4Game>>(emptyList())
    private var defaultGameRoots by mutableStateOf<List<String>>(emptyList())
    private var customGameRoots by mutableStateOf<List<String>>(emptyList())
    private var hasAllFilesPermission by mutableStateOf(false)
    private var gameProfiles by mutableStateOf<Map<String, GameRuntimeProfile>>(emptyMap())
    private var shaderCacheStatuses by mutableStateOf<Map<String, GameShaderCacheStatus>>(emptyMap())
    private var installedDrivers by mutableStateOf<List<InstalledVulkanDriver>>(emptyList())
    private var selectedDriverId by mutableStateOf<String?>(null)
    private var firmwareReport by mutableStateOf<FirmwareValidationReport?>(null)
    private var secondaryDisplayInfo by mutableStateOf<SecondaryDisplayInfo?>(null)
    private var dualScreenEnabled by mutableStateOf(true)
    private var lastTouchpadWireLine by mutableStateOf("Toca la pantalla inferior (AYN Thor) para probar el Touchpad DS4...")
    private var statusBannerMessage by mutableStateOf<String?>(null)
    private var isExtracting by mutableStateOf(false)
    private var inputSequence by mutableLongStateOf(0L)
    private var pendingCrashReportFile by mutableStateOf<java.io.File?>(null)

    private val pickDriverZipLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            importDriverArchive(uri)
        }
    }

    private val pickSprxFilesLauncher = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            importSprxModules(uris)
        }
    }

    private val pickGameFolderLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri: Uri? ->
        if (uri != null) {
            addGameFolderFromTreeUri(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        runtimeStorage = RuntimeStorage(this)
        appSettingsStore = AppSettingsStore(runtimeStorage)
        shaderCacheManager = ShaderCacheManager(runtimeStorage)
        gameLibrary = GameLibraryRepository(runtimeStorage)
        gameProfileStore = GameProfileStore(runtimeStorage.profilesDir)
        driverManager = DriverManager(runtimeStorage)
        firmwareValidator = FirmwareValidator(runtimeStorage)
        secondaryDisplayManager = SecondaryDisplayManager(this)

        val profile = HardwareProfiler.inspect(this)
        hardwareProfile = profile
        selectedTier = profile.recommendedTier
        val loadedSettings = appSettingsStore.load(profile.recommendedTier)
        appSettings = loadedSettings
        dualScreenEnabled = loadedSettings.dualScreenEnabled
        selectedDriverId = loadedSettings.selectedDriverId
        refreshAllState()
        startTelemetryLoop()

        setContent {
            AegisDashboardScreen(
                hardwareProfile = hardwareProfile,
                selectedTier = selectedTier,
                onSelectTier = { tier ->
                    selectedTier = tier
                    reloadGameProfiles()
                    pushCompanionTelemetry()
                },
                appSettings = appSettings,
                onUpdateSettings = { updated ->
                    appSettings = updated
                    dualScreenEnabled = updated.dualScreenEnabled
                    selectedDriverId = updated.selectedDriverId
                    appSettingsStore.save(updated)
                    reloadShaderCacheStatuses()
                },
                runtimeStatus = runtimeStatus,
                nativeStackStatus = NativeHostStack.inspect(),
                installedGames = installedGames,
                defaultGameRoots = defaultGameRoots,
                customGameRoots = customGameRoots,
                hasAllFilesPermission = hasAllFilesPermission,
                onPickGameFolder = { launchGameFolderPicker() },
                onRemoveGameFolder = { path ->
                    if (gameLibrary.removeSearchRoot(path)) {
                        refreshAllState()
                        statusBannerMessage = "Carpeta quitada: $path"
                    }
                },
                onRequestAllFilesPermission = { requestAllFilesPermission() },
                gameProfiles = gameProfiles,
                shaderCacheStatuses = shaderCacheStatuses,
                onClearGameShaderCache = { titleId ->
                    shaderCacheManager.clearGameCache(titleId)
                    reloadShaderCacheStatuses()
                    statusBannerMessage = "Caché de sombreadores limpiada para $titleId (se recompilará en el próximo inicio)."
                },
                onClearAllShaderCaches = {
                    val count = shaderCacheManager.clearAllCaches()
                    reloadShaderCacheStatuses()
                    statusBannerMessage = "Caché de sombreadores reiniciada ($count título(s)). Se compilará al abrir cada juego."
                },
                onSaveGameProfile = { updated ->
                    gameProfileStore.save(updated)
                    reloadGameProfiles()
                    statusBannerMessage = "Perfil guardado para ${updated.titleId} (${updated.resolutionHeight}p · ${updated.vortekMaxMemoryMb} MB)"
                },
                installedDrivers = installedDrivers,
                selectedDriverId = selectedDriverId,
                onSelectDriver = { id ->
                    selectedDriverId = id
                    appSettings = appSettings.copy(selectedDriverId = id)
                    appSettingsStore.save(appSettings)
                    reloadShaderCacheStatuses()
                },
                onImportDriverZip = {
                    pickDriverZipLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                },
                onImportSprxFiles = {
                    pickSprxFilesLauncher.launch(arrayOf("*/*"))
                },
                firmwareReport = firmwareReport,
                liveMemory = liveMemory,
                secondaryDisplayInfo = secondaryDisplayInfo,
                dualScreenEnabled = dualScreenEnabled,
                onToggleDualScreen = { enabled ->
                    dualScreenEnabled = enabled
                    appSettings = appSettings.copy(dualScreenEnabled = enabled)
                    appSettingsStore.save(appSettings)
                    if (enabled) {
                        attachCompanionDisplay(secondaryDisplayManager.findSecondaryDisplay())
                    } else {
                        detachCompanionDisplay()
                    }
                },
                lastTouchpadWireLine = lastTouchpadWireLine,
                statusBannerMessage = statusBannerMessage,
                isExtracting = isExtracting,
                onExtractRuntime = { extractBundledRuntime() },
                onRefreshStatus = { refreshAllState() },
                onLaunchGame = { game -> launchSession(game) },
                onLaunchSandboxSession = { launchSession(null) },
            )

            val crashFile = pendingCrashReportFile
            if (crashFile != null) {
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { pendingCrashReportFile = null },
                    title = {
                        androidx.compose.material3.Text("Cierre nativo capturado")
                    },
                    text = {
                        androidx.compose.material3.Text(
                            "AegisPS4 guardó la caja negra del cierre anterior (símbolo exacto + últimas 24 llamadas Vulkan + shadps4.log). ¿Quieres compartir el .txt ahora por Telegram?",
                        )
                    },
                    confirmButton = {
                        androidx.compose.material3.TextButton(
                            onClick = {
                                shareDiagnosticFile(crashFile)
                                pendingCrashReportFile = null
                            },
                        ) {
                            androidx.compose.material3.Text("Enviar por Telegram (.txt)")
                        }
                    },
                    dismissButton = {
                        androidx.compose.material3.TextButton(
                            onClick = { pendingCrashReportFile = null },
                        ) {
                            androidx.compose.material3.Text("Cerrar")
                        }
                    },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val previouslyGranted = hasAllFilesPermission
        hasAllFilesPermission = Environment.isExternalStorageManager()
        if (hasAllFilesPermission && !previouslyGranted) {
            refreshAllState()
            statusBannerMessage = if (installedGames.isNotEmpty()) {
                "Acceso concedido · ${installedGames.size} juego(s) detectados."
            } else {
                "Acceso al almacenamiento concedido. Ya puedes elegir cualquier carpeta de juegos."
            }
        } else {
            refreshAllState()
        }
        checkPendingNativeCrash()
    }

    private fun checkPendingNativeCrash() {
        val rawCrash = java.io.File(runtimeStorage.logsDir, "last_native_crash.txt")
        if (!rawCrash.isFile) return
        val stamp = java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.US).format(java.util.Date())
        val outFile = java.io.File(runtimeStorage.logsDir, "aegis_native_crash_$stamp.txt")
        val shadLog = java.io.File(runtimeStorage.storageRoot, "xdg/data/shadPS4/log/shadps4.log")
        val shadCfg = java.io.File(runtimeStorage.storageRoot, "xdg/data/shadPS4/config.json")
        val ansiRegex = Regex("\u001B\\[[;\\d]*m")
        val merged = buildString {
            appendLine(runCatching { rawCrash.readText().trim() }.getOrDefault("(error leyendo caja negra)"))
            appendLine()
            appendLine("--- shadps4.log (last 400 lines) ---")
            if (shadLog.isFile) {
                runCatching { shadLog.readLines().takeLast(400) }.getOrDefault(emptyList())
                    .forEach { appendLine(it.replace(ansiRegex, "")) }
            } else {
                appendLine("(sin shadps4.log)")
            }
            appendLine()
            appendLine("--- config.json ---")
            if (shadCfg.isFile) {
                appendLine(runCatching { shadCfg.readText().trim() }.getOrDefault("(sin config.json)"))
            }
        }
        runCatching {
            outFile.writeText(merged)
            rawCrash.delete()
            pendingCrashReportFile = outFile
        }
    }

    private fun shareDiagnosticFile(file: java.io.File) {
        runCatching {
            val uri = androidx.core.content.FileProvider.getUriForFile(
                this,
                "${packageName}.fileprovider",
                file,
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "AegisPS4 Native Crash Report")
                clipData = android.content.ClipData.newRawUri("AegisPS4 Crash Report", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(shareIntent, "Enviar reporte AegisPS4 (Telegram / archivo)"))
        }.onFailure { err ->
            statusBannerMessage = "No se pudo compartir reporte: ${err.message}"
        }
    }

    override fun onStart() {
        super.onStart()
        secondaryDisplayManager.startObserving { display ->
            secondaryDisplayInfo = secondaryDisplayManager.inspectSecondaryDisplay()
            if (dualScreenEnabled) {
                attachCompanionDisplay(display)
            }
        }
    }

    override fun onStop() {
        super.onStop()
        secondaryDisplayManager.stopObserving()
        detachCompanionDisplay()
    }

    private fun launchGameFolderPicker() {
        hasAllFilesPermission = Environment.isExternalStorageManager()
        if (!hasAllFilesPermission) {
            statusBannerMessage = "Primero activa 'Permitir acceso para administrar todos los archivos' y vuelve atrás para elegir tu carpeta."
            requestAllFilesPermission()
            return
        }
        pickGameFolderLauncher.launch(null)
    }

    private fun requestAllFilesPermission() {
        val appIntent = Intent(
            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
            Uri.parse("package:$packageName"),
        )
        runCatching { startActivity(appIntent) }.onFailure {
            runCatching {
                startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }.onFailure { err ->
                statusBannerMessage = "No se pudo abrir Ajustes de almacenamiento: ${err.message}"
            }
        }
    }

    private fun addGameFolderFromTreeUri(uri: Uri) {
        runCatching {
            contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        val treeId = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull()
        val resolvedPath = GameLibraryRepository.resolveTreeDocumentIdToPath(treeId)
        if (resolvedPath == null) {
            statusBannerMessage = "No se pudo resolver la ruta de la carpeta seleccionada ($treeId)."
            return
        }
        gameLibrary.addSearchRoot(resolvedPath)
        refreshAllState()
        statusBannerMessage = if (installedGames.isNotEmpty()) {
            "Carpeta añadida: $resolvedPath · ${installedGames.size} juego(s) listos en tu biblioteca."
        } else {
            "Carpeta añadida: $resolvedPath · No se hallaron eboot.bin dentro todavía (acepta carpetas con eboot.bin o subcarpetas de juegos)."
        }
    }

    private fun refreshAllState() {
        hasAllFilesPermission = Environment.isExternalStorageManager()
        runtimeStatus = runtimeStorage.inspectStatus()
        defaultGameRoots = gameLibrary.getDefaultSearchRoots().map { it.absolutePath }
        customGameRoots = gameLibrary.getCustomSearchRoots()
        installedGames = gameLibrary.scanGames()
        reloadGameProfiles()
        installedDrivers = driverManager.listDrivers()
        if (selectedDriverId != null && installedDrivers.none { it.id == selectedDriverId }) {
            selectedDriverId = installedDrivers.firstOrNull()?.id
        }
        reloadShaderCacheStatuses()
        firmwareReport = firmwareValidator.inspect()
        liveMemory = HardwareProfiler.readLiveMemory(this)
        secondaryDisplayInfo = secondaryDisplayManager.inspectSecondaryDisplay()
    }

    private fun reloadGameProfiles() {
        gameProfiles = installedGames.associate { game ->
            game.titleId to gameProfileStore.loadOrDefault(game.titleId, selectedTier, game.title)
        }
    }

    private fun reloadShaderCacheStatuses() {
        val activeDriver = installedDrivers.firstOrNull { it.id == selectedDriverId }
        val fp = ShaderCacheManager.driverFingerprint(activeDriver?.libraryFile?.absolutePath)
        shaderCacheStatuses = installedGames.associate { game ->
            game.titleId to shaderCacheManager.inspectGameCache(game.titleId, fp)
        }
    }

    private fun launchSession(game: InstalledPs4Game?) {
        val perGame = game?.let {
            gameProfiles[it.titleId] ?: gameProfileStore.loadOrDefault(it.titleId, selectedTier, it.title)
        }
        val effectiveDriverId = perGame?.driverIdOverride ?: selectedDriverId
        val activeDriver = installedDrivers.firstOrNull { it.id == effectiveDriverId }

        val intent = Intent(this, GameSessionActivity::class.java).apply {
            putExtra(GameSessionActivity.EXTRA_GAME_TITLE, game?.title ?: "AegisPS4 Sandbox (AYN Thor)")
            putExtra(GameSessionActivity.EXTRA_TITLE_ID, game?.titleId ?: "SANDBOX")
            putExtra(
                GameSessionActivity.EXTRA_RESOLUTION_HEIGHT,
                perGame?.resolutionHeight ?: appSettings.internalResolutionHeight,
            )
            putExtra(GameSessionActivity.EXTRA_PRESET_LABEL, selectedTier.label)
            putExtra(GameSessionActivity.EXTRA_DRIVER_NAME, activeDriver?.name ?: "Sistema Vulkan")
            putExtra(GameSessionActivity.EXTRA_PRECOMPILE_SHADERS, appSettings.shaderPrecompileFirstBoot)
            perGame?.let {
                putExtra(GameSessionActivity.EXTRA_VORTEK_MEMORY_MB, it.vortekMaxMemoryMb)
            }
            game?.let { putExtra(GameSessionActivity.EXTRA_EBOOT_PATH, it.ebootFile.absolutePath) }
            game?.iconFile?.let { putExtra(GameSessionActivity.EXTRA_GAME_ICON_PATH, it.absolutePath) }
            activeDriver?.let { putExtra(GameSessionActivity.EXTRA_DRIVER_PATH, it.libraryFile.absolutePath) }
        }
        startActivity(intent)
    }

    private fun importDriverArchive(uri: Uri) {
        val displayName = resolveFileName(uri).removeSuffix(".zip")
        statusBannerMessage = "Importando driver Vulkan '$displayName'..."
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                contentResolver.openInputStream(uri)?.use { stream ->
                    driverManager.importDriverZip(stream, displayName)
                } ?: Result.failure(IllegalStateException("No se pudo abrir el archivo seleccionado"))
            }
            refreshAllState()
            statusBannerMessage = result.fold(
                onSuccess = { driver ->
                    selectedDriverId = driver.id
                    "Driver importado: ${driver.name} (${driver.version})"
                },
                onFailure = { err -> "Error importando driver: ${err.message}" },
            )
        }
    }

    private fun importSprxModules(uris: List<Uri>) {
        statusBannerMessage = "Importando ${uris.size} módulo(s) .sprx..."
        lifecycleScope.launch {
            var imported = 0
            var failed = 0
            withContext(Dispatchers.IO) {
                for (uri in uris) {
                    val fileName = resolveFileName(uri)
                    val res = contentResolver.openInputStream(uri)?.use { stream ->
                        firmwareValidator.importSprxModule(fileName, stream)
                    }
                    if (res?.isSuccess == true) imported++ else failed++
                }
            }
            refreshAllState()
            statusBannerMessage = "Firmware actualizado: $imported módulo(s) .sprx importados" +
                if (failed > 0) " ($failed omitidos)" else "."
        }
    }

    private fun resolveFileName(uri: Uri): String {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return cursor.getString(idx)
            }
        }
        return "file"
    }

    private fun startTelemetryLoop() {
        lifecycleScope.launch {
            while (isActive) {
                liveMemory = HardwareProfiler.readLiveMemory(this@MainActivity)
                pushCompanionTelemetry()
                delay(1500L)
            }
        }
    }

    private fun attachCompanionDisplay(display: Display?) {
        detachCompanionDisplay()
        if (display == null) return

        val presentation = ThorCompanionPresentation(
            outerContext = this,
            display = display,
            onTouchpadChanged = { down, tx, ty, buttonMask ->
                inputSequence += 1L
                val snapshot = ControllerSnapshot(
                    slot = 0,
                    sequence = inputSequence,
                    buttons = buttonMask,
                    touchDown = down,
                    touchX = tx,
                    touchY = ty,
                )
                lastTouchpadWireLine = snapshot.toWireLine().trimEnd()
            },
            onQuickMenuPressed = {
                lastTouchpadWireLine = "[AEGIS MENU] Boton rapido pulsado en pantalla inferior"
            },
        )
        runCatching {
            presentation.show()
            companionPresentation = presentation
            pushCompanionTelemetry()
        }
    }

    private fun detachCompanionDisplay() {
        runCatching { companionPresentation?.dismiss() }
        companionPresentation = null
    }

    private fun pushCompanionTelemetry() {
        companionPresentation?.updateTelemetry(
            CompanionTelemetry(
                fps = 0,
                memory = liveMemory,
                activePresetLabel = selectedTier.label,
                sessionState = if (runtimeStatus?.isReadyToLaunch == true) "READY" else "PHASE-2",
            ),
        )
    }

    private fun extractBundledRuntime() {
        if (isExtracting) return
        isExtracting = true
        statusBannerMessage = "Extrayendo runtime ARM64 (rootfs glibc + shadps4-arm64-fex)..."
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runtimeStorage.extractBundledRuntime { count ->
                    runOnUiThread {
                        statusBannerMessage = "Extrayendo runtime ARM64... ($count archivos)"
                    }
                }
            }
            isExtracting = false
            refreshAllState()
            statusBannerMessage = result.fold(
                onSuccess = { count -> "Runtime listo: $count archivos extraidos correctamente." },
                onFailure = { err -> "Error extrayendo runtime: ${err.message}" },
            )
            pushCompanionTelemetry()
        }
    }
}
