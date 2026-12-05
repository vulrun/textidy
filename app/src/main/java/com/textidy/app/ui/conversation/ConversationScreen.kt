package com.textidy.app.ui.conversation

import com.textidy.app.ui.theme.LocalHour24
import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.textidy.app.classify.OtpExtractor
import com.textidy.app.data.model.SmsMessage
import com.textidy.app.ui.components.ActionSheet
import com.textidy.app.ui.components.Avatar
import com.textidy.app.ui.components.ConfirmDialog
import com.textidy.app.ui.components.EmptyState
import com.textidy.app.ui.components.LinkifiedText
import com.textidy.app.ui.components.MessageComposer
import com.textidy.app.ui.components.NoticeStrip
import com.textidy.app.ui.components.OtpChip
import com.textidy.app.ui.components.SheetAction
import com.textidy.app.ui.components.textidyBarColors
import com.textidy.app.ui.theme.MessageTextStyle
import com.textidy.app.ui.theme.Spacing
import com.textidy.app.ui.theme.TextidyTheme
import com.textidy.app.ui.util.ClipboardHelper
import com.textidy.app.ui.util.TimeFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private sealed interface ChatRow {
    val key: Any
}

private data class DayRow(val label: String, override val key: Any) : ChatRow

/**
 * [joinPrev]/[joinNext]: the neighbouring message is on the same side within a few minutes, so
 * the bubbles are drawn as one group (tighter spacing, flatter inner corners, one timestamp).
 */
private data class MessageRow(val message: SmsMessage, val joinPrev: Boolean, val joinNext: Boolean) : ChatRow {
    override val key: Any get() = message.id
}

/** Messages closer together than this are grouped. */
private const val GROUP_WINDOW_MS = 3 * 60 * 1000L

