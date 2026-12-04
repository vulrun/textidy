package com.textidy.app.classify

import kotlin.math.abs

/**
 * Finds one-time passwords in message text.
 *
 * A message must mention an OTP-like keyword, and the code chosen is the standalone
 * 4–8 digit number (or `123-456` pair) closest to that keyword. Numbers that look like money,
 * masked account numbers (`XX1234`), dates or times are ignored.
 */
object OtpExtractor {

    private val keyword = Regex(
        "\\botp(?![a-z])|one[- ]?time[- ]?(?:pass(?:word|code)?|pin|code)|verification|verify|" +
            "security code|auth(?:entication)? code|login code|access code|confirmation code|" +
            "passcode|\\b2fa\\b|\\bpin\\b(?!\\s*code)|" +
            "(?<!(?:promo|coupon|discount|referral|pin)\\s?)\\bcode\\b",
        RegexOption.IGNORE_CASE,
    )

    private val candidate = Regex("\\d{3}[- ]\\d{3}|\\d{4,8}")

    private val currencyBefore = Regex("(rs\\.?|inr|usd|₹|\\$)\\s*$", RegexOption.IGNORE_CASE)

    fun extract(body: String): String? {
        val keywordPositions = keyword.findAll(body).map { it.range.first }.toList()
        if (keywordPositions.isEmpty()) return null

        var best: String? = null
        var bestDistance = Int.MAX_VALUE
        for (match in candidate.findAll(body)) {
            val start = match.range.first
            val end = match.range.last + 1
            if (!isStandalone(body, start, end)) continue
            val prefix = body.substring(maxOf(0, start - 5), start)
            if (currencyBefore.containsMatchIn(prefix)) continue

            val distance = keywordPositions.minOf { abs(it - start) }
            if (distance < bestDistance) {
                bestDistance = distance
                best = match.value.filter { it.isDigit() }
            }
        }
        return best
    }

    private fun isStandalone(text: String, start: Int, end: Int): Boolean {
        val before = text.getOrNull(start - 1)
        val after = text.getOrNull(end)

        if (before != null) {
            if (before.isLetterOrDigit()) return false
            if (before == '-') {
                // Accept a single-letter prefix like "G-123456"; reject "12-123456" or "AB-1234".
                val letter = text.getOrNull(start - 2)
                val beforeLetter = text.getOrNull(start - 3)
                if (letter == null || !letter.isLetter()) return false
                if (beforeLetter != null && beforeLetter.isLetterOrDigit()) return false
            }
            if (before in ".,/+₹$*#") return false
        }

        if (after != null) {
            if (after.isLetterOrDigit() || after == '%') return false
            val next = text.getOrNull(end + 1)
            if (after in ".,/-:" && next != null && next.isDigit()) return false
        }
        return true
    }
}
