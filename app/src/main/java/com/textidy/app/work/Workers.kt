package com.textidy.app.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.textidy.app.appContainer
import com.textidy.app.data.db.ReminderStatus
import com.textidy.app.sms.DefaultSmsHelper
import java.io.IOException
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

object ReminderScheduler {
    private const val KEY_ID = "reminder_id"

    /** Notifies at 10:00 the day before; if that has passed, at 09:00 on the day or right away. */
    fun schedule(context: Context, reminderId: Long, dueDate: LocalDate) {
        val zone = ZoneId.systemDefault()
        val now = ZonedDateTime.now(zone)
        if (dueDate.isBefore(now.toLocalDate())) return

        var at = dueDate.minusDays(1).atTime(10, 0).atZone(zone)
        if (at.isBefore(now)) at = dueDate.atTime(9, 0).atZone(zone)
        if (at.isBefore(now)) at = now.plusMinutes(1)

        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(Duration.between(now, at).toMillis().coerceAtLeast(0), TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(KEY_ID to reminderId))
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(workName(reminderId), ExistingWorkPolicy.REPLACE, request)
    }

    fun cancel(context: Context, reminderId: Long) {
        WorkManager.getInstance(context).cancelUniqueWork(workName(reminderId))
    }

    internal fun idFrom(params: WorkerParameters): Long = params.inputData.getLong(KEY_ID, -1)

    private fun workName(id: Long) = "reminder-$id"
}

class ReminderWorker(context: Context, private val params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val container = applicationContext.appContainer
        val reminder = container.database.reminderDao().get(ReminderScheduler.idFrom(params))
        if (reminder != null && reminder.status == ReminderStatus.PENDING) {
            container.notifier.showReminder(reminder)
        }
        return Result.success()
    }
}

/** Applies the message rules (old OTPs, promotions, blocked senders) every few hours. */
class CleanupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val container = applicationContext.appContainer
        val settings = container.settings.current()
        // Only the default SMS app may delete messages.
        if (settings.anyCleanupRule && DefaultSmsHelper.isDefault(applicationContext)) {
            container.runCleanupRules(settings)
        }
        return Result.success()
    }

    companion object {
        fun schedule(context: Context) {
            val manager = WorkManager.getInstance(context)
            // Replaces the OTP-only job of earlier versions.
            manager.cancelUniqueWork("otp-cleanup")
            val request = PeriodicWorkRequestBuilder<CleanupWorker>(6, TimeUnit.HOURS).build()
            manager.enqueueUniquePeriodicWork("message-cleanup", ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}

/** Saves a backup to the user's chosen backup location every few days. */
class AutoBackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        applicationContext.appContainer.backUpToLocation()
        Result.success()
    } catch (e: SecurityException) {
        // Access to the backup location was revoked; the Settings screen asks for a new one.
        Result.failure()
    } catch (e: Exception) {
        Result.retry()
    }

    companion object {
        private const val NAME = "auto-backup"

        /** [days] = 0 cancels automatic backups. */
        fun schedule(context: Context, days: Int) {
            val manager = WorkManager.getInstance(context)
            if (days <= 0) {
                manager.cancelUniqueWork(NAME)
                return
            }
            val request = PeriodicWorkRequestBuilder<AutoBackupWorker>(days.toLong(), TimeUnit.DAYS)
                .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).setRequiresStorageNotLow(true).build())
                .build()
            manager.enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
        }
    }
}

/** Asks GitHub once a day whether a newer Textidy is out, while Check for updates is on. */
class UpdateCheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val container = applicationContext.appContainer
        if (!container.settings.current().checkForUpdates) return Result.success()
        return try {
            container.settings.recordUpdateCheck(container.updates.latest(), System.currentTimeMillis())
            Result.success()
        } catch (e: IOException) {
            Result.retry()
        }
    }

    companion object {
        private const val NAME = "update-check"

        /**
         * Starts or stops the daily check. The first one runs a day from now: Settings checks
         * straight away when the switch is turned on.
         */
        fun schedule(context: Context, enabled: Boolean) {
            val manager = WorkManager.getInstance(context)
            if (!enabled) {
                manager.cancelUniqueWork(NAME)
                return
            }
            val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(1, TimeUnit.DAYS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            manager.enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
