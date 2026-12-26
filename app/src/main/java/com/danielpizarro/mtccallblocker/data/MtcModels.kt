package com.danielpizarro.mtccallblocker.data

data class MtcRanges(
    val version: String,
    val mobilePrefixes: List<String>,
    val fixedPrefixes: List<String>,
    val intelligentNetworkPrefixes: List<String>,
    val emergencyNumbers: Set<String>
)

enum class BlockReason {
    NOT_IN_MTC_WHITELIST,
    MANUAL_BLACKLIST,
    SERIE_500,
    ALLOWED_EMERGENCY,
    ALLOWED_CONTACT,
    ALLOWED_MTC_OR_DEFAULT
}

data class CallDecision(
    val isBlocked: Boolean,
    val reason: BlockReason,
    val normalizedNumber: String
)

data class CallLogEntry(
    val timestampMillis: Long,
    val rawNumber: String,
    val normalizedNumber: String,
    val reason: BlockReason,
    val isBlocked: Boolean,
    val isSimulated: Boolean = false
)

data class AppSettings(
    val strictWhitelistEnabled: Boolean = true,
    val allowContactsEnabled: Boolean = true,
    val blockSerie500Enabled: Boolean = true,
    val remoteJsonUrl: String = DEFAULT_REMOTE_JSON_URL,
    val lastSyncMessage: String = ""
) {
    companion object {
        const val DEFAULT_REMOTE_JSON_URL =
            "https://raw.githubusercontent.com/danielpizarrob/mtc-call-blocker-peru/main/app/src/main/res/raw/mtc_authorized_ranges.json"
    }
}
