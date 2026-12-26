package com.danielpizarro.mtccallblocker.data

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.danielpizarro.mtccallblocker.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "mtc_blocker_prefs")

class MtcRepository private constructor(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val rangesFile = File(context.filesDir, RANGES_FILE_NAME)
    private val blacklistFile = File(context.filesDir, BLACKLIST_FILE_NAME)
    private val logsFile = File(context.filesDir, LOGS_FILE_NAME)

    @Volatile
    private var cachedRanges: MtcRanges = loadRangesFromDiskOrRaw()

    @Volatile
    private var cachedSettings: AppSettings = AppSettings()

    @Volatile
    private var cachedBlacklist: List<String> = loadBlacklistFromDisk()

    private val _rangesFlow = MutableStateFlow(cachedRanges)
    val rangesFlow: StateFlow<MtcRanges> = _rangesFlow.asStateFlow()

    private val _settingsFlow = MutableStateFlow(cachedSettings)
    val settingsFlow: StateFlow<AppSettings> = _settingsFlow.asStateFlow()

    private val _blacklistFlow = MutableStateFlow(cachedBlacklist)
    val blacklistFlow: StateFlow<List<String>> = _blacklistFlow.asStateFlow()

    private val _logsFlow = MutableStateFlow(loadLogsFromDisk())
    val logsFlow: StateFlow<List<CallLogEntry>> = _logsFlow.asStateFlow()

    init {
        scope.launch {
            context.dataStore.data.collect { prefs ->
                val updated = AppSettings(
                    strictWhitelistEnabled = prefs[KEY_STRICT_WHITELIST] ?: true,
                    allowContactsEnabled = prefs[KEY_ALLOW_CONTACTS] ?: true,
                    blockSerie500Enabled = prefs[KEY_BLOCK_SERIE_500] ?: true,
                    remoteJsonUrl = prefs[KEY_REMOTE_JSON_URL] ?: AppSettings.DEFAULT_REMOTE_JSON_URL,
                    lastSyncMessage = prefs[KEY_LAST_SYNC_MESSAGE] ?: ""
                )
                cachedSettings = updated
                _settingsFlow.value = updated
            }
        }
    }

    /**
     * Evaluates an incoming or simulated call strictly using in-memory cached rules.
     */
    fun evaluateCall(
        rawNumber: String,
        isContactChecker: (normalizedNumber: String) -> Boolean
    ): CallDecision {
        val normalized = NumberNormalizer.normalize(rawNumber)
        val ranges = cachedRanges
        val settings = cachedSettings
        val blacklist = cachedBlacklist

        // 1. Emergency numbers -> Always allow
        if (normalized.isNotEmpty() && ranges.emergencyNumbers.contains(normalized)) {
            return CallDecision(
                isBlocked = false,
                reason = BlockReason.ALLOWED_EMERGENCY,
                normalizedNumber = normalized
            )
        }

        // 2. Contacts exception -> Allow if enabled and present in contacts
        if (settings.allowContactsEnabled && normalized.isNotEmpty() && isContactChecker(normalized)) {
            return CallDecision(
                isBlocked = false,
                reason = BlockReason.ALLOWED_CONTACT,
                normalizedNumber = normalized
            )
        }

        // 3. Manual blacklist -> Block exact or prefix match
        if (normalized.isNotEmpty() && blacklist.any { entry ->
                normalized == entry || normalized.startsWith(entry)
            }
        ) {
            return CallDecision(
                isBlocked = true,
                reason = BlockReason.MANUAL_BLACKLIST,
                normalizedNumber = normalized
            )
        }

        // 4. Serie 500 (9-digit telemarketing prefix) -> Block if enabled
        if (settings.blockSerie500Enabled && normalized.length == 9 && normalized.startsWith("500")) {
            return CallDecision(
                isBlocked = true,
                reason = BlockReason.SERIE_500,
                normalizedNumber = normalized
            )
        }

        // 5. Strict MTC Whitelist -> Block if not matching any authorized prefix
        if (settings.strictWhitelistEnabled && !isInMtcWhitelist(normalized, ranges)) {
            return CallDecision(
                isBlocked = true,
                reason = BlockReason.NOT_IN_MTC_WHITELIST,
                normalizedNumber = normalized
            )
        }

        // 6. Default -> Allow
        return CallDecision(
            isBlocked = false,
            reason = BlockReason.ALLOWED_MTC_OR_DEFAULT,
            normalizedNumber = normalized
        )
    }

    private fun isInMtcWhitelist(normalized: String, ranges: MtcRanges): Boolean {
        if (normalized.isEmpty()) return false

        // Peruvian mobile numbers: 9 digits starting with mobile prefix (typically "9")
        if (normalized.length == 9 && ranges.mobilePrefixes.any { normalized.startsWith(it) }) {
            return true
        }

        // Fixed lines: 7-9 digits (e.g. Lima 1xxxxxxx, Provinces 44xxxxxx or 044xxxxxx)
        if (normalized.length in 7..9) {
            val withoutLeadingZero = if (normalized.startsWith("0")) normalized.substring(1) else normalized
            if (ranges.fixedPrefixes.any { prefix ->
                    normalized.startsWith(prefix) || withoutLeadingZero.startsWith(prefix)
                }
            ) {
                return true
            }
        }

        // Intelligent network: 0800, 0801, 0802 (typically 8-10 digits)
        if (normalized.length >= 7 && ranges.intelligentNetworkPrefixes.any { prefix ->
                normalized.startsWith(prefix) ||
                    (prefix.startsWith("0") && normalized.startsWith(prefix.substring(1)))
            }
        ) {
            return true
        }

        return false
    }

    suspend fun setStrictWhitelistEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_STRICT_WHITELIST] = enabled }
    }

    suspend fun setAllowContactsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_ALLOW_CONTACTS] = enabled }
    }

    suspend fun setBlockSerie500Enabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_BLOCK_SERIE_500] = enabled }
    }

    suspend fun setRemoteJsonUrl(url: String) {
        context.dataStore.edit { it[KEY_REMOTE_JSON_URL] = url.trim() }
    }

    suspend fun getRemoteJsonUrl(): String {
        return context.dataStore.data.first()[KEY_REMOTE_JSON_URL]
            ?: AppSettings.DEFAULT_REMOTE_JSON_URL
    }

    suspend fun updateRangesFromUrl(urlString: String): Result<String> = withContext(Dispatchers.IO) {
        val cleanUrl = urlString.trim()
        if (!cleanUrl.startsWith("https://") && !cleanUrl.startsWith("http://")) {
            return@withContext Result.failure(IllegalArgumentException("URL inválida (debe iniciar con http:// o https://)"))
        }

        return@withContext try {
            val url = URL(cleanUrl)
            val connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 15_000
                requestMethod = "GET"
            }

            val responseCode = connection.responseCode
            if (responseCode !in 200..299) {
                throw IllegalStateException("HTTP $responseCode al descargar JSON")
            }

            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val parsed = parseRangesJson(body)

            val previousVersion = cachedRanges.version
            val tempFile = File(context.filesDir, "$RANGES_FILE_NAME.tmp")
            tempFile.writeText(body)
            if (!tempFile.renameTo(rangesFile)) {
                rangesFile.writeText(body)
                tempFile.delete()
            }

            cachedRanges = parsed
            _rangesFlow.value = parsed

            val msg = if (parsed.version != previousVersion) {
                "Actualizado a versión ${parsed.version}"
            } else {
                "Lista verificada (versión ${parsed.version})"
            }
            context.dataStore.edit {
                it[KEY_REMOTE_JSON_URL] = cleanUrl
                it[KEY_LAST_SYNC_MESSAGE] = msg
            }
            Log.i(TAG, "MTC ranges synced: $msg")
            Result.success(msg)
        } catch (e: Exception) {
            val errMsg = "Error: ${e.message ?: "desconocido"}"
            Log.w(TAG, "Failed to sync MTC ranges", e)
            context.dataStore.edit { it[KEY_LAST_SYNC_MESSAGE] = errMsg }
            Result.failure(e)
        }
    }

    fun addBlacklistEntry(rawEntry: String) {
        val normalized = NumberNormalizer.normalize(rawEntry)
        if (normalized.isEmpty()) return

        synchronized(this) {
            if (!cachedBlacklist.contains(normalized)) {
                val updated = listOf(normalized) + cachedBlacklist
                cachedBlacklist = updated
                _blacklistFlow.value = updated
                saveBlacklistToDisk(updated)
            }
        }
    }

    fun removeBlacklistEntry(entry: String) {
        synchronized(this) {
            val updated = cachedBlacklist.filterNot { it == entry }
            cachedBlacklist = updated
            _blacklistFlow.value = updated
            saveBlacklistToDisk(updated)
        }
    }

    fun recordCallEvent(
        rawNumber: String,
        decision: CallDecision,
        isSimulated: Boolean = false
    ) {
        val entry = CallLogEntry(
            timestampMillis = System.currentTimeMillis(),
            rawNumber = rawNumber.ifBlank { "(Número privado)" },
            normalizedNumber = decision.normalizedNumber.ifBlank { "-" },
            reason = decision.reason,
            isBlocked = decision.isBlocked,
            isSimulated = isSimulated
        )
        synchronized(this) {
            val updated = (listOf(entry) + _logsFlow.value).take(MAX_LOG_ENTRIES)
            _logsFlow.value = updated
            saveLogsToDisk(updated)
        }
    }

    fun clearCallLogs() {
        synchronized(this) {
            _logsFlow.value = emptyList()
            if (logsFile.exists()) logsFile.delete()
        }
    }

    private fun loadRangesFromDiskOrRaw(): MtcRanges {
        if (rangesFile.exists()) {
            try {
                val text = rangesFile.readText()
                return parseRangesJson(text)
            } catch (e: Exception) {
                Log.w(TAG, "Corrupt local ranges file in filesDir, falling back to raw resource", e)
            }
        }
        val rawText = context.resources.openRawResource(R.raw.mtc_authorized_ranges)
            .bufferedReader().use { it.readText() }
        return parseRangesJson(rawText)
    }

    private fun loadBlacklistFromDisk(): List<String> {
        if (!blacklistFile.exists()) return emptyList()
        return try {
            val array = JSONArray(blacklistFile.readText())
            List(array.length()) { idx -> array.getString(idx) }.filter { it.isNotBlank() }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to read blacklist file", e)
            emptyList()
        }
    }

    private fun saveBlacklistToDisk(list: List<String>) {
        scope.launch {
            try {
                val array = JSONArray()
                list.forEach { array.put(it) }
                blacklistFile.writeText(array.toString())
            } catch (e: Exception) {
                Log.w(TAG, "Failed to save blacklist", e)
            }
        }
    }

    private fun loadLogsFromDisk(): List<CallLogEntry> {
        if (!logsFile.exists()) return emptyList()
        return try {
            val array = JSONArray(logsFile.readText())
            List(array.length()) { idx ->
                val obj = array.getJSONObject(idx)
                CallLogEntry(
                    timestampMillis = obj.getLong("timestampMillis"),
                    rawNumber = obj.getString("rawNumber"),
                    normalizedNumber = obj.getString("normalizedNumber"),
                    reason = BlockReason.valueOf(obj.getString("reason")),
                    isBlocked = obj.getBoolean("isBlocked"),
                    isSimulated = obj.optBoolean("isSimulated", false)
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to read logs file", e)
            emptyList()
        }
    }

    private fun saveLogsToDisk(logs: List<CallLogEntry>) {
        scope.launch {
            try {
                val array = JSONArray()
                logs.forEach { item ->
                    array.put(JSONObject().apply {
                        put("timestampMillis", item.timestampMillis)
                        put("rawNumber", item.rawNumber)
                        put("normalizedNumber", item.normalizedNumber)
                        put("reason", item.reason.name)
                        put("isBlocked", item.isBlocked)
                        put("isSimulated", item.isSimulated)
                    })
                }
                logsFile.writeText(array.toString())
            } catch (e: Exception) {
                Log.w(TAG, "Failed to save logs", e)
            }
        }
    }

    companion object {
        private const val TAG = "MtcCallBlocker"
        private const val RANGES_FILE_NAME = "mtc_authorized_ranges.json"
        private const val BLACKLIST_FILE_NAME = "manual_blacklist.json"
        private const val LOGS_FILE_NAME = "blocked_calls_log.json"
        private const val MAX_LOG_ENTRIES = 100

        private val KEY_STRICT_WHITELIST = booleanPreferencesKey("strict_whitelist_enabled")
        private val KEY_ALLOW_CONTACTS = booleanPreferencesKey("allow_contacts_enabled")
        private val KEY_BLOCK_SERIE_500 = booleanPreferencesKey("block_serie_500_enabled")
        private val KEY_REMOTE_JSON_URL = stringPreferencesKey("remote_json_url")
        private val KEY_LAST_SYNC_MESSAGE = stringPreferencesKey("last_sync_message")

        @Volatile
        private var instance: MtcRepository? = null

        fun getInstance(context: Context): MtcRepository {
            return instance ?: synchronized(this) {
                instance ?: MtcRepository(context.applicationContext).also { instance = it }
            }
        }

        internal fun parseRangesJson(jsonText: String): MtcRanges {
            val obj = JSONObject(jsonText)
            val version = obj.optString("version", "").trim()
            require(version.isNotEmpty()) { "JSON inválido: falta campo 'version'" }

            val mobile = jsonArrayToList(obj.optJSONArray("mobile_prefixes"))
            val fixed = jsonArrayToList(obj.optJSONArray("fixed_prefixes"))
            val intelligent = jsonArrayToList(obj.optJSONArray("intelligent_network_prefixes"))
            val emergency = jsonArrayToList(obj.optJSONArray("emergency_numbers")).toSet()

            require(mobile.isNotEmpty() || fixed.isNotEmpty() || intelligent.isNotEmpty()) {
                "JSON inválido: debe incluir al menos una categoría de prefijos"
            }

            return MtcRanges(
                version = version,
                mobilePrefixes = mobile,
                fixedPrefixes = fixed,
                intelligentNetworkPrefixes = intelligent,
                emergencyNumbers = emergency
            )
        }

        private fun jsonArrayToList(array: JSONArray?): List<String> {
            if (array == null) return emptyList()
            return List(array.length()) { idx -> array.optString(idx, "").trim() }
                .filter { it.isNotEmpty() }
        }
    }
}
