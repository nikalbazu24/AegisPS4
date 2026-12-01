// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project
// SPDX-License-Identifier: GPL-2.0-or-later

package com.aegisps4.app

import android.os.Bundle
import android.view.Display
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import com.aegisps4.core.runtime.DeviceHardwareProfile
import com.aegisps4.core.runtime.HardwareProfiler
import com.aegisps4.core.runtime.LiveMemorySnapshot
import com.aegisps4.core.runtime.PerformanceTier
import com.aegisps4.core.runtime.RuntimeStatus
import com.aegisps4.core.runtime.RuntimeStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private lateinit var runtimeStorage: RuntimeStorage
    private lateinit var secondaryDisplayManager: SecondaryDisplayManager
    private var companionPresentation: ThorCompanionPresentation? = null

    private var hardwareProfile by mutableStateOf<DeviceHardwareProfile?>(null)
    private var selectedTier by mutableStateOf(PerformanceTier.THOR_PRO_12GB)
    private var runtimeStatus by mutableStateOf<RuntimeStatus?>(null)
    private var liveMemory by mutableStateOf<LiveMemorySnapshot?>(null)
    private var secondaryDisplayInfo by mutableStateOf<SecondaryDisplayInfo?>(null)
    private var dualScreenEnabled by mutableStateOf(true)
    private var lastTouchpadWireLine by mutableStateOf("Toca la pantalla inferior (AYN Thor) para probar el Touchpad DS4...")
    private var extractionMessage by mutableStateOf<String?>(null)
    private var isExtracting by mutableStateOf(false)
    private var inputSequence by mutableLongStateOf(0L)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        runtimeStorage = RuntimeStorage(this)
        secondaryDisplayManager = SecondaryDisplayManager(this)

        val profile = HardwareProfiler.inspect(this)
        hardwareProfile = profile
        selectedTier = profile.recommendedTier
        runtimeStatus = runtimeStorage.inspectStatus()
        liveMemory = HardwareProfiler.readLiveMemory(this)
        secondaryDisplayInfo = secondaryDisplayManager.inspectSecondaryDisplay()

        startTelemetryLoop()

        setContent {
            AegisDashboardScreen(
                hardwareProfile = hardwareProfile,
                selectedTier = selectedTier,
                onSelectTier = { tier ->
                    selectedTier = tier
                    pushCompanionTelemetry()
                },
                runtimeStatus = runtimeStatus,
                liveMemory = liveMemory,
                secondaryDisplayInfo = secondaryDisplayInfo,
                dualScreenEnabled = dualScreenEnabled,
                onToggleDualScreen = { enabled ->
                    dualScreenEnabled = enabled
                    if (enabled) {
                        attachCompanionDisplay(secondaryDisplayManager.findSecondaryDisplay())
                    } else {
                        detachCompanionDisplay()
                    }
                },
                lastTouchpadWireLine = lastTouchpadWireLine,
                extractionMessage = extractionMessage,
                isExtracting = isExtracting,
                onExtractRuntime = { extractBundledRuntime() },
                onRefreshStatus = {
                    runtimeStatus = runtimeStorage.inspectStatus()
                    secondaryDisplayInfo = secondaryDisplayManager.inspectSecondaryDisplay()
                },
            )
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
                sessionState = if (runtimeStatus?.isReadyToLaunch == true) "READY" else "PHASE-0",
            ),
        )
    }

    private fun extractBundledRuntime() {
        if (isExtracting) return
        isExtracting = true
        extractionMessage = "Extrayendo runtime ARM64 (rootfs glibc + shadps4-arm64)..."
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runtimeStorage.extractBundledRuntime { count ->
                    runOnUiThread {
                        extractionMessage = "Extrayendo runtime ARM64... ($count archivos)"
                    }
                }
            }
            isExtracting = false
            runtimeStatus = runtimeStorage.inspectStatus()
            extractionMessage = result.fold(
                onSuccess = { count -> "Runtime listo: $count archivos extraidos correctamente." },
                onFailure = { err -> "Error extrayendo runtime: ${err.message}" },
            )
            pushCompanionTelemetry()
        }
    }
}
