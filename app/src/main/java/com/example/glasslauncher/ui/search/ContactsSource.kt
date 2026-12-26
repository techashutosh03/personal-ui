package com.example.glasslauncher.ui.search

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract.Contacts
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

class ContactsSource(private val context: Context) {

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    suspend fun search(query: String, limit: Int = 4): List<SearchItem.Contact> =
        withContext(Dispatchers.IO) {
            if (!hasPermission()) return@withContext emptyList()
            val uri = Uri.withAppendedPath(Contacts.CONTENT_FILTER_URI, Uri.encode(query))
            val out = ArrayList<SearchItem.Contact>(limit)
            try {
                context.contentResolver.query(
                    uri,
                    arrayOf(Contacts._ID, Contacts.LOOKUP_KEY, Contacts.DISPLAY_NAME_PRIMARY),
                    null,
                    null,
                    "${Contacts.SORT_KEY_PRIMARY} ASC",
                )?.use { c ->
                    val idCol = c.getColumnIndexOrThrow(Contacts._ID)
                    val keyCol = c.getColumnIndexOrThrow(Contacts.LOOKUP_KEY)
                    val nameCol = c.getColumnIndexOrThrow(Contacts.DISPLAY_NAME_PRIMARY)
                    while (out.size < limit && c.moveToNext()) {
                        ensureActive()
                        out += SearchItem.Contact(
                            id = c.getLong(idCol),
                            lookupKey = c.getString(keyCol) ?: continue,
                            name = c.getString(nameCol) ?: continue,
                        )
                    }
                }
            } catch (_: SecurityException) {
                // Permission revoked mid-query.
            }
            out
        }
}
