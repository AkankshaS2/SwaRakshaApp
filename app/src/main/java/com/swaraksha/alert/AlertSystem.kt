package com.swaraksha.alert

import android.content.Context
import android.telephony.SmsManager
import android.util.Log
import com.swaraksha.location.LocationResult

/**
 * AlertSystem
 *
 * Sends emergency SMS alerts to the user's registered emergency contacts.
 *
 * Message format:
 *   🚨 EMERGENCY ALERT 🚨
 *   I may be in danger. Please help!
 *   <Google Maps Link>
 *
 * Uses Android's SmsManager — no internet required.
 */
class AlertSystem(private val context: Context) {

    companion object {
        private const val TAG = "AlertSystem"
    }

    /**
     * Send emergency alert to all registered contacts.
     *
     * @param contacts List of phone numbers to alert
     * @param location Current GPS location (can be null if unavailable)
     * @return Number of SMS messages successfully sent
     */
    fun sendAlert(contacts: List<String>, location: LocationResult?): Int {
        if (contacts.isEmpty()) {
            Log.w(TAG, "No emergency contacts registered")
            return 0
        }

        val message = buildMessage(location)
        var successCount = 0

        val smsManager = context.getSystemService(SmsManager::class.java)

        for (contact in contacts) {
            try {
                val parts = smsManager.divideMessage(message)
                if (parts.size == 1) {
                    smsManager.sendTextMessage(contact, null, message, null, null)
                } else {
                    smsManager.sendMultipartTextMessage(contact, null, parts, null, null)
                }
                successCount++
                Log.d(TAG, "Alert sent to: $contact")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to send SMS to $contact: ${e.message}")
            }
        }

        Log.d(TAG, "Alerts sent: $successCount/${contacts.size}")
        return successCount
    }

    private fun buildMessage(location: LocationResult?): String {
        val locationPart = if (location != null) {
            "\n📍 My location:\n${location.mapsLink}"
        } else {
            "\n⚠️ Location unavailable — please track my phone."
        }

        return """
🚨 EMERGENCY ALERT 🚨
I may be in danger. Please help!
$locationPart

Sent by SwaRaksha Safety App
        """.trimIndent()
    }
}
