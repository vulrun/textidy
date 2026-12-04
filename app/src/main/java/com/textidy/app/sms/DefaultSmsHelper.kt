package com.textidy.app.sms

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Telephony

object DefaultSmsHelper {

    fun isDefault(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            context.getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_SMS) == true
        } else {
            Telephony.Sms.getDefaultSmsPackage(context) == context.packageName
        }

    /** Intent that asks the user to make this app the default SMS app. */
    fun requestIntent(context: Context): Intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            context.getSystemService(RoleManager::class.java).createRequestRoleIntent(RoleManager.ROLE_SMS)
        } else {
            Intent(Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT)
                .putExtra(Telephony.Sms.Intents.EXTRA_PACKAGE_NAME, context.packageName)
        }
}

/** Parses `sms:`, `smsto:`, `mms:` and `mmsto:` URIs. */
object SmsUri {
    val schemes = setOf("sms", "smsto", "mms", "mmsto")

    fun recipients(uri: Uri): List<String> {
        val raw = uri.encodedSchemeSpecificPart?.substringBefore('?') ?: return emptyList()
        return raw.split(',', ';')
            .map { Uri.decode(it).trim() }
            .filter { it.isNotEmpty() }
    }

    fun body(uri: Uri): String? {
        val query = uri.encodedSchemeSpecificPart?.substringAfter('?', "") ?: return null
        return query.split('&')
            .firstOrNull { it.startsWith("body=") }
            ?.removePrefix("body=")
            ?.let { Uri.decode(it) }
    }
}
