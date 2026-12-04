package com.textidy.app.classify

import com.textidy.app.data.model.Category
import com.textidy.app.data.model.MessageKind

data class RecentMessage(val body: String, val outgoing: Boolean)

/**
 * Rule-based, on-device message classifier. No network, no model download: it looks at the
 * sender, the TRAI header suffix and a weighted keyword score.
 */
object MessageClassifier {

    private val transactionalWords = Regex(
        "\\b(debited|credited|debit|credit|a/c|acct|account|txn|transaction|upi|imps|neft|rtgs|" +
            "avl\\.? bal|available balance|balance|bill|due|payment|paid|received|refund(ed)?|" +
            "order(ed)?|shipped|delivered|dispatched|out for delivery|pnr|booking|booked|ticket|" +
            "flight|train|recharged|statement|emi|policy|premium|appointment|invoice|receipt|" +
            "transferred|withdrawn|atm|spent|purchase)\\b",
        RegexOption.IGNORE_CASE,
    )

    private val promotionalWords = Regex(
        "\\b(offers?|sale|discount|cashback|deals?|free|win|won|winner|prize|lucky|hurry|" +
            "limited (period|time)|exclusive|coupon|voucher|shop now|buy now|order now|book now|" +
            "click|visit|register now|apply now|pre-?approved|loan up ?to|up ?to|t&c|tnc|" +
            "unsubscribe|to stop|opt[- ]?out|lowest price|best price|extra|bonanza|festive|grab|" +
            "enjoy|subscribe|download|install|congratulations|reward|gift)\\b",
        RegexOption.IGNORE_CASE,
    )

    private val percentOff = Regex("\\d{1,2}\\s?%", RegexOption.IGNORE_CASE)
    private val link = Regex("(https?://|www\\.)\\S+|\\b[a-z0-9-]+\\.(ly|link|me|in|com|co|app)/\\S*", RegexOption.IGNORE_CASE)
    private val amount = Regex("(rs\\.?|inr|₹)\\s?\\d", RegexOption.IGNORE_CASE)

    fun promotionScore(body: String): Int {
        var score = distinctMatches(promotionalWords, body)
        if (percentOff.containsMatchIn(body)) score += 2
        if (link.containsMatchIn(body)) score += 1
        return score
    }

    fun transactionScore(body: String): Int = distinctMatches(transactionalWords, body)

    fun classify(address: String, body: String): MessageKind {
        if (OtpExtractor.extract(body) != null) return MessageKind.OTP
        val promo = promotionScore(body)
        val txn = transactionScore(body)

        if (!SenderInfo.isBusiness(address)) {
            return when {
                promo >= 3 && promo > txn -> MessageKind.PROMOTION
                txn >= 3 && txn > promo && amount.containsMatchIn(body) -> MessageKind.TRANSACTION
                else -> MessageKind.PERSONAL
            }
        }

        when (SenderInfo.traiSuffix(address)) {
            'P' -> return MessageKind.PROMOTION
            'T', 'S', 'G' -> return MessageKind.TRANSACTION
        }
        return if (promo > txn) MessageKind.PROMOTION else MessageKind.TRANSACTION
    }

    /**
     * Picks the inbox tab for a conversation from its most recent messages (newest first).
     */
    fun categorize(address: String, recent: List<RecentMessage>, isContact: Boolean): Category {
        if (isContact) return Category.PERSONAL
        val business = SenderInfo.isBusiness(address)
        if (!business && recent.any { it.outgoing }) return Category.PERSONAL

        val kinds = recent.filter { !it.outgoing }.map { classify(address, it.body) }
        if (kinds.isEmpty()) return if (business) Category.TRANSACTIONS else Category.PERSONAL

        if (!business) {
            return when {
                kinds.all { it == MessageKind.PROMOTION } -> Category.PROMOTIONS
                kinds.all { it == MessageKind.OTP || it == MessageKind.TRANSACTION } -> Category.TRANSACTIONS
                else -> Category.PERSONAL
            }
        }

        when (SenderInfo.traiSuffix(address)) {
            'P' -> return Category.PROMOTIONS
            'T', 'S', 'G' -> return Category.TRANSACTIONS
        }
        val promotions = kinds.count { it == MessageKind.PROMOTION }
        return if (promotions * 2 > kinds.size) Category.PROMOTIONS else Category.TRANSACTIONS
    }

    private fun distinctMatches(regex: Regex, body: String): Int =
        regex.findAll(body).map { it.value.lowercase() }.toSet().size
}
