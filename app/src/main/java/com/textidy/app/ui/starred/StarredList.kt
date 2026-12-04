package com.textidy.app.ui.starred

import com.textidy.app.ui.theme.LocalHour24
import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.textidy.app.appContainer
import com.textidy.app.classify.SenderInfo
import com.textidy.app.data.db.StarredMessage
import com.textidy.app.ui.components.Avatar
import com.textidy.app.ui.components.EmptyState
import com.textidy.app.ui.theme.TextidyTheme
import com.textidy.app.ui.theme.Spacing
import com.textidy.app.ui.util.TimeFormat
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class StarredViewModel(app: Application) : AndroidViewModel(app) {
    private val c = app.appContainer

    val starred: StateFlow<List<StarredMessage>?> = c.database.metaDao().observeStarred()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun titleFor(address: String): String = c.contacts.nameFor(address) ?: SenderInfo.displayName(address)

    fun unstar(id: Long) = viewModelScope.launch { c.database.metaDao().unstar(id) }
}

/**
 * Starred messages, shown as the Starred tab of the inbox. Tapping a card opens its conversation.
 */
@Composable
fun StarredList(
    onOpenConversation: (String) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(top = Spacing.xs, bottom = Spacing.xxl),
    vm: StarredViewModel = viewModel(),
) {
    val starred by vm.starred.collectAsStateWithLifecycle()
    val list = starred.orEmpty()
    when {
        starred == null -> Unit
        list.isEmpty() -> EmptyState(
            Icons.Outlined.StarOutline,
            "No starred messages",
            "Long-press a message and choose Star to keep it handy.",
            modifier,
        )
        else -> LazyColumn(modifier.fillMaxSize(), contentPadding = contentPadding) {
            items(list, key = { it.messageId }) { m ->
                StarredCard(
                    m,
                    title = vm.titleFor(m.address),
                    onOpen = { onOpenConversation(m.conversationKey) },
                    onUnstar = { vm.unstar(m.messageId) },
                )
            }
        }
    }
}

@Composable
private fun StarredCard(m: StarredMessage, title: String, onOpen: () -> Unit, onUnstar: () -> Unit) {
    Surface(
        onClick = onOpen,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.screen, vertical = Spacing.xs),
    ) {
        Column(Modifier.padding(start = Spacing.l, end = Spacing.xs, top = Spacing.m, bottom = Spacing.l)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(title, SenderInfo.isBusiness(m.address), m.conversationKey, size = 32.dp)
                Spacer(Modifier.width(Spacing.m))
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        TimeFormat.short(m.date, LocalHour24.current),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onUnstar) {
                    Icon(Icons.Filled.Star, "Unstar", tint = TextidyTheme.colors.star)
                }
            }
            Spacer(Modifier.height(Spacing.s))
            Text(
                m.body,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 6,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = Spacing.m),
            )
        }
    }
}
