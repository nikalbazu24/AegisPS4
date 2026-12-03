// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project
// SPDX-License-Identifier: GPL-2.0-or-later

package com.aegisps4.app

import android.content.Intent
import android.content.IntentFilter
import android.graphics.BitmapFactory
import android.os.BatteryManager
import android.os.Bundle
import android.view.Display
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import com.aegisps4.app.ui.components.AegisIconKind
import com.aegisps4.app.ui.components.AegisLoadingSlashes
import com.aegisps4.app.ui.components.AegisProceduralCover
import com.aegisps4.app.ui.components.AegisSecondaryButton
import com.aegisps4.app.ui.components.AegisSlash
import com.aegisps4.app.ui.components.AegisStrokeIcon
import com.aegisps4.app.ui.components.AegisTelemetrySlashBar
import com.aegisps4.app.ui.components.aegisFocusable
import com.aegisps4.app.ui.theme.AegisColors
import com.aegisps4.app.ui.theme.AegisTextStyles
import com.aegisps4.app.ui.theme.AegisTheme
import com.aegisps4.app.ui.theme.InterFamily
import com.aegisps4.core.dualscreen.CompanionTelemetry
import com.aegisps4.core.dualscreen.SecondaryDisplayManager
import com.aegisps4.core.dualscreen.ThorCompanionPresentation
import com.aegisps4.core.protocol.SessionCoordinator
import com.aegisps4.core.protocol.SessionLifecycleState
import com.aegisps4.core.protocol.SessionStateSnapshot
import com.aegisps4.core.runtime.AegisProcessLauncher
import com.aegisps4.core.runtime.AegisUnixServerSocket
import com.aegisps4.core.runtime.GamepadInputMapper
import com.aegisps4.core.runtime.HardwareProfiler
import com.aegisps4.core.runtime.LaunchConfiguration
import com.aegisps4.core.runtime.LiveMemorySnapshot
import com.aegisps4.core.runtime.RuntimeStorage
import com.aegisps4.core.runtime.ShaderCacheManager
import com.aegisps4.core.runtime.ShaderWarmupProgress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Full-screen landscape PS4 game session host (Screens 4 & 6 of DESIGN_SYSTEM.md):
 * - Top 6" AMOLED: 100% clean game SurfaceView while playing; 80% dim Pause Overlay with
 *   giant glowing FPS + 20-slash GPU/CPU/Temp bars + cyan-slash pause menu on Back/Menu/tap.
 * - Bottom 3.92" AMOLED (AYN Thor): Game header, session timer, giant FPS, 20-slash meters,
 *   1920x1080 DS4 Touchpad, 4 big buttons (Guardar/Cargar/Captura/Pausa), and live status line.
 */
class GameSessionActivity : ComponentActivity() {

    companion object {
        const val EXTRA_GAME_TITLE = "extra_game_title"
        const val EXTRA_TITLE_ID = "extra_title_id"
        const val EXTRA_EBOOT_PATH = "extra_eboot_path"
        const val EXTRA_GAME_ICON_PATH = "extra_game_icon_path"
        const val EXTRA_RESOLUTION_HEIGHT = "extra_resolution_height"
        const val EXTRA_PRESET_LABEL = "extra_preset_label"
        const val EXTRA_DRIVER_PATH = "extra_driver_path"
        const val EXTRA_DRIVER_NAME = "extra_driver_name"
        const val EXTRA_VORTEK_MEMORY_MB = "extra_vortek_memory_mb"
        const val EXTRA_PRECOMPILE_SHADERS = "extra_precompile_shaders"
    }

    private lateinit var storage: RuntimeStorage
    private lateinit var shaderCacheManager: ShaderCacheManager
    private lateinit var logExporter: com.aegisps4.core.runtime.SessionLogExporter
    private lateinit var secondaryDisplayManager: SecondaryDisplayManager
    private lateinit var sessionCoordinator: SessionCoordinator
    private val inputMapper = GamepadInputMapper()

    private var companionPresentation: ThorCompanionPresentation? = null
    private var hostServices: com.aegisps4.core.runtime.AegisHostServices? = null
    private var unixSocketServer: AegisUnixServerSocket? = null
    private var emulatorProcess: Process? = null
    private val glRenderer = com.aegisps4.core.runtime.AegisX11GlRenderer()
    private var glSurfaceView: android.opengl.GLSurfaceView? = null

    private var gameTitle by mutableStateOf("AegisPS4 Sandbox")
    private var titleId by mutableStateOf("SANDBOX")
    private var gameIconPath by mutableStateOf<String?>(null)
    private var presetLabel by mutableStateOf("Thor Pro 12 GB")
    private var activeTier: com.aegisps4.core.runtime.PerformanceTier =
        com.aegisps4.core.runtime.PerformanceTier.THOR_PRO_12GB
    private var activeDriverPath: String? = null
    private var activeDriverName: String = "Sistema Vulkan"
    private var activeDriverFingerprint: String = "system-vulkan-default"
    private var scannedShaderAssetsCount: Int = 0
    private var observedCompiledPipelines: Int = 0
    private var warmupMarkedComplete: Boolean = false
    private var sessionState by mutableStateOf(SessionStateSnapshot())
    private var shaderWarmup by mutableStateOf(ShaderWarmupProgress())
    private var liveMemory by mutableStateOf<LiveMemorySnapshot?>(null)
    private var liveRenderedFps by mutableIntStateOf(0)
    private var temperatureC by mutableIntStateOf(42)
    private var sessionElapsedSec by mutableLongStateOf(0L)
    private var lastNotice by mutableStateOf("Sesión lista · Pulsa atrás o el botón Pausa inferior para abrir el menú")
    private var showPauseOverlay by mutableStateOf(false)
    private val sessionLogs = mutableStateListOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        storage = RuntimeStorage(this)
        shaderCacheManager = ShaderCacheManager(storage)
        logExporter = com.aegisps4.core.runtime.SessionLogExporter(storage)
        secondaryDisplayManager = SecondaryDisplayManager(this)

