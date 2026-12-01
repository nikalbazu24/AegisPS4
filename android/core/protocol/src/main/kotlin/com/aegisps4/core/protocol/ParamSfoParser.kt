// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project
// SPDX-License-Identifier: GPL-2.0-or-later

package com.aegisps4.core.protocol

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets

/**
 * Parsed metadata from a PlayStation 4 `sce_sys/param.sfo` binary file.
 */
data class Ps4GameMetadata(
    val titleId: String,
    val title: String,
    val appVersion: String,
    val category: String,
    val rawEntries: Map<String, String> = emptyMap(),
)

/**
 * Binary parser for Sony PSF / SFO (`\0PSF`) parameter files found in legally dumped PS4 titles.
 */
object ParamSfoParser {
    private const val MAGIC_PSF = 0x46535000 // "\0PSF" in little-endian
    private const val FMT_UTF8_SPECIAL = 0x0004
    private const val FMT_UTF8 = 0x0204
    private const val FMT_INT32 = 0x0404

    fun parse(bytes: ByteArray): Result<Ps4GameMetadata> = runCatching {
        require(bytes.size >= 20) { "param.sfo too small (${bytes.size} bytes)" }

        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val magic = buf.int
        require(magic == MAGIC_PSF) { "Invalid param.sfo magic: 0x${magic.toUInt().toString(16)}" }

        buf.int // version
        val keyTableStart = buf.int
        val dataTableStart = buf.int
        val entryCount = buf.int

        require(entryCount in 0..4096) { "Invalid entry count: $entryCount" }
        require(keyTableStart in 20..bytes.size) { "Invalid key table offset: $keyTableStart" }
        require(dataTableStart in keyTableStart..bytes.size) { "Invalid data table offset: $dataTableStart" }
        require(20 + entryCount * 16 <= bytes.size) { "Truncated index table" }

        val entries = linkedMapOf<String, String>()

        for (i in 0 until entryCount) {
            val entryOffset = 20 + i * 16
            val keyOffset = buf.getShort(entryOffset).toInt() and 0xFFFF
            val dataFmt = buf.getShort(entryOffset + 2).toInt() and 0xFFFF
            val dataLen = buf.getInt(entryOffset + 4)
            val dataMaxLen = buf.getInt(entryOffset + 8)
            val dataOffset = buf.getInt(entryOffset + 12)

            val keyStart = keyTableStart + keyOffset
            if (keyStart < 0 || keyStart >= bytes.size) continue
            val key = readNullTerminatedUtf8(bytes, keyStart)

            val valStart = dataTableStart + dataOffset
            if (valStart < 0 || valStart >= bytes.size) continue

            val value = when (dataFmt) {
                FMT_UTF8, FMT_UTF8_SPECIAL -> {
                    val effectiveLen = dataLen.coerceAtMost(dataMaxLen).coerceIn(0, bytes.size - valStart)
                    val raw = String(bytes, valStart, effectiveLen, StandardCharsets.UTF_8)
                    raw.trimEnd('\u0000')
                }
                FMT_INT32 -> {
                    if (valStart + 4 <= bytes.size) {
                        buf.getInt(valStart).toUInt().toString(16).padStart(8, '0')
                    } else {
                        ""
                    }
                }
                else -> ""
            }
            if (key.isNotEmpty()) {
                entries[key] = value
            }
        }

        Ps4GameMetadata(
            titleId = entries["TITLE_ID"]?.ifBlank { "UNKNOWN" } ?: "UNKNOWN",
            title = entries["TITLE"]?.ifBlank { entries["TITLE_ID"] ?: "Unknown PS4 Title" }
                ?: entries["TITLE_ID"] ?: "Unknown PS4 Title",
            appVersion = entries["APP_VER"] ?: entries["VERSION"] ?: "01.00",
            category = entries["CATEGORY"] ?: "gd",
            rawEntries = entries,
        )
    }

    private fun readNullTerminatedUtf8(bytes: ByteArray, start: Int): String {
        var end = start
        while (end < bytes.size && bytes[end].toInt() != 0) {
            end++
        }
        return String(bytes, start, end - start, StandardCharsets.UTF_8)
    }
}
