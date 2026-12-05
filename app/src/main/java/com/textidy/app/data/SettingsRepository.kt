package com.textidy.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.textidy.app.update.Release
import com.textidy.app.update.UpdateChecker
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Which inbox tab is shown when the app starts. */
enum class StartTab { PERSONAL, TRANSACTIONS, PROMOTIONS, LATEST }

/** App-wide text scale on top of the phone's own font size. */
enum class TextSize(val scale: Float) { SMALL(0.9f), DEFAULT(1f), LARGE(1.15f), LARGEST(1.3f) }

/**
 * Which message notifications stay off the lock screen until the phone is unlocked. Hidden ones
 * still make their sound. [FOLLOW_PHONE] leaves it to the phone's own lock screen setting.
 */
enum class LockScreen { FOLLOW_PHONE, HIDE_SENSITIVE, HIDE_ALL }

data class AppSettings(
    /** Off by default: deleting messages automatically should be the user's choice. */
    val otpAutoDelete: Boolean = false,
    val otpRetentionDays: Int = 1,
    /** 0 = never delete. */
    val promoRetentionDays: Int = 0,
    /** 0 = never delete. */
    val blockedRetentionDays: Int = 0,
    val notifyPromotions: Boolean = false,
    /** OTPs and payments are kept off the lock screen unless the user chooses otherwise. */
    val lockScreen: LockScreen = LockScreen.HIDE_SENSITIVE,
    val smartReminders: Boolean = true,
    val deliveryReports: Boolean = false,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val pureBlack: Boolean = false,
    val startTab: StartTab = StartTab.PERSONAL,
    val textSize: TextSize = TextSize.DEFAULT,
    /** Null follows the phone's 24-hour setting. */
    val use24Hour: Boolean? = null,
    /** Added on a new line to messages the user sends. Blank = none. */
    val signature: String = "",
    /** 0 = off, otherwise days between automatic backups. */
    val autoBackupDays: Int = 0,
    /**
     * Where Back up now and automatic backups write, picked with the system file picker: a single
     * file's document URI (which works with Google Drive), or a folder's tree URI (Textidy 0.1.0).
     */
    val backupLocation: String? = null,
    val lastBackupAt: Long = 0,
    val lastBackupMessages: Int = 0,
    val lastBackupBytes: Long = 0,
    /** Off by default: the update check is the app's only use of the internet. */
    val checkForUpdates: Boolean = false,
    /** Newest version GitHub reported (0.4.1) and its release page; null before the first check. */
    val latestVersion: String? = null,
    val latestVersionUrl: String? = null,
    val updateCheckedAt: Long = 0,
) {
    /** True when update checks are on and GitHub has a newer version than [currentVersion]. */
    fun updateAvailable(currentVersion: String): Boolean =
        checkForUpdates && latestVersion != null && UpdateChecker.isNewer(latestVersion, currentVersion)

    /** True when at least one clean-up rule is on. */
    val anyCleanupRule: Boolean get() = otpAutoDelete || promoRetentionDays > 0 || blockedRetentionDays > 0

    /** Whether a message notification is kept off the lock screen; [sensitive] = OTP or payment. */
    fun hidesOnLockScreen(sensitive: Boolean): Boolean = when (lockScreen) {
        LockScreen.FOLLOW_PHONE -> false
        LockScreen.HIDE_SENSITIVE -> sensitive
        LockScreen.HIDE_ALL -> true
    }

    /** [text] with the signature appended, ready to send. */
    fun signed(text: String): String =
        if (signature.isBlank()) text else "${text.trimEnd()}\n${signature.trim()}"
}

class SettingsRepository(private val context: Context) {

    private object Keys {
        val otpAutoDelete = booleanPreferencesKey("otp_auto_delete")
        val otpRetentionDays = intPreferencesKey("otp_retention_days")
        val promoRetentionDays = intPreferencesKey("promo_retention_days")
        val blockedRetentionDays = intPreferencesKey("blocked_retention_days")
        val notifyPromotions = booleanPreferencesKey("notify_promotions")
        val lockScreen = stringPreferencesKey("lock_screen")
        val smartReminders = booleanPreferencesKey("smart_reminders")
        val deliveryReports = booleanPreferencesKey("delivery_reports")
        val theme = stringPreferencesKey("theme")
        val dynamicColor = booleanPreferencesKey("dynamic_color")
        val pureBlack = booleanPreferencesKey("pure_black")
        val startTab = stringPreferencesKey("start_tab")
        val textSize = stringPreferencesKey("text_size")
        val use24Hour = booleanPreferencesKey("use_24_hour")
        val signature = stringPreferencesKey("signature")
        val autoBackupDays = intPreferencesKey("auto_backup_days")
        // Named when only folders could be chosen; kept so existing choices still work.
        val backupLocation = stringPreferencesKey("backup_folder")
        val lastBackupAt = longPreferencesKey("last_backup_at")
        val lastBackupMessages = intPreferencesKey("last_backup_messages")
        val lastBackupBytes = longPreferencesKey("last_backup_bytes")
        val checkForUpdates = booleanPreferencesKey("check_for_updates")
        val latestVersion = stringPreferencesKey("latest_version")
        val latestVersionUrl = stringPreferencesKey("latest_version_url")
        val updateCheckedAt = longPreferencesKey("update_checked_at")
    }

