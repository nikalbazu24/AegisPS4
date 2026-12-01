// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project
// SPDX-License-Identifier: GPL-2.0-or-later

package com.aegisps4.app

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Bundle
import android.view.Display
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

/**
 * Full-screen landscape PS4 game session host:
 * - Top 6" AMOLED: Game SurfaceView + toggleable HUD & console log
 * - Bottom 3.92" AMOLED (AYN Thor): DS4 Touchpad (1920x1080) + live FPS & RAM pressure
 * - Physical gamepad capture merged with bottom-screen touchpad into BACHATA/1 INPUT
 */
class GameSessionActivity : ComponentActivity() {

    companion object {
        const val EXTRA_GAME_TITLE = "extra_game_title"
        const val EXTRA_TITLE_ID = "extra_title_id"
        const val EXTRA_EBOOT_PATH = "extra_eboot_path"
        const val EXTRA_RESOLUTION_HEIGHT = "extra_resolution_height"
        const val EXTRA_PRESET_LABEL = "extra_preset_label"
        const val EXTRA_DRIVER_PATH = "extra_driver_path"
        const val EXTRA_VORTEK_MEMORY_MB = "extra_vortek_memory_mb"
    }

    private lateinit var storage: RuntimeStorage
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

    private var gameTitle by mutableStateOf("AegisPS4 Test Session")
    private var titleId by mutableStateOf("SANDBOX")
    private var presetLabel by mutableStateOf("Thor Pro 12 GB")
    private var activeTier: com.aegisps4.core.runtime.PerformanceTier =
        com.aegisps4.core.runtime.PerformanceTier.THOR_PRO_12GB
    private var activeDriverPath: String? = null
    private var sessionState by mutableStateOf(SessionStateSnapshot())
    private var liveMemory by mutableStateOf<LiveMemorySnapshot?>(null)
    private var lastInputLine by mutableStateOf("Mueve los sticks de tu AYN Thor o toca la pantalla inferior...")
    private var showOverlay by mutableStateOf(true)
    private val sessionLogs = mutableStateListOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        storage = RuntimeStorage(this)
        logExporter = com.aegisps4.core.runtime.SessionLogExporter(storage)
        secondaryDisplayManager = SecondaryDisplayManager(this)

        gameTitle = intent.getStringExtra(EXTRA_GAME_TITLE) ?: "AegisPS4 Sandbox Session"
        titleId = intent.getStringExtra(EXTRA_TITLE_ID) ?: "SANDBOX"
        presetLabel = intent.getStringExtra(EXTRA_PRESET_LABEL) ?: "Thor Pro 12 GB"
        activeTier = com.aegisps4.core.runtime.PerformanceTier.entries
            .firstOrNull { it.label == presetLabel }
            ?: com.aegisps4.core.runtime.PerformanceTier.THOR_PRO_12GB
        val resolutionHeight = intent.getIntExtra(EXTRA_RESOLUTION_HEIGHT, 540)
        val ebootPath = intent.getStringExtra(EXTRA_EBOOT_PATH)
        val driverPath = intent.getStringExtra(EXTRA_DRIVER_PATH)
        activeDriverPath = driverPath

        sessionCoordinator = SessionCoordinator(
            onStateChanged = { next ->
                runOnUiThread {
                    sessionState = next
                    pushCompanionTelemetry()
                }
            },
        )

        appendLog("Session initialized: $gameTitle [$titleId] @ ${resolutionHeight}p ($presetLabel)")

        if (ebootPath != null) {
            startCoreSession(
                ebootFile = File(ebootPath),
                resolutionHeight = resolutionHeight,
                customDriver = driverPath?.let { File(it) },
            )
        } else {
            appendLog("Modo Sandbox activo: probando GLSurfaceView + Gamepad físico AYN Thor + Touchpad DS4 Dual-Screen.")
        }

        startTelemetryLoop()

