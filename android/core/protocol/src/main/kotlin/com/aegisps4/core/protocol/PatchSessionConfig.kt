// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project
// SPDX-License-Identifier: GPL-2.0-or-later

package com.aegisps4.core.protocol

/**
 * XML selector identity matching `PatchSession::XmlSelectorInfo` in shadps4-arm64.
 */
data class PatchXmlSelector(
    val title: String,
    val name: String,
    val author: String = "",
    val appVer: String = "",
    val appElf: String = "eboot.bin",
)

data class PatchIdentity(
    val id: String,
    val selector: PatchXmlSelector,
)

/**
 * Frozen launch patch session matching `PatchSession::Config` (`schema = 1`) in
 * `shadps4-arm64/src/common/patch_session.cpp`.
 */
data class PatchSessionConfig(
    val repositoryId: String,
    val repositoryRevision: String,
    val serial: String,
    val appVersion: String,
    val patchFile: String,
    val patchSha256: String,
    val enabledPatchIds: List<String>,
    val identities: List<PatchIdentity> = emptyList(),
    val selectedPreset: String? = null,
) {
    companion object {
        const val SUPPORTED_SCHEMA = 1
        private val CUSA_REGEX = Regex("^CUSA\\d{5}$")
        private val SHA256_REGEX = Regex("^[0-9a-f]{64}$")

        fun isValidCusa(serial: String): Boolean = CUSA_REGEX.matches(serial)
        fun isValidSha256(hash: String): Boolean = SHA256_REGEX.matches(hash)
    }

    /**
     * Validates all invariants enforced by `PatchSession::Parse` and returns strict JSON.
     */
    fun toValidatedJson(): Result<String> = runCatching {
        require(repositoryId.isNotBlank()) { "repositoryId must not be blank" }
        require(repositoryRevision.isNotBlank()) { "repositoryRevision must not be blank" }
        require(isValidCusa(serial)) { "Invalid PS4 CUSA serial: $serial" }
        require(appVersion.isNotBlank()) { "appVersion must not be blank" }
        require(patchFile.isNotBlank() && !patchFile.startsWith("/") && !patchFile.contains("..")) {
            "patchFile must be a safe relative path: $patchFile"
        }
        val normalizedHash = patchSha256.lowercase()
        require(isValidSha256(normalizedHash)) { "patchSha256 must be 64 lowercase hex chars" }

        val distinctIds = enabledPatchIds.distinct()
        require(distinctIds.size == enabledPatchIds.size) { "Duplicate enabledPatchIds are not allowed" }

        val sb = StringBuilder(512)
        sb.append("{\n")
        sb.append("  \"schema\": ").append(SUPPORTED_SCHEMA).append(",\n")
        sb.append("  \"repository_id\": ").append(q(repositoryId)).append(",\n")
        sb.append("  \"repository_revision\": ").append(q(repositoryRevision)).append(",\n")
        sb.append("  \"serial\": ").append(q(serial)).append(",\n")
        sb.append("  \"app_version\": ").append(q(appVersion)).append(",\n")
        sb.append("  \"patch_file\": ").append(q(patchFile)).append(",\n")
        sb.append("  \"patch_sha256\": ").append(q(normalizedHash)).append(",\n")
        sb.append("  \"enabled_patch_ids\": [")
        sb.append(distinctIds.joinToString(", ") { q(it) })
        sb.append("],\n")
        sb.append("  \"identities\": [")
        if (identities.isNotEmpty()) {
            sb.append('\n')
            identities.forEachIndexed { idx, ident ->
                require(ident.id.isNotBlank()) { "Identity id must not be blank" }
                require(ident.selector.title.isNotBlank() && ident.selector.name.isNotBlank()) {
                    "Identity selector requires non-empty title and name"
                }
                sb.append("    {\n")
                sb.append("      \"id\": ").append(q(ident.id)).append(",\n")
                sb.append("      \"xml_selector\": {\n")
                sb.append("        \"title\": ").append(q(ident.selector.title)).append(",\n")
                sb.append("        \"name\": ").append(q(ident.selector.name)).append(",\n")
                sb.append("        \"author\": ").append(q(ident.selector.author)).append(",\n")
                sb.append("        \"app_ver\": ").append(q(ident.selector.appVer)).append(",\n")
                sb.append("        \"app_elf\": ").append(q(ident.selector.appElf)).append("\n")
                sb.append("      }\n")
                sb.append("    }")
                if (idx + 1 < identities.size) sb.append(',')
                sb.append('\n')
            }
            sb.append("  ")
        }
        sb.append("],\n")
        sb.append("  \"selected_preset\": ")
        if (selectedPreset != null) sb.append(q(selectedPreset)) else sb.append("null")
        sb.append("\n}\n")
        sb.toString()
    }

    private fun q(value: String): String {
        val escaped = buildString(value.length + 2) {
            append('"')
            for (ch in value) {
                when (ch) {
                    '\\' -> append("\\\\")
                    '"' -> append("\\\"")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> append(ch)
                }
            }
            append('"')
        }
        return escaped
    }
}
