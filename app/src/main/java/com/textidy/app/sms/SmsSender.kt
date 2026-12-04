package com.textidy.app.sms

import android.app.PendingIntent
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.telephony.SmsManager
import android.util.Log
import com.textidy.app.data.SettingsRepository
import com.textidy.app.data.SmsRepository

class SmsSender(
    private val context: Context,
    private val repo: SmsRepository,
    private val settings: SettingsRepository,
) {
    /**
     * Stores the message in the outbox, hands it to the radio and lets [SmsStatusReceiver]
     * move it to Sent / Failed. Returns false if it could not even be queued.
     */
    suspend fun send(address: String, body: String): Boolean {
        val text = body.trim()
        val to = address.trim()
        if (text.isEmpty() || to.isEmpty()) return false

        val uri = repo.insertOutgoing(to, text) ?: return false
        val id = ContentUris.parseId(uri)
        return try {
            val manager = smsManager()
            val parts = manager.divideMessage(text)
            val wantDelivery = settings.current().deliveryReports
            val sent = ArrayList<PendingIntent>(parts.size)
            val delivered = ArrayList<PendingIntent>(parts.size)
            for (i in parts.indices) {
                sent += statusIntent(SmsStatusReceiver.ACTION_SENT, uri, id, i, parts.size, mutable = false)
                if (wantDelivery) {
                    delivered += statusIntent(SmsStatusReceiver.ACTION_DELIVERED, uri, id, i, parts.size, mutable = true)
                }
            }
            if (parts.size > 1) {
                manager.sendMultipartTextMessage(to, null, parts, sent, if (wantDelivery) delivered else null)
            } else {
                manager.sendTextMessage(to, null, text, sent[0], delivered.firstOrNull())
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Sending failed", e)
            repo.markFailed(uri)
            false
        }
    }

    private fun smsManager(): SmsManager =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(SmsManager::class.java)
        } else {
            @Suppress("DEPRECATION")
            SmsManager.getDefault()
        }

    private fun statusIntent(
        action: String,
        uri: Uri,
        id: Long,
        part: Int,
        total: Int,
        mutable: Boolean,
    ): PendingIntent {
        val intent = Intent(context, SmsStatusReceiver::class.java).apply {
            this.action = action
            // A unique data URI keeps one PendingIntent per message part.
            data = Uri.parse("textidy://status/$id/$part")
            putExtra(SmsStatusReceiver.EXTRA_URI, uri.toString())
            putExtra(SmsStatusReceiver.EXTRA_PART, part)
            putExtra(SmsStatusReceiver.EXTRA_TOTAL, total)
        }
        // Delivery reports arrive as a PDU extra filled in by the system, so that intent must be mutable.
        val mutability = when {
            !mutable -> PendingIntent.FLAG_IMMUTABLE
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> PendingIntent.FLAG_MUTABLE
            else -> 0
        }
        return PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or mutability)
    }

    companion object {
        private const val TAG = "SmsSender"
    }
}
