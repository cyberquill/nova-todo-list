package com.nova.core.database.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "task_lists")
data class TaskListEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val accentColor: Int,
    val iconKey: String,
    val sortOrder: Int = 0,
    val isArchived: Boolean = false,
)
