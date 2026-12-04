package com.textidy.app.ui.util

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import android.widget.Toast
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object TimeFormat {
    private val zone: ZoneId get() = ZoneId.systemDefault()
    private val dayMonth = DateTimeFormatter.ofPattern("d MMM")
    private val shortDate = DateTimeFormatter.ofPattern("d/M/yy")
    private val weekdayDayMonth = DateTimeFormatter.ofPattern("EEE, d MMM")
    private val fullDate = DateTimeFormatter.ofPattern("d MMM yyyy")
    private val time24 = DateTimeFormatter.ofPattern("HH:mm")
    private val time12 = DateTimeFormatter.ofPattern("h:mm a")

    /** Set by the activity from Settings; screens pass `LocalHour24.current` instead so they redraw. */
    @Volatile var use24Hour: Boolean = false

    private fun clock(hour24: Boolean) = if (hour24) time24 else time12

    fun localDate(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

    /** Inbox list: time today, "Yesterday", "4 Dec" this year, else "4/12/25". */
    fun short(millis: Long, hour24: Boolean = use24Hour): String {
        val dt = Instant.ofEpochMilli(millis).atZone(zone)
        val today = LocalDate.now(zone)
        val day = dt.toLocalDate()
        return when {
            day == today -> clock(hour24).format(dt)
            day == today.minusDays(1) -> "Yesterday"
            day.year == today.year -> dayMonth.format(dt)
            else -> shortDate.format(dt)
        }
    }

    fun time(millis: Long, hour24: Boolean = use24Hour): String =
        clock(hour24).format(Instant.ofEpochMilli(millis).atZone(zone))

    fun dayHeader(millis: Long): String {
        val day = localDate(millis)
        val today = LocalDate.now(zone)
        return when {
            day == today -> "Today"
            day == today.minusDays(1) -> "Yesterday"
            day.year == today.year -> weekdayDayMonth.format(day)
            else -> fullDate.format(day)
        }
    }

    fun dueLabel(millis: Long): String {
        val day = localDate(millis)
        val today = LocalDate.now(zone)
        return when {
            day == today -> "Due today"
            day == today.plusDays(1) -> "Due tomorrow"
            day.isBefore(today) -> "Was due ${if (day.year == today.year) weekdayDayMonth.format(day) else fullDate.format(day)}"
            day.year == today.year -> "Due ${weekdayDayMonth.format(day)}"
            else -> "Due ${fullDate.format(day)}"
        }
    }

    /** For sentences: "today", "yesterday", "on 4 Dec", "on 4 Dec 2025". */
    fun onDay(millis: Long): String {
        val day = localDate(millis)
        val today = LocalDate.now(zone)
        return when {
            day == today -> "today"
            day == today.minusDays(1) -> "yesterday"
            day.year == today.year -> "on ${dayMonth.format(day)}"
            else -> "on ${fullDate.format(day)}"
        }
    }

    fun startOfToday(): Long = LocalDate.now(zone).atStartOfDay(zone).toInstant().toEpochMilli()

    fun startOfDay(date: LocalDate): Long = date.atStartOfDay(zone).toInstant().toEpochMilli()
}

object ClipboardHelper {
    /** Copies text; OTPs are marked sensitive so Android hides them in the clipboard preview. */
    fun copy(context: Context, label: String, text: String, sensitive: Boolean = false) {
        val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
        val clip = ClipData.newPlainText(label, text)
        if (sensitive) {
            val key = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ClipDescription.EXTRA_IS_SENSITIVE
            } else {
                "android.content.extra.IS_SENSITIVE"
            }
            clip.description.extras = PersistableBundle().apply { putBoolean(key, true) }
        }
        clipboard.setPrimaryClip(clip)
        // Android 13+ shows its own "copied" confirmation.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
        }
    }
}
