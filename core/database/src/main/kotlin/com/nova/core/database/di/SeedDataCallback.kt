package com.nova.core.database.di

import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.nova.core.model.INBOX_LIST_ID

/** Ensures the "Inbox" list (id 1) always exists; deleting a list moves tasks here, never deletes them. */
internal object SeedDataCallback : RoomDatabase.Callback() {
    override fun onCreate(db: SupportSQLiteDatabase) {
        super.onCreate(db)
        db.execSQL(
            "INSERT INTO task_lists (id, name, accentColor, iconKey, sortOrder, isArchived) " +
                "VALUES ($INBOX_LIST_ID, 'Inbox', ${0xFF7C4DFF.toInt()}, 'inbox', 0, 0)",
        )
    }
}
