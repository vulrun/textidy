package com.textidy.app

import android.app.Application
import android.content.Context
import android.net.Uri
import com.textidy.app.data.AppSettings
import com.textidy.app.data.BackupManager
import com.textidy.app.data.ContactResolver
import com.textidy.app.data.SettingsRepository
import com.textidy.app.data.SmsRepository
import com.textidy.app.data.model.Category
import com.textidy.app.data.db.AppDatabase
import com.textidy.app.notify.Notifier
import com.textidy.app.sms.IncomingMessageProcessor
import com.textidy.app.sms.SmsSender
import com.textidy.app.update.UpdateChecker
import com.textidy.app.work.CleanupWorker

class TextidyApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        Notifier.createChannels(this)
        CleanupWorker.schedule(this)
    }
}

/** Hand-wired dependencies; small enough not to need a DI framework. */
class AppContainer(context: Context) {
    private val app = context.applicationContext

    val database: AppDatabase = AppDatabase.build(app)
    val settings = SettingsRepository(app)
    val contacts = ContactResolver(app)
    val smsRepository = SmsRepository(app, contacts)
    val notifier = Notifier(app, contacts, smsRepository)
    val sender = SmsSender(app, smsRepository, settings)
    val incoming = IncomingMessageProcessor(app, smsRepository, database, settings, contacts, notifier)
    val backup = BackupManager(app, database)
    val updates = UpdateChecker(app.getString(R.string.source_url))

    /**
     * Applies the message rules that are switched on in [s]: old OTPs from businesses, old
     * promotions and old messages from blocked senders. Starred messages are always kept.
     * Returns how many messages were deleted.
     */
    suspend fun runCleanupRules(s: AppSettings): Int {
        val keep = database.metaDao().starredIds().toSet()
        var deleted = 0
        if (s.otpAutoDelete) {
            deleted += smsRepository.deleteOldOtps(cutoff(s.otpRetentionDays), keep)
        }
        if (s.promoRetentionDays > 0) {
            val overrides = database.metaDao().overrides().mapNotNull { o ->
                runCatching { o.senderKey to Category.valueOf(o.category) }.getOrNull()
            }.toMap()
            val threads = smsRepository.loadConversations(overrides)
                // Never a person's messages, even if they were moved to Promotions by hand.
                .filter { it.category == Category.PROMOTIONS && it.isBusiness }
                .flatMap { it.threadIds }
            deleted += smsRepository.deleteReceivedBefore(threads, cutoff(s.promoRetentionDays), keep)
        }
        if (s.blockedRetentionDays > 0) {
            val threads = smsRepository.threadIdsFor(database.metaDao().blocked().map { it.senderKey }.toSet())
            deleted += smsRepository.deleteReceivedBefore(threads, cutoff(s.blockedRetentionDays), keep)
        }
        return deleted
    }

    /**
     * Writes the rolling backup file at the chosen backup location and records when it happened.
     * Returns null when no location has been chosen.
     */
    suspend fun backUpToLocation(onProgress: (Int) -> Unit = {}): BackupManager.Result? {
        val location = settings.current().backupLocation ?: return null
        val (result, bytes) = backup.exportToLocation(Uri.parse(location), onProgress)
        settings.recordBackup(System.currentTimeMillis(), result.messages, bytes)
        return result
    }

    private fun cutoff(days: Int) = System.currentTimeMillis() - days * 24L * 60 * 60 * 1000
}

val Context.appContainer: AppContainer
    get() = (applicationContext as TextidyApp).container
