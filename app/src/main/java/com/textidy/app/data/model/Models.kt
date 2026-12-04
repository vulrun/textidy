package com.textidy.app.data.model

/** The inbox tabs. */
enum class Category(val label: String) {
    PERSONAL("Personal"),
    TRANSACTIONS("Transactions"),
    PROMOTIONS("Promotions"),
}

/** What a single message looks like to the classifier. */
enum class MessageKind { PERSONAL, OTP, TRANSACTION, PROMOTION }

/** Values of the `type` column in the system SMS provider. */
object SmsType {
    const val INBOX = 1
    const val SENT = 2
    const val DRAFT = 3
    const val OUTBOX = 4
    const val FAILED = 5
    const val QUEUED = 6
}

/** Values of the `status` column (delivery reports) in the system SMS provider. */
object SmsStatus {
    const val NONE = -1
    const val COMPLETE = 0
    const val PENDING = 32
    const val FAILED = 64
}

data class SmsMessage(
    val id: Long,
    val threadId: Long,
    val address: String,
    val body: String,
    val date: Long,
    val type: Int,
    val read: Boolean,
    val status: Int,
    val subId: Int,
) {
    val isIncoming: Boolean get() = type == SmsType.INBOX
    val isFailed: Boolean get() = type == SmsType.FAILED
    val isSending: Boolean get() = type == SmsType.OUTBOX || type == SmsType.QUEUED
    val isDelivered: Boolean get() = type == SmsType.SENT && status == SmsStatus.COMPLETE
}

/**
 * One row in the inbox. Messages are grouped by sender rather than by system thread, so a bank
 * that writes from "AX-HDFCBK" and "VM-HDFCBK" shows up once.
 */
data class Conversation(
    val key: String,
    val threadIds: List<Long>,
    val address: String,
    val title: String,
    val snippet: String,
    val date: Long,
    val unreadCount: Int,
    val category: Category,
    val isBusiness: Boolean,
    val lastMessageOutgoing: Boolean,
    val otp: String?,
)
