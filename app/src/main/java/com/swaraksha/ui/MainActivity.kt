package com.swaraksha.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.swaraksha.alert.ContactManager
import com.swaraksha.databinding.ActivityMainBinding
import com.swaraksha.service.SafetyMonitoringService

/**
 * MainActivity
 *
 * Entry point for SwaRaksha. Provides:
 *   - Start/Stop monitoring toggle
 *   - Status display
 *   - Navigation to contacts management
 *   - Runtime permission handling
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var contactManager: ContactManager
    private var isMonitoring = false

    private val requiredPermissions = buildList {
        add(Manifest.permission.RECORD_AUDIO)
        add(Manifest.permission.SEND_SMS)
        add(Manifest.permission.ACCESS_FINE_LOCATION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val allGranted = results.values.all { it }
        if (allGranted) {
            startMonitoring()
        } else {
            Toast.makeText(this, "Permissions required to monitor your safety.", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        contactManager = ContactManager(this)

        setupUI()
        updateUI()
    }

    private fun setupUI() {
        binding.btnToggleMonitoring.setOnClickListener {
            if (isMonitoring) stopMonitoring() else checkPermissionsAndStart()
        }

        binding.btnManageContacts.setOnClickListener {
            startActivity(Intent(this, ContactsActivity::class.java))
        }
    }

    private fun checkPermissionsAndStart() {
        if (!contactManager.hasContacts()) {
            Toast.makeText(this, "Please add at least one emergency contact first.", Toast.LENGTH_LONG).show()
            startActivity(Intent(this, ContactsActivity::class.java))
            return
        }

        val missingPermissions = requiredPermissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }

        if (missingPermissions.isEmpty()) {
            startMonitoring()
        } else {
            permissionLauncher.launch(missingPermissions.toTypedArray())
        }
    }

    private fun startMonitoring() {
        isMonitoring = true
        val intent = Intent(this, SafetyMonitoringService::class.java).apply {
            action = SafetyMonitoringService.ACTION_START
        }
        startForegroundService(intent)
        updateUI()
        Toast.makeText(this, "Safety monitoring started", Toast.LENGTH_SHORT).show()
    }

    private fun stopMonitoring() {
        isMonitoring = false
        val intent = Intent(this, SafetyMonitoringService::class.java).apply {
            action = SafetyMonitoringService.ACTION_STOP
        }
        startService(intent)
        updateUI()
        Toast.makeText(this, "Safety monitoring stopped", Toast.LENGTH_SHORT).show()
    }

    private fun updateUI() {
        val contactCount = contactManager.getContacts().size
        binding.tvStatus.text = if (isMonitoring) "🟢 Monitoring Active" else "🔴 Monitoring Inactive"
        binding.tvContactCount.text = "Emergency Contacts: $contactCount"
        binding.btnToggleMonitoring.text = if (isMonitoring) "Stop Monitoring" else "Start Monitoring"
    }

    override fun onResume() {
        super.onResume()
        updateUI()
    }
}
