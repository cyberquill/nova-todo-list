package com.nova.feature.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nova.core.database.repository.TaskListRepository
import com.nova.core.database.repository.TaskRepository
import com.nova.core.datastore.UserPreferencesRepository
import com.nova.core.model.CompletionFilter
import com.nova.core.model.DueRange
import com.nova.core.model.DueRangeKind
import com.nova.core.model.Task
import com.nova.core.model.TaskFilter
import com.nova.core.model.TaskList
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.stateIn
import kotlinx.datetime.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn
import javax.inject.Inject

data class CalendarUiState(
    val visibleMonth: LocalDate = LocalDate(2000, 1, 1),
    val today: LocalDate = LocalDate(2000, 1, 1),
    val selectedDate: LocalDate? = null,
    val tasksByDate: Map<LocalDate, List<Task>> = emptyMap(),
    val listsById: Map<Long, TaskList> = emptyMap(),
    val weekStart: DayOfWeek = DayOfWeek.MONDAY,
    val isLoading: Boolean = true,
) {
    val agendaTasks: List<Task> get() = selectedDate?.let { tasksByDate[it] }.orEmpty()
}

sealed interface CalendarAction {
    data class ShowMonth(val monthStart: LocalDate) : CalendarAction
    data object NextMonth : CalendarAction
    data object PreviousMonth : CalendarAction
    data object JumpToToday : CalendarAction
    data class SelectDate(val date: LocalDate) : CalendarAction
    data class ToggleComplete(val taskId: Long, val isCompleted: Boolean) : CalendarAction

    /** §10.2 — drag a task from the agenda onto a day cell to reschedule it. */
    data class Reschedule(val taskId: Long, val date: LocalDate) : CalendarAction
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CalendarViewModel @Inject constructor(
    private val taskRepository: TaskRepository,
    taskListRepository: TaskListRepository,
    preferencesRepository: UserPreferencesRepository,
) : ViewModel() {

    private val timeZone = TimeZone.currentSystemDefault()
    private val today = Clock.System.todayIn(timeZone)
    private val visibleMonth = MutableStateFlow(LocalDate(today.year, today.monthNumber, 1))
    private val selectedDate = MutableStateFlow<LocalDate?>(today)

    private val monthTasks = visibleMonth.flatMapLatest { month ->
        // One month either side is loaded so swiping between months doesn't flash empty cells
        // and the agenda for a spill-over week is already populated.
        val start = month.plus(DatePeriod(months = -1))
        val end = month.plus(DatePeriod(months = 2))
        val filter = TaskFilter(
            dueRange = DueRange(
                DueRangeKind.CUSTOM,
                startEpochMillis = start.atStartOfDayIn(timeZone).toEpochMilliseconds(),
                endEpochMillis = end.atStartOfDayIn(timeZone).toEpochMilliseconds(),
            ),
            completion = CompletionFilter.ALL,
        )
        taskRepository.observeFiltered(filter).map { tasks ->
            tasks.filter { it.dueAt != null }
                .groupBy { task -> Instant.fromEpochMilliseconds(task.dueAt!!).toLocalDateTime(timeZone).date }
        }
    }

    val uiState: StateFlow<CalendarUiState> = combine(
        visibleMonth,
        selectedDate,
        monthTasks,
        taskListRepository.observeLists(),
        preferencesRepository.preferences.map { it.weekStartIsoDayNumber },
    ) { month, selected, grouped, lists, weekStartIso ->
        CalendarUiState(
            visibleMonth = month,
            today = today,
            selectedDate = selected,
            tasksByDate = grouped,
            listsById = lists.associateBy { it.id },
            weekStart = runCatching { DayOfWeek(weekStartIso) }.getOrDefault(DayOfWeek.MONDAY),
            isLoading = false,
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        CalendarUiState(visibleMonth = visibleMonth.value, today = today, selectedDate = today),
    )

    fun onAction(action: CalendarAction) {
        when (action) {
            is CalendarAction.ShowMonth -> visibleMonth.value = action.monthStart
            CalendarAction.NextMonth -> visibleMonth.value = visibleMonth.value.plus(DatePeriod(months = 1))
            CalendarAction.PreviousMonth -> visibleMonth.value = visibleMonth.value.plus(DatePeriod(months = -1))
            CalendarAction.JumpToToday -> {
                visibleMonth.value = LocalDate(today.year, today.monthNumber, 1)
                selectedDate.value = today
            }
            is CalendarAction.SelectDate -> selectedDate.value = action.date
            is CalendarAction.ToggleComplete -> viewModelScope.launch {
                taskRepository.setCompleted(
                    action.taskId,
                    action.isCompleted,
                    if (action.isCompleted) System.currentTimeMillis() else null,
                )
            }
            is CalendarAction.Reschedule -> viewModelScope.launch { reschedule(action) }
        }
    }

    /** Preserves the original time of day when a dated-with-time task is moved (§4.2). */
    private suspend fun reschedule(action: CalendarAction.Reschedule) {
        val task = taskRepository.getTask(action.taskId) ?: return
        val newDue = if (task.dueHasTime && task.dueAt != null) {
            val time = Instant.fromEpochMilliseconds(task.dueAt!!).toLocalDateTime(timeZone).time
            kotlinx.datetime.LocalDateTime(action.date, time).toInstant(timeZone).toEpochMilliseconds()
        } else {
            action.date.atStartOfDayIn(timeZone).toEpochMilliseconds()
        }
        taskRepository.setDue(task.id, newDue, task.dueHasTime)
        selectedDate.value = action.date
    }
}
