package com.textidy.app.ui.reminders

import android.app.Application
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.textidy.app.appContainer
import com.textidy.app.classify.ReminderType
import com.textidy.app.data.db.ReminderEntity
import com.textidy.app.data.db.ReminderStatus
import com.textidy.app.ui.components.EmptyState
import com.textidy.app.ui.components.IconTile
import com.textidy.app.ui.components.LargeTitleBar
import com.textidy.app.ui.components.SectionLabel
import com.textidy.app.ui.theme.NumericFeatures
import com.textidy.app.ui.theme.TextidyTheme
import com.textidy.app.ui.theme.Spacing
import com.textidy.app.ui.util.TimeFormat
import com.textidy.app.work.ReminderScheduler
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

class RemindersViewModel(app: Application) : AndroidViewModel(app) {
    private val c = app.appContainer

    val reminders: StateFlow<List<ReminderEntity>?> = c.database.reminderDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun markDone(r: ReminderEntity) = viewModelScope.launch {
        c.database.reminderDao().setStatus(r.id, ReminderStatus.DONE)
        ReminderScheduler.cancel(getApplication(), r.id)
        c.notifier.cancelReminder(r.id)
    }

    fun reopen(r: ReminderEntity) = viewModelScope.launch {
        c.database.reminderDao().setStatus(r.id, ReminderStatus.PENDING)
        val day = Instant.ofEpochMilli(r.dueDate).atZone(ZoneId.systemDefault()).toLocalDate()
        ReminderScheduler.schedule(getApplication(), r.id, day)
    }

    fun delete(r: ReminderEntity) = viewModelScope.launch {
        c.database.reminderDao().delete(r.id)
        ReminderScheduler.cancel(getApplication(), r.id)
        c.notifier.cancelReminder(r.id)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemindersScreen(onBack: () -> Unit, onOpenConversation: (String) -> Unit, vm: RemindersViewModel = viewModel()) {
    val all by vm.reminders.collectAsStateWithLifecycle()
    val today = TimeFormat.startOfToday()
    val list = all.orEmpty()
    val upcoming = list.filter { it.status == ReminderStatus.PENDING && it.dueDate >= today }
    val overdue = list.filter { it.status == ReminderStatus.PENDING && it.dueDate < today }.sortedByDescending { it.dueDate }
    val done = list.filter { it.status == ReminderStatus.DONE }.sortedByDescending { it.dueDate }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { LargeTitleBar("Reminders", onBack, scrollBehavior) },
    ) { padding ->
        if (all != null && list.isEmpty()) {
            EmptyState(
                Icons.Outlined.Event,
                "No reminders yet",
                "Bill due dates, journeys and appointments from your messages appear here. " +
                    "You can also long-press any message and choose “Remind me”.",
                Modifier.padding(padding),
            )
            return@Scaffold
        }
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(bottom = Spacing.xxl),
        ) {
            if (all != null) {
                item(key = "summary") {
                    Row(
                        Modifier.padding(horizontal = Spacing.screen, vertical = Spacing.s),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
                    ) {
                        StatCard("Upcoming", upcoming.size, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                        StatCard("Overdue", overdue.size, MaterialTheme.colorScheme.error, Modifier.weight(1f))
                        StatCard("Done", done.size, TextidyTheme.colors.success, Modifier.weight(1f))
                    }
                }
            }
            section("Overdue", overdue, vm, onOpenConversation)
            section("Upcoming", upcoming, vm, onOpenConversation)
            section("Done", done, vm, onOpenConversation)
        }
    }
}

@Composable
private fun StatCard(label: String, value: Int, accent: Color, modifier: Modifier = Modifier) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.large, modifier = modifier) {
        Column(Modifier.padding(horizontal = Spacing.l, vertical = 14.dp)) {
            Text(
                "$value",
                style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = NumericFeatures),
                // Zero is not news: only non-empty counts get their accent colour.
                color = if (value > 0) accent else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun LazyListScope.section(
    title: String,
    entries: List<ReminderEntity>,
    vm: RemindersViewModel,
    onOpenConversation: (String) -> Unit,
) {
    if (entries.isEmpty()) return
    item(key = "header-$title") { SectionLabel(title) }
    items(entries, key = { it.id }) { r ->
        ReminderCard(
            r,
            onOpen = { r.conversationKey?.let(onOpenConversation) },
            onToggleDone = { if (r.status == ReminderStatus.DONE) vm.reopen(r) else vm.markDone(r) },
            onDelete = { vm.delete(r) },
        )
    }
}

private enum class Due { OVERDUE, SOON, LATER, DONE }

@Composable
private fun ReminderCard(r: ReminderEntity, onOpen: () -> Unit, onToggleDone: () -> Unit, onDelete: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val colors = TextidyTheme.colors
    val isDone = r.status == ReminderStatus.DONE
    val today = TimeFormat.startOfToday()
    val due = when {
        isDone -> Due.DONE
        r.dueDate < today -> Due.OVERDUE
        r.dueDate < today + 2 * 24 * 60 * 60 * 1000L -> Due.SOON
        else -> Due.LATER
    }
    val (tileIcon, tileTint) = typeStyle(r.type)
    Surface(
        color = scheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.screen, vertical = Spacing.xs)
            .clickable(enabled = r.conversationKey != null, onClick = onOpen),
    ) {
        Row(
            Modifier.padding(start = Spacing.l, top = 14.dp, bottom = 14.dp, end = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconTile(tileIcon, if (isDone) scheme.onSurfaceVariant else tileTint, size = 44.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    r.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (isDone) TextDecoration.LineThrough else null,
                    color = if (isDone) scheme.onSurfaceVariant else scheme.onSurface,
                )
                if (r.sender.isNotBlank()) {
                    Text(r.sender, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1)
                }
                Spacer(Modifier.height(Spacing.s))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val (pillBg, pillFg) = when (due) {
                        Due.OVERDUE -> scheme.errorContainer to scheme.onErrorContainer
                        Due.SOON -> colors.warningContainer to colors.onWarningContainer
                        Due.LATER -> scheme.secondaryContainer to scheme.onSecondaryContainer
                        Due.DONE -> scheme.surfaceContainerHigh to scheme.onSurfaceVariant
                    }
                    Surface(color = pillBg, contentColor = pillFg, shape = CircleShape) {
                        Text(
                            TimeFormat.dueLabel(r.dueDate),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                        )
                    }
                    r.amount?.let { amount ->
                        Spacer(Modifier.width(Spacing.s))
                        Text(
                            "₹$amount",
                            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = NumericFeatures),
                            color = if (isDone) scheme.onSurfaceVariant else scheme.onSurface,
                        )
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = onToggleDone) {
                    Icon(
                        if (isDone) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                        if (isDone) "Mark as not done" else "Mark done",
                        tint = if (isDone) colors.success else scheme.outline,
                        modifier = Modifier.size(26.dp),
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.Delete, "Delete", tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
private fun typeStyle(type: String): Pair<ImageVector, Color> = when (runCatching { ReminderType.valueOf(type) }.getOrNull()) {
    ReminderType.BILL -> Icons.Outlined.Receipt to TextidyTheme.colors.warning
    ReminderType.TRAVEL -> Icons.Outlined.Flight to MaterialTheme.colorScheme.tertiary
    ReminderType.EVENT -> Icons.Outlined.Event to MaterialTheme.colorScheme.primary
    else -> Icons.Outlined.NotificationsActive to MaterialTheme.colorScheme.secondary
}
