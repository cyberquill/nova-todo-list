package com.nova.core.model

/** Default list every install starts with; `TaskList` deletion moves tasks here rather than deleting them. */
const val INBOX_LIST_ID = 1L

data class TaskList(
    val id: Long = 0,
    val name: String,
    val accentColor: Int,
    val iconKey: String,
    val sortOrder: Int = 0,
    val isArchived: Boolean = false,
)

data class Tag(
    val id: Long = 0,
    val name: String,
    val color: Int,
)

data class Task(
    val id: Long = 0,
    val listId: Long,
    val title: String,
    val notes: String? = null,
    val priority: Priority? = null,
    val effort: Effort? = null,
    val estimatedDurationMinutes: Int? = null,
    val dueAt: Long? = null,
    val dueHasTime: Boolean = false,
    val isCompleted: Boolean = false,
    val completedAt: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val sortOrder: Int = 0,
    val userEditedFields: Set<TaskField> = emptySet(),
    val tags: List<Tag> = emptyList(),
    val reminders: List<Reminder> = emptyList(),
)

data class Reminder(
    val id: Long = 0,
    val taskId: Long,
    val triggerAt: Long,
    /** Immutable wall-clock moment of the very first occurrence; monthly clamping always anchors here (spec §4.3). */
    val anchorAt: Long = triggerAt,
    val style: ReminderStyle,
    val recurrence: Recurrence? = null,
    val endCondition: EndCondition? = null,
    val occurrenceIndex: Int = 0,
    val isEnabled: Boolean = true,
    val lastFiredAt: Long? = null,
)
