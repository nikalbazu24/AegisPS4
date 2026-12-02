// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project
// SPDX-License-Identifier: GPL-2.0-or-later

package com.aegisps4.core.runtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GameLibraryRepositoryTest {

    @Test
    fun resolvesPrimaryInternalStorageTreeId() {
        assertEquals(
            "/storage/emulated/0/Games/PS4",
            GameLibraryRepository.resolveTreeDocumentIdToPath("primary:Games/PS4"),
        )
        assertEquals(
            "/storage/emulated/0",
            GameLibraryRepository.resolveTreeDocumentIdToPath("primary:"),
        )
    }

    @Test
    fun resolvesMicroSdAndHomeAndRawTreeIds() {
        assertEquals(
            "/storage/9016-4EF8/PS4/Dumps",
            GameLibraryRepository.resolveTreeDocumentIdToPath("9016-4EF8:PS4/Dumps"),
        )
        assertEquals(
            "/storage/9016-4EF8",
            GameLibraryRepository.resolveTreeDocumentIdToPath("9016-4EF8:"),
        )
        assertEquals(
            "/storage/emulated/0/Documents/PS4",
            GameLibraryRepository.resolveTreeDocumentIdToPath("home:PS4"),
        )
        assertEquals(
            "/storage/emulated/0/Custom",
            GameLibraryRepository.resolveTreeDocumentIdToPath("raw:/storage/emulated/0/Custom/"),
        )
    }

    @Test
    fun rejectsMalformedOrEmptyTreeIds() {
        assertNull(GameLibraryRepository.resolveTreeDocumentIdToPath(null))
        assertNull(GameLibraryRepository.resolveTreeDocumentIdToPath(""))
        assertNull(GameLibraryRepository.resolveTreeDocumentIdToPath("no_colon_here"))
    }
}
