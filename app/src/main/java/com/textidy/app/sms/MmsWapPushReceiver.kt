package com.textidy.app.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.textidy.app.appContainer

/**
 * Android requires a default SMS app to accept MMS notifications. Downloading and showing MMS
 * is on the roadmap (see README); until then we tell the user one arrived instead of
 * dropping it silently.
 */
class MmsWapPushReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        context.appContainer.notifier.showUnsupportedMms()
    }
}
