package com.textidy.app.ui.conversation

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.textidy.app.appContainer
import com.textidy.app.classify.ReminderType
import com.textidy.app.classify.SenderInfo
import com.textidy.app.data.db.BlockedSender
import com.textidy.app.data.db.ReminderEntity
import com.textidy.app.data.db.StarredMessage
import com.textidy.app.data.model.SmsMessage
import com.textidy.app.ui.util.TimeFormat
import com.textidy.app.work.ReminderScheduler
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class ConversationState(
    val loading: Boolean = true,
    val title: String = "",
    val address: String = "",
    val isBusiness: Boolean = false,
    val canReply: Boolean = false,
    val messages: List<SmsMessage> = emptyList(),
    val starredIds: Set<Long> = emptySet(),
    val blocked: Boolean = false,
    val threadIds: List<Long> = emptyList(),
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class ConversationViewModel(
    app: Application,
    private val key: String,
    private val initialAddress: String?,
) : AndroidViewModel(app) {
    private val c = app.appContainer

    val state: StateFlow<ConversationState> = combine(
        c.smsRepository.changes().debounce(150),
        c.database.metaDao().observeStarredIds(),
        c.database.metaDao().observeIsBlocked(key),
    ) { _, starred, blocked -> starred.toSet() to blocked }
        .mapLatest { (starred, blocked) -> load(starred, blocked) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ConversationState())

    private suspend fun load(starred: Set<Long>, blocked: Boolean): ConversationState {
        val threadIds = c.smsRepository.resolveThreadIds(key)
        val messages = c.smsRepository.loadMessages(threadIds)
        val address = messages.lastOrNull { it.isIncoming }?.address
            ?: messages.lastOrNull()?.address
            ?: initialAddress
            ?: SenderInfo.addressFromKey(key)

        // Opening a conversation reads it.
        if (messages.any { it.isIncoming && !it.read }) c.smsRepository.markRead(threadIds)
        c.notifier.cancelConversation(key)

        return ConversationState(
            loading = false,
            title = c.contacts.nameFor(address) ?: SenderInfo.displayName(address),
            address = address,
            isBusiness = SenderInfo.isBusiness(address),
            canReply = SenderInfo.canReply(address),
            messages = messages,
            starredIds = starred,
            blocked = blocked,
            threadIds = threadIds,
        )
    }

    fun send(text: String) {
        val address = state.value.address
        if (address.isBlank() || text.isBlank()) return
        viewModelScope.launch { c.sender.send(address, c.settings.current().signed(text)) }
    }

    fun retry(message: SmsMessage) = viewModelScope.launch {
        c.smsRepository.deleteMessages(listOf(message.id))
        c.sender.send(message.address, message.body)
    }

    fun delete(message: SmsMessage) = viewModelScope.launch {
        c.smsRepository.deleteMessages(listOf(message.id))
        c.database.metaDao().unstar(message.id)
    }

    fun toggleStar(message: SmsMessage) = viewModelScope.launch {
        val dao = c.database.metaDao()
        if (message.id in state.value.starredIds) {
            dao.unstar(message.id)
        } else {
            dao.star(StarredMessage(message.id, key, message.address, message.body, message.date, System.currentTimeMillis()))
        }
    }

    fun addReminder(message: SmsMessage, date: LocalDate) = viewModelScope.launch {
        val title = message.body.replace('\n', ' ').let { if (it.length > 60) it.take(57) + "…" else it }
        val id = c.database.reminderDao().insert(
            ReminderEntity(
                messageId = null,
                conversationKey = key,
                sender = state.value.title,
                type = ReminderType.CUSTOM.name,
                title = title,
                amount = null,
                dueDate = TimeFormat.startOfDay(date),
                createdAt = System.currentTimeMillis(),
            ),
        )
        if (id > 0) ReminderScheduler.schedule(getApplication(), id, date)
    }

    fun toggleBlock() = viewModelScope.launch {
        val dao = c.database.metaDao()
        if (state.value.blocked) {
            dao.unblock(key)
        } else {
            dao.block(BlockedSender(key, state.value.address, System.currentTimeMillis()))
        }
    }

    fun deleteConversation(onDone: () -> Unit) = viewModelScope.launch {
        c.smsRepository.deleteThreads(state.value.threadIds)
        onDone()
    }
}
