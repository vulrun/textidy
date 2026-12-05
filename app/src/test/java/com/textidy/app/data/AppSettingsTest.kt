package com.textidy.app.data

import com.textidy.app.ui.util.TimeFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSettingsTest {

    @Test
    fun noSignatureLeavesTextAlone() {
        assertEquals("On my way", AppSettings().signed("On my way"))
        assertEquals("On my way", AppSettings(signature = "   ").signed("On my way"))
    }

    @Test
    fun signatureGoesOnItsOwnLine() {
        val s = AppSettings(signature = " – Sam ")
        assertEquals("On my way\n– Sam", s.signed("On my way  \n"))
    }

    @Test
    fun lockScreenHidesCodesAndPaymentsByDefault() {
        val s = AppSettings()
        assertTrue(s.hidesOnLockScreen(sensitive = true))
        assertFalse(s.hidesOnLockScreen(sensitive = false))
    }

    @Test
    fun lockScreenChoices() {
        val phone = AppSettings(lockScreen = LockScreen.FOLLOW_PHONE)
        assertFalse(phone.hidesOnLockScreen(sensitive = true))
        assertFalse(phone.hidesOnLockScreen(sensitive = false))
        val all = AppSettings(lockScreen = LockScreen.HIDE_ALL)
        assertTrue(all.hidesOnLockScreen(sensitive = true))
        assertTrue(all.hidesOnLockScreen(sensitive = false))
    }

    @Test
    fun updateOnlyShownWhenChecksAreOn() {
        assertFalse(AppSettings(latestVersion = "0.5.0").updateAvailable("0.4.0"))
        assertTrue(AppSettings(checkForUpdates = true, latestVersion = "0.5.0").updateAvailable("0.4.0"))
        assertFalse(AppSettings(checkForUpdates = true, latestVersion = "0.4.0").updateAvailable("0.4.0"))
        assertFalse(AppSettings(checkForUpdates = true).updateAvailable("0.4.0"))
    }

    @Test
    fun cleanupRulesAreOffByDefault() {
        assertFalse(AppSettings().anyCleanupRule)
        assertTrue(AppSettings(otpAutoDelete = true).anyCleanupRule)
        assertTrue(AppSettings(promoRetentionDays = 30).anyCleanupRule)
        assertTrue(AppSettings(blockedRetentionDays = 7).anyCleanupRule)
    }

    @Test
    fun clockFollowsTheSetting() {
        val afternoon = TimeFormat.startOfToday() + (13 * 60 + 45) * 60_000L
        assertEquals("13:45", TimeFormat.time(afternoon, hour24 = true))
        assertTrue(TimeFormat.time(afternoon, hour24 = false).startsWith("1:45"))
    }
}
