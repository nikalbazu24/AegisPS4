// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project
// SPDX-License-Identifier: GPL-2.0-or-later

package com.aegisps4.core.protocol

import org.junit.Assert.assertTrue
import org.junit.Test

class PatchSessionConfigTest {

    @Test
    fun `serializes valid schema 1 patch session matching shadps4-arm64 contract`() {
        val config = PatchSessionConfig(
            repositoryId = "goldhen",
            repositoryRevision = "2026-12-01",
            serial = "CUSA00900",
            appVersion = "01.09",
            patchFile = "xml/Bloodborne-Orbis.xml",
            patchSha256 = "a".repeat(64),
            enabledPatchIds = listOf("disable-motion-blur", "resolution-480p"),
            identities = listOf(
                PatchIdentity(
                    id = "disable-motion-blur",
                    selector = PatchXmlSelector(
                        title = "Bloodborne",
                        name = "Disable Motion Blur",
                        author = "illusion",
                        appVer = "01.09",
                    ),
                ),
            ),
            selectedPreset = "thor-pro-12gb",
        )

        val result = config.toValidatedJson()
        assertTrue(result.isSuccess)
        val json = result.getOrThrow()
        assertTrue(json.contains("\"schema\": 1"))
        assertTrue(json.contains("\"serial\": \"CUSA00900\""))
        assertTrue(json.contains("\"disable-motion-blur\""))
        assertTrue(json.contains("\"selected_preset\": \"thor-pro-12gb\""))
    }

    @Test
    fun `rejects invalid CUSA serial, unsafe path traversal, and invalid SHA-256`() {
        val badCusa = PatchSessionConfig(
            repositoryId = "goldhen",
            repositoryRevision = "rev1",
            serial = "INVALID",
            appVersion = "01.00",
            patchFile = "xml/test.xml",
            patchSha256 = "b".repeat(64),
            enabledPatchIds = emptyList(),
        )
        assertTrue(badCusa.toValidatedJson().isFailure)

        val traversal = badCusa.copy(serial = "CUSA01623", patchFile = "../escape.xml")
        assertTrue(traversal.toValidatedJson().isFailure)

        val badHash = badCusa.copy(serial = "CUSA01623", patchSha256 = "short")
        assertTrue(badHash.toValidatedJson().isFailure)
    }
}
