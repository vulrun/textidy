package com.textidy.app.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.textidy.app.BuildConfig
import com.textidy.app.R
import com.textidy.app.data.AppSettings
import com.textidy.app.data.BackupManager
import com.textidy.app.data.LockScreen
import com.textidy.app.data.StartTab
import com.textidy.app.data.TextSize
import com.textidy.app.data.ThemeMode
import com.textidy.app.ui.components.ChoiceSheet
import com.textidy.app.ui.components.ConfirmDialog
import com.textidy.app.ui.components.GroupDivider
import com.textidy.app.ui.components.GroupFootnote
import com.textidy.app.ui.components.GroupRow
import com.textidy.app.ui.components.GroupSwitchRow
import com.textidy.app.ui.components.LargeTitleBar
import com.textidy.app.ui.components.ReadOnlyBanner
import com.textidy.app.ui.components.RowGroup
import com.textidy.app.ui.components.SectionLabel
import com.textidy.app.ui.theme.LocalHour24
import com.textidy.app.ui.theme.TextidyTheme
import com.textidy.app.ui.theme.Spacing
import com.textidy.app.ui.util.TimeFormat
import java.time.LocalDate

/** Settings that are picked from a short list in a [ChoiceSheet]. */
private enum class Choice { START_TAB, TEXT_SIZE, LOCK_SCREEN, OTP, PROMOTIONS, BLOCKED, AUTO_BACKUP }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(readOnly: Boolean, onSetDefault: () -> Unit, onBack: () -> Unit, vm: SettingsViewModel = viewModel()) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val locationName by vm.backupLocationName.collectAsStateWithLifecycle()
    val checkingForUpdates by vm.checkingForUpdates.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val hour24 = LocalHour24.current
    val snackbar = remember { SnackbarHostState() }
    var choice by remember { mutableStateOf<Choice?>(null) }
    var confirmCleanup by remember { mutableStateOf(false) }
    var editSignature by remember { mutableStateOf(false) }
    // What to do once the backup location picker returns.
    var autoDaysAfterPick by rememberSaveable { mutableStateOf<Int?>(null) }
    var backUpAfterPick by rememberSaveable { mutableStateOf(false) }
    val sourceUrl = stringResource(R.string.source_url)
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val scheme = MaterialTheme.colorScheme
    val colors = TextidyTheme.colors
    val hasLocation = s.backupLocation != null && locationName != null
    val update = s.latestVersion?.takeIf { s.updateAvailable(vm.currentVersion) }
    val openUpdate: () -> Unit = { s.latestVersionUrl?.let { context.startActivity(Intent(Intent.ACTION_VIEW, it.toUri())) } }

    // A file, not a folder: Google Drive lets apps keep writing to a file but doesn't offer folders.
    val locationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.chooseBackupLocation(uri, autoDaysAfterPick, backUpAfterPick)
        autoDaysAfterPick = null
        backUpAfterPick = false
    }
    val saveCopyLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let(vm::saveCopy)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(vm::import)
    }

    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            vm.messageShown()
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = scheme.background,
        topBar = { LargeTitleBar("Settings", onBack, scrollBehavior) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())) {
            if (readOnly) {
                ReadOnlyBanner(onSetDefault)
            } else {
                Spacer(Modifier.height(Spacing.s))
                RowGroup {
                    GroupRow(
                        "Default SMS app",
                        subtitle = "Sending, notifications and message rules are on",
                        icon = Icons.Outlined.CheckCircle,
                        iconTint = colors.success,
                    )
                }
            }
            if (update != null) {
                Spacer(Modifier.height(Spacing.m))
                RowGroup { UpdateAvailableRow(update, openUpdate) }
            }

            SectionLabel("General")
            RowGroup {
                GroupRow(
                    "Open app on",
                    subtitle = "The tab you see first",
                    icon = Icons.Outlined.Home,
                    onClick = { choice = Choice.START_TAB },
                    trailing = { ValueLabel(s.startTab.label) },
                )
                GroupDivider()
                GroupRow(
                    "Text size",
                    subtitle = "On top of your phone's font size",
                    icon = Icons.Outlined.FormatSize,
                    onClick = { choice = Choice.TEXT_SIZE },
                    trailing = { ValueLabel(s.textSize.label) },
                )
                GroupDivider()
                GroupSwitchRow(
                    "24-hour time",
                    hour24,
                    vm::setUse24Hour,
                    subtitle = "Times look like ${TimeFormat.time(exampleAfternoon(), hour24)}",
                    icon = Icons.Outlined.Schedule,
                    iconTint = scheme.secondary,
                )
                GroupDivider()
                GroupSwitchRow(
                    "Smart reminders",
                    s.smartReminders,
                    vm::setSmartReminders,
                    subtitle = "Pick up bill due dates, journeys and appointments from messages",
                    icon = Icons.Outlined.AutoAwesome,
                )
            }

            SectionLabel("Notifications")
            RowGroup {
                GroupSwitchRow(
                    "Notify for promotions",
                    s.notifyPromotions,
                    vm::setNotifyPromotions,
                    subtitle = "Offers stay silent in the Promotions tab unless you switch this on",
                    icon = Icons.Outlined.Campaign,
                    iconTint = colors.warning,
                )
                GroupDivider()
                GroupRow(
                    "Lock screen",
                    subtitle = s.lockScreen.label,
                    icon = Icons.Outlined.Lock,
                    onClick = { choice = Choice.LOCK_SCREEN },
                )
                GroupDivider()
                GroupRow(
                    "Notification settings",
                    subtitle = "Sounds and importance for each kind of message",
                    icon = Icons.Outlined.Notifications,
                    iconTint = scheme.secondary,
                    showChevron = true,
                    onClick = {
                        context.startActivity(
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                        )
                    },
                )
            }

            SectionLabel("Sending")
            RowGroup {
                GroupRow(
                    "Signature",
                    subtitle = s.signature.replace('\n', ' ').ifBlank { "None" },
                    icon = Icons.Outlined.Draw,
                    showChevron = true,
                    onClick = { editSignature = true },
                )
                GroupDivider()
                GroupSwitchRow(
                    "Delivery reports",
                    s.deliveryReports,
                    vm::setDeliveryReports,
                    subtitle = "Show “Delivered” under sent messages (your carrier may charge)",
                    icon = Icons.Outlined.DoneAll,
                    iconTint = colors.success,
                )
            }

            SectionLabel("Message rules")
            RowGroup {
                GroupRow(
                    "One-time passwords",
                    subtitle = "Codes from businesses",
                    icon = Icons.Outlined.VpnKey,
                    iconTint = scheme.tertiary,
                    enabled = !readOnly,
                    onClick = { choice = Choice.OTP },
                    trailing = { ValueLabel(if (s.otpAutoDelete) period(s.otpRetentionDays) else "Off") },
                )
                GroupDivider()
                GroupRow(
                    "Promotions",
                    subtitle = "Offers and marketing messages",
                    icon = Icons.Outlined.Campaign,
                    iconTint = colors.warning,
                    enabled = !readOnly,
                    onClick = { choice = Choice.PROMOTIONS },
                    trailing = { ValueLabel(periodOrOff(s.promoRetentionDays)) },
                )
                GroupDivider()
                GroupRow(
                    "Blocked senders",
                    subtitle = "Hidden messages from people you blocked",
                    icon = Icons.Outlined.Block,
                    iconTint = scheme.error,
                    enabled = !readOnly,
                    onClick = { choice = Choice.BLOCKED },
                    trailing = { ValueLabel(periodOrOff(s.blockedRetentionDays)) },
                )
                GroupDivider()
                GroupRow(
                    "Clean up now",
                    subtitle = if (s.anyCleanupRule) "Apply the rules above right away" else "Turn on a rule above first",
                    icon = Icons.Outlined.CleaningServices,
                    iconTint = scheme.error,
                    enabled = !readOnly && busy == null && s.anyCleanupRule,
                    showChevron = true,
                    onClick = { confirmCleanup = true },
                )
            }
            GroupFootnote(RULES_NOTE)

            SectionLabel("Backup")
            RowGroup {
                GroupRow(
                    "Back up now",
                    subtitle = lastBackupLine(s, hour24) { Formatter.formatShortFileSize(context, it) },
                    icon = Icons.Outlined.Backup,
                    enabled = busy == null,
                    showChevron = true,
                    onClick = {
                        if (hasLocation) {
                            vm.backUpNow()
                        } else {
                            backUpAfterPick = true
                            locationLauncher.launch(BackupManager.AUTO_FILE_NAME)
                        }
                    },
                )
                GroupDivider()
                GroupRow(
                    "Automatic backup",
                    subtitle = "Keeps your backup file up to date",
                    icon = Icons.Outlined.Update,
                    onClick = { choice = Choice.AUTO_BACKUP },
                    trailing = { ValueLabel(backupFrequency(s.autoBackupDays)) },
                )
                GroupDivider()
                GroupRow(
                    "Backup location",
                    subtitle = when {
                        locationName != null -> locationName
                        s.backupLocation != null -> "Can't open the backup file any more. Choose it again."
                        else -> "Not chosen yet"
                    },
                    icon = Icons.Outlined.Folder,
                    iconTint = scheme.secondary,
                    showChevron = true,
                    onClick = { locationLauncher.launch(BackupManager.AUTO_FILE_NAME) },
                )
                GroupDivider()
                GroupRow(
                    "Save a copy",
                    subtitle = "To Google Drive, Downloads or any app that stores files",
                    icon = Icons.Outlined.SaveAlt,
                    iconTint = scheme.secondary,
                    enabled = busy == null,
                    showChevron = true,
                    onClick = { saveCopyLauncher.launch("textidy-backup-${LocalDate.now()}.json") },
                )
                GroupDivider()
                GroupRow(
                    "Restore from backup",
                    subtitle = "Messages already on the phone are skipped",
                    icon = Icons.Outlined.Restore,
                    iconTint = scheme.tertiary,
                    enabled = !readOnly && busy == null,
                    showChevron = true,
                    onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                )
                busy?.let {
                    GroupDivider(inset = false)
                    Column(Modifier.padding(Spacing.l)) {
                        Text(it, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(Spacing.s))
                        LinearProgressIndicator(
                            Modifier.fillMaxWidth().clip(CircleShape),
                            trackColor = scheme.surfaceContainerHigh,
                        )
                    }
                }
            }
            GroupFootnote(
                "Back up now and automatic backups replace one file each time. " +
                    "Save it in Google Drive to keep a copy off this phone.",
            )

            SectionLabel("Appearance")
            RowGroup {
                Column(Modifier.padding(Spacing.l)) {
                    Text("Theme", style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(Spacing.m))
                    Segmented(
                        options = ThemeMode.entries.map { it to it.label },
                        selected = s.theme,
                        onSelect = vm::setTheme,
                        icon = { it.icon },
                    )
                }
                GroupDivider(inset = false)
                GroupSwitchRow(
                    "Pure black",
                    s.pureBlack,
                    vm::setPureBlack,
                    subtitle = "Black background in the dark theme. Easier on OLED screens.",
                    icon = Icons.Outlined.Contrast,
                    iconTint = scheme.onSurfaceVariant,
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    GroupDivider()
                    GroupSwitchRow(
                        "Use wallpaper colours",
                        s.dynamicColor,
                        vm::setDynamicColor,
                        subtitle = "Match the app to your phone's colours",
                        icon = Icons.Outlined.Palette,
                        iconTint = scheme.tertiary,
                    )
                }
            }

            SectionLabel("About")
            AboutCard()
            if (vm.canCheckForUpdates || sourceUrl.isNotBlank()) {
                Spacer(Modifier.height(Spacing.m))
                RowGroup {
                    if (vm.canCheckForUpdates) {
                        GroupSwitchRow(
                            "Check for updates",
                            s.checkForUpdates,
                            vm::setCheckForUpdates,
                            subtitle = "Once a day, ask GitHub if there's a newer version. Nothing else is sent.",
                            icon = Icons.Outlined.SystemUpdate,
                        )
                        if (s.checkForUpdates) {
                            GroupDivider()
                            if (update != null) {
                                UpdateAvailableRow(update, openUpdate)
                            } else {
                                GroupRow(
                                    if (checkingForUpdates) "Checking…" else "You have the latest version",
                                    subtitle = updateCheckedLine(s.updateCheckedAt, hour24),
                                    icon = Icons.Outlined.CheckCircle,
                                    iconTint = colors.success,
                                    enabled = !checkingForUpdates,
                                    onClick = vm::checkForUpdatesNow,
                                )
                            }
                        }
                        if (sourceUrl.isNotBlank()) GroupDivider()
                    }
                    if (sourceUrl.isNotBlank()) GroupRow(
                        "Source code",
                        subtitle = sourceUrl,
                        icon = Icons.Outlined.Code,
                        iconTint = scheme.secondary,
                        showChevron = true,
                        onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(sourceUrl))) },
                    )
                }
            }
            Spacer(Modifier.height(Spacing.xxl + Spacing.l))
        }
    }

    val dismiss = { choice = null }
    when (choice) {
        Choice.START_TAB -> ChoiceSheet(
            title = "Open app on",
            options = StartTab.entries.map { it to it.label },
            selected = s.startTab,
            onSelect = vm::setStartTab,
            onDismiss = dismiss,
            note = "“Latest message” opens the tab with your newest message.",
        )
        Choice.TEXT_SIZE -> ChoiceSheet(
            title = "Text size",
            options = TextSize.entries.map { it to it.label },
            selected = s.textSize,
            onSelect = vm::setTextSize,
            onDismiss = dismiss,
            note = "Changes text in this app only, on top of your phone's font size.",
        )
        Choice.LOCK_SCREEN -> ChoiceSheet(
            title = "On the lock screen",
            options = LockScreen.entries.map { it to it.label },
            selected = s.lockScreen,
            onSelect = vm::setLockScreen,
            onDismiss = dismiss,
            note = "Hidden notifications still make their sound and show once you unlock. " +
                "This needs a screen lock such as a PIN, pattern or fingerprint.",
        )
        Choice.OTP -> ChoiceSheet(
            title = "Delete old one-time passwords",
            options = listOf<Pair<Int?, String>>(null to "Never") + listOf(1, 7, 30).map { it to "After ${period(it)}" },
            selected = if (s.otpAutoDelete) s.otpRetentionDays else null,
            onSelect = vm::setOtpCleanup,
            onDismiss = dismiss,
            note = "Only codes from businesses. Starred messages are kept.",
        )
        Choice.PROMOTIONS -> ChoiceSheet(
            title = "Delete old promotions",
            options = listOf(0 to "Never") + listOf(7, 30, 90).map { it to "After ${period(it)}" },
            selected = s.promoRetentionDays,
            onSelect = vm::setPromoRetentionDays,
            onDismiss = dismiss,
            note = "Messages in the Promotions tab. Starred messages are kept.",
        )
        Choice.BLOCKED -> ChoiceSheet(
            title = "Delete messages from blocked senders",
            options = listOf(0 to "Never") + listOf(7, 30, 90).map { it to "After ${period(it)}" },
            selected = s.blockedRetentionDays,
            onSelect = vm::setBlockedRetentionDays,
            onDismiss = dismiss,
            note = "These messages are already hidden. This removes them from the phone.",
        )
        Choice.AUTO_BACKUP -> ChoiceSheet(
            title = "Automatic backup",
            options = listOf(0, 1, 7, 30).map { it to backupFrequency(it) },
            selected = s.autoBackupDays,
            onSelect = { days ->
                if (days > 0 && !hasLocation) {
                    // Ask where to save before the first automatic backup.
                    autoDaysAfterPick = days
                    locationLauncher.launch(BackupManager.AUTO_FILE_NAME)
                } else {
                    vm.setAutoBackup(days)
                }
            },
            onDismiss = dismiss,
            note = "Runs when the battery isn't low. The backup file can be in Google Drive or on this phone.",
        )
        null -> Unit
    }

    if (confirmCleanup) {
        ConfirmDialog(
            title = "Clean up now?",
            text = cleanupSummary(s),
            confirmLabel = "Delete",
            icon = Icons.Outlined.CleaningServices,
            onConfirm = {
                confirmCleanup = false
                vm.cleanUpNow()
            },
            onDismiss = { confirmCleanup = false },
        )
    }

    if (editSignature) {
        SignatureDialog(
            current = s.signature,
            onSave = vm::setSignature,
            onDismiss = { editSignature = false },
        )
    }
}

