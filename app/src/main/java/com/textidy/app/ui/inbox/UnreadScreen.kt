package com.textidy.app.ui.inbox

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.textidy.app.data.model.Category
import com.textidy.app.ui.components.ConfirmDialog
import com.textidy.app.ui.components.EmptyState
import com.textidy.app.ui.components.LargeTitleBar
import com.textidy.app.ui.components.ListSkeleton
import com.textidy.app.ui.components.SectionLabel
import com.textidy.app.ui.theme.Spacing
import com.textidy.app.ui.util.ClipboardHelper

/**
 * Every unread conversation, across all inbox tabs, grouped by tab. Opening one reads it, so it
 * drops off this list when you come back.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnreadScreen(
    readOnly: Boolean,
    onBack: () -> Unit,
    onOpenConversation: (String) -> Unit,
    vm: InboxViewModel = viewModel(),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var confirmMarkRead by remember { mutableStateOf(false) }
    val groups = Category.entries.mapNotNull { category ->
        state.conversations[category].orEmpty()
            .filter { it.unreadCount > 0 }
            .takeIf { it.isNotEmpty() }
            ?.let { category to it }
    }
    val total = groups.sumOf { it.second.size }

    LifecycleResumeEffect(Unit) {
        vm.refresh()
        onPauseOrDispose { }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            LargeTitleBar(
                title = "Unread",
                onBack = onBack,
                scrollBehavior = scrollBehavior,
                actions = {
                    if (!readOnly && total > 0) {
                        IconButton(onClick = { confirmMarkRead = true }) {
                            Icon(Icons.Outlined.DoneAll, "Mark all as read")
                        }
                    }
                },
            )
        },
    ) { padding ->
        when {
            state.loading -> ListSkeleton(modifier = Modifier.padding(padding))
            total == 0 -> EmptyState(
                Icons.Outlined.TaskAlt,
                "You're all caught up",
                "New messages you haven't opened yet will show up here.",
                Modifier.padding(padding),
            )
            else -> LazyColumn(
                Modifier.padding(padding).fillMaxSize(),
                contentPadding = PaddingValues(bottom = Spacing.xxl),
            ) {
                groups.forEach { (category, list) ->
                    item(key = "header-${category.name}") {
                        SectionLabel("${category.label} · ${list.size}")
                    }
                    items(list, key = { it.key }) { conversation ->
                        ConversationRow(
                            conversation = conversation,
                            onClick = { onOpenConversation(conversation.key) },
                            onLongClick = null,
                            onCopyOtp = { otp -> ClipboardHelper.copy(context, "OTP", otp, sensitive = true) },
                        )
                    }
                }
            }
        }
    }

    if (confirmMarkRead) {
        ConfirmDialog(
            title = "Mark all as read?",
            text = if (total == 1) {
                "1 unread conversation will be marked as read."
            } else {
                "All $total unread conversations will be marked as read."
            },
            confirmLabel = "Mark as read",
            icon = Icons.Outlined.DoneAll,
            destructive = false,
            onConfirm = {
                vm.markAllRead()
                confirmMarkRead = false
            },
            onDismiss = { confirmMarkRead = false },
        )
    }
}
