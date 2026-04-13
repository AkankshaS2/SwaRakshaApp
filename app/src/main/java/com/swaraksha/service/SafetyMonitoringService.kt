package com.swaraksha.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.swaraksha.R
import com.swaraksha.alert.AlertSystem
import com.swaraksha.alert.ContactManager
import com.swaraksha.audio.AudioCaptureModule
import com.swaraksha.audio.MFCCProcessor
import com.swaraksha.location.LocationModule
import com.swaraksha.ml.DecisionEngine
import com.swaraksha.ml.DecisionResult
import com.swaraksha.ml.TFLiteInferenceEngine
import com.swaraksha.ui.MainActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * SafetyMonitoringService
 *
 * Core foreground service that orchestrates:
 *   1. Continuous audio capture
 *   2. MFCC feature extraction
 *   3. TFLite model inference
 *   4. Decision engine evaluation
 *   5. Emergency alert dispatch (GPS + SMS)
 *
 * Runs persistently in the background with a visible notification.
 */
class SafetyMonitoringService : LifecycleService() {

    companion object {
        private const val TAG = "SafetyMonitoringService"
        private const val CHANNEL_ID = "swaraksha_monitoring_channel"
        private const val NOTIFICATION_ID = 1001

        const val ACTION_START = "com.swaraksha.action.START_MONITORING"
        const val ACTION_STOP = "com.swaraksha.action.STOP_MONITORING"
    }

    private lateinit var audioCapture: AudioCaptureModule
    private lateinit var mfccProcessor: MFCCProcessor
    private lateinit var inferenceEngine: TFLiteInferenceEngine
    private lateinit var decisionEngine: DecisionEngine
    private lateinit var locationModule: LocationModule
    private lateinit var alertSystem: AlertSystem
    private lateinit var contactManager: ContactManager

    private var isAlertInProgress = false
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "SafetyMonitoringService created")

        mfccProcessor = MFCCProcessor()
        inferenceEngine = TFLiteInferenceEngine(this)
        decisionEngine = DecisionEngine()
        locationModule = LocationModule(this)
        alertSystem = AlertSystem(this)
        contactManager = ContactManager(this)

        audioCapture = AudioCaptureModule { audioChunk ->
            processAudioChunk(audioChunk)
        }

        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)

        when (intent?.action) {
            ACTION_START -> startMonitoring()
            ACTION_STOP -> stopMonitoring()
        }

        return START_STICKY
    }

    private fun startMonitoring() {
        Log.d(TAG, "Starting safety monitoring")

        if (!inferenceEngine.initialize()) {
            Log.e(TAG, "Failed to initialize ML engine — monitoring aborted")
            stopSelf()
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                buildNotification("Monitoring active…"),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE or ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            )
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                buildNotification("Monitoring active…"),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE or ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            )
        } else {
            startForeground(NOTIFICATION_ID, buildNotification("Monitoring active…"))
        }
        acquireWakeLock()
        audioCapture.start()
        Log.d(TAG, "Monitoring started")
    }

    private fun acquireWakeLock() {
        val powerManager = getSystemService(POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SwaRaksha::MonitoringWakeLock")
        wakeLock?.acquire(10 * 60 * 1000L /*10 minutes fallback*/)
    }

    private fun releaseWakeLock() {
        if (wakeLock?.isHeld == true) {
            wakeLock?.release()
        }
        wakeLock = null
    }

    private fun stopMonitoring() {
        Log.d(TAG, "Stopping safety monitoring")
        releaseWakeLock()
        audioCapture.stop()
        inferenceEngine.close()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun processAudioChunk(audioChunk: ShortArray) {
        lifecycleScope.launch(Dispatchers.Default) {
            try {
                // 1. Extract MFCC features
                val mfccFeatures = mfccProcessor.process(audioChunk)

                // 2. Run TFLite inference
                val inferenceResult = inferenceEngine.runInference(mfccFeatures)

                // 3. Evaluate decision
                val decision = decisionEngine.evaluate(inferenceResult)

                // 4. Handle result
                when (decision) {
                    is DecisionResult.AlertTriggered -> {
                        if (!isAlertInProgress) {
                            Log.w(TAG, "🚨 Alert triggered! Confidence: ${decision.confidence}")
                            triggerEmergencyAlert()
                        }
                    }
                    is DecisionResult.Building -> {
                        Log.d(TAG, "Building: ${decision.current}/${decision.required}")
                    }
                    else -> { /* NoThreat or CooldownActive */ }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error processing audio chunk: ${e.message}")
            }
        }
    }

    private fun triggerEmergencyAlert() {
        isAlertInProgress = true

        lifecycleScope.launch {
            try {
                // 1. Fetch GPS location
                val location = withContext(Dispatchers.IO) {
                    locationModule.getCurrentLocation()
                }

                // 2. Get emergency contacts
                val contacts = contactManager.getContacts()

                if (contacts.isEmpty()) {
                    Log.w(TAG, "No emergency contacts configured")
                    isAlertInProgress = false
                    return@launch
                }

                // 3. Send SMS alerts
                withContext(Dispatchers.IO) {
                    alertSystem.sendAlert(contacts, location)
                }

                Log.w(TAG, "🚨 Emergency alerts dispatched to ${contacts.size} contact(s)")
                updateNotification("🚨 Alert sent! Stay safe.")

            } catch (e: Exception) {
                Log.e(TAG, "Failed to send emergency alert: ${e.message}")
            } finally {
                isAlertInProgress = false
            }
        }
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "SwaRaksha Monitoring",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Active safety monitoring"
        }
        getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }

    private fun buildNotification(text: String): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent, PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("SwaRaksha")
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_shield)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun updateNotification(text: String) {
        val nm = getSystemService(NotificationManager::class.java)
        nm?.notify(NOTIFICATION_ID, buildNotification(text))
    }

    override fun onDestroy() {
        super.onDestroy()
        audioCapture.stop()
        inferenceEngine.close()
        Log.d(TAG, "SafetyMonitoringService destroyed")
    }
}
