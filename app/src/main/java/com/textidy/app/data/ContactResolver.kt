package com.textidy.app.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.textidy.app.classify.SenderInfo
import java.util.concurrent.ConcurrentHashMap

data class ContactSuggestion(val name: String, val number: String)

/** Looks up contact names for phone numbers, with a cache that clears when contacts change. */
class ContactResolver(private val context: Context) {

    // An empty string marks "looked up, no contact".
    private val cache = ConcurrentHashMap<String, String>()

    init {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) = clearCache()
        }
        runCatching {
            context.contentResolver.registerContentObserver(ContactsContract.Contacts.CONTENT_URI, true, observer)
        }
    }

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    fun clearCache() = cache.clear()

    fun nameFor(address: String): String? {
        if (address.isBlank() || SenderInfo.isBusiness(address) || !hasPermission()) return null
        cache[address]?.let { return it.ifEmpty { null } }
        val name = try {
            val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(address))
            context.contentResolver.query(uri, arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME), null, null, null)
                ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
        } catch (e: Exception) {
            null
        }
        cache[address] = name.orEmpty()
        return name
    }

    fun search(query: String, limit: Int = 20): List<ContactSuggestion> {
        if (query.isBlank() || !hasPermission()) return emptyList()
        val uri = Uri.withAppendedPath(ContactsContract.CommonDataKinds.Phone.CONTENT_FILTER_URI, Uri.encode(query))
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
        )
        val results = LinkedHashMap<String, ContactSuggestion>()
        try {
            context.contentResolver.query(uri, projection, null, null, null)?.use { c ->
                while (c.moveToNext() && results.size < limit) {
                    val name = c.getString(0) ?: continue
                    val number = c.getString(1) ?: continue
                    results.putIfAbsent(SenderInfo.senderKey(number), ContactSuggestion(name, number))
                }
            }
        } catch (e: Exception) {
            return emptyList()
        }
        return results.values.toList()
    }
}