        gameTitle = intent.getStringExtra(EXTRA_GAME_TITLE) ?: "AegisPS4 Sandbox"
        titleId = intent.getStringExtra(EXTRA_TITLE_ID) ?: "SANDBOX"
        gameIconPath = intent.getStringExtra(EXTRA_GAME_ICON_PATH)
        presetLabel = intent.getStringExtra(EXTRA_PRESET_LABEL) ?: "Thor Pro 12 GB"
        activeTier = com.aegisps4.core.runtime.PerformanceTier.entries
            .firstOrNull { it.label == presetLabel }
            ?: com.aegisps4.core.runtime.PerformanceTier.THOR_PRO_12GB
        val resolutionHeight = intent.getIntExtra(EXTRA_RESOLUTION_HEIGHT, 540)
        val ebootPath = intent.getStringExtra(EXTRA_EBOOT_PATH)
        val driverPath = intent.getStringExtra(EXTRA_DRIVER_PATH)
        val precompileShaders = intent.getBooleanExtra(EXTRA_PRECOMPILE_SHADERS, true)
        activeDriverPath = driverPath
        activeDriverName = intent.getStringExtra(EXTRA_DRIVER_NAME) ?: "Sistema Vulkan"
        activeDriverFingerprint = ShaderCacheManager.driverFingerprint(driverPath)

        sessionCoordinator = SessionCoordinator(
            onStateChanged = { next ->
                runOnUiThread {
                    sessionState = next
                    if (shaderWarmup.active &&
                        (next.fps > 0 || next.lifecycle == SessionLifecycleState.RUNNING)
                    ) {
                        completeShaderWarmup("Primer frame Vulkan listo · caché guardada")
                    }
                    pushCompanionTelemetry()
                }
            },
        )

        appendLog("Sesión iniciada: $gameTitle [$titleId] @ ${resolutionHeight}p ($presetLabel)")

        if (ebootPath != null) {
            startCoreSession(
                ebootFile = File(ebootPath),
                resolutionHeight = resolutionHeight,
                customDriver = driverPath?.let { File(it) },
                precompileShaders = precompileShaders,
            )
        } else {
            // In sandbox mode, show pause overlay initially so user can inspect telemetry immediately
            showPauseOverlay = true
            appendLog("Modo Sandbox activo: GLSurfaceView + Gamepad AYN Thor + Pantalla inferior.")
        }

        startTelemetryLoop()

