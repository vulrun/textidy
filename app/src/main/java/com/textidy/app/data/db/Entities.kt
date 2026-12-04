package com.textidy.app.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** The user moved a sender to a different inbox tab. */
@Entity(tableName = "sender_override")
data class SenderOverride(
    @PrimaryKey val senderKey: String,
    val category: String,
)

/** Messages from blocked senders are kept but hidden and never notify. */
@Entity(tableName = "blocked_sender")
data class BlockedSender(
    @PrimaryKey val senderKey: String,
    val address: String,
    val blockedAt: Long,
)

object ReminderStatus {
    const val PENDING = "PENDING"
    const val DONE = "DONE"
}

@Entity(tableName = "reminder", indices = [Index(value = ["messageId"], unique = true)])
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Provider id of the message it came from; null for manual or restored reminders. */
    val messageId: Long?,
    val conversationKey: String?,
    val sender: String,
    val type: String,
    val title: String,
    val amount: String?,
    /** Local midnight of the due day, epoch millis. */
    val dueDate: Long,
    val status: String = ReminderStatus.PENDING,
    val createdAt: Long,
)

/** A copy of the text is kept so starred messages survive in the Starred list. */
@Entity(tableName = "starred_message")
data class StarredMessage(
    @PrimaryKey val messageId: Long,
    val conversationKey: String,
    val address: String,
    val body: String,
    val date: Long,
    val starredAt: Long,
)
