package com.nova.feature.tasks.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.nova.core.designsystem.component.NovaEmptyState
import com.nova.core.designsystem.component.SectionHeader
import com.nova.core.model.Task
import com.nova.feature.tasks.common.TaskRow
import com.nova.feature.tasks.filter.TaskFilterBar

@Composable
fun SearchRoute(
    onTaskClick: (Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    SearchScreen(
        uiState = uiState,
        onAction = viewModel::onAction,
        onTaskClick = onTaskClick,
        onBack = onBack,
        modifier = modifier,
    )
}

@Composable
fun SearchScreen(
    uiState: SearchUiState,
    onAction: (SearchAction) -> Unit,
    onTaskClick: (Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(start = 4.dp, end = 12.dp, top = 4.dp),
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            TextField(
                value = uiState.query,
                onValueChange = { onAction(SearchAction.UpdateQuery(it)) },
                modifier = Modifier.weight(1f).focusRequester(focusRequester),
                placeholder = { Text("Search tasks and notes") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (uiState.query.isNotEmpty()) {
                        IconButton(onClick = { onAction(SearchAction.UpdateQuery("")) }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
            )
        }

        TaskFilterBar(
            filter = uiState.filter,
            tags = uiState.allTags,
            onFilterChange = { onAction(SearchAction.UpdateFilter(it)) },
            modifier = Modifier.padding(vertical = 4.dp),
        )

        when {
            !uiState.hasCriteria -> NovaEmptyState(
                icon = Icons.Outlined.Search,
                title = "Find anything",
                body = "Search titles and notes, or narrow things down with the filters above.",
                modifier = Modifier.padding(16.dp),
            )

            uiState.results.isEmpty() -> NovaEmptyState(
                icon = Icons.Outlined.SearchOff,
                title = "No matches",
                body = "Nothing matched \"${uiState.query}\" with these filters.",
                modifier = Modifier.padding(16.dp),
            )

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                item {
                    SectionHeader(
                        title = "${uiState.results.size} result${if (uiState.results.size == 1) "" else "s"}",
                    )
                }
                items(uiState.results, key = Task::id) { task ->
                    val list = uiState.listsById[task.listId]
                    TaskRow(
                        task = task,
                        onClick = { onTaskClick(task.id) },
                        onToggleComplete = { onAction(SearchAction.ToggleComplete(task.id, it)) },
                        listAccent = list?.let { Color(it.accentColor) } ?: Color.Unspecified,
                        showListChip = list?.name,
                    )
                }
            }
        }
    }
}
