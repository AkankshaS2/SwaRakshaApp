package com.swaraksha

import android.content.Context
import android.content.SharedPreferences
import com.swaraksha.alert.ContactManager
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito.*

class ContactManagerTest {

    private lateinit var contactManager: ContactManager
    private lateinit var mockContext: Context
    private lateinit var mockPrefs: SharedPreferences
    private lateinit var mockEditor: SharedPreferences.Editor

    @Before
    fun setUp() {
        mockEditor = mock(SharedPreferences.Editor::class.java)
        `when`(mockEditor.putString(anyString(), anyString())).thenReturn(mockEditor)
        `when`(mockEditor.remove(anyString())).thenReturn(mockEditor)

        mockPrefs = mock(SharedPreferences::class.java)
        `when`(mockPrefs.edit()).thenReturn(mockEditor)
        `when`(mockPrefs.getString(anyString(), anyString())).thenReturn("")

        mockContext = mock(Context::class.java)
        `when`(mockContext.getSharedPreferences(anyString(), anyInt())).thenReturn(mockPrefs)

        contactManager = ContactManager(mockContext)
    }

    @Test
    fun `empty contacts list returns false for hasContacts`() {
        `when`(mockPrefs.getString(anyString(), anyString())).thenReturn("")
        assertFalse(contactManager.hasContacts())
    }

    @Test
    fun `getContacts returns empty list when no contacts saved`() {
        `when`(mockPrefs.getString(anyString(), anyString())).thenReturn("")
        val contacts = contactManager.getContacts()
        assertTrue(contacts.isEmpty())
    }

    @Test
    fun `getContacts parses saved contacts correctly`() {
        `when`(mockPrefs.getString(anyString(), anyString())).thenReturn("+911234567890,+919876543210")
        val contacts = contactManager.getContacts()
        assertEquals(2, contacts.size)
        assertEquals("+911234567890", contacts[0])
        assertEquals("+919876543210", contacts[1])
    }
}
