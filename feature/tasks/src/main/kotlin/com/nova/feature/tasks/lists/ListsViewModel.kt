package com.nova.feature.tasks.lists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nova.core.database.repository.TaskListRepository
import com.nova.core.database.repository.TaskRepository
import com.nova.core.model.INBOX_LIST_ID
import com.nova.core.model.TaskList
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TaskListCardUiState(
    val list: TaskList,
    val openCount: Int,
    val totalCount: Int,
) {
    val progress: Float get() = if (totalCount == 0) 0f else (totalCount - openCount).toFloat() / totalCount
    val isDeletable: Boolean get() = list.id != INBOX_LIST_ID
}

data class ListsUiState(
    val cards: List<TaskListCardUiState> = emptyList(),
    val isLoading: Boolean = true,
) {
    val totalOpen: Int get() = cards.sumOf { it.openCount }
}

sealed interface ListsAction {
    data class Save(val list: TaskList) : ListsAction
    data class DeleteList(val listId: Long) : ListsAction
}

@HiltViewModel
class ListsViewModel @Inject constructor(
    private val taskListRepository: TaskListRepository,
    private val taskRepository: TaskRepository,
) : ViewModel() {

    val uiState: StateFlow<ListsUiState> = combine(
        taskListRepository.observeLists(),
        taskRepository.observeListCounts(),
    ) { lists, counts ->
        val countsByList = counts.associateBy { it.listId }
        ListsUiState(
            cards = lists.map { list ->
                val c = countsByList[list.id]
                TaskListCardUiState(list = list, openCount = c?.open ?: 0, totalCount = c?.total ?: 0)
            },
            isLoading = false,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ListsUiState())

    fun onAction(action: ListsAction) {
        when (action) {
            is ListsAction.Save -> viewModelScope.launch {
                val sortOrder = if (action.list.id == 0L) uiState.value.cards.size else action.list.sortOrder
                taskListRepository.upsert(action.list.copy(sortOrder = sortOrder))
            }
            // Deleting a list rehomes its tasks to Inbox; it never deletes tasks (§4.2).
            is ListsAction.DeleteList -> viewModelScope.launch {
                taskListRepository.delete(action.listId)
            }
        }
    }
}
