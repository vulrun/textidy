package com.textidy.app.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** The newest published release: its version (0.4.1) and its GitHub page. */
data class Release(val version: String, val pageUrl: String)

/**
 * Asks GitHub for the newest Textidy release. This is the app's only use of the internet, and it
 * happens only when the user turns on Check for updates. The request carries no data about the
 * user or their messages.
 *
 * [sourceUrl] is the repository the build came from (Settings > Source code). Builds that don't
 * come from a GitHub repository can't check, and [canCheck] is false.
 */
class UpdateChecker(private val sourceUrl: String) {

    val canCheck: Boolean get() = apiUrl(sourceUrl) != null

    /** The newest release, or null if there is none. Throws [IOException] when GitHub can't be reached. */
    suspend fun latest(): Release? = withContext(Dispatchers.IO) {
        val api = apiUrl(sourceUrl) ?: return@withContext null
        val connection = URL(api).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            // GitHub's API requires a User-Agent; this one names nothing but the app.
            connection.setRequestProperty("User-Agent", "Textidy-update-check")
            when (connection.responseCode) {
                HttpURLConnection.HTTP_OK -> parse(connection.inputStream.bufferedReader().use { it.readText() })
                HttpURLConnection.HTTP_NOT_FOUND -> null // no releases yet
                else -> throw IOException("GitHub answered ${connection.responseCode}")
            }
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        private const val TIMEOUT_MS = 15_000

        /** GitHub's "latest release" endpoint for a https://github.com/owner/repo URL, else null. */
        fun apiUrl(sourceUrl: String): String? {
            val match = Regex("^https://github\\.com/([\\w.-]+)/([\\w.-]+?)(?:\\.git)?/?$").find(sourceUrl.trim())
                ?: return null
            val (owner, repo) = match.destructured
            return "https://api.github.com/repos/$owner/$repo/releases/latest"
        }

        /** Reads the version and page from a release, as GitHub's API returns it. */
        fun parse(json: String): Release? {
            val tag = Regex("\"tag_name\"\\s*:\\s*\"([^\"]+)\"").find(json)?.groupValues?.get(1) ?: return null
            // The release's own page; the author's profile also has an html_url.
            val page = Regex("\"html_url\"\\s*:\\s*\"(https://github\\.com/[^\"]+/releases/tag/[^\"]+)\"")
                .find(json)?.groupValues?.get(1) ?: return null
            return Release(tag.removePrefix("v"), page)
        }

        /** True when [latest] (0.4.1) is a higher version than [current] (0.4.0, or 0.4.0-debug). */
        fun isNewer(latest: String, current: String): Boolean {
            fun parts(version: String) = version.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
            val a = parts(latest)
            val b = parts(current)
            for (i in 0 until maxOf(a.size, b.size)) {
                val x = a.getOrElse(i) { 0 }
                val y = b.getOrElse(i) { 0 }
                if (x != y) return x > y
            }
            return false
        }
    }
}