        setContent {
            GameSessionScreen(
                gameTitle = gameTitle,
                titleId = titleId,
                presetLabel = presetLabel,
                sessionState = sessionState,
                liveMemory = liveMemory,
                lastInputLine = lastInputLine,
                showOverlay = showOverlay,
                logs = sessionLogs,
                glRenderer = glRenderer,
                onGlSurfaceReady = { view -> glSurfaceView = view },
                onExportLogs = { exportSessionDiagnostics() },
                onToggleOverlay = { showOverlay = !showOverlay },
                onExitSession = { finish() },
            )
        }
    }

    private fun exportSessionDiagnostics() {
        val hw = HardwareProfiler.inspect(this)
        logExporter.export(
            titleId = titleId,
            gameTitle = gameTitle,
            profile = hw,
            runtimeProfile = null,
            driverPath = activeDriverPath,
            logs = sessionLogs.toList(),
        ).onSuccess { file ->
            appendLog("Log guardado en: ${file.absolutePath}")
        }.onFailure { err ->
            appendLog("Error guardando log: ${err.message}")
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
        if (inputMapper.onKeyEvent(keyCode, true)) {
            dispatchCurrentInput()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if (inputMapper.onKeyEvent(keyCode, false)) {
            dispatchCurrentInput()
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (inputMapper.onGenericMotionEvent(event)) {
            dispatchCurrentInput()
            return true
        }
        return super.onGenericMotionEvent(event)
    }

    private fun dispatchCurrentInput() {
        val snapshot = inputMapper.buildSnapshot(slot = 0)
        lastInputLine = snapshot.toWireLine().trimEnd()
        sessionCoordinator.sendControllerSnapshot(snapshot)
    }

    private fun startCoreSession(
        ebootFile: File,
        resolutionHeight: Int,
        customDriver: File?,
    ) {
        val status = storage.inspectStatus()
        if (!status.isReadyToLaunch) {
            appendLog("Runtime ARM64 incompleto (loader=${status.hostLoaderPresent}, rootfs=${status.rootfsExtracted}, bin=${status.emulatorBinaryPresent}).")
            return
        }

        val width16x9 = (resolutionHeight * 16) / 9
        val services = com.aegisps4.core.runtime.AegisHostServices(
            context = this,
            storage = storage,
            width = width16x9,
            height = resolutionHeight,
            tier = activeTier,
            customVulkanDriver = customDriver,
            onWindowContentUpdated = { windowId ->
                glRenderer.setActiveWindow(windowId)
                glSurfaceView?.requestRender()
            },
        )
        hostServices = services
        services.start().onFailure { err ->
            appendLog("Host X11/ALSA/Vortek no disponible aún: ${err.message}")
            return
        }
        glRenderer.attachXServer(services.activeXServer)
        glSurfaceView?.requestRender()
        appendLog("Servicios nativos activos: X11 (:0), SysVSHM, ALSA y Vortek Vulkan (${width16x9}x${resolutionHeight}).")

        val ipcServer = AegisUnixServerSocket(storage.controlSocketFile, sessionCoordinator)
        unixSocketServer = ipcServer
        ipcServer.start().onFailure { err ->
            appendLog("IPC socket pendiente: ${err.message}")
            return
        }
        appendLog("Socket BACHATA/1 escuchando en ${storage.controlSocketFile.absolutePath}")

        val launcher = AegisProcessLauncher(storage)
        val config = LaunchConfiguration(
            gameExecutable = ebootFile,
            resolutionHeight = resolutionHeight,
            customDriverPath = customDriver,
        )

        lifecycleScope.launch(Dispatchers.IO) {
            runCatching {
                val process = launcher.launch(config)
                emulatorProcess = process
                appendLog("shadps4-arm64 iniciado (PID activo). Leyendo stdout/stderr...")
                process.inputStream.bufferedReader().useLines { lines ->
                    lines.forEach { line -> appendLog(line) }
                }
                val code = process.waitFor()
                appendLog("shadps4-arm64 finalizó con código $code")
            }.onFailure { err ->
                appendLog("Error lanzando shadps4-arm64: ${err.message}")
            }
        }
    }

    private fun startTelemetryLoop() {
        lifecycleScope.launch {
            while (isActive) {
                liveMemory = HardwareProfiler.readLiveMemory(this@GameSessionActivity)
                pushCompanionTelemetry()
                delay(1000L)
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
                inputMapper.updateCompanionTouchpad(down, tx, ty, buttonMask)
                dispatchCurrentInput()
            },
            onQuickMenuPressed = {
                runOnUiThread { showOverlay = !showOverlay }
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
        val stateName = when (sessionState.lifecycle) {
            SessionLifecycleState.IDLE -> "SANDBOX"
            else -> sessionState.lifecycle.name
        }
        companionPresentation?.updateTelemetry(
            CompanionTelemetry(
                fps = sessionState.fps,
                memory = liveMemory,
                activePresetLabel = presetLabel,
                sessionState = stateName,
            ),
        )
    }

    private fun appendLog(message: String) {
        runOnUiThread {
            if (sessionLogs.size >= 80) {
                sessionLogs.removeAt(0)
            }
            sessionLogs.add(message)
        }
    }
}

@Composable
private fun GameSessionScreen(
    gameTitle: String,
    titleId: String,
    presetLabel: String,
    sessionState: SessionStateSnapshot,
    liveMemory: LiveMemorySnapshot?,
    lastInputLine: String,
    showOverlay: Boolean,
    logs: List<String>,
    glRenderer: com.aegisps4.core.runtime.AegisX11GlRenderer,
    onGlSurfaceReady: (android.opengl.GLSurfaceView) -> Unit,
    onExportLogs: () -> Unit,
    onToggleOverlay: () -> Unit,
    onExitSession: () -> Unit,
) {
    Surface(modifier = Modifier.fillMaxSize(), color = ComposeColor.Black) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Zero-copy OpenGL ES 2.0 presenter bound to Vortek GPUImage (EGLImageKHR)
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

            // Compact top telemetry bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ComposeColor(0xAA0A0E17))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "$gameTitle [$titleId] · ${sessionState.fps} FPS · ${sessionState.lifecycle.name} · $presetLabel",
                    color = ComposeColor(0xFF38BDF8),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    liveMemory?.let { mem ->
                        Text(
                            text = "RAM ${mem.usedMb}/${mem.totalMb} MB (${mem.usagePercent}%)",
                            color = if (mem.usagePercent >= 84) ComposeColor(0xFFF87171) else ComposeColor(0xFF34D399),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            modifier = Modifier.align(Alignment.CenterVertically),
                        )
                    }
                    Button(
                        onClick = onExportLogs,
                        colors = ButtonDefaults.buttonColors(containerColor = ComposeColor(0xFF0F766E)),
                    ) {
                        Text("Log", fontSize = 12.sp)
                    }
                    Button(
                        onClick = onToggleOverlay,
                        colors = ButtonDefaults.buttonColors(containerColor = ComposeColor(0xFF1E293B)),
                    ) {
                        Text(if (showOverlay) "Ocultar HUD" else "Mostrar HUD", fontSize = 12.sp)
                    }
                    Button(
                        onClick = onExitSession,
                        colors = ButtonDefaults.buttonColors(containerColor = ComposeColor(0xFF991B1B)),
                    ) {
                        Text("Salir", fontSize = 12.sp)
                    }
                }
            }

            if (showOverlay) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(16.dp)
                        .background(ComposeColor(0xCC0B1220), RoundedCornerShape(12.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "INPUT EN VIVO (Gamepad AYN Thor + Touchpad Pantalla Inferior):",
                        color = ComposeColor(0xFF38BDF8),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                    )
                    Text(
                        text = lastInputLine,
                        color = ComposeColor.White,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                    ) {
                        logs.takeLast(6).forEach { line ->
                            Text(
                                text = "• $line",
                                color = ComposeColor(0xFF94A3B8),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun drawStandbyFrame(holder: SurfaceHolder, title: String, titleId: String) {
    val canvas: Canvas = holder.lockCanvas() ?: return
    try {
        canvas.drawColor(Color.parseColor("#070B14"))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#38BDF8")
            textSize = 42f
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8")
            textSize = 26f
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("AEGIS PS4 · VULKAN / X11 SURFACE", canvas.width / 2f, canvas.height * 0.42f, paint)
        canvas.drawText("$title [$titleId]", canvas.width / 2f, canvas.height * 0.50f, subPaint)
    } finally {
        holder.unlockCanvasAndPost(canvas)
    }
}
