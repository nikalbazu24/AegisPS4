// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project
// SPDX-License-Identifier: GPL-2.0-or-later

package com.aegisps4.core.runtime

import android.content.Context
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipInputStream

data class RuntimeStatus(
    val hostLoaderPresent: Boolean,
    val hostLoaderPath: String,
    val bundledRuntimeAssetPresent: Boolean,
    val rootfsExtracted: Boolean,
    val emulatorBinaryPresent: Boolean,
    val rootfsDir: File,
) {
    val isReadyToLaunch: Boolean
        get() = hostLoaderPresent && rootfsExtracted && emulatorBinaryPresent
}

/**
 * Manages AegisPS4 app-private runtime storage, socket paths, and safe rootfs extraction.
 */
class RuntimeStorage(private val context: Context) {

    companion object {
        const val HOST_LOADER_FILENAME = "libaegis_host_loader.so"
        const val BUNDLED_RUNTIME_ASSET = "runtime/runtime.zip"
    }

    val storageRoot: File = File(context.filesDir, "aegis_storage")
    val rootfsDir: File = File(storageRoot, "rootfs")
    val runDir: File = File(storageRoot, "run")
    val gamesDir: File = File(storageRoot, "games")
    val firmwareDir: File = File(storageRoot, "firmware")
    val driversDir: File = File(storageRoot, "drivers")
    val patchDir: File = File(storageRoot, "patches")
    val profilesDir: File = File(storageRoot, "profiles")
    val logsDir: File = File(storageRoot, "logs")

    val controlSocketFile: File = File(runDir, "control.sock")
    val alsaSocketFile: File = File(storageRoot, "tmp/.sound/AS0")
    val vortekSocketFile: File = File(storageRoot, "tmp/.vortek/V0")
    val sysvshmSocketFile: File = File(storageRoot, "tmp/.sysvshm/SM0")

    val emulatorBinary: File
        get() {
            val fexBinary = File(rootfsDir, "host/shadps4-arm64-fex")
            return if (fexBinary.isFile) fexBinary else File(rootfsDir, "bin/shadps4-arm64")
        }
    val vortekIcdJson: File = File(rootfsDir, "host/vulkan/icd.d/vortek.json")
    val hostLoaderFile: File = File(context.applicationInfo.nativeLibraryDir, HOST_LOADER_FILENAME)

    fun ensureDirectories() {
        listOf(
            storageRoot,
            rootfsDir,
            runDir,
            gamesDir,
            firmwareDir,
            driversDir,
            patchDir,
            profilesDir,
            logsDir,
        ).forEach { dir ->
            if (!dir.exists()) {
                dir.mkdirs()
            }
        }
    }

    fun hasBundledRuntimeAsset(): Boolean =
        runCatching {
            context.assets.open(BUNDLED_RUNTIME_ASSET).use { true }
        }.getOrDefault(false)

    fun inspectStatus(): RuntimeStatus {
        ensureDirectories()
        return RuntimeStatus(
            hostLoaderPresent = hostLoaderFile.exists() && hostLoaderFile.canExecute(),
            hostLoaderPath = hostLoaderFile.absolutePath,
            bundledRuntimeAssetPresent = hasBundledRuntimeAsset(),
            rootfsExtracted = File(rootfsDir, "host").isDirectory,
            emulatorBinaryPresent = emulatorBinary.isFile,
            rootfsDir = rootfsDir,
        )
    }

    private val runtimeStampFile: File = File(rootfsDir, ".aegis_runtime_stamp")

    private fun currentApkRuntimeStamp(): String = runCatching {
        val pkg = context.packageManager.getPackageInfo(context.packageName, 0)
        val versionCode = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            pkg.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            pkg.versionCode.toLong()
        }
        "${versionCode}:${pkg.lastUpdateTime}"
    }.getOrDefault("unknown")

    fun needsRuntimeUpdate(): Boolean {
        if (!hasBundledRuntimeAsset()) return false
        val status = inspectStatus()
        if (!status.isReadyToLaunch) return true
        val installedStamp = runCatching { runtimeStampFile.readText().trim() }.getOrNull()
        return installedStamp != currentApkRuntimeStamp()
    }

    /**
     * Safely extracts `assets/runtime/runtime.zip` into [rootfsDir] with Zip-Slip protection.
     */
    fun extractBundledRuntime(onProgress: (extractedFiles: Int) -> Unit = {}): Result<Int> = runCatching {
        ensureDirectories()
        val canonicalRoot = rootfsDir.canonicalFile
        var count = 0

        context.assets.open(BUNDLED_RUNTIME_ASSET).use { rawStream ->
            ZipInputStream(BufferedInputStream(rawStream)).use { zip ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val entry = zip.nextEntry ?: break
                    val target = File(canonicalRoot, entry.name).canonicalFile
                    require(target.path.startsWith(canonicalRoot.path + File.separator)) {
                        "Unsafe zip entry rejected: ${entry.name}"
                    }

                    if (entry.isDirectory) {
                        target.mkdirs()
                    } else {
                        target.parentFile?.mkdirs()
                        FileOutputStream(target).use { out ->
                            while (true) {
                                val read = zip.read(buffer)
                                if (read <= 0) break
                                out.write(buffer, 0, read)
                            }
                        }
                        if (entry.name.startsWith("bin/") ||
                            entry.name.startsWith("host/shadps4") ||
                            entry.name.endsWith(".so") ||
                            entry.name.contains(".so.")
                        ) {
                            target.setExecutable(true, false)
                        }
                        count++
                        if (count % 25 == 0) {
                            onProgress(count)
                        }
                    }
                    zip.closeEntry()
                }
            }
        }
        runCatching { runtimeStampFile.writeText(currentApkRuntimeStamp()) }
        onProgress(count)
        count
    }
}
