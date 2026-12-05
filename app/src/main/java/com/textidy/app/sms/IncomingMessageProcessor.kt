package com.textidy.app.sms

import android.content.Context
import com.textidy.app.classify.MessageClassifier
import com.textidy.app.classify.OtpExtractor
import com.textidy.app.classify.PaymentExtractor
import com.textidy.app.classify.ReminderExtractor
import com.textidy.app.classify.SenderInfo
import com.textidy.app.data.ContactResolver
import com.textidy.app.data.SettingsRepository
import com.textidy.app.data.SmsRepository
import com.textidy.app.data.db.AppDatabase
import com.textidy.app.data.db.ReminderEntity
import com.textidy.app.data.model.Category
import com.textidy.app.data.model.MessageKind
import com.textidy.app.notify.Notifier
import com.textidy.app.work.ReminderScheduler
import java.time.LocalDate
import java.time.ZoneId

/** Everything that happens when an SMS arrives: store, classify, remind, notify. */
class IncomingMessageProcessor(
    private val context: Context,
    private val repo: SmsRepository,
    private val db: AppDatabase,
    private val settings: SettingsRepository,
    private val contacts: ContactResolver,
    private val notifier: Notifier,
) {
    suspend fun process(address: String, body: String, sentAt: Long, subId: Int) {
        val receivedAt = System.currentTimeMillis()
        val inserted = repo.insertIncoming(address, body, receivedAt, sentAt, subId)
        val messageId = inserted?.first ?: -1L
        val threadId = inserted?.second ?: -1L
        val key = SenderInfo.senderKey(address)
        val meta = db.metaDao()

        if (meta.isBlocked(key)) {
            if (messageId > 0) repo.markMessageRead(messageId)
            return
        }

        val prefs = settings.current()
        val kind = MessageClassifier.classify(address, body)
        val override = meta.override(key)?.let { runCatching { Category.valueOf(it.category) }.getOrNull() }
        val isContact = contacts.nameFor(address) != null

        if (prefs.smartReminders && kind == MessageKind.TRANSACTION) {
            createReminder(address, body, messageId, key)
        }

        val otp = if (kind == MessageKind.OTP) OtpExtractor.extract(body) else null
        val payment = if (kind == MessageKind.TRANSACTION) PaymentExtractor.extract(body) else null
        val channel = when {
            otp != null -> Notifier.CH_OTP
            isContact -> Notifier.CH_PERSONAL
            override == Category.PERSONAL -> Notifier.CH_PERSONAL
            override == Category.PROMOTIONS -> Notifier.CH_PROMOTIONS
            override == Category.TRANSACTIONS -> Notifier.CH_TRANSACTIONS
            kind == MessageKind.PROMOTION -> Notifier.CH_PROMOTIONS
            kind == MessageKind.TRANSACTION -> Notifier.CH_TRANSACTIONS
            else -> Notifier.CH_PERSONAL
        }
        if (channel == Notifier.CH_PROMOTIONS && !prefs.notifyPromotions) return

        // A payment from a sender the user treats as personal stays a normal conversation.
        val paymentCard = payment?.takeIf { channel == Notifier.CH_TRANSACTIONS }
        notifier.showMessage(
            key, address, body, channel, otp, threadId, messageId, paymentCard,
            hideOnLockScreen = prefs.hidesOnLockScreen(sensitive = otp != null || payment != null),
        )
    }

    private suspend fun createReminder(address: String, body: String, messageId: Long, key: String) {
        val candidate = ReminderExtractor.extract(body, LocalDate.now()) ?: return
        val due = candidate.dueDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val id = db.reminderDao().insert(
            ReminderEntity(
                messageId = messageId.takeIf { it > 0 },
                conversationKey = key,
                sender = SenderInfo.displayName(address),
                type = candidate.type.name,
                title = candidate.title,
                amount = candidate.amount,
                dueDate = due,
                createdAt = System.currentTimeMillis(),
            ),
        )
        if (id > 0) ReminderScheduler.schedule(context, id, candidate.dueDate)
    }
}