private fun groups(a: SmsMessage, b: SmsMessage): Boolean =
    a.isIncoming == b.isIncoming &&
        kotlin.math.abs(b.date - a.date) < GROUP_WINDOW_MS &&
        TimeFormat.localDate(a.date) == TimeFormat.localDate(b.date)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationScreen(
    conversationKey: String,
    initialAddress: String?,
    readOnly: Boolean,
    onSetDefault: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val app = context.applicationContext as Application
    val vm: ConversationViewModel = viewModel(
        factory = viewModelFactory { initializer { ConversationViewModel(app, conversationKey, initialAddress) } },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    var draft by rememberSaveable { mutableStateOf("") }
    var selected by remember { mutableStateOf<SmsMessage?>(null) }
    var reminderFor by remember { mutableStateOf<SmsMessage?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val rows = remember(state.messages) {
        val messages = state.messages
        val out = ArrayList<ChatRow>(messages.size + 8)
        var lastDay: LocalDate? = null
        messages.forEachIndexed { i, m ->
            val day = TimeFormat.localDate(m.date)
            if (day != lastDay) {
                out += DayRow(TimeFormat.dayHeader(m.date), "day-$day")
                lastDay = day
            }
            val prev = messages.getOrNull(i - 1)
            val next = messages.getOrNull(i + 1)
            out += MessageRow(
                message = m,
                joinPrev = prev != null && groups(prev, m),
                joinNext = next != null && groups(m, next),
            )
        }
        out.asReversed()
    }

    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) listState.animateScrollToItem(0)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = textidyBarColors(),
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!state.loading) {
                            Avatar(state.title, state.isBusiness, conversationKey, size = 38.dp)
                            Spacer(Modifier.width(Spacing.m))
                        }
                        Column {
                            Text(
                                state.title,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val subtitle = when {
                                state.loading -> null
                                state.address.isNotBlank() && state.address != state.title -> state.address
                                state.isBusiness -> "Business"
                                else -> null
                            }
                            if (subtitle != null) {
                                Text(
                                    subtitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                },
                actions = {
                    if (state.canReply) {
                        IconButton(onClick = {
                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", state.address, null)))
                        }) { Icon(Icons.Outlined.Call, "Call") }
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }) { Icon(Icons.Outlined.MoreVert, "More options") }
                        DropdownMenu(
                            expanded = menuOpen,
                            onDismissRequest = { menuOpen = false },
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            DropdownMenuItem(
                                text = { Text(if (state.blocked) "Unblock" else "Block") },
                                leadingIcon = { Icon(Icons.Outlined.Block, null) },
                                onClick = { menuOpen = false; vm.toggleBlock() },
                            )
                            if (!readOnly) {
                                DropdownMenuItem(
                                    text = { Text("Delete conversation", color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = MaterialTheme.colorScheme.error) },
                                    onClick = { menuOpen = false; confirmDelete = true },
                                )
                            }
                        }
                    }
                },
            )
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.background) {
                Column(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))) {
                    HorizontalDivider(color = TextidyTheme.colors.hairline)
                    when {
                        readOnly -> NoticeStrip(
                            Icons.Outlined.Lock,
                            "Set Textidy as default to reply",
                            Modifier.padding(Spacing.m),
                            actionLabel = "Set default",
                            onAction = onSetDefault,
                        )
                        !(state.canReply || state.loading) -> NoticeStrip(
                            Icons.Outlined.Block,
                            "This sender doesn't accept replies",
                            Modifier.padding(Spacing.m),
                        )
                        else -> MessageComposer(
                            value = draft,
                            onValueChange = { draft = it },
                            onSend = {
                                vm.send(draft)
                                draft = ""
                            },
                            placeholder = "Text message",
                        )
                    }
                }
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (state.blocked) {
                NoticeStrip(
                    Icons.Outlined.Block,
                    "You blocked this sender. New messages stay silent.",
                    Modifier.padding(horizontal = Spacing.screen, vertical = Spacing.s),
                    actionLabel = "Unblock",
                    onAction = { vm.toggleBlock() },
                )
            }
            when {
                state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(strokeWidth = 3.dp)
                }
                state.messages.isEmpty() -> EmptyState(
                    Icons.Outlined.Forum,
                    "No messages yet",
                    if (state.canReply && !readOnly) "Say hello below." else null,
                )
                else -> LazyColumn(
                    state = listState,
                    reverseLayout = true,
                    contentPadding = PaddingValues(horizontal = Spacing.m, vertical = Spacing.s),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(rows, key = { it.key }) { row ->
                        when (row) {
                            is DayRow -> DayHeader(row.label)
                            is MessageRow -> MessageBubble(
                                row = row,
                                starred = row.message.id in state.starredIds,
                                onLongClick = { selected = row.message },
                                onCopyOtp = { ClipboardHelper.copy(context, "OTP", it, sensitive = true) },
                                onRetry = if (!readOnly && row.message.isFailed) ({ vm.retry(row.message) }) else null,
                            )
                        }
                    }
                }
            }
        }
    }

    selected?.let { message ->
        val starred = message.id in state.starredIds
        ActionSheet(
            onDismiss = { selected = null },
            header = {
                Text(
                    if (message.isIncoming) state.title else "You",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(Spacing.xs))
                Text(
                    message.body.replace(Regex("\\s+"), " "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            },
        ) {
            SheetAction(Icons.Outlined.ContentCopy, "Copy text") {
                ClipboardHelper.copy(context, "Message", message.body)
                selected = null
            }
            SheetAction(if (starred) Icons.Filled.Star else Icons.Outlined.StarOutline, if (starred) "Unstar" else "Star") {
                vm.toggleStar(message)
                selected = null
            }
            SheetAction(Icons.Outlined.Event, "Remind me") {
                reminderFor = message
                selected = null
            }
            SheetAction(Icons.Outlined.Share, "Share") {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, message.body)
                context.startActivity(Intent.createChooser(send, null))
                selected = null
            }
            if (!readOnly) {
                SheetAction(Icons.Outlined.Delete, "Delete", destructive = true) {
                    vm.delete(message)
                    selected = null
                }
            }
        }
    }

    reminderFor?.let { message ->
        val todayUtc = LocalDate.now().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = todayUtc + 24 * 60 * 60 * 1000L,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= todayUtc
            },
        )
        DatePickerDialog(
            onDismissRequest = { reminderFor = null },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        vm.addReminder(message, Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    reminderFor = null
                }) { Text("Set reminder") }
            },
            dismissButton = { TextButton(onClick = { reminderFor = null }) { Text("Cancel") } },
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = "Delete conversation?",
            text = "All messages with ${state.title} will be permanently deleted.",
            confirmLabel = "Delete",
            icon = Icons.Outlined.Delete,
            onConfirm = {
                confirmDelete = false
                vm.deleteConversation(onBack)
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun DayHeader(label: String) {
    Box(Modifier.fillMaxWidth().padding(top = Spacing.l, bottom = Spacing.s), contentAlignment = Alignment.Center) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = CircleShape) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.m, vertical = Spacing.xs),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    row: MessageRow,
    starred: Boolean,
    onLongClick: () -> Unit,
    onCopyOtp: (String) -> Unit,
    onRetry: (() -> Unit)?,
) {
    val message = row.message
    val incoming = message.isIncoming
    val colors = TextidyTheme.colors
    val scheme = MaterialTheme.colorScheme
    val otp = remember(message.id, message.body) { if (incoming) OtpExtractor.extract(message.body) else null }
    val bubble = if (incoming) colors.bubbleIncoming else colors.bubbleOutgoing
    val onBubble = if (incoming) colors.onBubbleIncoming else colors.onBubbleOutgoing
    val big = 20.dp
    val small = 6.dp
    val shape = if (incoming) {
        RoundedCornerShape(
            topStart = if (row.joinPrev) small else big,
            bottomStart = if (row.joinNext) small else big,
            topEnd = big,
            bottomEnd = big,
        )
    } else {
        RoundedCornerShape(
            topEnd = if (row.joinPrev) small else big,
            bottomEnd = if (row.joinNext) small else big,
            topStart = big,
            bottomStart = big,
        )
    }
    val maxWidth = (LocalConfiguration.current.screenWidthDp * 0.8f).dp
    val showMeta = !row.joinNext || starred || message.isFailed || message.isSending

    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = if (row.joinPrev) 2.dp else Spacing.s),
        horizontalAlignment = if (incoming) Alignment.Start else Alignment.End,
    ) {
        Surface(
            color = if (message.isFailed) scheme.errorContainer else bubble,
            contentColor = onBubble,
            shape = shape,
            modifier = Modifier.widthIn(max = maxWidth).combinedClickable(onClick = {}, onLongClick = onLongClick),
        ) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                LinkifiedText(
                    message.body,
                    style = MessageTextStyle,
                    color = if (message.isFailed) scheme.onErrorContainer else onBubble,
                    linkColor = if (incoming) scheme.primary else onBubble,
                )
                if (otp != null) {
                    Spacer(Modifier.height(10.dp))
                    OtpChip(
                        otp,
                        onCopy = { onCopyOtp(otp) },
                        large = true,
                        container = scheme.surfaceContainerLowest,
                        content = scheme.primary,
                    )
                }
            }
        }
        if (showMeta) {
            Row(
                Modifier.padding(horizontal = Spacing.xs, vertical = Spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                if (starred) {
                    Icon(Icons.Filled.Star, "Starred", Modifier.size(13.dp), tint = colors.star)
                }
                if (message.isFailed) {
                    Icon(Icons.Outlined.ErrorOutline, null, Modifier.size(13.dp), tint = scheme.error)
                }
                Text(
                    statusLine(message, LocalHour24.current),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (message.isFailed) scheme.error else scheme.onSurfaceVariant,
                )
                if (onRetry != null) {
                    Row(
                        Modifier.clip(CircleShape).clickable(onClick = onRetry).padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Replay, null, Modifier.size(13.dp), tint = scheme.primary)
                        Spacer(Modifier.width(2.dp))
                        Text("Retry", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = scheme.primary)
                    }
                }
            }
        }
    }
}

private fun statusLine(m: SmsMessage, hour24: Boolean): String {
    val time = TimeFormat.time(m.date, hour24)
    return when {
        m.isFailed -> "Not sent · $time"
        m.isSending -> "Sending…"
        m.isDelivered -> "Delivered · $time"
        else -> time
    }
}
