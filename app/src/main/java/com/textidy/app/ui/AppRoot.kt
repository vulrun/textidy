package com.textidy.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.textidy.app.appContainer
import com.textidy.app.notify.Notifier
import com.textidy.app.sms.DefaultSmsHelper
import com.textidy.app.sms.SmsUri
import com.textidy.app.ui.blocked.BlockedScreen
import com.textidy.app.ui.compose.NewMessageScreen
import com.textidy.app.ui.conversation.ConversationScreen
import com.textidy.app.ui.inbox.InboxScreen
import com.textidy.app.ui.inbox.UnreadScreen
import com.textidy.app.ui.onboarding.OnboardingScreen
import com.textidy.app.ui.reminders.RemindersScreen
import com.textidy.app.ui.search.SearchScreen
import com.textidy.app.ui.settings.SettingsScreen
import kotlinx.coroutines.flow.StateFlow

object Routes {
    const val INBOX = "inbox"
    const val CONVERSATION = "conversation/{key}?address={address}"
    const val COMPOSE = "compose?to={to}&body={body}"
    const val SEARCH = "search"
    const val REMINDERS = "reminders"
    const val UNREAD = "unread"
    const val BLOCKED = "blocked"
    const val SETTINGS = "settings"

    fun conversation(key: String, address: String? = null): String =
        "conversation/${Uri.encode(key)}" + (address?.let { "?address=${Uri.encode(it)}" } ?: "")

    fun compose(to: String? = null, body: String? = null): String {
        val params = buildList {
            if (!to.isNullOrBlank()) add("to=${Uri.encode(to)}")
            if (!body.isNullOrBlank()) add("body=${Uri.encode(body)}")
        }
        return "compose" + if (params.isEmpty()) "" else "?" + params.joinToString("&")
    }
}

@Composable
fun AppRoot(intents: StateFlow<Intent?>, onIntentHandled: () -> Unit) {
    val context = LocalContext.current
    val container = context.appContainer
    var isDefault by remember { mutableStateOf(DefaultSmsHelper.isDefault(context)) }
    var canRead by remember { mutableStateOf(container.smsRepository.hasReadPermission()) }

    LifecycleResumeEffect(Unit) {
        isDefault = DefaultSmsHelper.isDefault(context)
        canRead = container.smsRepository.hasReadPermission()
        onPauseOrDispose { }
    }

    val roleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        isDefault = DefaultSmsHelper.isDefault(context)
        canRead = container.smsRepository.hasReadPermission()
    }
    val requestDefault: () -> Unit = { roleLauncher.launch(DefaultSmsHelper.requestIntent(context)) }

    // Contacts (names instead of numbers) and notifications are optional; ask once we can read SMS.
    val optionalLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        container.contacts.clearCache()
    }
    var askedOptional by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(canRead) {
        if (canRead && !askedOptional) {
            askedOptional = true
            val wanted = buildList {
                add(Manifest.permission.READ_CONTACTS)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
            }
            val missing = wanted.filter {
                ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
            }
            if (missing.isNotEmpty()) optionalLauncher.launch(missing.toTypedArray())
        }
    }

    val readLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        canRead = container.smsRepository.hasReadPermission()
    }

    if (!canRead) {
        OnboardingScreen(
            onSetDefault = requestDefault,
            onBrowse = { readLauncher.launch(arrayOf(Manifest.permission.READ_SMS)) },
        )
        return
    }

    val nav = rememberNavController()
    AppNavHost(nav, readOnly = !isDefault, onSetDefault = requestDefault)

    val pending by intents.collectAsStateWithLifecycle()
    LaunchedEffect(pending) {
        val intent = pending ?: return@LaunchedEffect
        route(intent, nav)
        onIntentHandled()
    }
}

