package com.textidy.app.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.provider.Telephony
import android.util.JsonReader
import android.util.JsonWriter
import com.textidy.app.classify.SenderInfo
import com.textidy.app.data.db.AppDatabase
import com.textidy.app.data.db.BlockedSender
import com.textidy.app.data.db.ReminderEntity
import com.textidy.app.data.db.ReminderStatus
import com.textidy.app.data.db.SenderOverride
import com.textidy.app.data.db.StarredMessage
import com.textidy.app.data.model.SmsType
import com.textidy.app.sms.DefaultSmsHelper
import com.textidy.app.work.ReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStreamReader
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Backs up messages and app data to a JSON file the user picks. Through the system file picker
 * that can be local storage, Google Drive, a USB stick or any other storage provider.
 * The file is streamed, so large inboxes don't need to fit in memory.
 */
class BackupManager(private val context: Context, private val db: AppDatabase) {

    data class Result(val messages: Int, val skipped: Int = 0)

    suspend fun export(target: Uri, onProgress: (Int) -> Unit = {}): Result = withContext(Dispatchers.IO) {
        var count = 0
        JsonWriter(OutputStreamWriter(openForWriting(target), Charsets.UTF_8)).use { w ->
            w.beginObject()
            w.name("format").value(FORMAT)
            w.name("version").value(VERSION.toLong())
            w.name("exportedAt").value(System.currentTimeMillis())

            w.name("messages").beginArray()
            context.contentResolver.query(
                Telephony.Sms.CONTENT_URI,
                arrayOf(
                    Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE,
                    Telephony.Sms.DATE_SENT, Telephony.Sms.TYPE, Telephony.Sms.READ,
                ),
                "${Telephony.Sms.TYPE} != ${SmsType.DRAFT}",
                null,
                "${Telephony.Sms.DATE} ASC",
            )?.use { c ->
                while (c.moveToNext()) {
                    val address = c.getString(0) ?: continue
                    w.beginObject()
                    w.name("address").value(address)
                    w.name("body").value(c.getString(1).orEmpty())
                    w.name("date").value(c.getLong(2))
                    w.name("dateSent").value(c.getLong(3))
                    w.name("type").value(c.getInt(4).toLong())
                    w.name("read").value(c.getInt(5) != 0)
                    w.endObject()
                    if (++count % 500 == 0) onProgress(count)
                }
            }
            w.endArray()

            val meta = db.metaDao()
            w.name("blocked").beginArray()
            meta.blocked().forEach {
                w.beginObject()
                w.name("key").value(it.senderKey)
                w.name("address").value(it.address)
                w.name("blockedAt").value(it.blockedAt)
                w.endObject()
            }
            w.endArray()

            w.name("categories").beginArray()
            meta.overrides().forEach {
                w.beginObject()
                w.name("key").value(it.senderKey)
                w.name("category").value(it.category)
                w.endObject()
            }
            w.endArray()

            w.name("starred").beginArray()
            meta.starred().forEach {
                w.beginObject()
                w.name("address").value(it.address)
                w.name("body").value(it.body)
                w.name("date").value(it.date)
                w.name("starredAt").value(it.starredAt)
                w.endObject()
            }
            w.endArray()

            w.name("reminders").beginArray()
            db.reminderDao().all().forEach {
                w.beginObject()
                w.name("key").value(it.conversationKey)
                w.name("sender").value(it.sender)
                w.name("type").value(it.type)
                w.name("title").value(it.title)
                w.name("amount").value(it.amount)
                w.name("dueDate").value(it.dueDate)
                w.name("status").value(it.status)
                w.name("createdAt").value(it.createdAt)
                w.endObject()
            }
            w.endArray()

            w.endObject()
        }
        onProgress(count)
        Result(count)
    }

    suspend fun import(source: Uri, onProgress: (Int) -> Unit = {}): Result = withContext(Dispatchers.IO) {
        check(DefaultSmsHelper.isDefault(context)) { "Set Textidy as the default SMS app before restoring." }

        val existing = HashSet<String>()
        context.contentResolver.query(
            Telephony.Sms.CONTENT_URI,
            arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE, Telephony.Sms.TYPE),
            null, null, null,
        )?.use { c ->
            while (c.moveToNext()) {
                existing += fingerprint(c.getString(0).orEmpty(), c.getLong(2), c.getInt(3), c.getString(1).orEmpty())
            }
        }

