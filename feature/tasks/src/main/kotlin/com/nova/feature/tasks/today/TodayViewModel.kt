package com.nova.feature.tasks.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nova.core.database.repository.TaskListRepository
import com.nova.core.database.repository.TaskRepository
import com.nova.core.datastore.UserPreferencesRepository
import com.nova.core.model.CompletionFilter
import com.nova.core.model.DueRange
import com.nova.core.model.DueRangeKind
import com.nova.core.model.INBOX_LIST_ID
import com.nova.core.model.Task
import com.nova.core.model.TaskFilter
import com.nova.core.model.TaskList
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.todayIn
import javax.inject.Inject

data class TodayUiState(
    val overdue: List<Task> = emptyList(),
    val today: List<Task> = emptyList(),
    val upcoming: List<Task> = emptyList(),
    val completedToday: List<Task> = emptyList(),
    /** §8.2 Tasks — "whether completed tasks stay visible". The ring always counts them. */
    val showCompletedSection: Boolean = true,
    val listsById: Map<Long, TaskList> = emptyMap(),
    val isLoading: Boolean = true,
) {
    /** The hero ring measures today's workload only — overdue is called out separately. */
    val progress: Float
        get() {
            val done = completedToday.size
            val total = done + today.size
            return if (total == 0) 0f else done.toFloat() / total
        }

    val isEmpty: Boolean
        get() = overdue.isEmpty() && today.isEmpty() && upcoming.isEmpty() && completedToday.isEmpty()
}

sealed interface TodayAction {
    data class ToggleComplete(val taskId: Long, val isCompleted: Boolean) : TodayAction
    data class QuickAdd(val title: String) : TodayAction
}

@HiltViewModel
class TodayViewModel @Inject constructor(
    private val taskRepository: TaskRepository,
    private val taskListRepository: TaskListRepository,
    private val preferencesRepository: UserPreferencesRepository,
) : ViewModel() {

    private val overdueFlow = taskRepository.observeFiltered(
        TaskFilter(dueRange = DueRange(DueRangeKind.OVERDUE), completion = CompletionFilter.OPEN),
    )
    private val todayFlow = taskRepository.observeFiltered(
        TaskFilter(dueRange = DueRange(DueRangeKind.TODAY), completion = CompletionFilter.OPEN),
    )
    private val upcomingFlow = taskRepository.observeFiltered(
        TaskFilter(dueRange = DueRange(DueRangeKind.WEEK), completion = CompletionFilter.OPEN),
    )
    private val completedTodayFlow = taskRepository.observeFiltered(
        TaskFilter(dueRange = DueRange(DueRangeKind.TODAY), completion = CompletionFilter.COMPLETED),
    )

    val uiState: StateFlow<TodayUiState> = combine(
        overdueFlow,
        todayFlow,
        upcomingFlow,
        completedTodayFlow,
        combine(
            taskListRepository.observeLists(),
            preferencesRepository.preferences,
        ) { lists, prefs -> lists to prefs.keepCompletedVisible },
    ) { overdue, today, upcoming, completed, (lists, keepCompletedVisible) ->
        val todayIds = today.map { it.id }.toSet()
        TodayUiState(
            overdue = overdue,
            today = today,
            // "This week" overlaps "today"; showing a task twice reads as a bug, not a feature.
            upcoming = upcoming.filterNot { it.id in todayIds },
            completedToday = completed,
            showCompletedSection = keepCompletedVisible,
            listsById = lists.associateBy { it.id },
            isLoading = false,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayUiState())

    fun onAction(action: TodayAction) {
        when (action) {
            is TodayAction.ToggleComplete -> viewModelScope.launch {
                taskRepository.setCompleted(
                    action.taskId,
                    action.isCompleted,
                    if (action.isCompleted) System.currentTimeMillis() else null,
                )
            }
            is TodayAction.QuickAdd -> viewModelScope.launch {
                val title = action.title.trim()
                if (title.isEmpty()) return@launch
                val prefs = preferencesRepository.preferences.first()
                val now = System.currentTimeMillis()
                val timeZone = TimeZone.currentSystemDefault()
                // Inline quick-add deliberately skips AI: it is a capture affordance, and the
                // full composer is one tap away when the details matter (§10 row 1). It is
                // dated today so the task actually lands in the section it was typed into.
                taskRepository.save(
                    Task(
                        listId = prefs.defaultListId ?: INBOX_LIST_ID,
                        title = title,
                        dueAt = Clock.System.todayIn(timeZone).atStartOfDayIn(timeZone).toEpochMilliseconds(),
                        dueHasTime = false,
                        createdAt = now,
                        updatedAt = now,
                    ),
                    emptyList(),
                )
            }
        }
    }
}
