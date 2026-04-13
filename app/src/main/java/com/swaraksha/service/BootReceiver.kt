package com.swaraksha.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.swaraksha.alert.ContactManager

/**
 * BootReceiver
 *
 * Optionally auto-starts the SafetyMonitoringService on device boot,
 * only if the user has configured emergency contacts.
 */
class BootReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "BootReceiver"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        val contactManager = ContactManager(context)
        if (!contactManager.hasContacts()) {
            Log.d(TAG, "No contacts configured — skipping auto-start")
            return
        }

        Log.d(TAG, "Boot completed — starting SafetyMonitoringService")
        val serviceIntent = Intent(context, SafetyMonitoringService::class.java).apply {
            action = SafetyMonitoringService.ACTION_START
        }
        context.startForegroundService(serviceIntent)
    }
}