        var added = 0
        var skipped = 0
        var formatOk = false
        val input = context.contentResolver.openInputStream(source)
            ?: throw IllegalStateException("Could not open the backup file")
        JsonReader(InputStreamReader(input, Charsets.UTF_8)).use { r ->
            r.beginObject()
            while (r.hasNext()) {
                when (r.nextName()) {
                    "format" -> {
                        require(r.nextString() in ACCEPTED_FORMATS) { NOT_A_BACKUP }
                        formatOk = true
                    }
                    "messages" -> {
                        require(formatOk) { NOT_A_BACKUP }
                        r.beginArray()
                        while (r.hasNext()) {
                            val m = readObject(r)
                            val address = m["address"] as? String
                            val date = m["date"] as? Long
                            val type = (m["type"] as? Long)?.toInt()
                            val body = m["body"] as? String ?: ""
                            if (address == null || date == null || type == null || type == SmsType.DRAFT) {
                                skipped++
                            } else if (!existing.add(fingerprint(address, date, type, body))) {
                                skipped++
                            } else {
                                val values = ContentValues().apply {
                                    put(Telephony.Sms.ADDRESS, address)
                                    put(Telephony.Sms.BODY, body)
                                    put(Telephony.Sms.DATE, date)
                                    put(Telephony.Sms.DATE_SENT, m["dateSent"] as? Long ?: 0L)
                                    put(Telephony.Sms.TYPE, type)
                                    put(Telephony.Sms.READ, if (m["read"] == false) 0 else 1)
                                    put(Telephony.Sms.SEEN, 1)
                                }
                                if (context.contentResolver.insert(Telephony.Sms.CONTENT_URI, values) != null) added++ else skipped++
                            }
                            if ((added + skipped) % 200 == 0) onProgress(added + skipped)
                        }
                        r.endArray()
                    }
                    "blocked" -> readArray(r) { o ->
                        val key = o["key"] as? String ?: return@readArray
                        db.metaDao().block(BlockedSender(key, o["address"] as? String ?: SenderInfo.addressFromKey(key), o["blockedAt"] as? Long ?: 0L))
                    }
                    "categories" -> readArray(r) { o ->
                        val key = o["key"] as? String ?: return@readArray
                        val category = o["category"] as? String ?: return@readArray
                        db.metaDao().upsertOverride(SenderOverride(key, category))
                    }
                    "starred" -> readArray(r) { o ->
                        val address = o["address"] as? String ?: return@readArray
                        val date = o["date"] as? Long ?: return@readArray
                        val id = findMessageId(address, date) ?: return@readArray
                        db.metaDao().star(
                            StarredMessage(id, SenderInfo.senderKey(address), address, o["body"] as? String ?: "", date, o["starredAt"] as? Long ?: date),
                        )
                    }
                    "reminders" -> readArray(r) { o -> restoreReminder(o) }
                    else -> r.skipValue()
                }
            }
            r.endObject()
        }
        require(formatOk) { NOT_A_BACKUP }
        onProgress(added + skipped)
        Result(added, skipped)
    }

    private suspend fun restoreReminder(o: Map<String, Any?>) {
        val dueDate = o["dueDate"] as? Long ?: return
        val reminder = ReminderEntity(
            messageId = null,
            conversationKey = o["key"] as? String,
            sender = o["sender"] as? String ?: "",
            type = o["type"] as? String ?: "CUSTOM",
            title = o["title"] as? String ?: "Reminder",
            amount = o["amount"] as? String,
            dueDate = dueDate,
            status = o["status"] as? String ?: ReminderStatus.PENDING,
            createdAt = o["createdAt"] as? Long ?: System.currentTimeMillis(),
        )
        val id = db.reminderDao().insert(reminder)
        if (id > 0 && reminder.status == ReminderStatus.PENDING) {
            val day: LocalDate = Instant.ofEpochMilli(dueDate).atZone(ZoneId.systemDefault()).toLocalDate()
            ReminderScheduler.schedule(context, id, day)
        }
    }

    private fun findMessageId(address: String, date: Long): Long? =
        context.contentResolver.query(
            Telephony.Sms.CONTENT_URI,
            arrayOf(Telephony.Sms._ID),
            "${Telephony.Sms.ADDRESS} = ? AND ${Telephony.Sms.DATE} = ?",
            arrayOf(address, date.toString()),
            null,
        )?.use { if (it.moveToFirst()) it.getLong(0) else null }

    private suspend fun readArray(r: JsonReader, each: suspend (Map<String, Any?>) -> Unit) {
        r.beginArray()
        while (r.hasNext()) each(readObject(r))
        r.endArray()
    }

    /** Reads a flat JSON object; numbers become Long, nested values are skipped. */
    private fun readObject(r: JsonReader): Map<String, Any?> {
        val out = HashMap<String, Any?>()
        r.beginObject()
        while (r.hasNext()) {
            val name = r.nextName()
            out[name] = when (r.peek()) {
                android.util.JsonToken.STRING -> r.nextString()
                android.util.JsonToken.NUMBER -> r.nextLong()
                android.util.JsonToken.BOOLEAN -> r.nextBoolean()
                android.util.JsonToken.NULL -> {
                    r.nextNull()
                    null
                }
                else -> {
                    r.skipValue()
                    null
                }
            }
        }
        r.endObject()
        return out
    }

    private fun fingerprint(address: String, date: Long, type: Int, body: String) =
        "$date|$type|$address|${body.hashCode()}"

    /**
     * "wt" so a shorter backup doesn't leave the end of the old one behind. If a storage provider
     * rejects that mode, plain "w" is tried, which replaces the whole file on providers that upload it.
     */
    private fun openForWriting(target: Uri): OutputStream {
        val resolver = context.contentResolver
        val truncating = try {
            resolver.openOutputStream(target, "wt")
        } catch (e: IllegalArgumentException) {
            null
        } catch (e: UnsupportedOperationException) {
            null
        }
        return truncating
            ?: resolver.openOutputStream(target, "w")
            ?: throw IllegalStateException("Could not open the backup file")
    }

    /**
     * Back up now and automatic backups. [location] is either one file (a document URI, which is
     * what Google Drive offers, since it doesn't give apps a folder) that is replaced each time, or a
     * folder (a tree URI, as chosen in Textidy 0.1.0) holding [AUTO_FILE_NAME].
     * Returns the result and the file size in bytes.
     */
    suspend fun exportToLocation(location: Uri, onProgress: (Int) -> Unit = {}): Pair<Result, Long> =
        if (DocumentsContract.isTreeUri(location)) {
            exportToFolder(location, onProgress)
        } else {
            export(location, onProgress) to sizeOf(location)
        }

    /**
     * Automatic backup into a folder the user picked ([folder] is a document tree URI).
     * Keeps one rolling file, [AUTO_FILE_NAME], which is overwritten each time.
     * Returns the result and the file size in bytes.
     */
    private suspend fun exportToFolder(folder: Uri, onProgress: (Int) -> Unit = {}): Pair<Result, Long> = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val parentId = DocumentsContract.getTreeDocumentId(folder)
        val parent = DocumentsContract.buildDocumentUriUsingTree(folder, parentId)
        val existing = resolver.query(
            DocumentsContract.buildChildDocumentsUriUsingTree(folder, parentId),
            arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null, null, null,
        )?.use { c ->
            var found: Uri? = null
            while (found == null && c.moveToNext()) {
                if (c.getString(1) == AUTO_FILE_NAME) found = DocumentsContract.buildDocumentUriUsingTree(folder, c.getString(0))
            }
            found
        }
        val target = existing
            ?: DocumentsContract.createDocument(resolver, parent, "application/json", AUTO_FILE_NAME)
            ?: throw IllegalStateException("Could not create the backup file")
        val result = export(target, onProgress)
        result to sizeOf(target)
    }

    /** Size of a picked file in bytes, or 0 if the provider doesn't say. */
    fun sizeOf(uri: Uri): Long = try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else 0L
        } ?: 0L
    } catch (e: Exception) {
        0L
    }

    /**
     * Human name of the backup location: a folder's name, e.g. "Backups", or a file's name, e.g.
     * "Google Drive · textidy-auto-backup.json". Null when it can't be opened any more.
     */
    fun locationName(location: Uri): String? = try {
        val doc = if (DocumentsContract.isTreeUri(location)) {
            DocumentsContract.buildDocumentUriUsingTree(location, DocumentsContract.getTreeDocumentId(location))
        } else {
            location
        }
        val name = context.contentResolver
            .query(doc, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)
            ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
        if (name != null && location.authority?.startsWith(GOOGLE_DRIVE_AUTHORITY) == true) "Google Drive · $name" else name
    } catch (e: Exception) {
        null
    }

    companion object {
        const val FORMAT = "textidy-backup"
        /** Backups made before the app was renamed to Textidy can still be restored. */
        private val ACCEPTED_FORMATS = setOf(FORMAT, "smsora-backup")
        private const val NOT_A_BACKUP = "This is not a Textidy backup file."
        const val VERSION = 1
        const val AUTO_FILE_NAME = "textidy-auto-backup.json"
        /** Google Drive's storage provider; its files are named as such in Settings. */
        private const val GOOGLE_DRIVE_AUTHORITY = "com.google.android.apps.docs"
    }
}