private const val RULES_NOTE =
    "Rules run in the background a few times a day. Only messages you received are deleted, and starred messages are always kept."

private const val SIGNATURE_MAX = 60

/** 1:45 pm today, to show what the clock setting looks like. */
private fun exampleAfternoon() = TimeFormat.startOfToday() + (13 * 60 + 45) * 60_000L

private fun period(days: Int) = when (days) {
    1 -> "1 day"
    7 -> "1 week"
    30 -> "1 month"
    90 -> "3 months"
    else -> "$days days"
}

private fun periodOrOff(days: Int) = if (days > 0) period(days) else "Off"

private fun backupFrequency(days: Int) = when (days) {
    0 -> "Off"
    1 -> "Every day"
    7 -> "Every week"
    30 -> "Every month"
    else -> "Every $days days"
}

private fun lastBackupLine(s: AppSettings, hour24: Boolean, size: (Long) -> String): String {
    if (s.lastBackupAt == 0L) return "Never backed up"
    val parts = buildList {
        add("Last ${TimeFormat.onDay(s.lastBackupAt)}, ${TimeFormat.time(s.lastBackupAt, hour24)}")
        add(if (s.lastBackupMessages == 1) "1 message" else "%,d messages".format(s.lastBackupMessages))
        if (s.lastBackupBytes > 0) add(size(s.lastBackupBytes))
    }
    return parts.joinToString(" · ")
}

