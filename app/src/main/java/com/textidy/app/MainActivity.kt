package com.textidy.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.format.DateFormat
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.textidy.app.data.AppSettings
import com.textidy.app.ui.AppRoot
import com.textidy.app.ui.theme.TextidyTheme
import com.textidy.app.ui.theme.isDark
import com.textidy.app.ui.util.TimeFormat
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    /** Intents (notification taps, sms: links, shares) waiting to be routed by the UI. */
    private val pendingIntent = MutableStateFlow<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) pendingIntent.value = intent

        setContent {
            val settings by appContainer.settings.settings.collectAsStateWithLifecycle(AppSettings())
            val dark = settings.theme.isDark()
            DisposableEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                    navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { dark },
                )
                onDispose {}
            }
            val hour24 = settings.use24Hour ?: DateFormat.is24HourFormat(this)
            TimeFormat.use24Hour = hour24
            TextidyTheme(
                theme = settings.theme,
                dynamicColor = settings.dynamicColor,
                pureBlack = settings.pureBlack,
                textScale = settings.textSize.scale,
                hour24 = hour24,
            ) {
                AppRoot(intents = pendingIntent, onIntentHandled = { pendingIntent.value = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingIntent.value = intent
    }

    private companion object {
        val LIGHT_SCRIM = Color.argb(0xE6, 0xFF, 0xFF, 0xFF)
        val DARK_SCRIM = Color.argb(0x80, 0x1B, 0x1B, 0x1B)
    }
}
