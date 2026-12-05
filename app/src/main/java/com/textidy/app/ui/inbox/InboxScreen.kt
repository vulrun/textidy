package com.textidy.app.ui.inbox

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.textidy.app.data.model.Category
import com.textidy.app.data.model.Conversation
import com.textidy.app.ui.components.ActionSheet
import com.textidy.app.ui.components.Avatar
import com.textidy.app.ui.components.ConfirmDialog
import com.textidy.app.ui.components.CountBadge
import com.textidy.app.ui.components.EmptyState
import com.textidy.app.ui.components.IconTile
import com.textidy.app.ui.components.ListSkeleton
import com.textidy.app.ui.components.ReadOnlyBanner
import com.textidy.app.ui.components.SheetAction
import com.textidy.app.ui.components.icon
import com.textidy.app.ui.components.textidyBarColors
import com.textidy.app.ui.theme.TextidyTheme
import com.textidy.app.ui.theme.Spacing
import com.textidy.app.ui.util.ClipboardHelper
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.MarkEmailUnread
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.LocalDensity
import com.textidy.app.ui.starred.StarredList
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InboxScreen(
    readOnly: Boolean,
    onSetDefault: () -> Unit,
    onOpenConversation: (String) -> Unit,
    onCompose: () -> Unit,
    onSearch: () -> Unit,
    onReminders: () -> Unit,
    onUnread: () -> Unit,
    onBlocked: () -> Unit,
    onSettings: () -> Unit,
    vm: InboxViewModel = viewModel(),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val updateAvailable by vm.updateAvailable.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val tabs = Category.entries
    // One page per inbox tab, then Starred last.
    val starredPage = tabs.size
    val pagerState = rememberPagerState(pageCount = { tabs.size + 1 })
    // Open on the tab chosen in Settings, once per launch (not when coming back to the inbox).
    var startTabApplied by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (startTabApplied) return@LaunchedEffect
        startTabApplied = true
        val page = tabs.indexOf(vm.startCategory())
        if (page > 0 && pagerState.currentPage == 0 && !pagerState.isScrollInProgress) pagerState.scrollToPage(page)
    }
    val scope = rememberCoroutineScope()
    var menuOpen by remember { mutableStateOf(false) }
    var actionTarget by remember { mutableStateOf<Conversation?>(null) }
    var confirmDelete by remember { mutableStateOf<Conversation?>(null) }
    var confirmMarkRead by remember { mutableStateOf<Category?>(null) }
    val totalUnread = state.unread.values.sum()
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()

    // The compose button shrinks to an icon while scrolling down and grows back on the way up.
    var fabExpanded by remember { mutableStateOf(true) }
    val fabScroll = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < -4f) fabExpanded = false else if (available.y > 4f) fabExpanded = true
                return Offset.Zero
            }
        }
    }

    // Contact names or permissions may have changed while we were away.
    LifecycleResumeEffect(Unit) {
        vm.refresh()
        onPauseOrDispose { }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(fabScroll).nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Messages", style = MaterialTheme.typography.headlineSmall) },
                colors = textidyBarColors().copy(scrolledContainerColor = MaterialTheme.colorScheme.background),
                scrollBehavior = scrollBehavior,
                actions = {
                    IconButton(onClick = onSearch) { Icon(Icons.Outlined.Search, "Search") }
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            // A dot when a new version is out; Settings has the download.
                            BadgedBox(badge = { if (updateAvailable) Badge(containerColor = MaterialTheme.colorScheme.primary) }) {
                                Icon(Icons.Outlined.MoreVert, if (updateAvailable) "More options, update available" else "More options")
                            }
                        }
                        DropdownMenu(
                            expanded = menuOpen,
                            onDismissRequest = { menuOpen = false },
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            DropdownMenuItem(
                                text = { Text("Unread messages") },
                                leadingIcon = { Icon(Icons.Outlined.MarkEmailUnread, null) },
                                trailingIcon = { if (totalUnread > 0) CountBadge(totalUnread) },
                                onClick = { menuOpen = false; onUnread() },
                            )
                            DropdownMenuItem(
                                text = { Text("Reminders") },
                                leadingIcon = { Icon(Icons.Outlined.Event, null) },
                                trailingIcon = { if (state.upcomingReminders > 0) CountBadge(state.upcomingReminders) },
                                onClick = { menuOpen = false; onReminders() },
                            )
                            // Applies to the tab on screen; the Starred tab has nothing to mark.
                            val current = tabs.getOrNull(pagerState.currentPage)
                            if (!readOnly && current != null) {
                                DropdownMenuItem(
                                    text = { Text("Mark all as read") },
                                    leadingIcon = { Icon(Icons.Outlined.DoneAll, null) },
                                    enabled = (state.unread[current] ?: 0) > 0,
                                    onClick = {
                                        menuOpen = false
                                        confirmMarkRead = current
                                    },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Blocked senders") },
                                leadingIcon = { Icon(Icons.Outlined.Block, null) },
                                onClick = { menuOpen = false; onBlocked() },
                            )
                            DropdownMenuItem(
                                text = { Text("Settings") },
                                leadingIcon = { Icon(Icons.Outlined.Settings, null) },
                                trailingIcon = { if (updateAvailable) Badge(containerColor = MaterialTheme.colorScheme.primary) },
                                onClick = { menuOpen = false; onSettings() },
                            )
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            if (!readOnly) {
                ExtendedFloatingActionButton(
                    onClick = onCompose,
                    expanded = fabExpanded,
                    icon = { Icon(Icons.Outlined.Edit, null) },
                    text = { Text("Start chat") },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = MaterialTheme.shapes.large,
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 3.dp, pressedElevation = 6.dp),
                )
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (readOnly) ReadOnlyBanner(onSetDefault)
            CategoryTabs(
                tabs = tabs,
                selected = pagerState.targetPage,
                unread = state.unread,
                onSelect = { index -> scope.launch { pagerState.animateScrollToPage(index) } },
            )
            HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize(), beyondViewportPageCount = 1) { page ->
                if (page == starredPage) {
                    StarredList(
                        onOpenConversation = onOpenConversation,
                        contentPadding = PaddingValues(top = Spacing.xs, bottom = 104.dp),
                    )
                    return@HorizontalPager
                }
                val category = tabs[page]
                val list = state.conversations[category].orEmpty()
                val listState = rememberLazyListState()
                val showBanner = category == Category.TRANSACTIONS && state.upcomingReminders > 0
                // A banner added above the list would land off-screen; bring it into view if we were at the top.
                LaunchedEffect(showBanner) {
                    if (showBanner && listState.firstVisibleItemIndex == 1 && listState.firstVisibleItemScrollOffset == 0) {
                        listState.scrollToItem(0)
                    }
                }
                when {
                    state.loading -> ListSkeleton()
                    list.isEmpty() -> EmptyState(
                        category.icon,
                        when (category) {
                            Category.PERSONAL -> "No conversations yet"
                            Category.TRANSACTIONS -> "No transactions"
                            Category.PROMOTIONS -> "No promotions"
                        },
                        when (category) {
                            Category.PERSONAL -> "Messages from people show up here."
                            Category.TRANSACTIONS -> "Bank alerts, OTPs, bills and orders show up here."
                            Category.PROMOTIONS -> "Offers and marketing messages are kept out of your way here."
                        },
                    )
                    else -> LazyColumn(
                        Modifier.fillMaxSize(),
                        state = listState,
                        contentPadding = PaddingValues(top = Spacing.xs, bottom = 104.dp),
                    ) {
                        if (showBanner) {
                            item(key = "reminders-banner") { ReminderBanner(state.upcomingReminders, onReminders) }
                        }
                        items(list, key = { it.key }) { conversation ->
                            ConversationRow(
                                conversation = conversation,
                                onClick = { onOpenConversation(conversation.key) },
                                onLongClick = { actionTarget = conversation },
                                onCopyOtp = { otp -> ClipboardHelper.copy(context, "OTP", otp, sensitive = true) },
                            )
                        }
                    }
                }
            }
        }
    }

    actionTarget?.let { conversation ->
        ActionSheet(
            onDismiss = { actionTarget = null },
            header = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar(conversation.title, conversation.isBusiness, conversation.key, size = 40.dp)
                    Spacer(Modifier.width(Spacing.m))
                    Column {
                        Text(conversation.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "In ${conversation.category.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
        ) {
            if (!readOnly && conversation.unreadCount > 0) {
                SheetAction(Icons.Outlined.MarkEmailRead, "Mark as read") {
                    vm.markRead(conversation)
                    actionTarget = null
                }
            }
            Category.entries.filter { it != conversation.category }.forEach { target ->
                SheetAction(target.icon, "Move to ${target.label}") {
                    vm.moveTo(conversation, target)
                    actionTarget = null
                }
            }
            SheetAction(Icons.Outlined.Block, "Block ${conversation.title}") {
                vm.block(conversation)
                actionTarget = null
            }
            if (!readOnly) {
                SheetAction(Icons.Outlined.Delete, "Delete conversation", destructive = true) {
                    confirmDelete = conversation
                    actionTarget = null
                }
            }
        }
    }

    confirmDelete?.let { conversation ->
        ConfirmDialog(
            title = "Delete conversation?",
            text = "All messages with ${conversation.title} will be permanently deleted.",
            confirmLabel = "Delete",
            icon = Icons.Outlined.Delete,
            onConfirm = {
                vm.delete(conversation)
                confirmDelete = null
            },
            onDismiss = { confirmDelete = null },
        )
    }

    confirmMarkRead?.let { category ->
        val count = state.unread[category] ?: 0
        ConfirmDialog(
            title = "Mark all as read?",
            text = if (count == 1) {
                "1 unread conversation in ${category.label} will be marked as read."
            } else {
                "$count unread conversations in ${category.label} will be marked as read."
            },
            confirmLabel = "Mark as read",
            icon = Icons.Outlined.DoneAll,
            destructive = false,
            onConfirm = {
                vm.markAllRead(category)
                confirmMarkRead = null
            },
            onDismiss = { confirmMarkRead = null },
        )
    }
}

/**
 * Pill-shaped tab switcher: one pill per inbox tab with its unread count, then Starred.
 * Scrolls sideways on narrow screens and keeps the selected pill in view.
 */
@Composable
private fun CategoryTabs(
    tabs: List<Category>,
    selected: Int,
    unread: Map<Category, Int>,
    onSelect: (Int) -> Unit,
) {
    val scroll = rememberScrollState()
    // Layout handles, read when the selection changes; positions are measured against the
    // scrolling content so they don't depend on the current scroll offset.
    val pills = remember { mutableMapOf<Int, LayoutCoordinates>() }
    val content = remember { arrayOfNulls<LayoutCoordinates>(1) }
    var viewport by remember { mutableIntStateOf(0) }
    val edge = with(LocalDensity.current) { Spacing.screen.roundToPx() }
    LaunchedEffect(selected, viewport) {
        val row = content[0]?.takeIf { it.isAttached } ?: return@LaunchedEffect
        val pill = pills[selected]?.takeIf { it.isAttached } ?: return@LaunchedEffect
        val left = row.localPositionOf(pill, Offset.Zero).x.toInt()
        val right = left + pill.size.width
        when {
            left - edge < scroll.value -> scroll.animateScrollTo(left - edge)
            right + edge > scroll.value + viewport -> scroll.animateScrollTo(right + edge - viewport)
        }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .onSizeChanged { viewport = it.width }
            .horizontalScroll(scroll)
            .onGloballyPositioned { content[0] = it }
            .padding(horizontal = Spacing.screen, vertical = Spacing.s),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        tabs.forEachIndexed { index, category ->
            TabPill(
                label = category.label,
                selected = index == selected,
                count = unread[category] ?: 0,
                onClick = { onSelect(index) },
                modifier = Modifier.onGloballyPositioned { pills[index] = it },
            )
        }
        TabPill(
            label = "Starred",
            selected = selected == tabs.size,
            count = 0,
            onClick = { onSelect(tabs.size) },
            leadingIcon = Icons.Filled.Star,
            leadingTint = TextidyTheme.colors.star,
            modifier = Modifier.onGloballyPositioned { pills[tabs.size] = it },
        )
    }
}

@Composable
private fun TabPill(
    label: String,
    selected: Boolean,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    leadingTint: Color = Color.Unspecified,
) {
    val scheme = MaterialTheme.colorScheme
    val container by animateColorAsState(if (selected) scheme.primary else scheme.surfaceContainer, label = "tab-bg")
    val content by animateColorAsState(if (selected) scheme.onPrimary else scheme.onSurfaceVariant, label = "tab-fg")
    Surface(onClick = onClick, shape = CircleShape, color = container, contentColor = content, modifier = modifier) {
        Row(
            Modifier.height(38.dp).padding(start = if (leadingIcon != null) Spacing.m else 14.dp, end = if (count > 0) Spacing.s else 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leadingIcon != null) {
                Icon(
                    leadingIcon,
                    null,
                    tint = if (selected) content else leadingTint,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
            if (count > 0) {
                Spacer(Modifier.width(Spacing.s))
                CountBadge(
                    count,
                    container = if (selected) scheme.onPrimary.copy(alpha = 0.22f) else scheme.primary,
                    content = scheme.onPrimary,
                )
            }
        }
    }
}

@Composable
private fun ReminderBanner(count: Int, onClick: () -> Unit) {
    val colors = TextidyTheme.colors
    Surface(
        onClick = onClick,
        color = colors.warningContainer,
        contentColor = colors.onWarningContainer,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.screen, vertical = Spacing.s),
    ) {
        Row(Modifier.padding(Spacing.m), verticalAlignment = Alignment.CenterVertically) {
            IconTile(Icons.Outlined.Event, colors.warning, size = 40.dp)
            Spacer(Modifier.width(Spacing.m))
            Column(Modifier.weight(1f)) {
                Text(
                    if (count == 1) "1 upcoming reminder" else "$count upcoming reminders",
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    "Bills, journeys and appointments",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onWarningContainer.copy(alpha = 0.75f),
                )
            }
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = colors.warning)
        }
    }
}
