package com.textidy.app.ui.compose

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.textidy.app.appContainer
import com.textidy.app.classify.SenderInfo
import com.textidy.app.data.ContactSuggestion
import com.textidy.app.ui.components.Avatar
import com.textidy.app.ui.components.EmptyState
import com.textidy.app.ui.components.MessageComposer
import com.textidy.app.ui.components.ReadOnlyBanner
import com.textidy.app.ui.components.SectionLabel
import com.textidy.app.ui.components.TextidyTopBar
import com.textidy.app.ui.theme.TextidyTheme
import com.textidy.app.ui.theme.Spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class NewMessageViewModel(app: Application) : AndroidViewModel(app) {
    private val c = app.appContainer
    private val query = MutableStateFlow("")

    val suggestions: StateFlow<List<ContactSuggestion>> = query
        .debounce(200)
        .mapLatest { q ->
            val last = q.substringAfterLast(',').trim()
            if (last.length < 2) emptyList() else withContext(Dispatchers.IO) { c.contacts.search(last) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun onRecipientsChanged(text: String) {
        query.value = text
    }

    /** Sends to every recipient; returns how many were queued. */
    suspend fun send(recipients: List<String>, body: String): Int {
        val signed = c.settings.current().signed(body)
        return recipients.count { c.sender.send(it, signed) }
    }
}

fun parseRecipients(text: String): List<String> =
    text.split(',', ';').map { it.trim() }.filter { r -> r.any { it.isDigit() } }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewMessageScreen(
    initialTo: String,
    initialBody: String,
    readOnly: Boolean,
    onSetDefault: () -> Unit,
    onBack: () -> Unit,
    onOpenConversation: (key: String, address: String) -> Unit,
    vm: NewMessageViewModel = viewModel(),
) {
    var to by rememberSaveable { mutableStateOf(initialTo) }
    var body by rememberSaveable { mutableStateOf(initialBody) }
    val suggestions by vm.suggestions.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val focus = remember { FocusRequester() }

    LaunchedEffect(Unit) { if (initialTo.isBlank()) focus.requestFocus() }

    fun submit() {
        val recipients = parseRecipients(to)
        if (recipients.isEmpty()) {
            scope.launch { snackbar.showSnackbar("Enter a phone number") }
            return
        }
        val first = recipients.first()
        if (body.isBlank()) {
            // No text yet: just open the conversation so the user can type there.
            onOpenConversation(SenderInfo.senderKey(first), first)
            return
        }
        scope.launch {
            val sent = vm.send(recipients, body)
            when {
                sent == 0 -> snackbar.showSnackbar("Couldn't send the message")
                recipients.size == 1 -> onOpenConversation(SenderInfo.senderKey(first), first)
                else -> {
                    snackbar.showSnackbar("Sent to $sent of ${recipients.size} recipients")
                    onBack()
                }
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { TextidyTopBar(title = { Text("New message") }, onBack = onBack) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars)),
        ) {
            if (readOnly) ReadOnlyBanner(onSetDefault)
            RecipientField(
                value = to,
                onValueChange = {
                    to = it
                    vm.onRecipientsChanged(it)
                },
                focusRequester = focus,
                modifier = Modifier.padding(horizontal = Spacing.screen, vertical = Spacing.s),
            )
            Text(
                "Separate several numbers with commas",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.screen + 4.dp),
            )
            Box(Modifier.weight(1f)) {
                if (suggestions.isEmpty()) {
                    if (to.isBlank()) {
                        EmptyState(
                            Icons.Outlined.Contacts,
                            "Who's it for?",
                            "Type a name to search your contacts, or enter a number.",
                        )
                    }
                } else {
                    LazyColumn(Modifier.fillMaxSize()) {
                        item(key = "label") { SectionLabel("Contacts") }
                        items(suggestions, key = { it.number }) { s ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val before = to.substringBeforeLast(',', "").trim()
                                        to = if (before.isEmpty()) s.number else "$before, ${s.number}"
                                        vm.onRecipientsChanged("")
                                    }
                                    .padding(horizontal = Spacing.screen, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Avatar(s.name, false, SenderInfo.senderKey(s.number), 40.dp)
                                Spacer(Modifier.width(14.dp))
                                Column {
                                    Text(s.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
                                    Text(s.number, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = TextidyTheme.colors.hairline)
            MessageComposer(
                value = body,
                onValueChange = { body = it },
                onSend = ::submit,
                enabled = !readOnly,
                sendEnabled = !readOnly && to.isNotBlank(),
                placeholder = "Text message",
            )
        }
    }
}

/** "To" field: a rounded row with an inline label and a clear button. */
@Composable
private fun RecipientField(
    value: String,
    onValueChange: (String) -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(scheme.surfaceContainerLow)
            .defaultMinSize(minHeight = 56.dp)
            .padding(start = Spacing.l, end = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("To", style = MaterialTheme.typography.labelLarge, color = scheme.primary)
        Spacer(Modifier.width(Spacing.m))
        Box(Modifier.weight(1f).padding(vertical = Spacing.m), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) {
                Text("Name or number", style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
                cursorBrush = SolidColor(scheme.primary),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
            )
        }
        if (value.isNotEmpty()) {
            IconButton(onClick = { onValueChange("") }) {
                Icon(Icons.Outlined.Close, "Clear", tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
        }
    }
}
