package com.nova.core.database.export

import com.nova.core.database.repository.ReminderRepository
import com.nova.core.database.repository.TagRepository
import com.nova.core.database.repository.TaskListRepository
import com.nova.core.database.repository.TaskRepository
import com.nova.core.model.EndCondition
import com.nova.core.model.INBOX_LIST_ID
import com.nova.core.model.MonthDayPolicy
import com.nova.core.model.Recurrence
import com.nova.core.model.RecurrenceFrequency
import com.nova.core.model.Reminder
import com.nova.core.model.ReminderStyle
import com.nova.core.model.Task
import com.nova.core.model.TaskField
import com.nova.core.model.TaskList
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.isoDayNumber
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/**
 * §8.2 Data — export/import JSON.
 *
 * The archive is a plain, human-readable document rather than a database dump: ids are
 * preserved only as *local* references (lists and tags are matched by name on import) so an
 * archive taken from one install can be merged into another without primary-key collisions.
 */
@Serializable
data class NovaArchive(
    val version: Int = ARCHIVE_VERSION,
    val exportedAtEpochMillis: Long = 0,
    val lists: List<ArchivedList> = emptyList(),
    val tags: List<ArchivedTag> = emptyList(),
    val tasks: List<ArchivedTask> = emptyList(),
) {
    companion object {
        const val ARCHIVE_VERSION = 1
    }
}

@Serializable
data class ArchivedList(
    val name: String,
    val accentColor: Int,
    val iconKey: String,
    val sortOrder: Int = 0,
    val isArchived: Boolean = false,
)

@Serializable
data class ArchivedTag(val name: String, val color: Int)

@Serializable
data class ArchivedTask(
    val listName: String,
    val title: String,
    val notes: String? = null,
    val priority: String? = null,
    val effort: String? = null,
    val estimatedDurationMinutes: Int? = null,
    val dueAt: Long? = null,
    val dueHasTime: Boolean = false,
    val isCompleted: Boolean = false,
    val completedAt: Long? = null,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    val sortOrder: Int = 0,
    val userEditedFields: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val reminders: List<ArchivedReminder> = emptyList(),
)

@Serializable
data class ArchivedReminder(
    val triggerAt: Long,
    val anchorAt: Long,
    val style: String,
    val recurrence: ArchivedRecurrence? = null,
    val endCondition: ArchivedEndCondition? = null,
    val occurrenceIndex: Int = 0,
    val isEnabled: Boolean = true,
)

@Serializable
data class ArchivedRecurrence(
    val frequency: String,
    val interval: Int,
    val daysOfWeek: List<Int> = emptyList(),
    val monthDayPolicy: String = MonthDayPolicy.SAME_DAY_OF_MONTH.name,
)

@Serializable
data class ArchivedEndCondition(
    val kind: String,
    val epochMillis: Long? = null,
    val count: Int? = null,
)

