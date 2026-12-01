// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project
// SPDX-License-Identifier: GPL-2.0-or-later

package com.aegisps4.core.protocol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets

class ParamSfoParserTest {

    private fun buildSyntheticSfo(entries: Map<String, String>): ByteArray {
        val keysStream = ByteArrayOutputStream()
        val dataStream = ByteArrayOutputStream()
        val indexRows = mutableListOf<ByteArray>()

        entries.forEach { (key, value) ->
            val keyOffset = keysStream.size()
            keysStream.write(key.toByteArray(StandardCharsets.UTF_8))
            keysStream.write(0)

            val dataOffset = dataStream.size()
            val valBytes = value.toByteArray(StandardCharsets.UTF_8) + byteArrayOf(0)
            val paddedLen = ((valBytes.size + 3) / 4) * 4
            dataStream.write(valBytes)
            repeat(paddedLen - valBytes.size) { dataStream.write(0) }

            val row = ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN)
            row.putShort(keyOffset.toShort())
            row.putShort(0x0204.toShort())
            row.putInt(valBytes.size)
            row.putInt(paddedLen)
            row.putInt(dataOffset)
            indexRows.add(row.array())
        }

        val keyBytes = keysStream.toByteArray()
        val keyPad = (4 - (keyBytes.size % 4)) % 4
        val keyTableStart = 20 + entries.size * 16
        val dataTableStart = keyTableStart + keyBytes.size + keyPad

        val out = ByteArrayOutputStream()
        val header = ByteBuffer.allocate(20).order(ByteOrder.LITTLE_ENDIAN)
        header.putInt(0x46535000)
        header.putInt(0x00000101)
        header.putInt(keyTableStart)
        header.putInt(dataTableStart)
        header.putInt(entries.size)
        out.write(header.array())

        indexRows.forEach { out.write(it) }
        out.write(keyBytes)
        repeat(keyPad) { out.write(0) }
        out.write(dataStream.toByteArray())
        return out.toByteArray()
    }

    @Test
    fun `parses authentic PS4 param sfo metadata`() {
        val sfoBytes = buildSyntheticSfo(
            linkedMapOf(
                "APP_VER" to "01.09",
                "CATEGORY" to "gd",
                "TITLE" to "Bloodborne",
                "TITLE_ID" to "CUSA00900",
            ),
        )

        val result = ParamSfoParser.parse(sfoBytes)
        assertTrue(result.isSuccess)
        val meta = result.getOrThrow()
        assertEquals("CUSA00900", meta.titleId)
        assertEquals("Bloodborne", meta.title)
        assertEquals("01.09", meta.appVersion)
        assertEquals("gd", meta.category)
    }

    @Test
    fun `rejects corrupted binary header`() {
        val result = ParamSfoParser.parse(byteArrayOf(0x01, 0x02, 0x03, 0x04))
        assertTrue(result.isFailure)
    }
}
