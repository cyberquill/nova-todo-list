package com.nova.feature.tasks.listdetail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nova.core.database.repository.TagRepository
import com.nova.core.database.repository.TaskListRepository
import com.nova.core.database.repository.TaskRepository
import com.nova.core.model.CompletionFilter
import com.nova.core.model.Tag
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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** §10 row 3 — grouped task list with a filter bar, sort control and per-list stats. */
enum class TaskSort(val label: String) {
    DUE_DATE("Due date"),
    PRIORITY("Priority"),
    EFFORT("Effort"),
    CREATED("Recently added"),
    ALPHABETICAL("A–Z"),
}

data class ListDetailUiState(
    val list: TaskList? = null,
    val tasks: List<Task> = emptyList(),
    val allTags: List<Tag> = emptyList(),
    val filter: TaskFilter = TaskFilter(),
    val sort: TaskSort = TaskSort.DUE_DATE,
    val isLoading: Boolean = true,
) {
    val openCount: Int get() = tasks.count { !it.isCompleted }
    val completedCount: Int get() = tasks.count { it.isCompleted }
    val estimatedMinutes: Int get() = tasks.filterNot { it.isCompleted }.sumOf { it.estimatedDurationMinutes ?: 0 }
}

sealed interface ListDetailAction {
    data class Load(val listId: Long) : ListDetailAction
    data class UpdateFilter(val filter: TaskFilter) : ListDetailAction
    data class UpdateSort(val sort: TaskSort) : ListDetailAction
    data class ToggleComplete(val taskId: Long, val isCompleted: Boolean) : ListDetailAction
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ListDetailViewModel @Inject constructor(
    private val taskRepository: TaskRepository,
    private val taskListRepository: TaskListRepository,
    private val tagRepository: TagRepository,
) : ViewModel() {

    private val listId = MutableStateFlow<Long?>(null)
    private val filter = MutableStateFlow(TaskFilter(completion = CompletionFilter.OPEN))
    private val sort = MutableStateFlow(TaskSort.DUE_DATE)

    private val tasksFlow = combine(listId, filter) { id, f -> id to f }
        .flatMapLatest { (id, f) ->
            // Filtering happens in SQL, never in Kotlin (§10.3); only ordering is applied here,
            // because sort keys like "priority" are enum names in the DB and would sort wrong.
            val effectiveFilter = if (id != null) f.copy(listIds = setOf(id)) else f
            taskRepository.observeFiltered(effectiveFilter)
        }

    val uiState: StateFlow<ListDetailUiState> = combine(
        listId,
        tasksFlow,
        filter,
        sort,
        combine(taskListRepository.observeLists(), tagRepository.observeTags()) { lists, tags -> lists to tags },
    ) { id, tasks, currentFilter, currentSort, (lists, tags) ->
        ListDetailUiState(
            list = lists.firstOrNull { it.id == id },
            tasks = tasks.sortedWith(currentSort.comparator()),
            allTags = tags,
            filter = currentFilter,
            sort = currentSort,
            isLoading = false,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ListDetailUiState())

    fun onAction(action: ListDetailAction) {
        when (action) {
            is ListDetailAction.Load -> listId.value = action.listId
            is ListDetailAction.UpdateFilter -> filter.value = action.filter
            is ListDetailAction.UpdateSort -> sort.value = action.sort
            is ListDetailAction.ToggleComplete -> viewModelScope.launch {
                taskRepository.setCompleted(
                    action.taskId,
                    action.isCompleted,
                    if (action.isCompleted) System.currentTimeMillis() else null,
                )
            }
        }
    }
}

fun TaskSort.comparator(): Comparator<Task> = when (this) {
    // Undated tasks sink to the bottom rather than pretending to be due at epoch zero.
    TaskSort.DUE_DATE -> compareBy<Task> { it.dueAt == null }.thenBy { it.dueAt ?: Long.MAX_VALUE }
    TaskSort.PRIORITY -> compareBy<Task> { it.priority == null }
        .thenByDescending { it.priority?.ordinal ?: -1 }
        .thenBy { it.dueAt ?: Long.MAX_VALUE }
    TaskSort.EFFORT -> compareBy<Task> { it.effort == null }.thenBy { it.effort?.ordinal ?: Int.MAX_VALUE }
    TaskSort.CREATED -> compareByDescending { it.createdAt }
    TaskSort.ALPHABETICAL -> compareBy { it.title.lowercase() }
}