/** What "Clean up now" is about to delete, one line per rule that is on. */
private fun cleanupSummary(s: AppSettings): String {
    val lines = buildList {
        if (s.otpAutoDelete) add("One-time passwords older than ${period(s.otpRetentionDays)}")
        if (s.promoRetentionDays > 0) add("Promotions older than ${period(s.promoRetentionDays)}")
        if (s.blockedRetentionDays > 0) add("Messages from blocked senders older than ${period(s.blockedRetentionDays)}")
    }
    return "These will be permanently deleted:\n\n" + lines.joinToString("\n") { "•  $it" } +
        "\n\nStarred messages are kept."
}

private val StartTab.label: String
    get() = when (this) {
        StartTab.PERSONAL -> "Personal"
        StartTab.TRANSACTIONS -> "Transactions"
        StartTab.PROMOTIONS -> "Promotions"
        StartTab.LATEST -> "Latest message"
    }

private val LockScreen.label: String
    get() = when (this) {
        LockScreen.FOLLOW_PHONE -> "Follow phone setting"
        LockScreen.HIDE_SENSITIVE -> "Hide codes and payments"
        LockScreen.HIDE_ALL -> "Hide all messages"
    }

private val TextSize.label: String
    get() = when (this) {
        TextSize.SMALL -> "Small"
        TextSize.DEFAULT -> "Default"
        TextSize.LARGE -> "Large"
        TextSize.LARGEST -> "Largest"
    }

