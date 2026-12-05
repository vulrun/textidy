package com.textidy.app.ui.search

import com.textidy.app.ui.theme.LocalHour24
import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.textidy.app.appContainer
import com.textidy.app.classify.SenderInfo
import com.textidy.app.data.model.SmsMessage
import com.textidy.app.ui.components.Avatar
import com.textidy.app.ui.components.EmptyState
import com.textidy.app.ui.components.SectionLabel
import com.textidy.app.ui.components.TextidyTopBar
import com.textidy.app.ui.theme.Spacing
import com.textidy.app.ui.util.TimeFormat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn

data class SearchResult(val message: SmsMessage, val title: String, val key: String, val isBusiness: Boolean)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class SearchViewModel(app: Application) : AndroidViewModel(app) {
    private val c = app.appContainer
    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    val results: StateFlow<List<SearchResult>> = _query
        .debounce(250)
        .mapLatest { q ->
            c.smsRepository.search(q).map {
                SearchResult(
                    message = it,
                    title = c.contacts.nameFor(it.address) ?: SenderInfo.displayName(it.address),
                    key = SenderInfo.senderKey(it.address),
                    isBusiness = SenderInfo.isBusiness(it.address),
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun onQuery(text: String) {
        _query.value = text
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(onBack: () -> Unit, onOpenConversation: (String) -> Unit, vm: SearchViewModel = viewModel()) {
    val query by vm.query.collectAsStateWithLifecycle()
    val results by vm.results.collectAsStateWithLifecycle()
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val q = query.trim()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TextidyTopBar(
                onBack = onBack,
                title = { SearchField(query, vm::onQuery, focus, Modifier.padding(end = Spacing.screen)) },
            )
        },
    ) { padding ->
        when {
            q.length < 2 -> EmptyState(
                Icons.Outlined.Search,
                "Search your messages",
                "Find codes, amounts, names and links across every conversation.",
                Modifier.padding(padding),
            )
            results.isEmpty() -> EmptyState(
                Icons.Outlined.SearchOff,
                "No matches",
                "Nothing contains “$q”. Try a shorter word.",
                Modifier.padding(padding),
            )
            else -> LazyColumn(
                Modifier.padding(padding).fillMaxSize(),
                contentPadding = PaddingValues(bottom = Spacing.xl),
            ) {
                item(key = "count") {
                    SectionLabel(if (results.size == 1) "1 result" else "${results.size} results")
                }
                items(results, key = { it.message.id }) { r ->
                    ResultRow(r, q, onClick = { onOpenConversation(r.key) })
                }
            }
        }
    }
}

@Composable
private fun SearchField(value: String, onValueChange: (String) -> Unit, focus: FocusRequester, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(CircleShape)
            .background(scheme.surfaceContainerHigh)
            .padding(start = Spacing.l, end = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Search, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(Spacing.m))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) {
                Text("Search messages", style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
                cursorBrush = SolidColor(scheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        }
        if (value.isNotEmpty()) {
            IconButton(onClick = { onValueChange("") }) {
                Icon(Icons.Outlined.Close, "Clear", tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun ResultRow(r: SearchResult, query: String, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val snippet = remember(r.message.id, query, scheme.primaryContainer) {
        highlight(excerpt(r.message.body.replace('\n', ' '), query), query, scheme.primaryContainer, scheme.onPrimaryContainer)
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = Spacing.screen, vertical = Spacing.m),
        verticalAlignment = Alignment.Top,
    ) {
        Avatar(r.title, r.isBusiness, r.key, size = 40.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    r.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(Spacing.s))
                Text(TimeFormat.short(r.message.date, LocalHour24.current), style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(3.dp))
            Text(
                snippet,
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Starts the snippet a little before the first match so the match is visible in two lines. */
private fun excerpt(text: String, query: String): String {
    val index = text.indexOf(query, ignoreCase = true)
    if (index < 60) return text
    val start = text.lastIndexOf(' ', index - 30).let { if (it < 0) index - 30 else it + 1 }
    return "…" + text.substring(start)
}

private fun highlight(text: String, query: String, background: Color, color: Color): AnnotatedString = buildAnnotatedString {
    if (query.isEmpty()) {
        append(text)
        return@buildAnnotatedString
    }
    var start = 0
    while (true) {
        val index = text.indexOf(query, start, ignoreCase = true)
        if (index < 0) break
        append(text.substring(start, index))
        withStyle(SpanStyle(background = background, color = color, fontWeight = FontWeight.SemiBold)) {
            append(text.substring(index, index + query.length))
        }
        start = index + query.length
    }
    append(text.substring(start))
}
