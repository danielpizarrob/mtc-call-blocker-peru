package com.danielpizarro.mtccallblocker.service

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.telecom.Call
import android.telecom.CallScreeningService
import android.util.Log
import androidx.core.content.ContextCompat
import com.danielpizarro.mtccallblocker.data.MtcRepository

class MtcCallBlockerService : CallScreeningService() {

    override fun onScreenCall(callDetails: Call.Details) {
        val rawNumber = callDetails.handle?.schemeSpecificPart.orEmpty()
        val repository = MtcRepository.getInstance(applicationContext)

        val decision = repository.evaluateCall(rawNumber) { normalized ->
            isNumberInContacts(rawNumber, normalized)
        }

        val responseBuilder = CallResponse.Builder()
        if (decision.isBlocked) {
            responseBuilder
                .setDisallowCall(true)
                .setRejectCall(true)
                .setSkipNotification(true)
                .setSkipCallLog(false)

            repository.recordCallEvent(rawNumber = rawNumber, decision = decision, isSimulated = false)
            Log.i(
                TAG,
                "BLOCKED raw='$rawNumber' norm='${decision.normalizedNumber}' reason=${decision.reason.name}"
            )
        } else {
            responseBuilder.setDisallowCall(false)
            Log.d(
                TAG,
                "ALLOWED raw='$rawNumber' norm='${decision.normalizedNumber}' reason=${decision.reason.name}"
            )
        }

        respondToCall(callDetails, responseBuilder.build())
    }

    private fun isNumberInContacts(rawNumber: String, normalizedNumber: String): Boolean {
        val hasPermission = ContextCompat.checkSelfPermission(
            this,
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
            contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup._ID),
                null,
                null,
                null
            )?.use { cursor ->
                cursor.moveToFirst()
            } ?: false
        } catch (e: Exception) {
            Log.w(TAG, "Contact lookup failed", e)
            false
        }
    }

    companion object {
        private const val TAG = "MtcCallBlocker"
    }
}