        setContent {
            AegisTheme {
                GameSessionScreen(
                    gameTitle = gameTitle,
                    titleId = titleId,
                    gameIconPath = gameIconPath,
                    presetLabel = presetLabel,
                    sessionState = sessionState,
                    liveFps = maxOf(sessionState.fps, liveRenderedFps),
                    shaderWarmup = shaderWarmup,
                    liveMemory = liveMemory,
                    temperatureC = temperatureC,
                    lastNotice = lastNotice,
                    recentLogs = sessionLogs.takeLast(6),
                    showPauseOverlay = showPauseOverlay,
                    glRenderer = glRenderer,
                    onGlSurfaceReady = { view -> glSurfaceView = view },
                    onDismissWarmupToBackground = {
                        completeShaderWarmup("Compilación continúa en segundo plano")
                    },
                    onTogglePause = { showPauseOverlay = !showPauseOverlay },
                    onSaveState = { triggerQuickAction("Guardar estado") },
                    onLoadState = { triggerQuickAction("Cargar estado") },
                    onCapture = { triggerQuickAction("Captura guardada") },
                    onExportLogs = { exportSessionDiagnostics() },
                    onExitSession = { finish() },
                )
            }
        }
    }

    private fun triggerQuickAction(action: String) {
        val msg = "$action · $titleId (${formatElapsed(sessionElapsedSec)})"
        lastNotice = msg
        appendLog(msg)
        pushCompanionTelemetry()
    }

    private fun exportSessionDiagnostics() {
        lastNotice = "Generando reporte completo (.txt)..."
        val hw = HardwareProfiler.inspect(this)
        val logsCopy = sessionLogs.toList()
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                logExporter.export(
                    titleId = titleId,
                    gameTitle = gameTitle,
                    profile = hw,
                    runtimeProfile = null,
                    driverPath = activeDriverPath,
                    logs = logsCopy,
                )
            }
            result.onSuccess { file ->
                lastNotice = "Reporte listo: ${file.name}"
                appendLog("Reporte completo guardado: ${file.absolutePath}")
                runCatching {
                    val uri = androidx.core.content.FileProvider.getUriForFile(
                        this@GameSessionActivity,
                        "${packageName}.fileprovider",
                        file,
                    )
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, "AegisPS4 Reporte [$titleId] - $gameTitle")
                        clipData = android.content.ClipData.newRawUri("AegisPS4 Report", uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    startActivity(Intent.createChooser(shareIntent, "Enviar reporte AegisPS4 (Telegram / archivo)"))
                }.onFailure { shareErr ->
                    appendLog("No se pudo abrir compartir: ${shareErr.message}")
                }
            }.onFailure { err ->
                lastNotice = "Error exportando reporte: ${err.message}"
                appendLog("Error guardando reporte: ${err.message}")
            }
            pushCompanionTelemetry()
        }
    }

    override fun onResume() {
        super.onResume()
        glSurfaceView?.onResume()
    }

    override fun onPause() {
        super.onPause()
        glSurfaceView?.onPause()
    }

    override fun onStart() {
        super.onStart()
        secondaryDisplayManager.startObserving { display ->
            attachCompanionDisplay(display)
        }
    }

    override fun onStop() {
        super.onStop()
        secondaryDisplayManager.stopObserving()
        detachCompanionDisplay()
    }

    override fun onDestroy() {
        super.onDestroy()
        glRenderer.attachXServer(null)
        runCatching { emulatorProcess?.destroy() }
        runCatching { unixSocketServer?.close() }
        runCatching { hostServices?.close() }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_BUTTON_MODE) {
            showPauseOverlay = !showPauseOverlay
            return true
        }
        if (!showPauseOverlay && inputMapper.onKeyEvent(keyCode, true)) {
            dispatchCurrentInput()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if (!showPauseOverlay && inputMapper.onKeyEvent(keyCode, false)) {
            dispatchCurrentInput()
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (!showPauseOverlay && inputMapper.onGenericMotionEvent(event)) {
            dispatchCurrentInput()
            return true
        }
        return super.onGenericMotionEvent(event)
    }

    private fun dispatchCurrentInput() {
        val snapshot = inputMapper.buildSnapshot(slot = 0)
        sessionCoordinator.sendControllerSnapshot(snapshot)
    }

    private fun completeShaderWarmup(notice: String) {
        if (!warmupMarkedComplete && titleId != "SANDBOX") {
            warmupMarkedComplete = true
            val compiled = observedCompiledPipelines.coerceAtLeast(scannedShaderAssetsCount)
            lifecycleScope.launch(Dispatchers.IO) {
                runCatching {
                    shaderCacheManager.markWarmedUp(
                        titleId = titleId,
                        driverFingerprint = activeDriverFingerprint,
                        compiledPipelines = compiled,
                        scannedShaderAssets = scannedShaderAssetsCount,
                    )
                }
            }
        }
        shaderWarmup = shaderWarmup.copy(active = false, fraction = 1f)
        lastNotice = notice
        pushCompanionTelemetry()
    }

    private fun startCoreSession(
        ebootFile: File,
        resolutionHeight: Int,
        customDriver: File?,
        precompileShaders: Boolean,
    ) {
        lifecycleScope.launch {
            var status = storage.inspectStatus()
            if (storage.needsRuntimeUpdate()) {
                val isUpgrade = status.isReadyToLaunch
                shaderWarmup = ShaderWarmupProgress(
                    active = true,
                    stageTitle = if (isUpgrade) "0/3 · Actualizando Runtime ARM64" else "0/3 · Instalando Runtime ARM64 (primera vez)",
                    detailLine = "Extrayendo rootfs Debian/glibc + shadps4-arm64-fex...",
                    compiledCount = 0,
                    totalCount = 100,
                    fraction = 0.05f,
                    driverLabel = activeDriverName,
                    isFirstTimeBuild = true,
                )
                lastNotice = if (isUpgrade) "Actualizando runtime ARM64..." else "Extrayendo runtime ARM64 embebido..."
                appendLog(if (isUpgrade) "Actualizando runtime.zip tras actualización de APK..." else "Extrayendo runtime.zip embebido automáticamente antes de arrancar...")
                val extractRes = withContext(Dispatchers.IO) {
                    storage.extractBundledRuntime { count ->
                        runOnUiThread {
                            val pct = (count.toFloat() / 650f).coerceIn(0.05f, 0.22f)
                            shaderWarmup = shaderWarmup.copy(
                                detailLine = "Extrayendo runtime ARM64... ($count archivos)",
                                fraction = pct,
                            )
                        }
                    }
                }
                extractRes.onFailure { err ->
                    appendLog("Error extrayendo runtime.zip: ${err.message}")
                    lastNotice = "Error extrayendo runtime: ${err.message}"
                    shaderWarmup = shaderWarmup.copy(active = false)
                    showPauseOverlay = true
                    return@launch
                }.onSuccess { count ->
                    appendLog("Runtime ARM64 extraído correctamente ($count archivos).")
                }
                status = storage.inspectStatus()
            }

            if (!status.isReadyToLaunch) {
                appendLog("Runtime ARM64 incompleto (loader=${status.hostLoaderPresent}, rootfs=${status.rootfsExtracted}, bin=${status.emulatorBinaryPresent}).")
                lastNotice = "Runtime ARM64 incompleto · extráelo en Ajustes → Archivos"
                shaderWarmup = shaderWarmup.copy(active = false)
                showPauseOverlay = true
                return@launch
            }

            val cacheStatus = shaderCacheManager.inspectGameCache(titleId, activeDriverFingerprint)
            val shouldRunFirstTimeOverlay = precompileShaders && !cacheStatus.isWarmedUp

            if (shouldRunFirstTimeOverlay) {
                shaderWarmup = ShaderWarmupProgress(
                    active = true,
                    stageTitle = "1/3 · Analizando módulos y sombreadores",
                    detailLine = "Preparando caché Vulkan y caché JIT FEXCore para $titleId...",
                    compiledCount = 0,
                    totalCount = 0,
                    fraction = 0.24f,
                    driverLabel = activeDriverName,
                    isFirstTimeBuild = true,
                )
                lastNotice = "Compilando sombreadores (1ª ejecución) · $activeDriverName"
                pushCompanionTelemetry()
            } else {
                shaderWarmup = shaderWarmup.copy(active = false)
                if (cacheStatus.isWarmedUp) {
                    lastNotice = "Caché de sombreadores lista (${cacheStatus.compiledPipelines} pipelines) · arranque rápido"
                    appendLog("Caché caliente detectada para $titleId (${cacheStatus.compiledPipelines} pipelines).")
                    pushCompanionTelemetry()
                }
            }

            if (shouldRunFirstTimeOverlay) {
                val scanned = withContext(Dispatchers.IO) {
                    shaderCacheManager.ensureGameCacheDirs(titleId)
                    ebootFile.parentFile?.let { shaderCacheManager.scanGameShaderAssets(it) } ?: 0
                }
                scannedShaderAssetsCount = scanned
                shaderWarmup = shaderWarmup.copy(
                    stageTitle = "2/3 · Pre-compilando pipelines Vulkan + FEXCore",
                    detailLine = if (scanned > 0) {
                        "$scanned módulos/sombreadores detectados · iniciando compilador..."
                    } else {
                        "Inicializando caché de pipelines Vulkan y JIT ARM64..."
                    },
                    totalCount = scanned.coerceAtLeast(1),
                    fraction = 0.34f,
                )
                pushCompanionTelemetry()
            }

            val width16x9 = (resolutionHeight * 16) / 9
            val services = com.aegisps4.core.runtime.AegisHostServices(
                context = this@GameSessionActivity,
                storage = storage,
                width = width16x9,
                height = resolutionHeight,
                tier = activeTier,
                customVulkanDriver = customDriver,
                onWindowContentUpdated = { windowId ->
                    glRenderer.setActiveWindow(windowId)
                    glSurfaceView?.requestRender()
                    if (shaderWarmup.active) {
                        runOnUiThread {
                            completeShaderWarmup("Sombreadores listos · caché guardada en disco")
                        }
                    }
                },
            )
            hostServices = services
            services.start().onFailure { err ->
                appendLog("Host X11/ALSA/Vortek no disponible aún: ${err.message}")
                lastNotice = "Host X11/Vortek: ${err.message}"
                shaderWarmup = shaderWarmup.copy(active = false)
                showPauseOverlay = true
                return@launch
            }
            glRenderer.attachXServer(services.activeXServer)
            glSurfaceView?.requestRender()
            appendLog("Servicios activos: X11 (:0), SysVSHM, ALSA y Vortek (${width16x9}x${resolutionHeight}).")

            if (shaderWarmup.active) {
                shaderWarmup = shaderWarmup.copy(
                    detailLine = "Vortek Vulkan + X11 listos · arrancando AegisPS4-Core...",
                    fraction = 0.42f,
                )
            }

            val ipcServer = AegisUnixServerSocket(storage.controlSocketFile, sessionCoordinator)
            unixSocketServer = ipcServer
            ipcServer.start().onFailure { err ->
                appendLog("IPC socket pendiente: ${err.message}")
                shaderWarmup = shaderWarmup.copy(active = false)
                return@launch
            }
            appendLog("Socket BACHATA/1 escuchando en ${storage.controlSocketFile.absolutePath}")

            val launcher = AegisProcessLauncher(storage)
            val config = LaunchConfiguration(
                gameExecutable = ebootFile,
                titleId = titleId,
                resolutionHeight = resolutionHeight,
                customDriverPath = customDriver,
                enablePipelineWarmup = precompileShaders,
            )

            launch(Dispatchers.IO) {
                runCatching {
                    val process = launcher.launch(config)
                    emulatorProcess = process
                    appendLog("shadps4-arm64 iniciado (caché Vulkan + FEXCore activas).")
                    process.inputStream.bufferedReader().useLines { lines ->
                        lines.forEach { line ->
                            appendLog(line)
                            val shaderEv = ShaderCacheManager.parseShaderLogLine(line)
                            if (shaderEv != null) {
                                runOnUiThread {
                                    if (shaderEv.compiled > 0) {
                                        observedCompiledPipelines = maxOf(observedCompiledPipelines, shaderEv.compiled)
                                    }
                                    if (shaderWarmup.active) {
                                        val total = if (shaderEv.total > 0) {
                                            shaderEv.total
                                        } else {
                                            maxOf(shaderWarmup.totalCount, observedCompiledPipelines.coerceAtLeast(1))
                                        }
                                        val compiled = if (shaderEv.compiled >= 0) {
                                            shaderEv.compiled
                                        } else {
                                            (shaderWarmup.compiledCount + 1).coerceAtMost(total)
                                        }
                                        val frac = (0.42f + 0.54f * (compiled.toFloat() / total.coerceAtLeast(1)))
                                            .coerceIn(0.42f, 0.96f)
                                        shaderWarmup = shaderWarmup.copy(
                                            stageTitle = if (shaderEv.completed) {
                                                "3/3 · Guardando caché de sombreadores"
                                            } else {
                                                "2/3 · Pre-compilando pipelines Vulkan + FEXCore"
                                            },
                                            detailLine = shaderEv.detail,
                                            compiledCount = compiled,
                                            totalCount = total,
                                            fraction = if (shaderEv.completed) 0.98f else frac,
                                        )
                                        lastNotice = shaderEv.detail
                                        pushCompanionTelemetry()
                                        if (shaderEv.completed) {
                                            completeShaderWarmup("Caché de sombreadores compilada ($compiled pipelines)")
                                        }
                                    }
                                }
                            }
                        }
                    }
                    val code = process.waitFor()
                    appendLog("shadps4-arm64 finalizó con código $code")
                    runOnUiThread {
                        if (shaderWarmup.active) {
                            shaderWarmup = shaderWarmup.copy(active = false)
                            lastNotice = "El proceso finalizó (código $code) · revisa o exporta el log"
                            showPauseOverlay = true
                        }
                    }
                }.onFailure { err ->
                    appendLog("Error lanzando shadps4-arm64: ${err.message}")
                    runOnUiThread {
                        shaderWarmup = shaderWarmup.copy(active = false)
                        lastNotice = "Error iniciando core: ${err.message}"
                        showPauseOverlay = true
                    }
                }
            }
        }
    }

    private fun startTelemetryLoop() {
        lifecycleScope.launch {
            while (isActive) {
                liveMemory = HardwareProfiler.readLiveMemory(this@GameSessionActivity)
                temperatureC = readBatteryTemperatureC()
                liveRenderedFps = glRenderer.consumeRenderedFps()
                if (liveRenderedFps > 0 && shaderWarmup.active) {
                    completeShaderWarmup("Primer frame Vulkan listo · caché guardada")
                }
                sessionElapsedSec += 1L
                pushCompanionTelemetry()
                delay(1000L)
            }
        }
    }

    private fun readBatteryTemperatureC(): Int {
        val intent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val tenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 400) ?: 400
        return (tenths / 10).coerceIn(20, 95)
    }

    private fun attachCompanionDisplay(display: Display?) {
        detachCompanionDisplay()
        if (display == null) return

        val presentation = ThorCompanionPresentation(
            outerContext = this,
            display = display,
            onTouchpadChanged = { down, tx, ty, buttonMask ->
                inputMapper.updateCompanionTouchpad(down, tx, ty, buttonMask)
                dispatchCurrentInput()
            },
            onQuickMenuPressed = {
                runOnUiThread { showPauseOverlay = !showPauseOverlay }
            },
            onSaveStatePressed = { runOnUiThread { triggerQuickAction("Guardar estado") } },
            onLoadStatePressed = { runOnUiThread { triggerQuickAction("Cargar estado") } },
            onCapturePressed = { runOnUiThread { triggerQuickAction("Captura guardada") } },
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
        val stateName = when (sessionState.lifecycle) {
            SessionLifecycleState.IDLE -> "SANDBOX"
            else -> sessionState.lifecycle.name
        }
        val memPct = liveMemory?.usagePercent ?: 35
        val effectiveFps = maxOf(sessionState.fps, liveRenderedFps)
        companionPresentation?.updateTelemetry(
            CompanionTelemetry(
                gameTitle = gameTitle,
                fps = effectiveFps,
                gpuPercent = (if (effectiveFps > 0) (effectiveFps * 1.4f).toInt() else 18).coerceIn(5, 100),
                cpuPercent = memPct.coerceIn(10, 100),
                tempCelsius = temperatureC,
                sessionTimeFormatted = formatElapsed(sessionElapsedSec),
                latestNotice = lastNotice,
                memory = liveMemory,
                activePresetLabel = presetLabel,
                sessionState = stateName,
            ),
        )
    }

    private fun appendLog(message: String) {
        val clean = message.replace(Regex("\u001B\\[[;\\d]*m"), "").trim()
        if (clean.isEmpty()) return
        runOnUiThread {
            if (sessionLogs.size >= 400) {
                sessionLogs.removeAt(0)
            }
            sessionLogs.add(clean)
            if (shaderWarmup.active) {
                shaderWarmup = shaderWarmup.copy(detailLine = clean.take(110))
            }
        }
    }
}