    val settings: Flow<AppSettings> = context.settingsStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { p ->
            val defaults = AppSettings()
            AppSettings(
                otpAutoDelete = p[Keys.otpAutoDelete] ?: defaults.otpAutoDelete,
                otpRetentionDays = p[Keys.otpRetentionDays] ?: defaults.otpRetentionDays,
                promoRetentionDays = p[Keys.promoRetentionDays] ?: defaults.promoRetentionDays,
                blockedRetentionDays = p[Keys.blockedRetentionDays] ?: defaults.blockedRetentionDays,
                notifyPromotions = p[Keys.notifyPromotions] ?: defaults.notifyPromotions,
                lockScreen = p[Keys.lockScreen].toEnum(defaults.lockScreen),
                smartReminders = p[Keys.smartReminders] ?: defaults.smartReminders,
                deliveryReports = p[Keys.deliveryReports] ?: defaults.deliveryReports,
                theme = p[Keys.theme].toEnum(defaults.theme),
                dynamicColor = p[Keys.dynamicColor] ?: defaults.dynamicColor,
                pureBlack = p[Keys.pureBlack] ?: defaults.pureBlack,
                startTab = p[Keys.startTab].toEnum(defaults.startTab),
                textSize = p[Keys.textSize].toEnum(defaults.textSize),
                use24Hour = p[Keys.use24Hour],
                signature = p[Keys.signature] ?: defaults.signature,
                autoBackupDays = p[Keys.autoBackupDays] ?: defaults.autoBackupDays,
                backupLocation = p[Keys.backupLocation],
                lastBackupAt = p[Keys.lastBackupAt] ?: defaults.lastBackupAt,
                lastBackupMessages = p[Keys.lastBackupMessages] ?: defaults.lastBackupMessages,
                lastBackupBytes = p[Keys.lastBackupBytes] ?: defaults.lastBackupBytes,
                checkForUpdates = p[Keys.checkForUpdates] ?: defaults.checkForUpdates,
                latestVersion = p[Keys.latestVersion],
                latestVersionUrl = p[Keys.latestVersionUrl],
                updateCheckedAt = p[Keys.updateCheckedAt] ?: defaults.updateCheckedAt,
            )
        }

    suspend fun current(): AppSettings = settings.first()

    /** Auto-delete OTPs older than [days], or switch auto-delete off when null (the last period is kept). */
    suspend fun setOtpCleanup(days: Int?) = edit {
        it[Keys.otpAutoDelete] = days != null
        if (days != null) it[Keys.otpRetentionDays] = days
    }
    suspend fun setPromoRetentionDays(days: Int) = edit { it[Keys.promoRetentionDays] = days }
    suspend fun setBlockedRetentionDays(days: Int) = edit { it[Keys.blockedRetentionDays] = days }
    suspend fun setNotifyPromotions(value: Boolean) = edit { it[Keys.notifyPromotions] = value }
    suspend fun setLockScreen(value: LockScreen) = edit { it[Keys.lockScreen] = value.name }

    /** Turning update checks off also forgets what the last check found. */
    suspend fun setCheckForUpdates(value: Boolean) = edit {
        it[Keys.checkForUpdates] = value
        if (!value) {
            it.remove(Keys.latestVersion)
            it.remove(Keys.latestVersionUrl)
            it.remove(Keys.updateCheckedAt)
        }
    }

    /** Saves what an update check found; [release] null means GitHub has no releases. */
    suspend fun recordUpdateCheck(release: Release?, at: Long) = edit {
        if (release != null) {
            it[Keys.latestVersion] = release.version
            it[Keys.latestVersionUrl] = release.pageUrl
        }
        it[Keys.updateCheckedAt] = at
    }
    suspend fun setSmartReminders(value: Boolean) = edit { it[Keys.smartReminders] = value }
    suspend fun setDeliveryReports(value: Boolean) = edit { it[Keys.deliveryReports] = value }
    suspend fun setTheme(value: ThemeMode) = edit { it[Keys.theme] = value.name }
    suspend fun setDynamicColor(value: Boolean) = edit { it[Keys.dynamicColor] = value }
    suspend fun setPureBlack(value: Boolean) = edit { it[Keys.pureBlack] = value }
    suspend fun setStartTab(value: StartTab) = edit { it[Keys.startTab] = value.name }
    suspend fun setTextSize(value: TextSize) = edit { it[Keys.textSize] = value.name }
    suspend fun setUse24Hour(value: Boolean) = edit { it[Keys.use24Hour] = value }
    suspend fun setSignature(value: String) = edit { it[Keys.signature] = value.trim() }

    /** [days] = 0 turns automatic backups off; the backup location is remembered. */
    suspend fun setAutoBackup(days: Int, location: String? = null) = edit {
        it[Keys.autoBackupDays] = days
        if (location != null) it[Keys.backupLocation] = location
    }

    suspend fun recordBackup(at: Long, messages: Int, bytes: Long) = edit {
        it[Keys.lastBackupAt] = at
        it[Keys.lastBackupMessages] = messages
        it[Keys.lastBackupBytes] = bytes
    }

    private suspend fun edit(block: (MutablePreferences) -> Unit) {
        context.settingsStore.edit { block(it) }
    }
}

private inline fun <reified T : Enum<T>> String?.toEnum(default: T): T =
    this?.let { name -> runCatching { enumValueOf<T>(name) }.getOrNull() } ?: default
