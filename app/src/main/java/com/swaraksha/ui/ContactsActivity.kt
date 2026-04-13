package com.swaraksha.ui

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.swaraksha.alert.ContactManager
import com.swaraksha.databinding.ActivityContactsBinding

/**
 * ContactsActivity
 *
 * Allows users to add and remove emergency contacts.
 * Contacts are stored locally via ContactManager (SharedPreferences).
 */
class ContactsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityContactsBinding
    private lateinit var contactManager: ContactManager
    private lateinit var adapter: ContactsAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityContactsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        contactManager = ContactManager(this)
        setupRecyclerView()
        setupAddButton()
        refreshContacts()

        supportActionBar?.apply {
            title = "Emergency Contacts"
            setDisplayHomeAsUpEnabled(true)
        }
    }

    private fun setupRecyclerView() {
        adapter = ContactsAdapter(
            contacts = mutableListOf(),
            onRemove = { contact ->
                contactManager.removeContact(contact)
                refreshContacts()
                Toast.makeText(this, "Contact removed", Toast.LENGTH_SHORT).show()
            }
        )
        binding.rvContacts.layoutManager = LinearLayoutManager(this)
        binding.rvContacts.adapter = adapter
    }

    private fun setupAddButton() {
        binding.btnAddContact.setOnClickListener {
            val number = binding.etPhoneNumber.text.toString().trim()
            if (number.isEmpty()) {
                binding.etPhoneNumber.error = "Enter a phone number"
                return@setOnClickListener
            }

            val added = contactManager.addContact(number)
            if (added) {
                binding.etPhoneNumber.text?.clear()
                refreshContacts()
                Toast.makeText(this, "Contact added", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Contact already exists or limit reached (max ${ContactManager.MAX_CONTACTS})", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun refreshContacts() {
        val contacts = contactManager.getContacts()
        adapter.updateContacts(contacts)
        binding.tvContactHint.text = "${contacts.size}/${ContactManager.MAX_CONTACTS} contacts added"
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }
}
