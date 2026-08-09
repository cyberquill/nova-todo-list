package com.nova.core.database.mapper

import com.nova.core.database.entities.ReminderEntity
import com.nova.core.database.entities.TagEntity
import com.nova.core.database.entities.TaskEntity
import com.nova.core.database.entities.TaskListEntity
import com.nova.core.database.entities.TaskTagCrossRef
import com.nova.core.database.entities.TaskWithRelations
import com.nova.core.model.EndCondition
import com.nova.core.model.Effort
import com.nova.core.model.MonthDayPolicy
import com.nova.core.model.Priority
import com.nova.core.model.Recurrence
import com.nova.core.model.RecurrenceFrequency
import com.nova.core.model.Reminder
import com.nova.core.model.ReminderStyle
import com.nova.core.model.Tag
import com.nova.core.model.Task
import com.nova.core.model.TaskField
import com.nova.core.model.TaskList
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.isoDayNumber
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val json = Json { ignoreUnknownKeys = true }

fun TaskListEntity.toDomain(): TaskList = TaskList(
    id = id,
    name = name,
    accentColor = accentColor,
    iconKey = iconKey,
    sortOrder = sortOrder,
    isArchived = isArchived,
)

fun TaskList.toEntity(): TaskListEntity = TaskListEntity(
    id = id,
    name = name,
    accentColor = accentColor,
    iconKey = iconKey,
    sortOrder = sortOrder,
    isArchived = isArchived,
)

fun TagEntity.toDomain(): Tag = Tag(id = id, name = name, color = color)

fun Tag.toEntity(): TagEntity = TagEntity(id = id, name = name, color = color)

@kotlinx.serialization.Serializable
private data class RecurrenceDto(
    val frequency: RecurrenceFrequency,
    val interval: Int,
    val daysOfWeek: List<Int>,
    val monthDayPolicy: MonthDayPolicy,
)

@kotlinx.serialization.Serializable
private sealed interface EndConditionDto {
    @kotlinx.serialization.Serializable
    data object Never : EndConditionDto

    @kotlinx.serialization.Serializable
    data class OnDate(val epochMillis: Long) : EndConditionDto

    @kotlinx.serialization.Serializable
    data class AfterOccurrences(val count: Int) : EndConditionDto
}

private fun Recurrence.toDto() = RecurrenceDto(
    frequency = frequency,
    interval = interval,
    daysOfWeek = daysOfWeek.map { it.isoDayNumber },
    monthDayPolicy = monthDayPolicy,
)

private fun RecurrenceDto.toDomain() = Recurrence(
    frequency = frequency,
    interval = interval,
    daysOfWeek = daysOfWeek.map { DayOfWeek(it) }.toSet(),
    monthDayPolicy = monthDayPolicy,
)

private fun EndCondition.toDto(): EndConditionDto = when (this) {
    EndCondition.Never -> EndConditionDto.Never
    is EndCondition.OnDate -> EndConditionDto.OnDate(epochMillis)
    is EndCondition.AfterOccurrences -> EndConditionDto.AfterOccurrences(count)
}

private fun EndConditionDto.toDomain(): EndCondition = when (this) {
    EndConditionDto.Never -> EndCondition.Never
    is EndConditionDto.OnDate -> EndCondition.OnDate(epochMillis)
    is EndConditionDto.AfterOccurrences -> EndCondition.AfterOccurrences(count)
}

fun ReminderEntity.toDomain(): Reminder = Reminder(
    id = id,
    taskId = taskId,
    triggerAt = triggerAt,
    anchorAt = anchorAt,
    style = ReminderStyle.valueOf(style),
    recurrence = recurrenceJson?.let { json.decodeFromString<RecurrenceDto>(it).toDomain() },
    endCondition = endConditionJson?.let { json.decodeFromString<EndConditionDto>(it).toDomain() },
    occurrenceIndex = occurrenceIndex,
    isEnabled = isEnabled,
    lastFiredAt = lastFiredAt,
)

fun Reminder.toEntity(): ReminderEntity = ReminderEntity(
    id = id,
    taskId = taskId,
    triggerAt = triggerAt,
    anchorAt = anchorAt,
    style = style.name,
    recurrenceJson = recurrence?.let { json.encodeToString(it.toDto()) },
    endConditionJson = endCondition?.let { json.encodeToString(it.toDto()) },
    occurrenceIndex = occurrenceIndex,
    isEnabled = isEnabled,
    lastFiredAt = lastFiredAt,
)

private fun String.toTaskFieldSet(): Set<TaskField> =
    if (isBlank()) emptySet() else split(',').mapNotNull { runCatching { TaskField.valueOf(it) }.getOrNull() }.toSet()

private fun Set<TaskField>.toStorageString(): String = joinToString(",") { it.name }

fun TaskWithRelations.toDomain(): Task = Task(
    id = task.id,
    listId = task.listId,
    title = task.title,
    notes = task.notes,
    priority = task.priority?.let { Priority.valueOf(it) },
    effort = task.effort?.let { Effort.valueOf(it) },
    estimatedDurationMinutes = task.estimatedDurationMinutes,
    dueAt = task.dueAt,
    dueHasTime = task.dueHasTime,
    isCompleted = task.isCompleted,
    completedAt = task.completedAt,
    createdAt = task.createdAt,
    updatedAt = task.updatedAt,
    sortOrder = task.sortOrder,
    userEditedFields = task.userEditedFields.toTaskFieldSet(),
    tags = tags.map { it.toDomain() },
    reminders = reminders.map { it.toDomain() },
)

fun Task.toEntity(): TaskEntity = TaskEntity(
    id = id,
    listId = listId,
    title = title,
    notes = notes,
    priority = priority?.name,
    effort = effort?.name,
    estimatedDurationMinutes = estimatedDurationMinutes,
    dueAt = dueAt,
    dueHasTime = dueHasTime,
    isCompleted = isCompleted,
    completedAt = completedAt,
    createdAt = createdAt,
    updatedAt = updatedAt,
    sortOrder = sortOrder,
    userEditedFields = userEditedFields.toStorageString(),
)

fun crossRefsFor(taskId: Long, tagIds: List<Long>): List<TaskTagCrossRef> =
    tagIds.map { TaskTagCrossRef(taskId = taskId, tagId = it) }
