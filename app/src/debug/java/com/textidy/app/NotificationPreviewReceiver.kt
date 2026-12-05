package com.textidy.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.textidy.app.classify.OtpExtractor
import com.textidy.app.classify.PaymentExtractor
import com.textidy.app.notify.Notifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Posts sample OTP and payment notifications in debug builds, to check the cards on a phone
 * without waiting for a real SMS:
 *
 *     adb shell am broadcast -n com.textidy.app.debug/com.textidy.app.NotificationPreviewReceiver --es kind otp
 *
 * kind is otp, debit or credit. The messages are made up and nothing is stored.
 */
class NotificationPreviewReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val (address, body, channel) = when (intent.getStringExtra("kind")) {
            "debit" -> Triple(
                "AX-EXBANK-T",
                "Rs.2,348.00 spent on Example Bank Card xx4417 at CORNER CAFE on 05-12-26. Avl bal Rs.12,652.00",
                Notifier.CH_TRANSACTIONS,
            )
            "credit" -> Triple(
                "AX-EXBANK-S",
                "Dear Customer, your A/c XX9012 has been credited with INR 25,000.00 on 05-12-26 by NEFT.",
                Notifier.CH_TRANSACTIONS,
            )
            else -> Triple(
                "JM-EXBANK-T",
                "079741 is your OTP for login to Example Bank. Valid for 5 minutes. Do not share it with anyone.",
                Notifier.CH_OTP,
            )
        }
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                context.appContainer.notifier.showMessage(
                    key = "preview-$address",
                    address = address,
                    body = body,
                    channel = channel,
                    otp = OtpExtractor.extract(body).takeIf { channel == Notifier.CH_OTP },
                    threadId = -1,
                    // No SMS has this id, so the preview's Delete button only dismisses it.
                    messageId = Long.MAX_VALUE,
                    payment = PaymentExtractor.extract(body).takeIf { channel == Notifier.CH_TRANSACTIONS },
                    // Every sample is an OTP or a payment, so the lock screen setting applies as to real ones.
                    hideOnLockScreen = context.appContainer.settings.current().hidesOnLockScreen(sensitive = true),
                )
            } finally {
                pending.finish()
            }
        }
    }
}