@Composable
private fun SignatureDialog(current: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(current) }
    val scheme = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.Draw, null) },
        title = { Text("Signature") },
        text = {
            Column {
                Text(
                    "Added on a new line at the end of messages you send. It counts towards the message length.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(Spacing.l))
                OutlinedTextField(
                    value = text,
                    onValueChange = { if (it.length <= SIGNATURE_MAX) text = it },
                    placeholder = { Text("For example, your name") },
                    supportingText = { Text("${text.length} / $SIGNATURE_MAX") },
                    maxLines = 2,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        containerColor = scheme.surfaceContainerLow,
        iconContentColor = scheme.primary,
        confirmButton = {
            TextButton(onClick = {
                onSave(text)
                onDismiss()
            }) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (current.isNotBlank()) {
                    TextButton(onClick = {
                        onSave("")
                        onDismiss()
                    }) { Text("Remove", color = scheme.error) }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

/** Current value of a setting, shown at the end of its row. */
@Composable
private fun ValueLabel(value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(value, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Icon(
            Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            null,
            tint = MaterialTheme.colorScheme.outline,
        )
    }
}

private val ThemeMode.label: String
    get() = when (this) {
        ThemeMode.SYSTEM -> "System"
        ThemeMode.LIGHT -> "Light"
        ThemeMode.DARK -> "Dark"
    }

private val ThemeMode.icon: ImageVector
    get() = when (this) {
        ThemeMode.SYSTEM -> Icons.Outlined.PhoneAndroid
        ThemeMode.LIGHT -> Icons.Outlined.LightMode
        ThemeMode.DARK -> Icons.Outlined.DarkMode
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> Segmented(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    icon: ((T) -> ImageVector)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (value, label) ->
            SegmentedButton(
                selected = value == selected,
                onClick = { onSelect(value) },
                shape = SegmentedButtonDefaults.itemShape(index, options.size),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = scheme.primary,
                    activeContentColor = scheme.onPrimary,
                    activeBorderColor = scheme.primary,
                    inactiveContainerColor = Color.Transparent,
                    inactiveBorderColor = scheme.outlineVariant,
                ),
                icon = {
                    if (icon != null) {
                        Icon(icon(value), null, Modifier.size(SegmentedButtonDefaults.IconSize))
                    } else {
                        SegmentedButtonDefaults.Icon(value == selected)
                    }
                },
                label = { Text(label, maxLines = 1) },
            )
        }
    }
}

/** "Update available" row: shown at the top of Settings and under About. Opens the release page. */
@Composable
private fun UpdateAvailableRow(version: String, onClick: () -> Unit) {
    GroupRow(
        "Update available: $version",
        subtitle = "Download the new version from GitHub",
        icon = Icons.Outlined.NewReleases,
        showChevron = true,
        onClick = onClick,
    )
}

private fun updateCheckedLine(at: Long, hour24: Boolean): String =
    if (at == 0L) "Not checked yet · Tap to check now"
    else "Checked ${TimeFormat.onDay(at)}, ${TimeFormat.time(at, hour24)} · Tap to check now"

/** App name, version and licence, on the same plain card as the other settings groups. */
@Composable
private fun AboutCard() {
    val scheme = MaterialTheme.colorScheme
    RowGroup {
        Row(Modifier.padding(Spacing.l), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(56.dp).clip(RoundedCornerShape(18.dp)).background(scheme.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(R.drawable.ic_launcher_foreground),
                    null,
                    tint = scheme.primary,
                    modifier = Modifier.requiredSize(76.dp),
                )
            }
            Spacer(Modifier.width(Spacing.l))
            Column {
                Text("Textidy", style = MaterialTheme.typography.titleMedium, color = scheme.onSurface)
                Text(
                    "Version ${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(Spacing.xs))
                Text(
                    "Free and open source · Apache License 2.0\nYour messages never leave this phone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}
