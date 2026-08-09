package com.nova.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.nova.core.database.dao.ReminderDao
import com.nova.core.database.dao.TagDao
import com.nova.core.database.dao.TaskDao
import com.nova.core.database.dao.TaskListDao
import com.nova.core.database.entities.ReminderEntity
import com.nova.core.database.entities.TagEntity
import com.nova.core.database.entities.TaskEntity
import com.nova.core.database.entities.TaskListEntity
import com.nova.core.database.entities.TaskTagCrossRef

@Database(
    entities = [
        TaskListEntity::class,
        TaskEntity::class,
        TagEntity::class,
        TaskTagCrossRef::class,
        ReminderEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class NovaDatabase : RoomDatabase() {
    abstract fun taskListDao(): TaskListDao
    abstract fun taskDao(): TaskDao
    abstract fun tagDao(): TagDao
    abstract fun reminderDao(): ReminderDao

    companion object {
        const val DATABASE_NAME = "nova.db"
    }
}
