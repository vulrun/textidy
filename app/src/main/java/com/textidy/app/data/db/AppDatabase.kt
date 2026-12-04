package com.textidy.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * App-only data. Messages themselves live in the system SMS provider so other apps
 * (and a future switch back to another SMS app) keep seeing them.
 */
@Database(
    entities = [SenderOverride::class, BlockedSender::class, ReminderEntity::class, StarredMessage::class],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun metaDao(): MetaDao
    abstract fun reminderDao(): ReminderDao

    companion object {
        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "textidy.db").build()
    }
}
