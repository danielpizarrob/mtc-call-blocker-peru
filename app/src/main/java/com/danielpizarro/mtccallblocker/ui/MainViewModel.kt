package com.danielpizarro.mtccallblocker.ui

import android.app.Application
import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.danielpizarro.mtccallblocker.data.AppSettings
import com.danielpizarro.mtccallblocker.data.CallDecision
import com.danielpizarro.mtccallblocker.data.CallLogEntry
import com.danielpizarro.mtccallblocker.data.MtcRanges
import com.danielpizarro.mtccallblocker.data.MtcRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = MtcRepository.getInstance(application)

    val ranges: StateFlow<MtcRanges> = repository.rangesFlow
    val settings: StateFlow<AppSettings> = repository.settingsFlow
    val blacklist: StateFlow<List<String>> = repository.blacklistFlow
    val logs: StateFlow<List<CallLogEntry>> = repository.logsFlow

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _syncResultMessage = MutableStateFlow<String?>(null)
    val syncResultMessage: StateFlow<String?> = _syncResultMessage.asStateFlow()

    private val _lastSimulationResult = MutableStateFlow<CallDecision?>(null)
    val lastSimulationResult: StateFlow<CallDecision?> = _lastSimulationResult.asStateFlow()

    fun setStrictWhitelist(enabled: Boolean) {
        viewModelScope.launch { repository.setStrictWhitelistEnabled(enabled) }
    }

    fun setAllowContacts(enabled: Boolean) {
        viewModelScope.launch { repository.setAllowContactsEnabled(enabled) }
    }

    fun setBlockSerie500(enabled: Boolean) {
        viewModelScope.launch { repository.setBlockSerie500Enabled(enabled) }
    }

    fun syncRangesNow(url: String) {
        if (_isSyncing.value) return
        viewModelScope.launch {
            _isSyncing.value = true
            _syncResultMessage.value = "Descargando..."
            repository.setRemoteJsonUrl(url)
            val result = repository.updateRangesFromUrl(url)
            _syncResultMessage.value = result.fold(
                onSuccess = { it },
                onFailure = { "Error: ${it.message ?: "no se pudo actualizar"}" }
            )
            _isSyncing.value = false
        }
    }

    fun addBlacklistEntry(entry: String) {
        repository.addBlacklistEntry(entry)
    }

    fun removeBlacklistEntry(entry: String) {
        repository.removeBlacklistEntry(entry)
    }

    fun simulateCall(rawNumber: String) {
        val decision = repository.evaluateCall(rawNumber) { normalized ->
            isNumberInContacts(rawNumber, normalized)
        }
        _lastSimulationResult.value = decision
        repository.recordCallEvent(
            rawNumber = rawNumber,
            decision = decision,
            isSimulated = true
        )
        Log.i(
            "MtcCallBlocker",
            "SIMULATED raw='$rawNumber' norm='${decision.normalizedNumber}' blocked=${decision.isBlocked} reason=${decision.reason.name}"
        )
    }

    fun clearLogs() {
        repository.clearCallLogs()
    }

    private fun isNumberInContacts(rawNumber: String, normalizedNumber: String): Boolean {
        val ctx = getApplication<Application>()
        val hasPermission = ContextCompat.checkSelfPermission(
            ctx,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPermission) return false

        return lookupContact(rawNumber) ||
            (normalizedNumber != rawNumber && lookupContact(normalizedNumber))
    }

    private fun lookupContact(phoneNumber: String): Boolean {
        if (phoneNumber.isBlank()) return false
        return try {
            val uri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(phoneNumber)
            )
            getApplication<Application>().contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup._ID),
                null,
                null,
                null
            )?.use { it.moveToFirst() } ?: false
        } catch (_: Exception) {
            false
        }
    }
}
