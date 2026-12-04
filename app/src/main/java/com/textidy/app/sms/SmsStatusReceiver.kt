package com.textidy.app.sms

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.telephony.SmsMessage
import com.textidy.app.appContainer
import com.textidy.app.data.model.SmsStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Receives "sent" and "delivered" callbacks for messages we sent. */
class SmsStatusReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val uri = intent.getStringExtra(EXTRA_URI)?.let(Uri::parse) ?: return
        val part = intent.getIntExtra(EXTRA_PART, 0)
        val total = intent.getIntExtra(EXTRA_TOTAL, 1)
        val result = resultCode
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val container = context.appContainer
                when (intent.action) {
                    ACTION_SENT ->
                        if (result == Activity.RESULT_OK) {
                            if (part == total - 1) container.smsRepository.markSent(uri)
                        } else {
                            container.smsRepository.markFailed(uri)
                            container.notifier.showSendFailed()
                        }
                    ACTION_DELIVERED -> container.smsRepository.markDelivery(uri, deliveryStatus(intent))
                }
            } finally {
                pending.finish()
            }
        }
    }

    private fun deliveryStatus(intent: Intent): Int {
        val pdu = intent.getByteArrayExtra("pdu") ?: return SmsStatus.COMPLETE
        val format = intent.getStringExtra("format")
        val raw = runCatching { SmsMessage.createFromPdu(pdu, format)?.status }.getOrNull() ?: return SmsStatus.COMPLETE
        return if (format == "3gpp2") {
            // CDMA: the error class sits in bits 24-25 (0 = none, 2 = temporary, 3 = permanent).
            when ((raw shr 24) and 0x03) {
                0 -> SmsStatus.COMPLETE
                2 -> SmsStatus.PENDING
                else -> SmsStatus.FAILED
            }
        } else {
            // GSM TP-Status: 0x00-0x1F done, 0x20-0x3F still trying, 0x40+ failed.
            when {
                raw < 0x20 -> SmsStatus.COMPLETE
                raw < 0x40 -> SmsStatus.PENDING
                else -> SmsStatus.FAILED
            }
        }
    }

    companion object {
        const val ACTION_SENT = "com.textidy.app.SMS_SENT"
        const val ACTION_DELIVERED = "com.textidy.app.SMS_DELIVERED"
        const val EXTRA_URI = "uri"
        const val EXTRA_PART = "part"
        const val EXTRA_TOTAL = "total"
    }
}
