package com.textidy.app.ui.inbox

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.textidy.app.BuildConfig
import com.textidy.app.appContainer
import com.textidy.app.data.StartTab
import com.textidy.app.data.db.BlockedSender
import com.textidy.app.data.db.SenderOverride
import com.textidy.app.data.model.Category
import com.textidy.app.data.model.Conversation
import com.textidy.app.ui.util.TimeFormat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class InboxState(
    val loading: Boolean = true,
    val conversations: Map<Category, List<Conversation>> = emptyMap(),
    val unread: Map<Category, Int> = emptyMap(),
    val upcomingReminders: Int = 0,
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class InboxViewModel(app: Application) : AndroidViewModel(app) {
    private val c = app.appContainer
    private val refresh = MutableStateFlow(0)

    val state: StateFlow<InboxState> = combine(
        c.smsRepository.changes().debounce(200),
        c.database.metaDao().observeOverrides(),
        c.database.metaDao().observeBlocked(),
        refresh,
    ) { _, overrides, blocked, _ -> overrides to blocked }
        .mapLatest { (overrides, blocked) ->
            val overrideMap = overrides.mapNotNull { o ->
                runCatching { o.senderKey to Category.valueOf(o.category) }.getOrNull()
            }.toMap()
            val blockedKeys = blocked.map { it.senderKey }.toSet()
            val grouped = c.smsRepository.loadConversations(overrideMap)
                .filter { it.key !in blockedKeys }
                .groupBy { it.category }
            grouped to grouped.mapValues { (_, list) -> list.count { it.unreadCount > 0 } }
        }
        .combine(c.database.reminderDao().observeUpcomingCount(TimeFormat.startOfToday())) { (grouped, unread), reminders ->
            InboxState(loading = false, conversations = grouped, unread = unread, upcomingReminders = reminders)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InboxState())

    /** A newer version is on GitHub (only known when Check for updates is on): ⋮ shows a dot. */
    val updateAvailable: StateFlow<Boolean> = c.settings.settings
        .map { it.updateAvailable(BuildConfig.VERSION_NAME) }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun refresh() {
        refresh.value++
    }

    /** The tab to open on, from Settings. "Latest message" waits for the inbox to load. */
    suspend fun startCategory(): Category = when (c.settings.current().startTab) {
        StartTab.PERSONAL -> Category.PERSONAL
        StartTab.TRANSACTIONS -> Category.TRANSACTIONS
        StartTab.PROMOTIONS -> Category.PROMOTIONS
        StartTab.LATEST -> {
            val all = state.first { !it.loading }.conversations.values.flatten()
            // Prefer the newest message you received over one you just sent.
            all.filter { !it.lastMessageOutgoing }.ifEmpty { all }
                .maxByOrNull { it.date }?.category ?: Category.PERSONAL
        }
    }

    fun markRead(conversation: Conversation) = viewModelScope.launch {
        c.smsRepository.markRead(conversation.threadIds)
        c.notifier.cancelConversation(conversation.key)
    }

    /** Marks every unread conversation in [category] as read, or in every tab when it is null. */
    fun markAllRead(category: Category? = null) = viewModelScope.launch {
        val unread = (if (category == null) state.value.conversations.values.flatten() else state.value.conversations[category].orEmpty())
            .filter { it.unreadCount > 0 }
        c.smsRepository.markRead(unread.flatMap { it.threadIds })
        unread.forEach { c.notifier.cancelConversation(it.key) }
    }

    fun moveTo(conversation: Conversation, category: Category) = viewModelScope.launch {
        c.database.metaDao().upsertOverride(SenderOverride(conversation.key, category.name))
    }

    fun block(conversation: Conversation) = viewModelScope.launch {
        c.database.metaDao().block(BlockedSender(conversation.key, conversation.address, System.currentTimeMillis()))
        c.smsRepository.markRead(conversation.threadIds)
        c.notifier.cancelConversation(conversation.key)
    }

    fun delete(conversation: Conversation) = viewModelScope.launch {
        c.smsRepository.deleteThreads(conversation.threadIds)
        c.notifier.cancelConversation(conversation.key)
    }
}
