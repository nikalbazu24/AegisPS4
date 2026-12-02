// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project
// SPDX-License-Identifier: GPL-2.0-or-later

package com.aegisps4.core.runtime

import java.io.File

data class LaunchConfiguration(
    val gameExecutable: File,
    val titleId: String = "UNKNOWN",
    val resolutionHeight: Int = 540,
    val customDriverPath: File? = null,
    val patchSessionFile: File? = null,
    val enablePipelineWarmup: Boolean = true,
    val enableVortekDebug: Boolean = false,
)

data class PreparedLaunchCommand(
    val argv: List<String>,
    val environment: Map<String, String>,
    val workingDirectory: File,
)

/**
 * Constructs the exact proot-free ProcessBuilder invocation for `shadps4-arm64`
 * via Android's executable `nativeLibraryDir/libaegis_host_loader.so` (`ld-linux-aarch64.so.1`),
 * configuring persistent Vulkan pipeline/shader caches and FEXCore JIT code caches per title.
 */
class AegisProcessLauncher(private val storage: RuntimeStorage) {

    fun buildCommand(config: LaunchConfiguration): PreparedLaunchCommand {
        storage.ensureDirectories()

        val shaderManager = ShaderCacheManager(storage)
        val (shaderCacheDir, fexCacheDir) = shaderManager.ensureGameCacheDirs(config.titleId)

        val xdgDataDir = File(storage.storageRoot, "xdg/data").apply { mkdirs() }
        val xdgConfigDir = File(storage.storageRoot, "xdg/config").apply { mkdirs() }
        val xdgCacheDir = File(storage.storageRoot, "xdg/cache").apply { mkdirs() }
        val tmpDir = File(storage.storageRoot, "tmp").apply { mkdirs() }

        // Ensure shadPS4 enables persistent pipeline/shader caching on disk
        ensureShadPs4CacheConfig(xdgDataDir, config)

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
            "TMPDIR" to tmpDir.absolutePath,
            "XDG_DATA_HOME" to xdgDataDir.absolutePath,
            "XDG_CONFIG_HOME" to xdgConfigDir.absolutePath,
            "XDG_CACHE_HOME" to xdgCacheDir.absolutePath,
            "LD_LIBRARY_PATH" to libraryPath,
            "DISPLAY" to ":0",
            "SDL_VIDEODRIVER" to "x11",
            "SDL_AUDIODRIVER" to "dummy",
            "XKB_CONFIG_ROOT" to File(storage.rootfsDir, "usr/share/X11/xkb").absolutePath,
            "SSL_CERT_FILE" to File(storage.rootfsDir, "etc/ssl/certs/ca-certificates.crt").absolutePath,
            "ANDROID_SYSVSHM_SERVER" to storage.sysvshmSocketFile.absolutePath,
            "BACHATA_ALSA_SOCKET" to storage.alsaSocketFile.absolutePath,
            "BACHATA_VORTEK_SOCKET" to storage.vortekSocketFile.absolutePath,
            "BACHATA_VORTEK_HANDSHAKE" to "0",
            "BACHATA_VORTEK_LOG_LEVEL" to if (config.enableVortekDebug) "2" else "1",
            "VK_ICD_FILENAMES" to storage.vortekIcdJson.absolutePath,
            "AEGIS_TARGET_HEIGHT" to config.resolutionHeight.toString(),
            "AEGIS_SHADER_CACHE_DIR" to shaderCacheDir.absolutePath,
            "FEX_CACHE_DIR" to fexCacheDir.absolutePath,
            "MESA_SHADER_CACHE_DIR" to shaderCacheDir.absolutePath,
            "MESA_SHADER_CACHE_MAX_SIZE" to "2G",
        )

        if (config.enablePipelineWarmup) {
            env["AEGIS_ENABLE_PIPELINE_WARMUP"] = "1"
        }

        config.customDriverPath?.let { driver ->
            env["AEGIS_CUSTOM_VULKAN_DRIVER"] = driver.absolutePath
        }

        return PreparedLaunchCommand(
            argv = argv,
            environment = env,
            workingDirectory = storage.storageRoot,
        )
    }

    private fun ensureShadPs4CacheConfig(xdgDataDir: File, config: LaunchConfiguration) {
        val userDir = File(xdgDataDir, "shadPS4").apply { mkdirs() }
        // Critical: shadPS4 8317cf4 shows a blocking SDL_ShowMessageBox("Config Migration")
        // on invisible X11 if config.toml exists without config.json. Always remove stale config.toml.
        val legacyToml = File(userDir, "config.toml")
        if (legacyToml.exists()) {
            legacyToml.delete()
        }

        val configFile = File(userDir, "config.json")
        val width16x9 = (config.resolutionHeight * 16) / 9
        configFile.writeText(
            """
            {
              "Log": {
                "enable": true,
                "sync": true,
                "skip_duplicate": true
              },
              "GPU": {
                "window_width": $width16x9,
                "window_height": ${config.resolutionHeight},
                "internal_screen_width": $width16x9,
                "internal_screen_height": ${config.resolutionHeight},
                "null_gpu": false,
                "vblank_frequency": 60,
                "full_screen": true,
                "present_mode": "Mailbox"
              },
              "Vulkan": {
                "pipeline_cache_enabled": true,
                "pipeline_cache_archived": true
              }
            }
            """.trimIndent() + "\n",
        )

        // Sync user-imported .sprx modules from firmwareDir into shadPS4's sys_modules dir
        val sysModulesDir = File(userDir, "sys_modules").apply { mkdirs() }
        storage.firmwareDir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".sprx", ignoreCase = true) }
            ?.forEach { src ->
                val dst = File(sysModulesDir, src.name)
                if (!dst.exists() || dst.length() != src.length() || dst.lastModified() < src.lastModified()) {
                    runCatching { src.copyTo(dst, overwrite = true) }
                }
            }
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
