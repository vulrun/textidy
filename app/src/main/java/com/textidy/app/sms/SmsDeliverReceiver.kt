package com.textidy.app.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.textidy.app.appContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Receives new SMS while we are the default SMS app. As the default app we are responsible
 * for writing the message to the system provider.
 */
class SmsDeliverReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_DELIVER_ACTION) return
        val parts = Telephony.Sms.Intents.getMessagesFromIntent(intent)?.filterNotNull().orEmpty()
        if (parts.isEmpty()) return

        val subId = intent.getIntExtra(
            "android.telephony.extra.SUBSCRIPTION_INDEX",
            intent.getIntExtra("subscription", -1),
        )
        // Long messages arrive split into parts; join them per sender.
        val bySender = parts.groupBy { it.displayOriginatingAddress ?: it.originatingAddress.orEmpty() }

        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val processor = context.appContainer.incoming
                for ((address, messageParts) in bySender) {
                    val body = messageParts.joinToString("") { it.displayMessageBody ?: it.messageBody.orEmpty() }
                    processor.process(address, body, messageParts.first().timestampMillis, subId)
                }
            } finally {
                pending.finish()
            }
        }
    }
}
