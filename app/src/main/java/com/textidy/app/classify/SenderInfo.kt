package com.textidy.app.classify

/**
 * Helpers for reasoning about who sent a message.
 *
 * Business senders in India use registered headers such as `AX-HDFCBK` or, since the 2024 TRAI
 * rules, `AX-HDFCBK-S` where the last letter says what kind of message it is:
 * P = promotional, S = service, T = transactional, G = government.
 */
object SenderInfo {

    private val header = Regex("^[A-Z]{2}-([A-Z0-9]{3,11})(?:-([PSTG]))?$", RegexOption.IGNORE_CASE)

    /** Alphanumeric senders and short codes are businesses; normal phone numbers are people. */
    fun isBusiness(address: String): Boolean {
        val a = address.trim()
        if (a.isEmpty()) return false
        if (a.any { it.isLetter() }) return true
        val digits = a.count { it.isDigit() }
        return digits in 1..6
    }

    /** True when you can reply by SMS. Alphanumeric senders cannot receive messages. */
    fun canReply(address: String): Boolean {
        val a = address.trim()
        return a.isNotEmpty() && a.none { it.isLetter() } && a.any { it.isDigit() }
    }

    /** The TRAI suffix of a header (`AX-HDFCBK-S` gives 'S'), or null. */
    fun traiSuffix(address: String): Char? =
        header.matchEntire(address.trim())
            ?.groupValues?.get(2)
            ?.takeIf { it.isNotEmpty() }
            ?.uppercase()?.first()

    /** "VM-HDFCBK" and "AX-HDFCBK-S" both become "HDFCBK". */
    fun businessName(address: String): String {
        val a = address.trim()
        header.matchEntire(a)?.let { return it.groupValues[1].uppercase() }
        return a.uppercase()
    }

    /**
     * Stable identity for grouping messages into one conversation, blocking and categorising.
     * Businesses: `b:<NAME>`. People: `p:<last 10 digits>` so +91 98765 43210 and 9876543210 match.
     */
    fun senderKey(address: String): String {
        if (isBusiness(address)) return "b:" + businessName(address)
        val digits = address.filter { it.isDigit() }
        return "p:" + if (digits.length > 10) digits.takeLast(10) else digits
    }

    /** Best-effort address for a key when no message is available yet. */
    fun addressFromKey(key: String): String = key.substringAfter(':')

    fun displayName(address: String): String =
        if (isBusiness(address)) businessName(address) else address.trim()
}
