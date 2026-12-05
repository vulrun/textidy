package com.textidy.app.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput
import com.textidy.app.appContainer
import com.textidy.app.data.db.ReminderStatus
import com.textidy.app.ui.util.ClipboardHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class NotificationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val container = context.appContainer
        val key = intent.getStringExtra(Notifier.EXTRA_CONVERSATION_KEY)

        when (intent.action) {
            Notifier.ACTION_COPY_OTP -> {
                val otp = intent.getStringExtra(Notifier.EXTRA_OTP) ?: return
                ClipboardHelper.copy(context, "OTP", otp, sensitive = true)
                if (key != null) container.notifier.cancelConversation(key)
            }

            Notifier.ACTION_DELETE_MESSAGE -> runAsync {
                val id = intent.getLongExtra(Notifier.EXTRA_MESSAGE_ID, -1)
                if (key == null || id <= 0) return@runAsync
                container.smsRepository.deleteMessages(listOf(id))
                container.notifier.cancelConversation(key)
            }

            Notifier.ACTION_MARK_READ -> runAsync {
                if (key == null) return@runAsync
                container.smsRepository.markRead(container.smsRepository.resolveThreadIds(key))
                container.notifier.cancelConversation(key)
            }

            Notifier.ACTION_REPLY -> {
                val text = RemoteInput.getResultsFromIntent(intent)
                    ?.getCharSequence(Notifier.KEY_REPLY_TEXT)?.toString()
                val address = intent.getStringExtra(Notifier.EXTRA_ADDRESS)
                runAsync {
                    if (key == null || address == null || text.isNullOrBlank()) return@runAsync
                    container.sender.send(address, container.settings.current().signed(text))
                    container.smsRepository.markRead(container.smsRepository.resolveThreadIds(key))
                    container.notifier.cancelConversation(key)
                }
            }

            Notifier.ACTION_REMINDER_DONE -> runAsync {
                val id = intent.getLongExtra(Notifier.EXTRA_REMINDER_ID, -1)
                if (id < 0) return@runAsync
                container.database.reminderDao().setStatus(id, ReminderStatus.DONE)
                container.notifier.cancelReminder(id)
            }
        }
    }

    private fun runAsync(block: suspend () -> Unit) {
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                block()
            } finally {
                pending.finish()
            }
        }
    }
}
