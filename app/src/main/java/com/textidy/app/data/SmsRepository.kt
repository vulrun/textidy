package com.textidy.app.data

import android.Manifest
import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.database.Cursor
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Telephony
import android.util.Log
import androidx.core.content.ContextCompat
import com.textidy.app.classify.MessageClassifier
import com.textidy.app.classify.OtpExtractor
import com.textidy.app.classify.RecentMessage
import com.textidy.app.classify.SenderInfo
import com.textidy.app.data.model.Category
import com.textidy.app.data.model.Conversation
import com.textidy.app.data.model.SmsMessage
import com.textidy.app.data.model.SmsStatus
import com.textidy.app.data.model.SmsType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.withContext

/**
 * Reads and writes messages in the system SMS provider (`content://sms`).
 * Writing needs the app to be the default SMS app; reads only need READ_SMS.
 */
class SmsRepository(
    private val context: Context,
    private val contacts: ContactResolver,
) {
    private val resolver: ContentResolver get() = context.contentResolver
    private val smsUri: Uri = Telephony.Sms.CONTENT_URI

    private val messageProjection = arrayOf(
        Telephony.Sms._ID,
        Telephony.Sms.THREAD_ID,
        Telephony.Sms.ADDRESS,
        Telephony.Sms.BODY,
        Telephony.Sms.DATE,
        Telephony.Sms.TYPE,
        Telephony.Sms.READ,
        Telephony.Sms.STATUS,
        Telephony.Sms.SUBSCRIPTION_ID,
    )

    fun hasReadPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) ==
            PackageManager.PERMISSION_GRANTED

    /** Emits once immediately and again whenever any SMS changes. */
    fun changes(): Flow<Unit> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        runCatching { resolver.registerContentObserver(smsUri, true, observer) }
        trySend(Unit)
        awaitClose { runCatching { resolver.unregisterContentObserver(observer) } }
    }.conflate()

    suspend fun loadConversations(overrides: Map<String, Category>): List<Conversation> =
        withContext(Dispatchers.IO) {
            if (!hasReadPermission()) return@withContext emptyList()
            val builders = LinkedHashMap<String, ConversationBuilder>()
            val projection = arrayOf(
                Telephony.Sms.THREAD_ID, Telephony.Sms.ADDRESS, Telephony.Sms.BODY,
                Telephony.Sms.DATE, Telephony.Sms.TYPE, Telephony.Sms.READ,
            )
            query(smsUri, projection, "${Telephony.Sms.TYPE} != ${SmsType.DRAFT}", null, "${Telephony.Sms.DATE} DESC")
                ?.use { c ->
                    val keys = HashMap<String, String>()
                    while (c.moveToNext()) {
                        val address = c.getString(1)?.takeIf { it.isNotBlank() } ?: continue
                        val key = keys.getOrPut(address) { SenderInfo.senderKey(address) }
                        val type = c.getInt(4)
                        val incoming = type == SmsType.INBOX
                        val builder = builders.getOrPut(key) {
                            ConversationBuilder(key, address, c.getLong(3), c.getString(2).orEmpty(), !incoming)
                        }
                        builder.threadIds += c.getLong(0)
                        if (incoming && c.getInt(5) == 0) builder.unread++
                        if (builder.recent.size < RECENT_FOR_CLASSIFICATION) {
                            builder.recent += RecentMessage(c.getString(2).orEmpty(), !incoming)
                        }
                    }
                }

            builders.values.map { b ->
                val name = contacts.nameFor(b.address)
                Conversation(
                    key = b.key,
                    threadIds = b.threadIds.toList(),
                    address = b.address,
                    title = name ?: SenderInfo.displayName(b.address),
                    snippet = b.snippet,
                    date = b.date,
                    unreadCount = b.unread,
                    category = overrides[b.key] ?: MessageClassifier.categorize(b.address, b.recent, name != null),
                    isBusiness = SenderInfo.isBusiness(b.address),
                    lastMessageOutgoing = b.lastOutgoing,
                    otp = if (b.lastOutgoing) null else OtpExtractor.extract(b.snippet),
                )
            }
        }

    /** All system thread ids whose sender maps to [key]. */
    suspend fun resolveThreadIds(key: String): List<Long> = withContext(Dispatchers.IO) {
        val ids = LinkedHashSet<Long>()
        query(smsUri, arrayOf(Telephony.Sms.THREAD_ID, Telephony.Sms.ADDRESS), null, null, "${Telephony.Sms.DATE} DESC")
            ?.use { c ->
                val keys = HashMap<String, String>()
                while (c.moveToNext()) {
                    val address = c.getString(1) ?: continue
                    if (keys.getOrPut(address) { SenderInfo.senderKey(address) } == key) ids += c.getLong(0)
                }
            }
        ids.toList()
    }

    suspend fun loadMessages(threadIds: Collection<Long>): List<SmsMessage> = withContext(Dispatchers.IO) {
        if (threadIds.isEmpty()) return@withContext emptyList()
        val selection = "${Telephony.Sms.THREAD_ID} IN (${threadIds.joinToString(",")}) AND " +
            "${Telephony.Sms.TYPE} != ${SmsType.DRAFT}"
        query(smsUri, messageProjection, selection, null, "${Telephony.Sms.DATE} ASC")
            ?.use { it.toMessages() }
            .orEmpty()
    }

    suspend fun unreadMessages(threadIds: Collection<Long>, limit: Int): List<SmsMessage> =
        withContext(Dispatchers.IO) {
            if (threadIds.isEmpty()) return@withContext emptyList()
            val selection = "${Telephony.Sms.THREAD_ID} IN (${threadIds.joinToString(",")}) AND " +
                "${Telephony.Sms.READ} = 0 AND ${Telephony.Sms.TYPE} = ${SmsType.INBOX}"
            query(smsUri, messageProjection, selection, null, "${Telephony.Sms.DATE} DESC")
                ?.use { it.toMessages(limit) }
                .orEmpty()
                .reversed()
        }

    suspend fun search(text: String, limit: Int = 200): List<SmsMessage> = withContext(Dispatchers.IO) {
        val q = text.trim()
        if (q.length < 2) return@withContext emptyList()
        val like = "%" + q.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"
        val selection = "(${Telephony.Sms.BODY} LIKE ? ESCAPE '\\' OR ${Telephony.Sms.ADDRESS} LIKE ? ESCAPE '\\') " +
            "AND ${Telephony.Sms.TYPE} != ${SmsType.DRAFT}"
        query(smsUri, messageProjection, selection, arrayOf(like, like), "${Telephony.Sms.DATE} DESC")
            ?.use { it.toMessages(limit) }
            .orEmpty()
    }

    suspend fun markRead(threadIds: Collection<Long>): Int = withContext(Dispatchers.IO) {
        if (threadIds.isEmpty()) return@withContext 0
        val values = ContentValues().apply {
            put(Telephony.Sms.READ, 1)
            put(Telephony.Sms.SEEN, 1)
        }
        val selection = "${Telephony.Sms.THREAD_ID} IN (${threadIds.joinToString(",")}) AND ${Telephony.Sms.READ} = 0"
        safeWrite { resolver.update(smsUri, values, selection, null) }
    }

    suspend fun markMessageRead(id: Long): Int = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            put(Telephony.Sms.READ, 1)
            put(Telephony.Sms.SEEN, 1)
        }
        safeWrite { resolver.update(ContentUris.withAppendedId(smsUri, id), values, null, null) }
    }

    suspend fun deleteThreads(threadIds: Collection<Long>): Int = withContext(Dispatchers.IO) {
        if (threadIds.isEmpty()) return@withContext 0
        safeWrite {
            resolver.delete(smsUri, "${Telephony.Sms.THREAD_ID} IN (${threadIds.joinToString(",")})", null)
        }
    }

    suspend fun deleteMessages(ids: Collection<Long>): Int = withContext(Dispatchers.IO) {
        var deleted = 0
        ids.chunked(200).forEach { chunk ->
            deleted += safeWrite {
                resolver.delete(smsUri, "${Telephony.Sms._ID} IN (${chunk.joinToString(",")})", null)
            }
        }
        deleted
    }

    /** Writes a received message; returns (messageId, threadId) or null if we may not write. */
    suspend fun insertIncoming(
        address: String,
        body: String,
        receivedAt: Long,
        sentAt: Long,
        subId: Int,
    ): Pair<Long, Long>? = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            put(Telephony.Sms.ADDRESS, address)
            put(Telephony.Sms.BODY, body)
            put(Telephony.Sms.DATE, receivedAt)
            put(Telephony.Sms.DATE_SENT, sentAt)
            put(Telephony.Sms.READ, 0)
            put(Telephony.Sms.SEEN, 0)
            put(Telephony.Sms.TYPE, SmsType.INBOX)
            if (subId >= 0) put(Telephony.Sms.SUBSCRIPTION_ID, subId)
        }
        val uri = try {
            resolver.insert(Telephony.Sms.Inbox.CONTENT_URI, values)
        } catch (e: Exception) {
            Log.e(TAG, "Could not store incoming SMS", e)
            null
        } ?: return@withContext null
        val threadId = query(uri, arrayOf(Telephony.Sms.THREAD_ID))
            ?.use { if (it.moveToFirst()) it.getLong(0) else null } ?: -1L
        ContentUris.parseId(uri) to threadId
    }

    suspend fun insertOutgoing(address: String, body: String): Uri? = withContext(Dispatchers.IO) {
        val threadId = runCatching { Telephony.Threads.getOrCreateThreadId(context, address) }.getOrNull()
        val values = ContentValues().apply {
            put(Telephony.Sms.ADDRESS, address)
            put(Telephony.Sms.BODY, body)
            put(Telephony.Sms.DATE, System.currentTimeMillis())
            put(Telephony.Sms.READ, 1)
            put(Telephony.Sms.SEEN, 1)
            put(Telephony.Sms.TYPE, SmsType.OUTBOX)
            threadId?.let { put(Telephony.Sms.THREAD_ID, it) }
        }
        try {
            resolver.insert(Telephony.Sms.Outbox.CONTENT_URI, values)
        } catch (e: Exception) {
            Log.e(TAG, "Could not store outgoing SMS", e)
            null
        }
    }

    /** Multipart messages report each part; a failed part must not be overwritten by a later success. */
    suspend fun markSent(uri: Uri) = updateType(uri, SmsType.SENT, onlyIfNotFailed = true)

    suspend fun markFailed(uri: Uri) = updateType(uri, SmsType.FAILED, onlyIfNotFailed = false)

    suspend fun markDelivery(uri: Uri, status: Int): Int = withContext(Dispatchers.IO) {
        val values = ContentValues().apply { put(Telephony.Sms.STATUS, status) }
        safeWrite { resolver.update(uri, values, null, null) }
    }

    private suspend fun updateType(uri: Uri, type: Int, onlyIfNotFailed: Boolean): Int =
        withContext(Dispatchers.IO) {
            val values = ContentValues().apply { put(Telephony.Sms.TYPE, type) }
            val selection = if (onlyIfNotFailed) "${Telephony.Sms.TYPE} != ${SmsType.FAILED}" else null
            safeWrite { resolver.update(uri, values, selection, null) }
        }

    /**
     * Deletes OTP messages older than [cutoff]. For safety only business senders are touched,
     * never people, and starred messages are always kept.
     */
    suspend fun deleteOldOtps(cutoff: Long, keep: Set<Long>): Int = withContext(Dispatchers.IO) {
        val ids = mutableListOf<Long>()
        query(
            smsUri,
            arrayOf(Telephony.Sms._ID, Telephony.Sms.ADDRESS, Telephony.Sms.BODY),
            "${Telephony.Sms.TYPE} = ${SmsType.INBOX} AND ${Telephony.Sms.DATE} < ?",
            arrayOf(cutoff.toString()),
            null,
        )?.use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(0)
                if (id in keep) continue
                val address = c.getString(1) ?: continue
                if (!SenderInfo.isBusiness(address)) continue
                if (OtpExtractor.extract(c.getString(2).orEmpty()) != null) ids += id
            }
        }
        deleteMessages(ids)
    }

    /** System thread ids of every sender in [keys], found in one pass. */
    suspend fun threadIdsFor(keys: Set<String>): List<Long> = withContext(Dispatchers.IO) {
        if (keys.isEmpty()) return@withContext emptyList()
        val ids = LinkedHashSet<Long>()
        query(smsUri, arrayOf(Telephony.Sms.THREAD_ID, Telephony.Sms.ADDRESS))?.use { c ->
            val seen = HashMap<String, String>()
            while (c.moveToNext()) {
                val address = c.getString(1) ?: continue
                if (seen.getOrPut(address) { SenderInfo.senderKey(address) } in keys) ids += c.getLong(0)
            }
        }
        ids.toList()
    }

    /** Deletes received messages older than [cutoff] in [threadIds], except ids in [keep]. */
    suspend fun deleteReceivedBefore(threadIds: Collection<Long>, cutoff: Long, keep: Set<Long>): Int =
        withContext(Dispatchers.IO) {
            val ids = mutableListOf<Long>()
            threadIds.distinct().chunked(200).forEach { chunk ->
                query(
                    smsUri,
                    arrayOf(Telephony.Sms._ID),
                    "${Telephony.Sms.TYPE} = ${SmsType.INBOX} AND ${Telephony.Sms.DATE} < ? " +
                        "AND ${Telephony.Sms.THREAD_ID} IN (${chunk.joinToString(",")})",
                    arrayOf(cutoff.toString()),
                )?.use { c ->
                    while (c.moveToNext()) {
                        val id = c.getLong(0)
                        if (id !in keep) ids += id
                    }
                }
            }
            deleteMessages(ids)
        }

    private fun query(
        uri: Uri,
        projection: Array<String>,
        selection: String? = null,
        args: Array<String>? = null,
        sort: String? = null,
    ): Cursor? = try {
        resolver.query(uri, projection, selection, args, sort)
    } catch (e: SecurityException) {
        Log.w(TAG, "No permission to read SMS", e)
        null
    } catch (e: Exception) {
        Log.e(TAG, "SMS query failed", e)
        null
    }

    private inline fun safeWrite(block: () -> Int): Int = try {
        block()
    } catch (e: SecurityException) {
        Log.w(TAG, "Not the default SMS app; write refused", e)
        0
    } catch (e: Exception) {
        Log.e(TAG, "SMS write failed", e)
        0
    }

    private fun Cursor.toMessages(limit: Int = Int.MAX_VALUE): List<SmsMessage> {
        val out = ArrayList<SmsMessage>(minOf(count, limit))
        val iId = getColumnIndexOrThrow(Telephony.Sms._ID)
        val iThread = getColumnIndexOrThrow(Telephony.Sms.THREAD_ID)
        val iAddress = getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
        val iBody = getColumnIndexOrThrow(Telephony.Sms.BODY)
        val iDate = getColumnIndexOrThrow(Telephony.Sms.DATE)
        val iType = getColumnIndexOrThrow(Telephony.Sms.TYPE)
        val iRead = getColumnIndexOrThrow(Telephony.Sms.READ)
        val iStatus = getColumnIndex(Telephony.Sms.STATUS)
        val iSub = getColumnIndex(Telephony.Sms.SUBSCRIPTION_ID)
        while (moveToNext() && out.size < limit) {
            out += SmsMessage(
                id = getLong(iId),
                threadId = getLong(iThread),
                address = getString(iAddress).orEmpty(),
                body = getString(iBody).orEmpty(),
                date = getLong(iDate),
                type = getInt(iType),
                read = getInt(iRead) != 0,
                status = if (iStatus >= 0 && !isNull(iStatus)) getInt(iStatus) else SmsStatus.NONE,
                subId = if (iSub >= 0 && !isNull(iSub)) getInt(iSub) else -1,
            )
        }
        return out
    }

    private class ConversationBuilder(
        val key: String,
        val address: String,
        val date: Long,
        val snippet: String,
        val lastOutgoing: Boolean,
    ) {
        val threadIds = LinkedHashSet<Long>()
        var unread = 0
        val recent = ArrayList<RecentMessage>(RECENT_FOR_CLASSIFICATION)
    }

    companion object {
        private const val TAG = "SmsRepository"
        private const val RECENT_FOR_CLASSIFICATION = 8
    }
}
