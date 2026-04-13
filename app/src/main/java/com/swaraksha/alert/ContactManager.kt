package com.swaraksha.alert

import android.content.Context
import android.content.SharedPreferences
import android.util.Log

/**
 * ContactManager
 *
 * Manages emergency contacts using SharedPreferences.
 * Supports add, remove, and retrieve operations.
 */
class ContactManager(context: Context) {

    companion object {
        private const val TAG = "ContactManager"
        private const val PREFS_NAME = "swaraksha_contacts"
        private const val KEY_CONTACTS = "emergency_contacts"
        private const val SEPARATOR = ","
        const val MAX_CONTACTS = 5
    }

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * Get all saved emergency contacts.
     */
    fun getContacts(): List<String> {
        val raw = prefs.getString(KEY_CONTACTS, "") ?: ""
        return if (raw.isBlank()) emptyList()
        else raw.split(SEPARATOR).filter { it.isNotBlank() }
    }

    /**
     * Add a new emergency contact.
     * @return true if added successfully, false if contact already exists or limit reached
     */
    fun addContact(phoneNumber: String): Boolean {
        val normalized = normalizeNumber(phoneNumber)
        val current = getContacts().toMutableList()

        if (current.size >= MAX_CONTACTS) {
            Log.w(TAG, "Maximum contacts ($MAX_CONTACTS) reached")
            return false
        }

        if (current.contains(normalized)) {
            Log.w(TAG, "Contact $normalized already exists")
            return false
        }

        current.add(normalized)
        saveContacts(current)
        Log.d(TAG, "Contact added: $normalized")
        return true
    }

    /**
     * Remove an emergency contact.
     * @return true if removed, false if not found
     */
    fun removeContact(phoneNumber: String): Boolean {
        val normalized = normalizeNumber(phoneNumber)
        val current = getContacts().toMutableList()
        val removed = current.remove(normalized)
        if (removed) {
            saveContacts(current)
            Log.d(TAG, "Contact removed: $normalized")
        }
        return removed
    }

    /**
     * Clear all emergency contacts.
     */
    fun clearContacts() {
        prefs.edit().remove(KEY_CONTACTS).apply()
        Log.d(TAG, "All contacts cleared")
    }

    /**
     * Check if at least one contact is configured.
     */
    fun hasContacts(): Boolean = getContacts().isNotEmpty()

    private fun saveContacts(contacts: List<String>) {
        prefs.edit().putString(KEY_CONTACTS, contacts.joinToString(SEPARATOR)).apply()
    }

    private fun normalizeNumber(number: String): String {
        return number.trim().replace(" ", "").replace("-", "")
    }
}