@Singleton
class TaskArchiveRepository @Inject constructor(
    private val taskRepository: TaskRepository,
    private val taskListRepository: TaskListRepository,
    private val tagRepository: TagRepository,
    private val reminderRepository: ReminderRepository,
) {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun export(): String {
        val lists = taskListRepository.getAll()
        val listNamesById = lists.associate { it.id to it.name }
        val tasks = taskRepository.getAll()

        val archive = NovaArchive(
            exportedAtEpochMillis = System.currentTimeMillis(),
            lists = lists.map {
                ArchivedList(it.name, it.accentColor, it.iconKey, it.sortOrder, it.isArchived)
            },
            tags = tagRepository.getAll().map { ArchivedTag(it.name, it.color) },
            tasks = tasks.map { task ->
                ArchivedTask(
                    listName = listNamesById[task.listId] ?: "Inbox",
                    title = task.title,
                    notes = task.notes,
                    priority = task.priority?.name,
                    effort = task.effort?.name,
                    estimatedDurationMinutes = task.estimatedDurationMinutes,
                    dueAt = task.dueAt,
                    dueHasTime = task.dueHasTime,
                    isCompleted = task.isCompleted,
                    completedAt = task.completedAt,
                    createdAt = task.createdAt,
                    updatedAt = task.updatedAt,
                    sortOrder = task.sortOrder,
                    userEditedFields = task.userEditedFields.map { it.name },
                    tags = task.tags.map { it.name },
                    reminders = task.reminders.map { it.toArchived() },
                )
            },
        )
        return json.encodeToString(NovaArchive.serializer(), archive)
    }

    /**
     * Merges [rawJson] into the current database. Existing data is never deleted — lists and
     * tags are looked up by name and created only when missing, mirroring the additive tag
     * policy used everywhere else (§7.3).
     *
     * Returns the number of tasks imported, or a failure if the document isn't a Nova archive.
     */
    suspend fun import(rawJson: String): Result<Int> = runCatching {
        val archive = json.decodeFromString(NovaArchive.serializer(), rawJson)
        require(archive.version <= NovaArchive.ARCHIVE_VERSION) {
            "This archive was created by a newer version of Nova."
        }

        val existingByName = taskListRepository.getAll().associateBy { it.name.lowercase() }.toMutableMap()

        for (list in archive.lists) {
            if (existingByName.containsKey(list.name.lowercase())) continue
            val id = taskListRepository.upsert(
                TaskList(
                    name = list.name,
                    accentColor = list.accentColor,
                    iconKey = list.iconKey,
                    sortOrder = list.sortOrder,
                    isArchived = list.isArchived,
                ),
            )
            existingByName[list.name.lowercase()] = TaskList(
                id = id,
                name = list.name,
                accentColor = list.accentColor,
                iconKey = list.iconKey,
            )
        }

        var imported = 0
        for (archived in archive.tasks) {
            val listId = existingByName[archived.listName.lowercase()]?.id ?: INBOX_LIST_ID
            val now = System.currentTimeMillis()
            val task = Task(
                listId = listId,
                title = archived.title,
                notes = archived.notes,
                priority = archived.priority?.let { runCatching { enumValueOf<com.nova.core.model.Priority>(it) }.getOrNull() },
                effort = archived.effort?.let { runCatching { enumValueOf<com.nova.core.model.Effort>(it) }.getOrNull() },
                estimatedDurationMinutes = archived.estimatedDurationMinutes,
                dueAt = archived.dueAt,
                dueHasTime = archived.dueHasTime,
                isCompleted = archived.isCompleted,
                completedAt = archived.completedAt,
                createdAt = archived.createdAt.takeIf { it > 0 } ?: now,
                updatedAt = now,
                sortOrder = archived.sortOrder,
                userEditedFields = archived.userEditedFields
                    .mapNotNull { runCatching { TaskField.valueOf(it) }.getOrNull() }
                    .toSet(),
            )
            val taskId = taskRepository.save(task, archived.tags)
            for (reminder in archived.reminders) {
                reminderRepository.upsert(reminder.toDomain(taskId))
            }
            imported++
        }
        imported
    }
}

private fun Reminder.toArchived() = ArchivedReminder(
    triggerAt = triggerAt,
    anchorAt = anchorAt,
    style = style.name,
    recurrence = recurrence?.let {
        ArchivedRecurrence(
            frequency = it.frequency.name,
            interval = it.interval,
            daysOfWeek = it.daysOfWeek.map { day -> day.isoDayNumber },
            monthDayPolicy = it.monthDayPolicy.name,
        )
    },
    endCondition = when (val end = endCondition) {
        null -> null
        EndCondition.Never -> ArchivedEndCondition("NEVER")
        is EndCondition.OnDate -> ArchivedEndCondition("ON_DATE", epochMillis = end.epochMillis)
        is EndCondition.AfterOccurrences -> ArchivedEndCondition("AFTER_OCCURRENCES", count = end.count)
    },
    occurrenceIndex = occurrenceIndex,
    isEnabled = isEnabled,
)

private fun ArchivedReminder.toDomain(taskId: Long) = Reminder(
    taskId = taskId,
    triggerAt = triggerAt,
    anchorAt = anchorAt,
    style = runCatching { ReminderStyle.valueOf(style) }.getOrDefault(ReminderStyle.NOTIFICATION),
    recurrence = recurrence?.let {
        Recurrence(
            frequency = runCatching { RecurrenceFrequency.valueOf(it.frequency) }
                .getOrDefault(RecurrenceFrequency.DAILY),
            interval = it.interval.coerceAtLeast(1),
            daysOfWeek = it.daysOfWeek.mapNotNull { d -> runCatching { DayOfWeek(d) }.getOrNull() }.toSet(),
            monthDayPolicy = runCatching { MonthDayPolicy.valueOf(it.monthDayPolicy) }
                .getOrDefault(MonthDayPolicy.SAME_DAY_OF_MONTH),
        )
    },
    endCondition = endCondition?.let {
        when (it.kind) {
            "ON_DATE" -> it.epochMillis?.let { millis -> EndCondition.OnDate(millis) }
            "AFTER_OCCURRENCES" -> it.count?.let { count -> EndCondition.AfterOccurrences(count) }
            else -> EndCondition.Never
        }
    },
    occurrenceIndex = occurrenceIndex,
    isEnabled = isEnabled,
)
