package com.nova.core.database.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "tasks",
    indices = [Index("listId"), Index("dueAt"), Index("isCompleted")],
)
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val listId: Long,
    val title: String,
    val notes: String? = null,
    val priority: String? = null,
    val effort: String? = null,
    val estimatedDurationMinutes: Int? = null,
    val dueAt: Long? = null,
    val dueHasTime: Boolean = false,
    val isCompleted: Boolean = false,
    val completedAt: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val sortOrder: Int = 0,
    /** Comma-joined [com.nova.core.model.TaskField] names. Load-bearing — see spec §7.5/§7.3. */
    @ColumnInfo(name = "userEditedFields", defaultValue = "")
    val userEditedFields: String = "",
)
