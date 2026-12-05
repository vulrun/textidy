package com.textidy.app.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import com.textidy.app.MainActivity
import com.textidy.app.R
import com.textidy.app.classify.Payment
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

    /**
     * Shows a received message. An OTP or a payment gets a card with the code or amount in large
     * type and its buttons in the card ([otpCard], [paymentCard]); anything else is a conversation.
     * [messageId] is the stored SMS, for the OTP card's Delete button; -1 when it couldn't be stored.
     * [hideOnLockScreen] keeps the notification off a secured lock screen until the phone is unlocked.
     */
    suspend fun showMessage(
        key: String,
        address: String,
        body: String,
        channel: String,
        otp: String?,
        threadId: Long,
        messageId: Long = -1,
        payment: Payment? = null,
        hideOnLockScreen: Boolean = false,
    ) {
        if (!canNotify()) return
        val name = contacts.nameFor(address) ?: SenderInfo.displayName(address)
        val id = notificationId(key)

        val builder = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_message)
            .setColor(ContextCompat.getColor(context, R.color.brand))
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            // SECRET: not shown on a secured lock screen at all. PRIVATE: the phone's own lock
            // screen setting decides whether the content is shown.
            .setVisibility(if (hideOnLockScreen) NotificationCompat.VISIBILITY_SECRET else NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setContentIntent(openConversation(key, id))

        if (otp != null) {
            otpCard(builder, key, id, name, body, otp, messageId)
        } else if (payment != null) {
            paymentCard(builder, key, id, name, body, payment)
        } else {
            builder.addAction(0, "Mark as read", action(ACTION_MARK_READ, key, id))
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

    /** OTP card: the code, who sent it, Copy and Delete (Mark read if the message can't be deleted). */
    private fun otpCard(
        builder: NotificationCompat.Builder,
        key: String,
        id: Int,
        name: String,
        body: String,
        otp: String,
        messageId: Long,
    ) {
        val copy = action(ACTION_COPY_OTP, key, id) { putExtra(EXTRA_OTP, otp) }
        val delete = if (messageId > 0) action(ACTION_DELETE_MESSAGE, key, id) { putExtra(EXTRA_MESSAGE_ID, messageId) } else null
        val markRead = action(ACTION_MARK_READ, key, id)
        val subtitle = "OTP from $name"
        fun card(expanded: Boolean) = cardView(R.id.headline, otp, subtitle, body.takeIf { expanded }).apply {
            button(R.id.copy, "Copy", copy)
            if (delete != null) button(R.id.delete, "Delete", delete)
            else button(R.id.mark_read, "Read", markRead)
        }
        builder
            // Text for the lock screen, watches and accessibility; the card replaces it on the phone.
            .setContentTitle("$otp · $name")
            .setContentText(body)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(card(expanded = false))
            .setCustomBigContentView(card(expanded = true))
            .setTimeoutAfter(OTP_NOTIFICATION_TIMEOUT_MS)
            .extend(
                NotificationCompat.WearableExtender()
                    .addAction(NotificationCompat.Action(0, "Copy $otp", copy))
                    .addAction(NotificationCompat.Action(0, if (delete != null) "Delete" else "Mark as read", delete ?: markRead)),
            )
    }

    /** Payment card: the amount in red (debit) or green (credit), the account and sender, Mark read. */
    private fun paymentCard(
        builder: NotificationCompat.Builder,
        key: String,
        id: Int,
        name: String,
        body: String,
        payment: Payment,
    ) {
        val markRead = action(ACTION_MARK_READ, key, id)
        val debit = payment.direction == Payment.Direction.DEBIT
        val account = payment.account?.let { "••$it" }
        val subtitle = when {
            debit && account != null -> "Debited from $account · $name"
            debit -> "Debited · $name"
            account != null -> "Credited to $account · $name"
            else -> "Credited · $name"
        }
        val headline = if (debit) R.id.headline_debit else R.id.headline_credit
        fun card(expanded: Boolean) = cardView(headline, payment.formattedAmount, subtitle, body.takeIf { expanded }).apply {
            button(R.id.mark_read, "Mark read", markRead)
        }
        builder
            .setContentTitle("${payment.formattedAmount} ${if (debit) "debited" else "credited"} · $name")
            .setContentText(body)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(card(expanded = false))
            .setCustomBigContentView(card(expanded = true))
            .extend(NotificationCompat.WearableExtender().addAction(NotificationCompat.Action(0, "Mark as read", markRead)))
    }

    /** The card layout with one headline shown; [body] (the full message) only in the expanded card. */
    private fun cardView(headlineId: Int, headline: String, subtitle: String, body: String?) =
        RemoteViews(context.packageName, R.layout.notification_card).apply {
            if (headlineId != R.id.headline) setViewVisibility(R.id.headline, View.GONE)
            setViewVisibility(headlineId, View.VISIBLE)
            setTextViewText(headlineId, headline)
            setTextViewText(R.id.subtitle, subtitle)
            if (body != null) {
                setViewVisibility(R.id.body, View.VISIBLE)
                setTextViewText(R.id.body, body)
            }
        }

    private fun RemoteViews.button(id: Int, label: String, intent: PendingIntent) {
        setViewVisibility(id, View.VISIBLE)
        setTextViewText(id, label)
        setOnClickPendingIntent(id, intent)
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
        const val ACTION_DELETE_MESSAGE = "com.textidy.app.DELETE_MESSAGE"
        const val ACTION_REPLY = "com.textidy.app.REPLY"
        const val ACTION_REMINDER_DONE = "com.textidy.app.REMINDER_DONE"

        const val EXTRA_CONVERSATION_KEY = "conversation_key"
        const val EXTRA_ADDRESS = "address"
        const val EXTRA_OTP = "otp"
        const val EXTRA_MESSAGE_ID = "message_id"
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
