package com.textidy.app.ui.blocked

import android.app.Application
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.textidy.app.appContainer
import com.textidy.app.classify.SenderInfo
import com.textidy.app.data.db.BlockedSender
import com.textidy.app.ui.components.Avatar
import com.textidy.app.ui.components.EmptyState
import com.textidy.app.ui.components.GroupDivider
import com.textidy.app.ui.components.GroupRow
import com.textidy.app.ui.components.LargeTitleBar
import com.textidy.app.ui.components.RowGroup
import com.textidy.app.ui.theme.Spacing
import com.textidy.app.ui.util.TimeFormat
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class BlockedViewModel(app: Application) : AndroidViewModel(app) {
    private val c = app.appContainer

    val blocked: StateFlow<List<BlockedSender>?> = c.database.metaDao().observeBlocked()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun titleFor(address: String): String = c.contacts.nameFor(address) ?: SenderInfo.displayName(address)

    fun unblock(key: String) = viewModelScope.launch { c.database.metaDao().unblock(key) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BlockedScreen(onBack: () -> Unit, onOpenConversation: (String) -> Unit, vm: BlockedViewModel = viewModel()) {
    val blocked by vm.blocked.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { LargeTitleBar("Blocked senders", onBack, scrollBehavior) },
    ) { padding ->
        val list = blocked.orEmpty()
        if (blocked != null && list.isEmpty()) {
            EmptyState(
                Icons.Outlined.Block,
                "No blocked senders",
                "Blocked senders' messages are kept here quietly. They never notify you or clutter your inbox.",
                Modifier.padding(padding),
            )
            return@Scaffold
        }
        LazyColumn(Modifier.padding(padding).fillMaxSize()) {
            item(key = "intro") {
                Text(
                    "Messages from these senders are kept, but hidden from your inbox and never notify. Tap one to read them.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = Spacing.screen + 4.dp, end = Spacing.screen, bottom = Spacing.l),
                )
            }
            item(key = "group") {
                RowGroup {
                    list.forEachIndexed { index, b ->
                        if (index > 0) GroupDivider()
                        val title = vm.titleFor(b.address)
                        GroupRow(
                            title = title,
                            subtitle = "Blocked ${TimeFormat.onDay(b.blockedAt)}",
                            leading = { Avatar(title, SenderInfo.isBusiness(b.address), b.senderKey, size = 40.dp) },
                            onClick = { onOpenConversation(b.senderKey) },
                            trailing = {
                                OutlinedButton(
                                    onClick = { vm.unblock(b.senderKey) },
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 14.dp),
                                ) { Text("Unblock") }
                            },
                        )
                    }
                }
            }
        }
    }
}
