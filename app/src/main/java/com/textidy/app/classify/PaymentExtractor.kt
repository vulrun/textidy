package com.textidy.app.classify

import java.math.BigDecimal
import java.math.RoundingMode

/** Money that has already moved: how much, which way and, when the message says, which account. */
data class Payment(val direction: Direction, val amount: BigDecimal, val account: String?) {
    enum class Direction { DEBIT, CREDIT }

    /** Rupees with Indian digit grouping, paise only when there are any: ₹1,25,000 or ₹411.82. */
    val formattedAmount: String
        get() {
            // Grouped by hand: java.text on the JVM ignores the 2-digit groups of en-IN.
            val decimals = if (amount.stripTrailingZeros().scale() > 0) 2 else 0
            val parts = amount.setScale(decimals, RoundingMode.HALF_UP).toPlainString().split('.')
            val whole = parts[0]
            val grouped = if (whole.length <= 3) whole else
                whole.dropLast(3).reversed().chunked(2).joinToString(",").reversed() + "," + whole.takeLast(3)
            return "₹" + grouped + (parts.getOrNull(1)?.let { ".$it" } ?: "")
        }
}

/**
 * Finds a completed debit or credit in a bank, card, wallet or UPI message.
 *
 * The message needs a past-tense money verb ("debited", "spent", "credited"…), a rupee amount and
 * a word that ties it to an account, card or UPI. Bills, requests, failed attempts and future
 * debits ("will be debited") give null, so only money that really moved is shown as a payment.
 * Balances and limits ("Avl Bal Rs 5,000") are never taken as the amount.
 */
object PaymentExtractor {

    private val debit = Regex(
        "\\b(?:debited|spent|withdrawn|deducted|charged|paid|purchased?|used (?:for|at))\\b|\\bsent(?=\\s*(?:rs|inr|₹))",
        RegexOption.IGNORE_CASE,
    )

    private val credit = Regex(
        "\\b(credited|deposited|received|refund(?:ed)?|reversed|added)\\b",
        RegexOption.IGNORE_CASE,
    )

    private val accountContext = Regex(
        "\\b(a/c|acct|account|card|upi|vpa|wallet|bank|imps|neft|rtgs)\\b",
        RegexOption.IGNORE_CASE,
    )

    private val notDone = Regex(
        "\\b(will be|to be|would be|shall be|is due|are due|due (?:on|by|date)|requests?|requested|" +
            "requesting|collect|failed|declined|unsuccessful|not been|could not|insufficient|initiated|pending)\\b",
        RegexOption.IGNORE_CASE,
    )

    private val amount = Regex("(?:rs\\.?|inr|₹)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)", RegexOption.IGNORE_CASE)

    /** Words just before an amount that make it a balance or limit, not the payment. */
    private val balanceBefore = Regex(
        "(bal|balance|limit|outstanding|total due|min(?:imum)? due)[^0-9]{0,12}$",
        RegexOption.IGNORE_CASE,
    )

    private val maskedAccount = Regex(
        "(?<![A-Za-z0-9])[xX*•]+\\s?(\\d{3,6})(?!\\d)|\\bending\\s+(?:with\\s+|in\\s+)?(\\d{3,6})(?!\\d)",
        RegexOption.IGNORE_CASE,
    )

    fun extract(body: String): Payment? {
        if (notDone.containsMatchIn(body) || !accountContext.containsMatchIn(body)) return null

        val debitAt = debit.find(body)?.range?.first
        val creditAt = credit.find(body)?.range?.first
        val (direction, keywordAt) = when {
            debitAt != null && (creditAt == null || debitAt < creditAt) -> Payment.Direction.DEBIT to debitAt
            creditAt != null -> Payment.Direction.CREDIT to creditAt
            else -> return null
        }

        val value = amount.findAll(body)
            .filterNot { balanceBefore.containsMatchIn(body.substring(maxOf(0, it.range.first - 25), it.range.first)) }
            .minByOrNull { kotlin.math.abs(it.range.first - keywordAt) }
            ?.groupValues?.get(1)
            ?.trimEnd('.', ',')
            ?.replace(",", "")
            ?.toBigDecimalOrNull()
            ?.takeIf { it.signum() > 0 }
            ?: return null

        val account = maskedAccount.find(body)?.let { m -> m.groupValues.drop(1).firstOrNull { it.isNotEmpty() } }
        return Payment(direction, value, account?.takeLast(4))
    }
}
