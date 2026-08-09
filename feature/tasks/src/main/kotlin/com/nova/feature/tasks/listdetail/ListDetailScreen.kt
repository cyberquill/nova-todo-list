package com.nova.feature.tasks.listdetail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.ChecklistRtl
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.nova.core.designsystem.component.AuroraBackground
import com.nova.core.designsystem.component.ListIcons
import com.nova.core.designsystem.component.NovaEmptyState
import com.nova.core.designsystem.component.ProgressRing
import com.nova.core.designsystem.format.TaskFormat
import com.nova.core.designsystem.theme.TextSecondary
import com.nova.core.model.Task
import com.nova.feature.tasks.common.TaskRow
import com.nova.feature.tasks.filter.TaskFilterBar

@Composable
fun ListDetailRoute(
    listId: Long,
    onTaskClick: (Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ListDetailViewModel = hiltViewModel(),
) {
    LaunchedEffect(listId) { viewModel.onAction(ListDetailAction.Load(listId)) }
    val uiState by viewModel.uiState.collectAsState()
    ListDetailScreen(
        uiState = uiState,
        onTaskClick = onTaskClick,
        onBack = onBack,
        onAction = viewModel::onAction,
        modifier = modifier,
    )
}

@Composable
fun ListDetailScreen(
    uiState: ListDetailUiState,
    onTaskClick: (Long) -> Unit,
    onBack: () -> Unit,
    onAction: (ListDetailAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = uiState.list?.let { Color(it.accentColor) } ?: MaterialTheme.colorScheme.primary
    var sortMenuOpen by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxWidth()) {
            AuroraBackground(modifier = Modifier.matchParentSize(), intensity = 0.7f)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(start = 4.dp, end = 16.dp, top = 4.dp, bottom = 12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Spacer(Modifier.weight(1f))
                    Box {
                        IconButton(onClick = { sortMenuOpen = true }) {
                            Icon(Icons.AutoMirrored.Outlined.Sort, contentDescription = "Sort tasks")
                        }
                        DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                            TaskSort.entries.forEach { sort ->
                                DropdownMenuItem(
                                    text = { Text(sort.label) },
                                    onClick = {
                                        onAction(ListDetailAction.UpdateSort(sort))
                                        sortMenuOpen = false
                                    },
                                    trailingIcon = {
                                        if (sort == uiState.sort) Text("✓", color = accent)
                                    },
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            uiState.list?.let {
                                Icon(
                                    ListIcons.forKey(it.iconKey),
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Text(
                                text = uiState.list?.name ?: "List",
                                style = MaterialTheme.typography.headlineMedium,
                            )
                        }
                        Text(
                            text = statsLine(uiState),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    val total = uiState.openCount + uiState.completedCount
                    ProgressRing(
                        progress = if (total == 0) 0f else uiState.completedCount.toFloat() / total,
                        size = 52.dp,
                        strokeWidth = 6.dp,
                        gradient = Brush.sweepGradient(listOf(accent, accent.copy(alpha = 0.4f), accent)),
                    )
                }
            }
        }

        TaskFilterBar(
            filter = uiState.filter,
            tags = uiState.allTags,
            onFilterChange = { onAction(ListDetailAction.UpdateFilter(it)) },
            modifier = Modifier.padding(vertical = 4.dp),
        )

        if (uiState.tasks.isEmpty() && !uiState.isLoading) {
            NovaEmptyState(
                icon = Icons.Outlined.ChecklistRtl,
                title = "Nothing here",
                body = "Either this list is clear, or your filters are hiding everything.",
                modifier = Modifier.padding(16.dp),
            )
            return@Column
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(uiState.tasks, key = Task::id) { task ->
                TaskRow(
                    task = task,
                    onClick = { onTaskClick(task.id) },
                    onToggleComplete = { onAction(ListDetailAction.ToggleComplete(task.id, it)) },
                    listAccent = accent,
                )
            }
        }
    }
}

private fun statsLine(uiState: ListDetailUiState): String {
    val parts = mutableListOf("${uiState.openCount} open")
    if (uiState.completedCount > 0) parts += "${uiState.completedCount} done"
    if (uiState.estimatedMinutes > 0) parts += "~${TaskFormat.durationLabel(uiState.estimatedMinutes)} of work"
    return parts.joinToString(" · ")
}