@Composable
private fun AppNavHost(nav: NavHostController, readOnly: Boolean, onSetDefault: () -> Unit) {
    // Shared-axis style: a short slide with a fade, quicker than the default cross-fade.
    val spec = tween<IntOffset>(durationMillis = 320, easing = FastOutSlowInEasing)
    val fade = tween<Float>(durationMillis = 220)
    NavHost(
        navController = nav,
        startDestination = Routes.INBOX,
        enterTransition = { slideInHorizontally(spec) { it / 8 } + fadeIn(fade) },
        exitTransition = { slideOutHorizontally(spec) { -it / 8 } + fadeOut(fade) },
        popEnterTransition = { slideInHorizontally(spec) { -it / 8 } + fadeIn(fade) },
        popExitTransition = { slideOutHorizontally(spec) { it / 8 } + fadeOut(fade) },
    ) {
        composable(Routes.INBOX) {
            InboxScreen(
                readOnly = readOnly,
                onSetDefault = onSetDefault,
                onOpenConversation = { nav.navigate(Routes.conversation(it)) },
                onCompose = { nav.navigate(Routes.compose()) },
                onSearch = { nav.navigate(Routes.SEARCH) },
                onReminders = { nav.navigate(Routes.REMINDERS) },
                onUnread = { nav.navigate(Routes.UNREAD) },
                onBlocked = { nav.navigate(Routes.BLOCKED) },
                onSettings = { nav.navigate(Routes.SETTINGS) },
            )
        }
        composable(
            Routes.CONVERSATION,
            arguments = listOf(
                navArgument("key") { type = NavType.StringType },
                navArgument("address") { type = NavType.StringType; nullable = true; defaultValue = null },
            ),
        ) { entry ->
            ConversationScreen(
                conversationKey = entry.arguments?.getString("key").orEmpty(),
                initialAddress = entry.arguments?.getString("address"),
                readOnly = readOnly,
                onSetDefault = onSetDefault,
                onBack = { nav.popBackStack() },
            )
        }
        composable(
            Routes.COMPOSE,
            arguments = listOf(
                navArgument("to") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("body") { type = NavType.StringType; nullable = true; defaultValue = null },
            ),
        ) { entry ->
            NewMessageScreen(
                initialTo = entry.arguments?.getString("to").orEmpty(),
                initialBody = entry.arguments?.getString("body").orEmpty(),
                readOnly = readOnly,
                onSetDefault = onSetDefault,
                onBack = { nav.popBackStack() },
                onOpenConversation = { key, address ->
                    nav.navigate(Routes.conversation(key, address)) {
                        popUpTo(Routes.COMPOSE) { inclusive = true }
                    }
                },
            )
        }
        composable(Routes.SEARCH) {
            SearchScreen(onBack = { nav.popBackStack() }, onOpenConversation = { nav.navigate(Routes.conversation(it)) })
        }
        composable(Routes.REMINDERS) {
            RemindersScreen(onBack = { nav.popBackStack() }, onOpenConversation = { nav.navigate(Routes.conversation(it)) })
        }
        composable(Routes.UNREAD) {
            UnreadScreen(
                readOnly = readOnly,
                onBack = { nav.popBackStack() },
                onOpenConversation = { nav.navigate(Routes.conversation(it)) },
            )
        }
        composable(Routes.BLOCKED) {
            BlockedScreen(onBack = { nav.popBackStack() }, onOpenConversation = { nav.navigate(Routes.conversation(it)) })
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(readOnly = readOnly, onSetDefault = onSetDefault, onBack = { nav.popBackStack() })
        }
    }
}

/** Sends an incoming intent (notification tap, sms: link, share) to the right screen. */
private fun route(intent: Intent, nav: NavHostController) {
    intent.getStringExtra(Notifier.EXTRA_CONVERSATION_KEY)?.let { key ->
        nav.navigate(Routes.conversation(key)) { launchSingleTop = true }
        return
    }
    val data = intent.data
    when (intent.action) {
        Intent.ACTION_SENDTO, Intent.ACTION_VIEW, Intent.ACTION_SEND -> {
            if (data != null && data.scheme in SmsUri.schemes) {
                val to = SmsUri.recipients(data).joinToString(", ")
                val body = intent.getStringExtra("sms_body")
                    ?: SmsUri.body(data)
                    ?: intent.getStringExtra(Intent.EXTRA_TEXT)
                nav.navigate(Routes.compose(to, body))
            } else if (intent.action == Intent.ACTION_SEND) {
                intent.getStringExtra(Intent.EXTRA_TEXT)?.let { nav.navigate(Routes.compose(body = it)) }
            }
        }
    }
}
