package com.textidy.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface MetaDao {
    // Inbox tab overrides
    @Query("SELECT * FROM sender_override")
    fun observeOverrides(): Flow<List<SenderOverride>>

    @Query("SELECT * FROM sender_override")
    suspend fun overrides(): List<SenderOverride>

    @Query("SELECT * FROM sender_override WHERE senderKey = :key")
    suspend fun override(key: String): SenderOverride?

    @Upsert
    suspend fun upsertOverride(override: SenderOverride)

    // Blocking
    @Query("SELECT * FROM blocked_sender ORDER BY blockedAt DESC")
    fun observeBlocked(): Flow<List<BlockedSender>>

    @Query("SELECT * FROM blocked_sender")
    suspend fun blocked(): List<BlockedSender>

    @Query("SELECT EXISTS(SELECT 1 FROM blocked_sender WHERE senderKey = :key)")
    suspend fun isBlocked(key: String): Boolean

    @Query("SELECT EXISTS(SELECT 1 FROM blocked_sender WHERE senderKey = :key)")
    fun observeIsBlocked(key: String): Flow<Boolean>

    @Upsert
    suspend fun block(sender: BlockedSender)

    @Query("DELETE FROM blocked_sender WHERE senderKey = :key")
    suspend fun unblock(key: String)

    // Starred
    @Query("SELECT * FROM starred_message ORDER BY date DESC")
    fun observeStarred(): Flow<List<StarredMessage>>

    @Query("SELECT * FROM starred_message")
    suspend fun starred(): List<StarredMessage>

    @Query("SELECT messageId FROM starred_message")
    fun observeStarredIds(): Flow<List<Long>>

    @Query("SELECT messageId FROM starred_message")
    suspend fun starredIds(): List<Long>

    @Upsert
    suspend fun star(message: StarredMessage)

    @Query("DELETE FROM starred_message WHERE messageId = :id")
    suspend fun unstar(id: Long)
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminder ORDER BY dueDate ASC")
    fun observeAll(): Flow<List<ReminderEntity>>

    @Query("SELECT COUNT(*) FROM reminder WHERE status = 'PENDING' AND dueDate >= :from")
    fun observeUpcomingCount(from: Long): Flow<Int>

    @Query("SELECT * FROM reminder")
    suspend fun all(): List<ReminderEntity>

    @Query("SELECT * FROM reminder WHERE id = :id")
    suspend fun get(id: Long): ReminderEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(reminder: ReminderEntity): Long

    @Query("UPDATE reminder SET status = :status WHERE id = :id")
    suspend fun setStatus(id: Long, status: String)

    @Query("DELETE FROM reminder WHERE id = :id")
    suspend fun delete(id: Long)
}
