package com.heysiri.assistant.commands

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.core.content.ContextCompat

/**
 * Looks up a phone number by display name (e.g., "Mom", "Dad", "Alex") from the user's contacts.
 */
class ContactsHelper(private val context: Context) {

    data class ContactMatch(
        val displayName: String,
        val phoneNumber: String
    )

    fun hasContactsPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED

    fun findContactByName(query: String): ContactMatch? {
        if (!hasContactsPermission()) return null

        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        val selection = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"
        val selectionArgs = arrayOf("%${query.trim()}%")

        return runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
            )?.use { cursor ->
                var bestMatch: ContactMatch? = null
                while (cursor.moveToNext()) {
                    val name = cursor.getString(0).orEmpty()
                    val number = cursor.getString(1).orEmpty()
                    if (number.isBlank()) continue
                    if (name.equals(query.trim(), ignoreCase = true)) {
                        return@use ContactMatch(name, number)
                    }
                    if (bestMatch == null) {
                        bestMatch = ContactMatch(name, number)
                    }
                }
                bestMatch
            }
        }.getOrNull()
    }
}
