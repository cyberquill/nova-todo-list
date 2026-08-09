package com.nova.core.database.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "reminders",
    indices = [Index("taskId"), Index("triggerAt")],
    foreignKeys = [
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: Long,
    val triggerAt: Long,
    @ColumnInfo(defaultValue = "0")
    val anchorAt: Long = triggerAt,
    val style: String,
    /** JSON-encoded [com.nova.core.model.Recurrence], or null for a one-shot reminder. */
    val recurrenceJson: String? = null,
    /** JSON-encoded [com.nova.core.model.EndCondition], or null. */
    val endConditionJson: String? = null,
    val occurrenceIndex: Int = 0,
    val isEnabled: Boolean = true,
    val lastFiredAt: Long? = null,
)
