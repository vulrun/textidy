package com.textidy.app.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import com.textidy.app.MainActivity
import com.textidy.app.R
import com.textidy.app.classify.SenderInfo
import com.textidy.app.data.ContactResolver
import com.textidy.app.data.SmsRepository
import com.textidy.app.data.db.ReminderEntity
import com.textidy.app.ui.util.TimeFormat

class Notifier(
    private val context: Context,
    private val contacts: ContactResolver,
    private val repo: SmsRepository,
) {
    private val manager = NotificationManagerCompat.from(context)

    fun canNotify(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    suspend fun showMessage(
        key: String,
        address: String,
        body: String,
        channel: String,
        otp: String?,
        threadId: Long,
    ) {
        if (!canNotify()) return
        val name = contacts.nameFor(address) ?: SenderInfo.displayName(address)
        val id = notificationId(key)

        val builder = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_message)
            .setColor(ContextCompat.getColor(context, R.color.brand))
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setContentIntent(openConversation(key, id))
            .addAction(0, "Mark as read", action(ACTION_MARK_READ, key, id))

        if (otp != null) {
            builder
                .setContentTitle("$otp · $name")
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setTimeoutAfter(OTP_NOTIFICATION_TIMEOUT_MS)
                .addAction(
                    0,
                    "Copy $otp",
                    action(ACTION_COPY_OTP, key, id) { putExtra(EXTRA_OTP, otp) },
                )
        } else {
            val sender = Person.Builder().setName(name).setKey(key).build()
            val style = NotificationCompat.MessagingStyle(Person.Builder().setName("You").build())
            val unread = if (threadId > 0) repo.unreadMessages(listOf(threadId), 6) else emptyList()
            if (unread.isEmpty()) {
                style.addMessage(body, System.currentTimeMillis(), sender)
            } else {
                unread.forEach { style.addMessage(it.body, it.date, sender) }
            }
            builder.setStyle(style).setContentTitle(name).setContentText(body)
        }

        if (SenderInfo.canReply(address)) builder.addAction(replyAction(key, address, id))

        manager.notifySafely(id, builder)
    }

    fun cancelConversation(key: String) = manager.cancel(notificationId(key))

    fun showReminder(reminder: ReminderEntity) {
        if (!canNotify()) return
        val id = REMINDER_ID_BASE + reminder.id.toInt()
        val text = listOfNotNull(
            reminder.amount?.let { "₹$it" },
            TimeFormat.dueLabel(reminder.dueDate),
            reminder.sender.takeIf { it.isNotBlank() }?.let { "from $it" },
        ).joinToString(" · ")
        val open = reminder.conversationKey?.let { openConversation(it, id) } ?: openApp(id)
        val done = PendingIntent.getBroadcast(
            context,
            id,
            Intent(context, NotificationActionReceiver::class.java)
                .setAction(ACTION_REMINDER_DONE)
                .putExtra(EXTRA_REMINDER_ID, reminder.id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(context, CH_REMINDERS)
            .setSmallIcon(R.drawable.ic_stat_message)
            .setColor(ContextCompat.getColor(context, R.color.brand))
            .setContentTitle(reminder.title)
            .setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(open)
            .addAction(0, "Mark done", done)
        manager.notifySafely(id, builder)
    }

    fun cancelReminder(reminderId: Long) = manager.cancel(REMINDER_ID_BASE + reminderId.toInt())

    fun showUnsupportedMms() {
        if (!canNotify()) return
        val builder = NotificationCompat.Builder(context, CH_GENERAL)
            .setSmallIcon(R.drawable.ic_stat_message)
            .setContentTitle("Multimedia message received")
            .setContentText("MMS isn't supported yet. Ask the sender to resend as SMS.")
            .setAutoCancel(true)
            .setContentIntent(openApp(MMS_ID))
        manager.notifySafely(MMS_ID, builder)
    }

    fun showSendFailed() {
        if (!canNotify()) return
        val builder = NotificationCompat.Builder(context, CH_GENERAL)
            .setSmallIcon(R.drawable.ic_stat_message)
            .setContentTitle("Message not sent")
            .setContentText("Check your signal and SIM, then try again.")
            .setAutoCancel(true)
            .setContentIntent(openApp(SEND_FAILED_ID))
        manager.notifySafely(SEND_FAILED_ID, builder)
    }

    private fun NotificationManagerCompat.notifySafely(id: Int, builder: NotificationCompat.Builder) {
        try {
            notify(id, builder.build())
        } catch (e: SecurityException) {
            // Notification permission was revoked between the check and the call.
        }
    }

    private fun openConversation(key: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .putExtra(EXTRA_CONVERSATION_KEY, key)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun openApp(requestCode: Int): PendingIntent =
        PendingIntent.getActivity(
            context, requestCode,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun action(
        action: String,
        key: String,
        requestCode: Int,
        extras: Intent.() -> Unit = {},
    ): PendingIntent {
        val intent = Intent(context, NotificationActionReceiver::class.java)
            .setAction(action)
            .putExtra(EXTRA_CONVERSATION_KEY, key)
            .apply(extras)
        return PendingIntent.getBroadcast(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun replyAction(key: String, address: String, requestCode: Int): NotificationCompat.Action {
        val intent = Intent(context, NotificationActionReceiver::class.java)
            .setAction(ACTION_REPLY)
            .putExtra(EXTRA_CONVERSATION_KEY, key)
            .putExtra(EXTRA_ADDRESS, address)
        // RemoteInput fills in the typed text, so this PendingIntent has to be mutable.
        val mutable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
        val pending = PendingIntent.getBroadcast(
            context, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or mutable,
        )
        val input = RemoteInput.Builder(KEY_REPLY_TEXT).setLabel("Reply").build()
        return NotificationCompat.Action.Builder(R.drawable.ic_stat_message, "Reply", pending)
            .addRemoteInput(input)
            .setAllowGeneratedReplies(true)
            .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_REPLY)
            .setShowsUserInterface(false)
            .build()
    }

    companion object {
        const val CH_PERSONAL = "personal"
        const val CH_OTP = "otp"
        const val CH_TRANSACTIONS = "transactions"
        const val CH_PROMOTIONS = "promotions"
        const val CH_REMINDERS = "reminders"
        const val CH_GENERAL = "general"

        const val ACTION_MARK_READ = "com.textidy.app.MARK_READ"
        const val ACTION_COPY_OTP = "com.textidy.app.COPY_OTP"
        const val ACTION_REPLY = "com.textidy.app.REPLY"
        const val ACTION_REMINDER_DONE = "com.textidy.app.REMINDER_DONE"

        const val EXTRA_CONVERSATION_KEY = "conversation_key"
        const val EXTRA_ADDRESS = "address"
        const val EXTRA_OTP = "otp"
        const val EXTRA_REMINDER_ID = "reminder_id"
        const val KEY_REPLY_TEXT = "reply_text"

        private const val REMINDER_ID_BASE = 1_000_000
        private const val MMS_ID = 2
        private const val SEND_FAILED_ID = 3
        private const val OTP_NOTIFICATION_TIMEOUT_MS = 15 * 60 * 1000L

        fun notificationId(key: String): Int = key.hashCode() and 0x7FFFFFFF or 0x10

        fun createChannels(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            nm.createNotificationChannels(
                listOf(
                    NotificationChannel(CH_PERSONAL, "Personal messages", NotificationManager.IMPORTANCE_HIGH)
                        .apply { description = "Messages from people" },
                    NotificationChannel(CH_OTP, "One-time passwords", NotificationManager.IMPORTANCE_HIGH)
                        .apply { description = "Verification codes, with a copy button" },
                    NotificationChannel(CH_TRANSACTIONS, "Transactions", NotificationManager.IMPORTANCE_DEFAULT)
                        .apply { description = "Bank, bills, orders and travel updates" },
                    NotificationChannel(CH_PROMOTIONS, "Promotions", NotificationManager.IMPORTANCE_LOW)
                        .apply { description = "Offers and marketing (only if enabled in Settings)" },
                    NotificationChannel(CH_REMINDERS, "Reminders", NotificationManager.IMPORTANCE_HIGH)
                        .apply { description = "Bill due dates, journeys and appointments" },
                    NotificationChannel(CH_GENERAL, "General", NotificationManager.IMPORTANCE_DEFAULT)
                        .apply { description = "Sending problems and other notices" },
                ),
            )
        }
    }
}
