// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project
// SPDX-License-Identifier: GPL-2.0-or-later

package com.aegisps4.core.runtime

import java.io.File

data class LaunchConfiguration(
    val gameExecutable: File,
    val resolutionHeight: Int = 540,
    val customDriverPath: File? = null,
    val patchSessionFile: File? = null,
    val enableVortekDebug: Boolean = false,
)

data class PreparedLaunchCommand(
    val argv: List<String>,
    val environment: Map<String, String>,
    val workingDirectory: File,
)

/**
 * Constructs the exact proot-free ProcessBuilder invocation for `shadps4-arm64`
 * via Android's executable `nativeLibraryDir/libaegis_host_loader.so` (`ld-linux-aarch64.so.1`).
 */
class AegisProcessLauncher(private val storage: RuntimeStorage) {

    fun buildCommand(config: LaunchConfiguration): PreparedLaunchCommand {
        storage.ensureDirectories()

        val hostDir = File(storage.rootfsDir, "host")
        val hostLibDir = File(hostDir, "lib")
        val libraryPath = listOf(hostDir.absolutePath, hostLibDir.absolutePath)
            .joinToString(":")

        val argv = mutableListOf(
            storage.hostLoaderFile.absolutePath,
            "--library-path",
            libraryPath,
            storage.emulatorBinary.absolutePath,
            "--bachata-socket",
            storage.controlSocketFile.absolutePath,
            "--bachata-storage-root",
            storage.storageRoot.absolutePath,
            "-f",
            "true",
        )

        config.patchSessionFile?.let { patchSession ->
            argv.add("--patch-session")
            argv.add(patchSession.absolutePath)
        }

        argv.add("-g")
        argv.add(config.gameExecutable.absolutePath)

        val env = linkedMapOf(
            "HOME" to storage.storageRoot.absolutePath,
            "XDG_DATA_HOME" to File(storage.storageRoot, "xdg/data").absolutePath,
            "XDG_CONFIG_HOME" to File(storage.storageRoot, "xdg/config").absolutePath,
            "XDG_CACHE_HOME" to File(storage.storageRoot, "xdg/cache").absolutePath,
            "DISPLAY" to ":0",
            "BACHATA_ALSA_SOCKET" to storage.alsaSocketFile.absolutePath,
            "BACHATA_VORTEK_SOCKET" to storage.vortekSocketFile.absolutePath,
            "BACHATA_VORTEK_LOG_LEVEL" to if (config.enableVortekDebug) "2" else "1",
            "VK_ICD_FILENAMES" to storage.vortekIcdJson.absolutePath,
            "AEGIS_TARGET_HEIGHT" to config.resolutionHeight.toString(),
        )

        config.customDriverPath?.let { driver ->
            env["AEGIS_CUSTOM_VULKAN_DRIVER"] = driver.absolutePath
        }

        return PreparedLaunchCommand(
            argv = argv,
            environment = env,
            workingDirectory = storage.storageRoot,
        )
    }

    fun launch(config: LaunchConfiguration): Process {
        val status = storage.inspectStatus()
        check(status.isReadyToLaunch) {
            "AegisPS4 runtime is not ready (loader=${status.hostLoaderPresent}, " +
                "rootfs=${status.rootfsExtracted}, binary=${status.emulatorBinaryPresent})"
        }

        val prepared = buildCommand(config)
        val builder = ProcessBuilder(prepared.argv)
            .directory(prepared.workingDirectory)
            .redirectErrorStream(true)

        val env = builder.environment()
        env.clear()
        env.putAll(prepared.environment)
        return builder.start()
    }
}
