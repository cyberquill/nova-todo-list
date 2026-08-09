package com.nova.feature.tasks.search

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
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SearchUiState(
    val query: String = "",
    val filter: TaskFilter = TaskFilter(completion = CompletionFilter.ALL),
    val results: List<Task> = emptyList(),
    val allTags: List<Tag> = emptyList(),
    val listsById: Map<Long, TaskList> = emptyMap(),
) {
    val hasCriteria: Boolean
        get() = query.isNotBlank() || filter.copy(query = null, completion = CompletionFilter.ALL) != TaskFilter(completion = CompletionFilter.ALL)
}

sealed interface SearchAction {
    data class UpdateQuery(val query: String) : SearchAction
    data class UpdateFilter(val filter: TaskFilter) : SearchAction
    data class ToggleComplete(val taskId: Long, val isCompleted: Boolean) : SearchAction
}

/** Screen #7 — full-text over titles/notes, plus the shared filter chips (§10 row 7). */
@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val taskRepository: TaskRepository,
    taskListRepository: TaskListRepository,
    tagRepository: TagRepository,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val filter = MutableStateFlow(TaskFilter(completion = CompletionFilter.ALL))

    private val resultsFlow = combine(
        query.debounce(180).distinctUntilChanged(),
        filter,
    ) { q, f -> f.copy(query = q.trim().takeIf { it.isNotBlank() }) }
        .flatMapLatest { effective ->
            // An empty search with no facets would just dump the whole database, which is
            // noise rather than a result. Show the empty state instead.
            if (effective.query == null && effective == TaskFilter(completion = effective.completion)) {
                flowOf(emptyList())
            } else {
                taskRepository.observeFiltered(effective)
            }
        }

    val uiState: StateFlow<SearchUiState> = combine(
        query,
        filter,
        resultsFlow,
        tagRepository.observeTags(),
        taskListRepository.observeLists(),
    ) { q, f, results, tags, lists ->
        SearchUiState(
            query = q,
            filter = f,
            results = results,
            allTags = tags,
            listsById = lists.associateBy { it.id },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchUiState())

    fun onAction(action: SearchAction) {
        when (action) {
            is SearchAction.UpdateQuery -> query.value = action.query
            is SearchAction.UpdateFilter -> filter.value = action.filter
            is SearchAction.ToggleComplete -> viewModelScope.launch {
                taskRepository.setCompleted(
                    action.taskId,
                    action.isCompleted,
                    if (action.isCompleted) System.currentTimeMillis() else null,
                )
            }
        }
    }
}
