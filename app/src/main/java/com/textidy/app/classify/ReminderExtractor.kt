package com.textidy.app.classify

import java.time.DateTimeException
import java.time.LocalDate
import kotlin.math.abs

enum class ReminderType { BILL, TRAVEL, EVENT, CUSTOM }

data class ReminderCandidate(
    val type: ReminderType,
    val title: String,
    val dueDate: LocalDate,
    val amount: String?,
)

/**
 * Spots bill due dates, journeys and appointments in transactional messages.
 * Dates are read day-first (15/12/2026), as used in India and most of the world.
 */
object ReminderExtractor {

    private val billTrigger = Regex("\\b(due|pay by|payable by|last date|pay before)\\b", RegexOption.IGNORE_CASE)
    private val ignoreIfPaid = Regex("(please )?(ignore|disregard)[^.]{0,40}?paid", RegexOption.IGNORE_CASE)
    private val billSettled = Regex(
        "\\b(paid|received|successful(ly)?|thank you for (your )?payment|has been credited)\\b",
        RegexOption.IGNORE_CASE,
    )
    private val travelTrigger = Regex(
        "\\b(pnr|flight|boarding|departure|doj|date of journey|journey date|check-?in)\\b",
        RegexOption.IGNORE_CASE,
    )
    private val eventTrigger = Regex(
        "\\b(appointment|scheduled (for|on)|slot|reservation|booking confirmed)\\b",
        RegexOption.IGNORE_CASE,
    )
    private val amountRegex = Regex("(?:rs\\.?|inr|₹)\\s?([0-9][0-9,]*(?:\\.[0-9]{1,2})?)", RegexOption.IGNORE_CASE)
    private val pnrRegex = Regex("\\bpnr\\b\\s*(?:no\\.?|number|:|-)?\\s*:?\\s*([A-Z0-9]{5,10})\\b", RegexOption.IGNORE_CASE)

    fun extract(body: String, received: LocalDate): ReminderCandidate? {
        val dates = DateFinder.find(body, received)
        if (dates.isEmpty()) return null

        val cleaned = ignoreIfPaid.replace(body, "")
        val amount = amountRegex.find(body)?.groupValues?.get(1)?.trimEnd('.', ',')

        billTrigger.find(cleaned)?.let { trigger ->
            if (!billSettled.containsMatchIn(cleaned)) {
                pick(dates, trigger.range.first, received)?.let { date ->
                    return ReminderCandidate(ReminderType.BILL, "Payment due", date, amount)
                }
            }
        }

        travelTrigger.find(body)?.let { trigger ->
            pick(dates, trigger.range.first, received)?.let { date ->
                val pnr = pnrRegex.find(body)?.groupValues?.get(1)?.takeIf { code -> code.any { it.isDigit() } }
                val title = if (pnr != null) "Journey · PNR ${pnr.uppercase()}" else "Journey"
                return ReminderCandidate(ReminderType.TRAVEL, title, date, null)
            }
        }

        eventTrigger.find(body)?.let { trigger ->
            pick(dates, trigger.range.first, received)?.let { date ->
                return ReminderCandidate(ReminderType.EVENT, "Appointment", date, null)
            }
        }
        return null
    }

    /** Prefers the first future date after the trigger word, otherwise the nearest future date. */
    private fun pick(dates: List<FoundDate>, triggerPos: Int, received: LocalDate): LocalDate? {
        val future = dates.filter { !it.date.isBefore(received) }
        if (future.isEmpty()) return null
        return future.firstOrNull { it.position >= triggerPos }?.date
            ?: future.minByOrNull { abs(it.position - triggerPos) }?.date
    }
}

internal data class FoundDate(val position: Int, val date: LocalDate)

internal object DateFinder {
    private const val MONTHS = "jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec"

    private val numeric = Regex("\\b(\\d{1,2})[-/.](\\d{1,2})[-/.](\\d{4}|\\d{2})\\b")
    private val iso = Regex("\\b(\\d{4})-(\\d{1,2})-(\\d{1,2})\\b")
    private val dayMonth = Regex(
        "\\b(\\d{1,2})(?:st|nd|rd|th)?[\\s-]*($MONTHS)[a-z]*\\.?[\\s,-]*(\\d{4}|\\d{2})?(?![:\\d])",
        RegexOption.IGNORE_CASE,
    )
    private val monthDay = Regex(
        "\\b($MONTHS)[a-z]*\\.?\\s+(\\d{1,2})(?:st|nd|rd|th)?(?:,?\\s*(\\d{4}))?\\b",
        RegexOption.IGNORE_CASE,
    )

    fun find(text: String, received: LocalDate): List<FoundDate> {
        val found = mutableListOf<Pair<IntRange, LocalDate>>()

        numeric.findAll(text).forEach { m ->
            build(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3], received)
                ?.let { found += m.range to it }
        }
        iso.findAll(text).forEach { m ->
            safeDate(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())
                ?.let { found += m.range to it }
        }
        dayMonth.findAll(text).forEach { m ->
            build(m.groupValues[1].toInt(), monthIndex(m.groupValues[2]), m.groupValues[3].ifEmpty { null }, received)
                ?.let { found += m.range to it }
        }
        monthDay.findAll(text).forEach { m ->
            build(m.groupValues[2].toInt(), monthIndex(m.groupValues[1]), m.groupValues[3].ifEmpty { null }, received)
                ?.let { found += m.range to it }
        }

        // Keep the earliest match where patterns overlap.
        val result = mutableListOf<FoundDate>()
        var lastEnd = -1
        for ((range, date) in found.sortedBy { it.first.first }) {
            if (range.first > lastEnd) {
                result += FoundDate(range.first, date)
                lastEnd = range.last
            }
        }
        return result
    }

    private fun build(day: Int, month: Int, yearRaw: String?, received: LocalDate): LocalDate? {
        if (yearRaw == null) {
            val candidate = safeDate(received.year, month, day) ?: return null
            // "5 Jan" read in late December means next January.
            return if (candidate.isBefore(received.minusDays(60))) candidate.plusYears(1) else candidate
        }
        val year = yearRaw.toInt().let { if (yearRaw.length == 2) 2000 + it else it }
        return safeDate(year, month, day)
    }

    private fun monthIndex(name: String): Int =
        MONTHS.split('|').indexOf(name.lowercase().take(3)) + 1

    private fun safeDate(year: Int, month: Int, day: Int): LocalDate? =
        try {
            LocalDate.of(year, month, day)
        } catch (e: DateTimeException) {
            null
        }
}
