package com.nova.feature.tasks.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nova.core.database.repository.ReminderRepository
import com.nova.core.database.repository.TagRepository
import com.nova.core.database.repository.TaskListRepository
import com.nova.core.database.repository.TaskRepository
import com.nova.core.datastore.UserPreferencesRepository
import com.nova.core.model.Effort
import com.nova.core.model.Priority
import com.nova.core.model.Reminder
import com.nova.core.model.ReminderStyle
import com.nova.core.model.Tag
import com.nova.core.model.Task
import com.nova.core.model.TaskField
import com.nova.core.model.TaskList
import com.nova.core.reminders.ReminderScheduler
import com.nova.feature.tasks.common.DueValue
import com.nova.feature.tasks.common.ReminderValue
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TaskDetailUiState(
    val task: Task? = null,
    val list: TaskList? = null,
    val lists: List<TaskList> = emptyList(),
    val allTags: List<Tag> = emptyList(),
    val defaultReminderStyle: ReminderStyle = ReminderStyle.NOTIFICATION,
    val isLoading: Boolean = true,
)

sealed interface TaskDetailAction {
    data class Load(val taskId: Long) : TaskDetailAction
    data class ToggleComplete(val isCompleted: Boolean) : TaskDetailAction
    data class SetTitle(val title: String) : TaskDetailAction
    data class SetNotes(val notes: String?) : TaskDetailAction
    data class SetPriority(val priority: Priority?) : TaskDetailAction
    data class SetEffort(val effort: Effort?) : TaskDetailAction
    data class SetDuration(val minutes: Int?) : TaskDetailAction
    data class SetDue(val due: DueValue) : TaskDetailAction
    data class SetList(val listId: Long) : TaskDetailAction
    data class SetTags(val tags: List<String>) : TaskDetailAction
    data class UpsertReminder(val reminderId: Long?, val value: ReminderValue) : TaskDetailAction
    data class DeleteReminder(val reminderId: Long) : TaskDetailAction
    data class SkipNextOccurrence(val reminderId: Long) : TaskDetailAction
    data object Delete : TaskDetailAction
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TaskDetailViewModel @Inject constructor(
    private val taskRepository: TaskRepository,
    private val taskListRepository: TaskListRepository,
    private val tagRepository: TagRepository,
    private val reminderRepository: ReminderRepository,
    private val reminderScheduler: ReminderScheduler,
    private val preferencesRepository: UserPreferencesRepository,
) : ViewModel() {

    private val taskId = MutableStateFlow<Long?>(null)

    private val taskFlow = taskId.flatMapLatest { id ->
        if (id == null) flowOf(null) else taskRepository.observeTask(id)
    }

    val uiState: StateFlow<TaskDetailUiState> = combine(
        taskFlow,
        taskListRepository.observeLists(),
        tagRepository.observeTags(),
        preferencesRepository.preferences.map { it.defaultReminderStyle },
    ) { task, lists, tags, defaultStyle ->
        TaskDetailUiState(
            task = task,
            list = lists.firstOrNull { it.id == task?.listId },
            lists = lists,
            allTags = tags,
            defaultReminderStyle = defaultStyle,
            isLoading = false,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TaskDetailUiState())

    fun onAction(action: TaskDetailAction) {
        when (action) {
            is TaskDetailAction.Load -> taskId.value = action.taskId
            is TaskDetailAction.ToggleComplete -> withTask { task ->
                taskRepository.setCompleted(
                    task.id,
                    action.isCompleted,
                    if (action.isCompleted) System.currentTimeMillis() else null,
                )
            }
            is TaskDetailAction.SetTitle -> edit(null) { it.copy(title = action.title) }
            is TaskDetailAction.SetNotes -> edit(TaskField.NOTES) { it.copy(notes = action.notes) }
            is TaskDetailAction.SetPriority -> edit(TaskField.PRIORITY) { it.copy(priority = action.priority) }
            is TaskDetailAction.SetEffort -> edit(TaskField.EFFORT) { it.copy(effort = action.effort) }
            is TaskDetailAction.SetDuration -> edit(TaskField.DURATION) {
                it.copy(estimatedDurationMinutes = action.minutes)
            }
            is TaskDetailAction.SetDue -> edit(TaskField.DUE_AT) {
                it.copy(dueAt = action.due.epochMillis, dueHasTime = action.due.hasTime)
            }
            is TaskDetailAction.SetList -> edit(TaskField.LIST) { it.copy(listId = action.listId) }
            is TaskDetailAction.SetTags -> withTask { task ->
                // Editing here is an explicit user action, so the field locks permanently (§7.3).
                taskRepository.save(
                    task.copy(
                        userEditedFields = task.userEditedFields + TaskField.TAGS,
                        updatedAt = System.currentTimeMillis(),
                    ),
                    action.tags,
                )
            }
            is TaskDetailAction.UpsertReminder -> withTask { task -> upsertReminder(task, action) }
            is TaskDetailAction.DeleteReminder -> viewModelScope.launch {
                reminderScheduler.cancel(action.reminderId)
                reminderRepository.delete(action.reminderId)
            }
            is TaskDetailAction.SkipNextOccurrence -> viewModelScope.launch {
                // §4.3 — "Offer 'Skip next occurrence'": advance the series by one without firing.
                reminderRepository.getById(action.reminderId)?.let { reminderScheduler.armNextOccurrence(it) }
            }
            TaskDetailAction.Delete -> withTask { task -> taskRepository.delete(task.id) }
        }
    }

    private suspend fun upsertReminder(task: Task, action: TaskDetailAction.UpsertReminder) {
        val trigger = action.value.triggerAt
        if (trigger == null) {
            action.reminderId?.let {
                reminderScheduler.cancel(it)
                reminderRepository.delete(it)
            }
            return
        }
        val reminder = Reminder(
            id = action.reminderId ?: 0,
            taskId = task.id,
            triggerAt = trigger,
            anchorAt = trigger,
            style = action.value.style,
            recurrence = action.value.recurrence,
            endCondition = action.value.endCondition,
        )
        val id = reminderRepository.upsert(reminder)
        reminderScheduler.schedule(reminder.copy(id = id))
    }

    private fun withTask(block: suspend (Task) -> Unit) {
        val id = taskId.value ?: return
        viewModelScope.launch {
            taskRepository.getTask(id)?.let { block(it) }
        }
    }

    /**
     * Applies [transform] and, when [lock] is non-null, records the field as user-edited so a
     * later "re-suggest" on this task can never overwrite it (§7.3/§7.5).
     */
    private fun edit(lock: TaskField?, transform: (Task) -> Task) = withTask { task ->
        val updated = transform(task).copy(
            updatedAt = System.currentTimeMillis(),
            userEditedFields = if (lock != null) task.userEditedFields + lock else task.userEditedFields,
        )
        taskRepository.save(updated, task.tags.map { it.name })
    }
}