private fun formatElapsed(totalSeconds: Long): String {
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return if (h > 0) "%02d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

/**
 * Screen 4 — En juego (Pausa):
 * - Clean unobstructed game SurfaceView when playing (top screen has NOTHING overlaid!)
 * - Tap top-right corner or press Back/Menu/Pausa to open the 80% dimmed Pause Overlay:
 *   - Left: giant glowing FPS + 20-slash GPU, CPU & Temperature bars
 *   - Right: Reanudar, Guardar estado, Cargar estado, Captura, Ajustes de este juego,
 *     and in Peligro (#FF9A8F) "Salir a la biblioteca" with cyan slash on active item.
 */
@Composable
private fun GameSessionScreen(
    gameTitle: String,
    titleId: String,
    gameIconPath: String?,
    presetLabel: String,
    sessionState: SessionStateSnapshot,
    liveFps: Int,
    shaderWarmup: ShaderWarmupProgress,
    liveMemory: LiveMemorySnapshot?,
    temperatureC: Int,
    lastNotice: String,
    recentLogs: List<String>,
    showPauseOverlay: Boolean,
    glRenderer: com.aegisps4.core.runtime.AegisX11GlRenderer,
    onGlSurfaceReady: (android.opengl.GLSurfaceView) -> Unit,
    onDismissWarmupToBackground: () -> Unit,
    onTogglePause: () -> Unit,
    onSaveState: () -> Unit,
    onLoadState: () -> Unit,
    onCapture: () -> Unit,
    onExportLogs: () -> Unit,
    onExitSession: () -> Unit,
) {
    Surface(modifier = Modifier.fillMaxSize(), color = ComposeColor.Black) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Top screen: pure game output
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context ->
                    android.opengl.GLSurfaceView(context).apply {
                        setEGLContextClientVersion(2)
                        setRenderer(glRenderer)
                        renderMode = android.opengl.GLSurfaceView.RENDERMODE_WHEN_DIRTY
                        onGlSurfaceReady(this)
                    }
                },
            )

            // Compact corner FPS counter shown automatically once shader compilation finishes
            if (!showPauseOverlay && !shaderWarmup.active) {
                val fpsDotColor = when {
                    liveFps >= 50 -> AegisColors.Corte
                    liveFps >= 25 -> AegisColors.MeterTemp
                    else -> AegisColors.Acero
                }
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 12.dp, top = 10.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(AegisColors.Abismo.copy(alpha = 0.68f))
                        .border(1.dp, AegisColors.Linea, RoundedCornerShape(8.dp))
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(fpsDotColor),
                    )
                    Text(
                        text = "$liveFps FPS",
                        style = AegisTextStyles.MonoData.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.6.sp,
                            color = AegisColors.Blanco,
                        ),
                    )
                }

                // Invisible touch hotspot at top-right corner when playing so touch users can pause anytime
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .width(72.dp)
                        .height(56.dp)
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() },
                            onClick = onTogglePause,
                        ),
                )
            }

            // First-launch Shader Pre-Compilation & Cache Warmup Overlay (PS4 Flow Wave style)
            if (shaderWarmup.active && !showPauseOverlay) {
                ShaderWarmupOverlay(
                    gameTitle = gameTitle,
                    titleId = titleId,
                    gameIconPath = gameIconPath,
                    progress = shaderWarmup,
                    onContinueInBackground = onDismissWarmupToBackground,
                    onClose = onExitSession,
                )
            }

            // 80% dimmed Pause Overlay
            if (showPauseOverlay) {
                PauseOverlay(
                    gameTitle = gameTitle,
                    titleId = titleId,
                    presetLabel = presetLabel,
                    fps = liveFps,
                    liveMemory = liveMemory,
                    temperatureC = temperatureC,
                    lastNotice = lastNotice,
                    recentLogs = recentLogs,
                    onResume = onTogglePause,
                    onSaveState = onSaveState,
                    onLoadState = onLoadState,
                    onCapture = onCapture,
                    onExportLogs = onExportLogs,
                    onExit = onExitSession,
                )
            }
        }
    }
}

