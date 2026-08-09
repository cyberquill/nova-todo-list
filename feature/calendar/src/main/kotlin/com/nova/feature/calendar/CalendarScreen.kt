package com.nova.feature.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.nova.core.designsystem.component.AuroraBackground
import com.nova.core.designsystem.component.NovaEmptyState
import com.nova.core.designsystem.format.TaskFormat
import com.nova.core.designsystem.theme.Outline
import com.nova.core.designsystem.theme.Overdue
import com.nova.core.designsystem.theme.TextSecondary
import com.nova.core.designsystem.theme.priorityColor
import com.nova.core.model.Task
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.plus

/** Screen #6 — month grid with density dots plus an agenda pane (§10.2). */
@Composable
fun CalendarRoute(
    onTaskClick: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CalendarViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    CalendarScreen(
        uiState = uiState,
        onAction = viewModel::onAction,
        onTaskClick = onTaskClick,
        modifier = modifier,
    )
}

@Composable
fun CalendarScreen(
    uiState: CalendarUiState,
    onAction: (CalendarAction) -> Unit,
    onTaskClick: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Drag-to-reschedule needs to know where every day cell landed on screen, because the drag
    // starts in the agenda list and ends over the grid — two separate scrollable subtrees.
    val cellBounds = remember { mutableStateMapOf<LocalDate, Rect>() }
    var dragPosition by remember { mutableStateOf<Offset?>(null) }
    var draggingTask by remember { mutableStateOf<Task?>(null) }
    val hoveredDate = dragPosition?.let { position ->
        cellBounds.entries.firstOrNull { it.value.contains(position) }?.key
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            CalendarHeader(uiState = uiState, onAction = onAction)

            MonthGrid(
                uiState = uiState,
                hoveredDate = hoveredDate,
                onDateSelected = { onAction(CalendarAction.SelectDate(it)) },
                onCellPositioned = { date, rect -> cellBounds[date] = rect },
            )

            AgendaPane(
                uiState = uiState,
                onTaskClick = onTaskClick,
                onToggleComplete = { id, done -> onAction(CalendarAction.ToggleComplete(id, done)) },
                onDragStart = { task, offset ->
                    draggingTask = task
                    dragPosition = offset
                },
                onDrag = { dragPosition = it },
                onDragEnd = {
                    val task = draggingTask
                    val target = hoveredDate
                    if (task != null && target != null) {
                        onAction(CalendarAction.Reschedule(task.id, target))
                    }
                    draggingTask = null
                    dragPosition = null
                },
                modifier = Modifier.weight(1f),
            )
        }

        // Floating hint while dragging, so the gesture has a visible subject.
        draggingTask?.let { task ->
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(8.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.small)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(
                    text = hoveredDate?.let { "Move to ${TaskFormat.dayLabel(it)}" } ?: "Drop on a day",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun CalendarHeader(uiState: CalendarUiState, onAction: (CalendarAction) -> Unit) {
    Box(modifier = Modifier.fillMaxWidth()) {
        AuroraBackground(modifier = Modifier.matchParentSize(), intensity = 0.6f)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { onAction(CalendarAction.PreviousMonth) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month")
            }
            Text(
                text = TaskFormat.monthTitle(uiState.visibleMonth),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = TaskFormat.monthTitle(uiState.visibleMonth) },
            )
            TextButton(onClick = { onAction(CalendarAction.JumpToToday) }) { Text("Today") }
            IconButton(onClick = { onAction(CalendarAction.NextMonth) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month")
            }
        }
    }
}

@Composable
private fun MonthGrid(
    uiState: CalendarUiState,
    hoveredDate: LocalDate?,
    onDateSelected: (LocalDate) -> Unit,
    onCellPositioned: (LocalDate, Rect) -> Unit,
) {
    val weekStartIso = uiState.weekStart.isoDayNumber
    val firstOfMonth = uiState.visibleMonth
    val leadingBlanks = ((firstOfMonth.dayOfWeek.isoDayNumber - weekStartIso) + 7) % 7
    val gridStart = firstOfMonth.plus(-leadingBlanks, DateTimeUnit.DAY)
    val weeks = 6

    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        Row(modifier = Modifier.fillMaxWidth()) {
            repeat(7) { index ->
                val day = DayOfWeek(((weekStartIso - 1 + index) % 7) + 1)
                Text(
                    text = TaskFormat.weekdayShort(day),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    modifier = Modifier.weight(1f).padding(vertical = 6.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }

        repeat(weeks) { week ->
            Row(modifier = Modifier.fillMaxWidth()) {
                repeat(7) { dayIndex ->
                    val date = gridStart.plus(week * 7 + dayIndex, DateTimeUnit.DAY)
                    val tasks = uiState.tasksByDate[date].orEmpty()
                    DayCell(
                        date = date,
                        tasks = tasks,
                        inVisibleMonth = date.monthNumber == firstOfMonth.monthNumber,
                        isToday = date == uiState.today,
                        isSelected = date == uiState.selectedDate,
                        isDropTarget = date == hoveredDate,
                        onClick = { onDateSelected(date) },
                        onPositioned = { onCellPositioned(date, it) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    tasks: List<Task>,
    inVisibleMonth: Boolean,
    isToday: Boolean,
    isSelected: Boolean,
    isDropTarget: Boolean,
    onClick: () -> Unit,
    onPositioned: (Rect) -> Unit,
    modifier: Modifier = Modifier,
) {
    val open = tasks.filterNot { it.isCompleted }
    val hasOverdue = open.any { task ->
        task.dueAt?.let { TaskFormat.isOverdue(it, task.dueHasTime) } == true
    }
    // Up to 3 dots coloured by the highest-priority task due that day, plus an overflow count.
    val dotColors = open.take(3).map { task ->
        task.priority?.let { priorityColor(it) } ?: TextSecondary
    }
    val overflow = (open.size - 3).coerceAtLeast(0)

    Column(
        modifier = modifier
            .aspectRatio(0.92f)
            .padding(2.dp)
            .clip(MaterialTheme.shapes.small)
            .background(
                when {
                    isDropTarget -> MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                    isSelected -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)
                    else -> Color.Transparent
                },
            )
            .border(
                width = if (isToday || hasOverdue) 1.dp else 0.dp,
                color = when {
                    hasOverdue -> Overdue
                    isToday -> MaterialTheme.colorScheme.secondary
                    else -> Color.Transparent
                },
                shape = MaterialTheme.shapes.small,
            )
            .clickable(onClick = onClick)
            .onGloballyPositioned { onPositioned(it.boundsInWindow()) }
            .semantics {
                contentDescription = buildString {
                    append("${TaskFormat.monthShort(date.monthNumber)} ${date.dayOfMonth}")
                    if (isToday) append(", today")
                    if (open.isEmpty()) append(", nothing due") else append(", ${open.size} due")
                    if (hasOverdue) append(", has overdue tasks")
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = date.dayOfMonth.toString(),
            style = MaterialTheme.typography.bodyMedium,
            color = when {
                !inVisibleMonth -> TextSecondary.copy(alpha = 0.4f)
                isToday -> MaterialTheme.colorScheme.secondary
                else -> MaterialTheme.colorScheme.onSurface
            },
        )
        Row(
            modifier = Modifier.height(10.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            dotColors.forEach { color ->
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(if (inVisibleMonth) color else color.copy(alpha = 0.4f)),
                )
            }
            if (overflow > 0) {
                Text("+$overflow", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }
        }
    }
}

@Composable
private fun AgendaPane(
    uiState: CalendarUiState,
    onTaskClick: (Long) -> Unit,
    onToggleComplete: (Long, Boolean) -> Unit,
    onDragStart: (Task, Offset) -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val selected = uiState.selectedDate
    val tasks = uiState.agendaTasks

    Column(modifier = modifier.fillMaxWidth().padding(top = 8.dp)) {
        Text(
            text = selected?.let { TaskFormat.dayLabel(it) } ?: "Select a day",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )

        if (tasks.isEmpty()) {
            NovaEmptyState(
                icon = Icons.Outlined.EventAvailable,
                title = "Clear day",
                body = "Nothing is due here. Drag a task onto another date to move it.",
                modifier = Modifier.padding(16.dp),
            )
            return@Column
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(tasks, key = Task::id) { task ->
                // Pointer offsets are local to the row, but the drop targets live in a
                // different subtree, so the row's own window origin is added to project the
                // finger position into the same coordinate space as the day cells.
                var rowOrigin by remember(task.id) { mutableStateOf(Offset.Zero) }
                Box(
                    modifier = Modifier
                        .onGloballyPositioned { rowOrigin = it.boundsInWindow().topLeft }
                        .pointerInput(task.id) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { offset ->
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onDragStart(task, rowOrigin + offset)
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    onDrag(rowOrigin + change.position)
                                },
                                onDragEnd = onDragEnd,
                                onDragCancel = onDragEnd,
                            )
                        },
                ) {
                    AgendaRow(
                        task = task,
                        accent = uiState.listsById[task.listId]?.let { Color(it.accentColor) }
                            ?: MaterialTheme.colorScheme.primary,
                        onClick = { onTaskClick(task.id) },
                        onToggleComplete = { onToggleComplete(task.id, it) },
                    )
                }
            }
        }
    }
}

@Composable
private fun AgendaRow(
    task: Task,
    accent: Color,
    onClick: () -> Unit,
    onToggleComplete: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, Outline, MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        com.nova.core.designsystem.component.CompletionToggle(
            checked = task.isCompleted,
            onCheckedChange = onToggleComplete,
            accent = accent,
            contentDescriptionText = if (task.isCompleted) "Mark ${task.title} as not done" else "Complete ${task.title}",
        )
        Column(modifier = Modifier.weight(1f).padding(start = 4.dp)) {
            Text(task.title, style = MaterialTheme.typography.bodyLarge)
            task.dueAt?.takeIf { task.dueHasTime }?.let {
                Text(
                    text = TaskFormat.dueLabel(it, true),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                )
            }
        }
        task.priority?.let {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(24.dp)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .background(priorityColor(it)),
            )
        }
    }
}
