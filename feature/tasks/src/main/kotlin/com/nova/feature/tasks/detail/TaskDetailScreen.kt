package com.nova.feature.tasks.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.nova.core.designsystem.component.AuroraBackground
import com.nova.core.designsystem.component.ColorDot
import com.nova.core.designsystem.component.CompletionToggle
import com.nova.core.designsystem.component.ListIcons
import com.nova.core.designsystem.component.PropertyChip
import com.nova.core.designsystem.format.TaskFormat
import com.nova.core.designsystem.theme.TextSecondary
import com.nova.core.designsystem.theme.effortColor
import com.nova.core.designsystem.theme.priorityColor
import com.nova.core.model.Reminder
import com.nova.core.model.ReminderStyle
import com.nova.feature.tasks.common.DueSheet
import com.nova.feature.tasks.common.DueValue
import com.nova.feature.tasks.common.DurationSheet
import com.nova.feature.tasks.common.EffortSheet
import com.nova.feature.tasks.common.ListSheet
import com.nova.feature.tasks.common.PropertyEditor
import com.nova.feature.tasks.common.PrioritySheet
import com.nova.feature.tasks.common.ReminderSheet
import com.nova.feature.tasks.common.ReminderValue
import com.nova.feature.tasks.common.TagsSheet
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** Screen #5 — full editor: properties, reminders, tags, notes, activity (§10 row 5). */
@Composable
fun TaskDetailRoute(
    taskId: Long,
    onBack: () -> Unit,
    onDeleted: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TaskDetailViewModel = hiltViewModel(),
) {
    LaunchedEffect(taskId) { viewModel.onAction(TaskDetailAction.Load(taskId)) }
    val uiState by viewModel.uiState.collectAsState()
    TaskDetailScreen(
        uiState = uiState,
        onAction = viewModel::onAction,
        onBack = onBack,
        onDeleted = onDeleted,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskDetailScreen(
    uiState: TaskDetailUiState,
    onAction: (TaskDetailAction) -> Unit,
    onBack: () -> Unit,
    onDeleted: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val task = uiState.task
    var editor by remember { mutableStateOf(PropertyEditor.NONE) }
    var editingReminder by remember { mutableStateOf<Reminder?>(null) }
    var addingReminder by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    if (task == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (!uiState.isLoading) Text("This task no longer exists.", color = TextSecondary)
        }
        return
    }

    val accent = uiState.list?.let { Color(it.accentColor) } ?: MaterialTheme.colorScheme.primary

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = {},
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            },
            actions = {
                IconButton(onClick = { confirmDelete = true }) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete task")
                }
            },
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 48.dp),
        ) {
            // Hero: completion + title, over a soft aurora wash tinted by the list accent.
            Box {
                AuroraBackground(modifier = Modifier.matchParentSize(), intensity = 0.5f)
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    CompletionToggle(
                        checked = task.isCompleted,
                        onCheckedChange = { onAction(TaskDetailAction.ToggleComplete(it)) },
                        accent = accent,
                        contentDescriptionText = if (task.isCompleted) "Mark as not done" else "Mark as done",
                    )
                    TitleField(
                        title = task.title,
                        isCompleted = task.isCompleted,
                        onCommit = { onAction(TaskDetailAction.SetTitle(it)) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            uiState.list?.let { list ->
                Row(
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .clip(MaterialTheme.shapes.small)
                        .clickable { editor = PropertyEditor.LIST }
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        ListIcons.forKey(list.iconKey),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(list.name, style = MaterialTheme.typography.labelLarge, color = accent)
                }
            }

            SectionLabel("Properties")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PropertyChip(
                    label = task.dueAt?.let { TaskFormat.dueLabel(it, task.dueHasTime) } ?: "Due date",
                    semanticLabel = task.dueAt?.let { "Due ${TaskFormat.dueLabel(it, task.dueHasTime)}" } ?: "Due date",
                    icon = Icons.Outlined.Event,
                    isAiSuggested = false,
                    isGhost = task.dueAt == null,
                    onClick = { editor = PropertyEditor.DUE },
                    onLongClick = { onAction(TaskDetailAction.SetDue(DueValue(null, false))) },
                )
                PropertyChip(
                    label = task.priority?.let { TaskFormat.priorityLabel(it) } ?: "Priority",
                    semanticLabel = task.priority?.let { "${TaskFormat.priorityLabel(it)} priority" } ?: "Priority",
                    icon = Icons.Outlined.Flag,
                    accent = task.priority?.let { priorityColor(it) } ?: Color.Unspecified,
                    isAiSuggested = false,
                    isGhost = task.priority == null,
                    onClick = { editor = PropertyEditor.PRIORITY },
                    onLongClick = { onAction(TaskDetailAction.SetPriority(null)) },
                )
                PropertyChip(
                    label = task.effort?.let { TaskFormat.effortLabel(it) } ?: "Effort",
                    semanticLabel = task.effort?.let { TaskFormat.effortDescription(it) } ?: "Effort",
                    icon = Icons.Outlined.Bolt,
                    accent = task.effort?.let { effortColor(it) } ?: Color.Unspecified,
                    isAiSuggested = false,
                    isGhost = task.effort == null,
                    onClick = { editor = PropertyEditor.EFFORT },
                    onLongClick = { onAction(TaskDetailAction.SetEffort(null)) },
                )
                PropertyChip(
                    label = task.estimatedDurationMinutes?.let { TaskFormat.durationLabel(it) } ?: "Duration",
                    semanticLabel = task.estimatedDurationMinutes
                        ?.let { "Takes ${TaskFormat.durationDescription(it)}" } ?: "Duration",
                    icon = Icons.Outlined.Schedule,
                    isAiSuggested = false,
                    isGhost = task.estimatedDurationMinutes == null,
                    onClick = { editor = PropertyEditor.DURATION },
                    onLongClick = { onAction(TaskDetailAction.SetDuration(null)) },
                )
            }

            SectionLabel("Tags")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                task.tags.forEach { tag ->
                    PropertyChip(
                        label = "#${tag.name}",
                        semanticLabel = "Tagged ${tag.name}",
                        accent = Color(tag.color),
                        isAiSuggested = false,
                        isGhost = false,
                        onClick = { editor = PropertyEditor.TAGS },
                        onLongClick = {
                            onAction(TaskDetailAction.SetTags(task.tags.map { it.name } - tag.name))
                        },
                    )
                }
                PropertyChip(
                    label = if (task.tags.isEmpty()) "Add tags" else "Edit",
                    isAiSuggested = false,
                    isGhost = true,
                    onClick = { editor = PropertyEditor.TAGS },
                )
            }

            SectionLabel("Reminders")
            if (task.reminders.isEmpty()) {
                Text(
                    text = "No reminders yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            }
            task.reminders.forEach { reminder ->
                ReminderCard(
                    reminder = reminder,
                    accent = accent,
                    onEdit = { editingReminder = reminder },
                    onDelete = { onAction(TaskDetailAction.DeleteReminder(reminder.id)) },
                    onSkip = { onAction(TaskDetailAction.SkipNextOccurrence(reminder.id)) },
                )
            }
            TextButton(onClick = { addingReminder = true }, modifier = Modifier.padding(top = 4.dp)) {
                Icon(Icons.Outlined.Alarm, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add reminder")
            }

            SectionLabel("Notes")
            NotesField(
                notes = task.notes,
                onCommit = { onAction(TaskDetailAction.SetNotes(it)) },
            )

            SectionLabel("Activity")
            ActivityRow("Created", task.createdAt)
            ActivityRow("Last updated", task.updatedAt)
            task.completedAt?.let { ActivityRow("Completed", it) }
        }
    }

    // ---- Sheets & dialogs -------------------------------------------------------------

    when (editor) {
        PropertyEditor.NONE -> Unit
        PropertyEditor.PRIORITY -> PrioritySheet(
            selected = task.priority,
            onSelect = { onAction(TaskDetailAction.SetPriority(it)) },
            onDismiss = { editor = PropertyEditor.NONE },
        )
        PropertyEditor.EFFORT -> EffortSheet(
            selected = task.effort,
            onSelect = { onAction(TaskDetailAction.SetEffort(it)) },
            onDismiss = { editor = PropertyEditor.NONE },
        )
        PropertyEditor.DURATION -> DurationSheet(
            selected = task.estimatedDurationMinutes,
            onSelect = { onAction(TaskDetailAction.SetDuration(it)) },
            onDismiss = { editor = PropertyEditor.NONE },
        )
        PropertyEditor.DUE -> DueSheet(
            value = DueValue(task.dueAt, task.dueHasTime),
            onSelect = { onAction(TaskDetailAction.SetDue(it)) },
            onDismiss = { editor = PropertyEditor.NONE },
        )
        PropertyEditor.LIST -> ListSheet(
            lists = uiState.lists,
            selectedId = task.listId,
            onSelect = { onAction(TaskDetailAction.SetList(it)) },
            onDismiss = { editor = PropertyEditor.NONE },
        )
        PropertyEditor.TAGS -> TagsSheet(
            allTags = uiState.allTags,
            selected = task.tags.map { it.name },
            onSelect = { onAction(TaskDetailAction.SetTags(it)) },
            onDismiss = { editor = PropertyEditor.NONE },
        )
        else -> Unit
    }

    if (addingReminder || editingReminder != null) {
        val current = editingReminder
        ReminderSheet(
            value = ReminderValue(
                triggerAt = current?.triggerAt,
                style = current?.style ?: uiState.defaultReminderStyle,
                recurrence = current?.recurrence,
                endCondition = current?.endCondition,
            ),
            defaultStyle = uiState.defaultReminderStyle,
            onSelect = { onAction(TaskDetailAction.UpsertReminder(current?.id, it)) },
            onDismiss = {
                addingReminder = false
                editingReminder = null
            },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this task?") },
            text = { Text("\"${task.title}\" and its reminders will be removed. This can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onAction(TaskDetailAction.Delete)
                    onDeleted()
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun TitleField(
    title: String,
    isCompleted: Boolean,
    onCommit: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var text by remember(title) { mutableStateOf(title) }
    TextField(
        value = text,
        onValueChange = { text = it },
        modifier = modifier.padding(top = 4.dp),
        textStyle = MaterialTheme.typography.headlineSmall.copy(
            textDecoration = if (isCompleted) TextDecoration.LineThrough else null,
        ),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            focusedIndicatorColor = MaterialTheme.colorScheme.primary,
            unfocusedIndicatorColor = Color.Transparent,
        ),
    )
    // Commit on leaving composition or when the text settles differs from the stored value.
    LaunchedEffect(text) {
        if (text.isNotBlank() && text != title) {
            kotlinx.coroutines.delay(600)
            onCommit(text.trim())
        }
    }
}

@Composable
private fun NotesField(notes: String?, onCommit: (String?) -> Unit) {
    var text by remember(notes) { mutableStateOf(notes.orEmpty()) }
    TextField(
        value = text,
        onValueChange = { text = it },
        modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp),
        placeholder = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Outlined.Notes, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Anything worth remembering…")
            }
        },
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
        ),
    )
    LaunchedEffect(text) {
        if (text != notes.orEmpty()) {
            kotlinx.coroutines.delay(600)
            onCommit(text.takeIf { it.isNotBlank() })
        }
    }
}

@Composable
private fun ReminderCard(
    reminder: Reminder,
    accent: Color,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onSkip: () -> Unit,
) {
    val timeZone = TimeZone.currentSystemDefault()
    val anchorLocal = Instant.fromEpochMilliseconds(reminder.anchorAt).toLocalDateTime(timeZone)
    val summary = buildString {
        append(TaskFormat.dateTimeLabel(reminder.triggerAt))
        append(" · ")
        append(TaskFormat.reminderStyleLabel(reminder.style))
        reminder.recurrence?.let { append(" · ${TaskFormat.recurrenceLabel(it, anchorLocal)}") }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onEdit)
            .padding(12.dp)
            .semantics { contentDescription = "Reminder, $summary, double tap to edit" },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (reminder.style == ReminderStyle.ALARM) {
                        Icons.Outlined.Alarm
                    } else {
                        Icons.Outlined.Notifications
                    },
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(TaskFormat.dateTimeLabel(reminder.triggerAt), style = MaterialTheme.typography.bodyLarge)
                reminder.recurrence?.let {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Outlined.Repeat, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(12.dp))
                        Text(
                            text = TaskFormat.recurrenceLabel(it, anchorLocal),
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary,
                        )
                    }
                }
                if (!reminder.isEnabled) {
                    Text("Finished", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                }
            }
            if (reminder.recurrence != null) {
                IconButton(onClick = onSkip) {
                    Icon(Icons.Outlined.SkipNext, contentDescription = "Skip next occurrence")
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete reminder")
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = TextSecondary,
        modifier = Modifier.padding(top = 24.dp, bottom = 8.dp),
    )
}

@Composable
private fun ActivityRow(label: String, epochMillis: Long) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        Text(TaskFormat.dateTimeLabel(epochMillis), style = MaterialTheme.typography.bodyMedium)
    }
}