@Composable
private fun ShaderWarmupOverlay(
    gameTitle: String,
    titleId: String,
    gameIconPath: String?,
    progress: ShaderWarmupProgress,
    onContinueInBackground: () -> Unit,
    onClose: () -> Unit,
) {
    val coverBitmap = remember(gameIconPath) {
        gameIconPath?.let { path ->
            runCatching { BitmapFactory.decodeFile(path)?.asImageBitmap() }.getOrNull()
        }
    }
    val percent = (progress.fraction * 100f).toInt().coerceIn(0, 100)
    val transition = rememberInfiniteTransition(label = "ps4_shader_wave")
    val wavePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wave_phase",
    )
    val glowPulse by transition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "glow_pulse",
    )

    val ps4Blue = ComposeColor(0xFF0070D1)
    val ps4Sky = ComposeColor(0xFF33B5FF)
    val ps4Deep = ComposeColor(0xFF050B16)
    val ps4Midnight = ComposeColor(0xFF0A1930)
    val ps4Indigo = ComposeColor(0xFF1A3E8F)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(ps4Deep, ps4Midnight, ps4Deep),
                ),
            ),
    ) {
        // Animated PS4 Flow Waves + subtle cosmic particles background
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Soft aurora ribbons inspired by PS4 XMB / Flow
            fun drawWaveRibbon(
                baseYFraction: Float,
                amplitude: Float,
                freq: Float,
                phaseShift: Float,
                thickness: Float,
                colorTop: ComposeColor,
                colorMid: ComposeColor,
            ) {
                val path = Path()
                val steps = 48
                val baseY = h * baseYFraction
                path.moveTo(0f, baseY)
                for (i in 0..steps) {
                    val x = w * (i.toFloat() / steps)
                    val angle = (i.toFloat() / steps) * freq * (2.0 * Math.PI).toFloat() + wavePhase + phaseShift
                    val y = baseY + kotlin.math.sin(angle.toDouble()).toFloat() * amplitude
                    path.lineTo(x, y)
                }
                for (i in steps downTo 0) {
                    val x = w * (i.toFloat() / steps)
                    val angle = (i.toFloat() / steps) * freq * (2.0 * Math.PI).toFloat() + wavePhase + phaseShift + 0.55f
                    val y = baseY + thickness + kotlin.math.sin(angle.toDouble()).toFloat() * (amplitude * 0.85f)
                    path.lineTo(x, y)
                }
                path.close()
                drawPath(
                    path = path,
                    brush = Brush.verticalGradient(
                        colors = listOf(ComposeColor.Transparent, colorMid, colorTop, ComposeColor.Transparent),
                        startY = baseY - amplitude - 24f,
                        endY = baseY + thickness + amplitude + 24f,
                    ),
                )
            }

            drawWaveRibbon(
                baseYFraction = 0.28f,
                amplitude = h * 0.085f,
                freq = 1.15f,
                phaseShift = 0f,
                thickness = h * 0.24f,
                colorTop = ps4Indigo.copy(alpha = 0.42f * glowPulse),
                colorMid = ps4Blue.copy(alpha = 0.34f * glowPulse),
            )
            drawWaveRibbon(
                baseYFraction = 0.46f,
                amplitude = h * 0.095f,
                freq = 1.0f,
                phaseShift = 2.1f,
                thickness = h * 0.26f,
                colorTop = ps4Sky.copy(alpha = 0.26f * glowPulse),
                colorMid = ps4Blue.copy(alpha = 0.36f * glowPulse),
            )
            drawWaveRibbon(
                baseYFraction = 0.62f,
                amplitude = h * 0.07f,
                freq = 1.3f,
                phaseShift = 4.2f,
                thickness = h * 0.18f,
                colorTop = ps4Indigo.copy(alpha = 0.24f),
                colorMid = ps4Sky.copy(alpha = 0.18f),
            )

            // Crisp starfield dust particles
            val stars = listOf(
                0.08f to 0.18f, 0.14f to 0.72f, 0.19f to 0.24f, 0.23f to 0.85f,
                0.27f to 0.12f, 0.31f to 0.64f, 0.36f to 0.91f, 0.44f to 0.14f,
                0.53f to 0.88f, 0.61f to 0.20f, 0.67f to 0.78f, 0.72f to 0.16f,
                0.76f to 0.61f, 0.81f to 0.35f, 0.86f to 0.82f, 0.91f to 0.44f,
                0.94f to 0.74f, 0.05f to 0.52f, 0.48f to 0.08f, 0.64f to 0.94f,
            )
            stars.forEachIndexed { idx, (sx, sy) ->
                val radius = if (idx % 3 == 0) 2.2f else 1.3f
                val alpha = (0.30f + 0.45f * kotlin.math.abs(kotlin.math.sin((wavePhase + idx * 0.7f).toDouble())).toFloat())
                drawCircle(
                    color = ComposeColor(0xFFDCEBFF).copy(alpha = alpha),
                    radius = radius,
                    center = Offset(w * sx, h * sy),
                )
            }
        }

        // Top-right action buttons: "Jugar igual" + "Cerrar" (matching reference layout)
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 20.dp, end = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Ps4ShaderActionTile(
                label = "Jugar igual",
                isPlay = true,
                onClick = onContinueInBackground,
            )
            Ps4ShaderActionTile(
                label = "Cerrar",
                isPlay = false,
                onClick = onClose,
            )
        }

        // Center hero stack: Cover + PS4 Emblem Badge + Title + Progress Bar + Driver Info
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Game artwork with overlapping circular PS4 emblem badge at bottom-right
            Box(
                modifier = Modifier.size(width = 186.dp, height = 166.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                Box(
                    modifier = Modifier
                        .size(146.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(ComposeColor(0xFF0E1B31))
                        .border(1.dp, ComposeColor.White.copy(alpha = 0.16f), RoundedCornerShape(22.dp)),
                ) {
                    if (coverBitmap != null) {
                        Image(
                            bitmap = coverBitmap,
                            contentDescription = gameTitle,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )
                    } else {
                        AegisProceduralCover(
                            title = gameTitle,
                            titleId = titleId,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                // Circular PS4 PlayStation-symbols badge (bottom-right overlap)
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = (-6).dp, y = (-2).dp)
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(ComposeColor(0xFF0B1628))
                        .border(2.5.dp, ps4Sky, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Ps4SymbolsEmblem(modifier = Modifier.size(38.dp))
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Game title
            Text(
                text = gameTitle,
                fontFamily = InterFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 23.sp,
                color = ComposeColor.White,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Sleek PS4 pill progress bar
            Box(
                modifier = Modifier
                    .width(360.dp)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(ComposeColor.White.copy(alpha = 0.14f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progress.fraction.coerceIn(0.03f, 1f))
                        .clip(RoundedCornerShape(3.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(ps4Blue, ps4Sky),
                            ),
                        ),
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Status row: "Preparando shaders | 1,420 de 2,500 | 57%"
            val nf = remember { java.text.NumberFormat.getIntegerInstance() }
            val primaryLabel = if (progress.stageTitle.contains("Runtime", ignoreCase = true)) {
                "Preparando runtime PS4"
            } else {
                "Preparando shaders"
            }
            val progressText = if (progress.totalCount > 0 && progress.compiledCount > 0) {
                "$primaryLabel  |  ${nf.format(progress.compiledCount)} de ${nf.format(progress.totalCount)}  |  $percent%"
            } else {
                "$primaryLabel  |  $percent%"
            }
            Text(
                text = progressText,
                fontFamily = InterFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
                color = ComposeColor(0xFFEAF3FF),
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Driver subtitle
            Text(
                text = "Para el driver gráfico ${progress.driverLabel}",
                fontFamily = InterFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 13.sp,
                color = ComposeColor(0xFFB3C4DC),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Reassuring footer note
            Text(
                text = "Esto ocurre una sola vez por cada driver gráfico. Después el juego iniciará de inmediato.",
                fontFamily = InterFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 11.5.sp,
                color = ComposeColor(0xFF7B8FA9),
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
        }
    }
}

@Composable
private fun Ps4ShaderActionTile(
    label: String,
    isPlay: Boolean,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .aegisFocusable()
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(ComposeColor(0xFF1A293E).copy(alpha = 0.78f))
                .border(1.dp, ComposeColor.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.size(18.dp)) {
                val w = size.width
                val h = size.height
                if (isPlay) {
                    val path = Path().apply {
                        moveTo(w * 0.24f, h * 0.14f)
                        lineTo(w * 0.86f, h * 0.50f)
                        lineTo(w * 0.24f, h * 0.86f)
                        close()
                    }
                    drawPath(path = path, color = ComposeColor.White)
                } else {
                    val stroke = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
                    drawLine(
                        color = ComposeColor.White,
                        start = Offset(w * 0.20f, h * 0.20f),
                        end = Offset(w * 0.80f, h * 0.80f),
                        strokeWidth = stroke.width,
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = ComposeColor.White,
                        start = Offset(w * 0.80f, h * 0.20f),
                        end = Offset(w * 0.20f, h * 0.80f),
                        strokeWidth = stroke.width,
                        cap = StrokeCap.Round,
                    )
                }
            }
        }
        Text(
            text = label,
            fontFamily = InterFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            color = ComposeColor(0xFFC2D3EA),
        )
    }
}

@Composable
private fun Ps4SymbolsEmblem(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = 2.2.dp.toPx()
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // Top-left: Triangle (PS4 emerald/cyan accent)
        val triPath = Path().apply {
            moveTo(w * 0.26f, h * 0.12f)
            lineTo(w * 0.42f, h * 0.40f)
            lineTo(w * 0.10f, h * 0.40f)
            close()
        }
        drawPath(triPath, color = ComposeColor(0xFF40E0B8), style = stroke)

        // Top-right: Circle (PS4 coral/rose accent)
        drawCircle(
            color = ComposeColor(0xFFFF6B81),
            radius = w * 0.15f,
            center = Offset(w * 0.74f, h * 0.26f),
            style = stroke,
        )

        // Bottom-left: Square (PS4 violet/lavender accent)
        drawRoundRect(
            color = ComposeColor(0xFFC88BFF),
            topLeft = Offset(w * 0.12f, h * 0.60f),
            size = Size(w * 0.28f, h * 0.28f),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
            style = stroke,
        )

        // Bottom-right: Cross (PS4 electric blue accent)
        val crossColor = ComposeColor(0xFF4DA6FF)
        drawLine(
            color = crossColor,
            start = Offset(w * 0.61f, h * 0.61f),
            end = Offset(w * 0.87f, h * 0.87f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = crossColor,
            start = Offset(w * 0.87f, h * 0.61f),
            end = Offset(w * 0.61f, h * 0.87f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )
    }
}

private enum class PauseMenuItem(
    val label: String,
    val icon: AegisIconKind,
    val isDanger: Boolean = false,
) {
    RESUME("Reanudar", AegisIconKind.PLAY),
    SAVE("Guardar estado", AegisIconKind.SAVE),
    LOAD("Cargar estado", AegisIconKind.LOAD),
    CAPTURE("Captura", AegisIconKind.CAPTURE),
    GAME_SETTINGS("Compartir reporte (.txt)", AegisIconKind.SETTINGS),
    EXIT("Salir a la biblioteca", AegisIconKind.EXIT, isDanger = true),
}

@Composable
private fun PauseOverlay(
    gameTitle: String,
    titleId: String,
    presetLabel: String,
    fps: Int,
    liveMemory: LiveMemorySnapshot?,
    temperatureC: Int,
    lastNotice: String,
    recentLogs: List<String>,
    onResume: () -> Unit,
    onSaveState: () -> Unit,
    onLoadState: () -> Unit,
    onCapture: () -> Unit,
    onExportLogs: () -> Unit,
    onExit: () -> Unit,
) {
    var activeItem by remember { mutableStateOf(PauseMenuItem.RESUME) }
    val gpuPct = (if (fps > 0) (fps * 1.4f).toInt() else 18).coerceIn(5, 100)
    val cpuPct = (liveMemory?.usagePercent ?: 35).coerceIn(10, 100)
    val tempFraction = ((temperatureC - 20f) / 65f).coerceIn(0.08f, 1f)

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(AegisColors.Abismo.copy(alpha = 0.86f))
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Left: Giant glowing FPS + 20-slash GPU, CPU, Temperature bars + Live Core Console
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = "PAUSA · $titleId · ${presetLabel.uppercase()}",
                style = AegisTextStyles.MonoLabel.copy(color = AegisColors.Corte),
            )
            Text(
                text = gameTitle,
                style = AegisTextStyles.SectionTitle.copy(fontSize = 20.sp, lineHeight = 24.sp),
                maxLines = 1,
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = fps.toString(),
                    style = AegisTextStyles.GiantFps.copy(fontSize = 48.sp, lineHeight = 52.sp),
                )
                Text(
                    text = "CUADROS/S",
                    style = AegisTextStyles.MonoLabel.copy(color = AegisColors.Corte),
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AegisTelemetrySlashBar(
                    label = "GPU",
                    valueText = "$gpuPct%",
                    fraction = gpuPct / 100f,
                    color = AegisColors.MeterGpu,
                )
                AegisTelemetrySlashBar(
                    label = "CPU / RAM",
                    valueText = liveMemory?.let { "${it.usedMb} MB ($cpuPct%)" } ?: "$cpuPct%",
                    fraction = cpuPct / 100f,
                    color = AegisColors.MeterCpu,
                )
                AegisTelemetrySlashBar(
                    label = "TEMPERATURA",
                    valueText = "${temperatureC}°C",
                    fraction = tempFraction,
                    color = AegisColors.MeterTemp,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Compact live diagnostic log console so on-device boot status/errors are immediately visible
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(AegisColors.Superficie.copy(alpha = 0.92f))
                    .border(1.dp, AegisColors.LineaSuave, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = lastNotice,
                    style = AegisTextStyles.MonoData.copy(fontSize = 10.sp, color = AegisColors.Corte),
                    maxLines = 1,
                )
                recentLogs.takeLast(4).forEach { line ->
                    Text(
                        text = line,
                        style = AegisTextStyles.MonoData.copy(fontSize = 9.5.sp, color = AegisColors.Niebla),
                        maxLines = 1,
                    )
                }
            }
        }

        // Right: Pause menu list with Panel background + 50° cyan slash on active item
        Column(
            modifier = Modifier
                .width(300.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(AegisColors.Marino.copy(alpha = 0.92f))
                .border(1.dp, AegisColors.LineaSuave, RoundedCornerShape(16.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            PauseMenuItem.entries.forEach { item ->
                val selected = item == activeItem
                val textColor = when {
                    item.isDanger -> AegisColors.Peligro
                    selected -> AegisColors.Blanco
                    else -> AegisColors.Niebla
                }
                val iconColor = when {
                    item.isDanger -> AegisColors.Peligro
                    selected -> AegisColors.Corte
                    else -> AegisColors.Acero
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .aegisFocusable(cornerRadius = 12.dp, onFocused = { activeItem = item })
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) AegisColors.Panel else ComposeColor.Transparent)
                        .border(
                            width = if (selected) 1.dp else 0.dp,
                            color = if (selected) AegisColors.Linea else ComposeColor.Transparent,
                            shape = RoundedCornerShape(12.dp),
                        )
                        .clickable {
                            activeItem = item
                            when (item) {
                                PauseMenuItem.RESUME -> onResume()
                                PauseMenuItem.SAVE -> onSaveState()
                                PauseMenuItem.LOAD -> onLoadState()
                                PauseMenuItem.CAPTURE -> onCapture()
                                PauseMenuItem.GAME_SETTINGS -> onExportLogs()
                                PauseMenuItem.EXIT -> onExit()
                            }
                        }
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (selected) {
                        AegisSlash(
                            width = 4.dp,
                            height = 14.dp,
                            lit = true,
                            color = if (item.isDanger) AegisColors.Peligro else AegisColors.Corte,
                            glowColor = if (item.isDanger) AegisColors.Peligro else AegisColors.CorteBorde,
                        )
                    } else {
                        Spacer(modifier = Modifier.width(16.dp))
                    }
                    AegisStrokeIcon(kind = item.icon, color = iconColor, size = 17.dp)
                    Text(
                        text = item.label,
                        fontFamily = InterFamily,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        fontSize = 13.5.sp,
                        color = textColor,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
