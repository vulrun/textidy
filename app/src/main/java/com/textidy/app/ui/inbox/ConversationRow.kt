package com.textidy.app.ui.inbox

import com.textidy.app.ui.theme.LocalHour24
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.textidy.app.data.model.Conversation
import com.textidy.app.ui.components.Avatar
import com.textidy.app.ui.components.CountBadge
import com.textidy.app.ui.components.OtpChip
import com.textidy.app.ui.theme.Spacing
import com.textidy.app.ui.util.TimeFormat

/** One conversation in a list: avatar, name, time, snippet, unread count and OTP shortcut. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ConversationRow(
    conversation: Conversation,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    onCopyOtp: (String) -> Unit,
) {
    val unread = conversation.unreadCount > 0
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = Spacing.screen, vertical = Spacing.m),
        verticalAlignment = Alignment.Top,
    ) {
        Avatar(conversation.title, conversation.isBusiness, conversation.key)
        Spacer(Modifier.width(Spacing.m))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    conversation.title,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (unread) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(Spacing.s))
                Text(
                    TimeFormat.short(conversation.date, LocalHour24.current),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (unread) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (unread) scheme.primary else scheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    buildSnippet(conversation),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (unread) scheme.onSurface else scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (unread) {
                    Spacer(Modifier.width(Spacing.m))
                    CountBadge(conversation.unreadCount, Modifier.padding(top = 1.dp))
                }
            }
            conversation.otp?.let { otp ->
                Spacer(Modifier.height(Spacing.s))
                OtpChip(otp, onCopy = { onCopyOtp(otp) })
            }
        }
    }
}

private fun buildSnippet(c: Conversation): String {
    val text = c.snippet.replace('\n', ' ')
    return if (c.lastMessageOutgoing) "You: $text" else text
}

