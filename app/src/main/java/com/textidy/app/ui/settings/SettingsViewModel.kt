package com.textidy.app.ui.settings

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.textidy.app.BuildConfig
import com.textidy.app.appContainer
import com.textidy.app.data.AppSettings
import com.textidy.app.data.LockScreen
import com.textidy.app.data.StartTab
import com.textidy.app.data.TextSize
import com.textidy.app.data.ThemeMode
import com.textidy.app.update.UpdateChecker
import com.textidy.app.work.AutoBackupWorker
import com.textidy.app.work.UpdateCheckWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.FileNotFoundException
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModel(private val app: Application) : AndroidViewModel(app) {
    private val c = app.appContainer

    val settings: StateFlow<AppSettings> = c.settings.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    /** Display name of the backup location; null when none is chosen or access was lost. */
    val backupLocationName: StateFlow<String?> = c.settings.settings
        .map { it.backupLocation }
        .distinctUntilChanged()
        .map { location -> location?.let { c.backup.locationName(Uri.parse(it)) } }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Text of a running long task (backup, restore, clean-up), or null. */
    private val _busy = MutableStateFlow<String?>(null)
    val busy: StateFlow<String?> = _busy.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun messageShown() {
        _message.value = null
    }

    // Updates. Only builds from a GitHub repository can check.
    val currentVersion: String = BuildConfig.VERSION_NAME
    val canCheckForUpdates: Boolean = c.updates.canCheck

    private val _checkingForUpdates = MutableStateFlow(false)
    val checkingForUpdates: StateFlow<Boolean> = _checkingForUpdates.asStateFlow()

    fun setCheckForUpdates(on: Boolean) = viewModelScope.launch {
        c.settings.setCheckForUpdates(on)
        UpdateCheckWorker.schedule(app, on)
        if (on) checkForUpdatesNow()
    }

    fun checkForUpdatesNow() {
        if (_checkingForUpdates.value) return
        viewModelScope.launch {
            _checkingForUpdates.value = true
            try {
                val release = c.updates.latest()
                c.settings.recordUpdateCheck(release, System.currentTimeMillis())
                if (release == null || !UpdateChecker.isNewer(release.version, currentVersion)) {
                    _message.value = "You have the latest version"
                }
            } catch (e: IOException) {
                _message.value = "Couldn't reach GitHub. Try again later."
            } finally {
                _checkingForUpdates.value = false
            }
        }
    }

    // General
    fun setStartTab(v: StartTab) = update { setStartTab(v) }
    fun setTextSize(v: TextSize) = update { setTextSize(v) }
    fun setUse24Hour(v: Boolean) = update { setUse24Hour(v) }
    fun setSmartReminders(v: Boolean) = update { setSmartReminders(v) }

    // Notifications and sending
    fun setNotifyPromotions(v: Boolean) = update { setNotifyPromotions(v) }
    fun setLockScreen(v: LockScreen) = update { setLockScreen(v) }
    fun setSignature(v: String) = update { setSignature(v) }
    fun setDeliveryReports(v: Boolean) = update { setDeliveryReports(v) }

    // Message rules. Null switches OTP clean-up off.
    fun setOtpCleanup(days: Int?) = update { setOtpCleanup(days) }
    fun setPromoRetentionDays(days: Int) = update { setPromoRetentionDays(days) }
    fun setBlockedRetentionDays(days: Int) = update { setBlockedRetentionDays(days) }

    // Appearance
    fun setTheme(v: ThemeMode) = update { setTheme(v) }
    fun setPureBlack(v: Boolean) = update { setPureBlack(v) }
    fun setDynamicColor(v: Boolean) = update { setDynamicColor(v) }

    fun cleanUpNow() = runTask("Cleaning up…") {
        when (val n = c.runCleanupRules(settings.value)) {
            0 -> "Nothing to clean up"
            1 -> "Deleted 1 message"
            else -> "Deleted $n messages"
        }
    }

    /** Turns automatic backups on or off. [days] = 0 is off. */
    fun setAutoBackup(days: Int) = viewModelScope.launch {
        c.settings.setAutoBackup(days)
        AutoBackupWorker.schedule(app, days)
    }

    /**
     * Saves the backup file the user picked (in Google Drive, on the phone or in another app) and
     * keeps access to it after restarts. When [thenBackUp] is set the first backup is made straight
     * away; [autoDays] turns automatic backups on.
     */
    fun chooseBackupLocation(location: Uri, autoDays: Int? = null, thenBackUp: Boolean = false) {
        viewModelScope.launch {
            val resolver = app.contentResolver
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            try {
                resolver.takePersistableUriPermission(location, flags)
            } catch (e: SecurityException) {
                _message.value = "Can't keep saving there. Pick another place."
                return@launch
            }
            // Let go of the old location so the app does not collect grants.
            settings.value.backupLocation?.let(Uri::parse)?.takeIf { it != location }?.let { old ->
                runCatching { resolver.releasePersistableUriPermission(old, flags) }
            }
            val days = autoDays ?: settings.value.autoBackupDays
            c.settings.setAutoBackup(days, location.toString())
            AutoBackupWorker.schedule(app, days)
            if (thenBackUp) backUpNow()
        }
    }

    /** Backs up to the backup location. The screen asks where to save first when there is none. */
    fun backUpNow() = runTask("Backing up…") {
        val result = try {
            c.backUpToLocation { _busy.value = "Backing up… $it messages" }
        } catch (e: FileNotFoundException) {
            // The backup file was deleted or moved, e.g. in Google Drive.
            return@runTask "Can't find the backup file any more. Choose where to save it again."
        } ?: return@runTask "Choose where to save backups first"
        "Backed up ${result.messages} messages"
    }

    /** One-off backup to a file anywhere (Downloads, Google Drive, another app). */
    fun saveCopy(uri: Uri) = runTask("Backing up…") {
        val result = c.backup.export(uri) { _busy.value = "Backing up… $it messages" }
        c.settings.recordBackup(System.currentTimeMillis(), result.messages, c.backup.sizeOf(uri))
        "Saved ${result.messages} messages"
    }

    fun import(uri: Uri) = runTask("Restoring…") {
        val result = c.backup.import(uri) { _busy.value = "Restoring… $it messages" }
        "Restored ${result.messages} messages (${result.skipped} already here)"
    }

    private fun update(block: suspend com.textidy.app.data.SettingsRepository.() -> Unit) {
        viewModelScope.launch { c.settings.block() }
    }

    private fun runTask(label: String, block: suspend () -> String) {
        if (_busy.value != null) return
        viewModelScope.launch {
            _busy.value = label
            _message.value = try {
                block()
            } catch (e: SecurityException) {
                "Can't open the backup location. Choose it again."
            } catch (e: Exception) {
                e.message ?: "Something went wrong"
            } finally {
                _busy.value = null
            }
        }
    }
}
