package com.nova.feature.tasks.composer

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.nova.core.designsystem.component.GradientButton
import com.nova.core.designsystem.component.PropertyChip
import com.nova.core.designsystem.component.aiShimmer
import com.nova.core.designsystem.format.TaskFormat
import com.nova.core.designsystem.theme.effortColor
import com.nova.core.designsystem.theme.priorityColor
import com.nova.core.model.ReminderStyle
import com.nova.core.model.TaskField
import com.nova.feature.tasks.common.DueSheet
import com.nova.feature.tasks.common.DueValue
import com.nova.feature.tasks.common.DurationSheet
import com.nova.feature.tasks.common.EffortSheet
import com.nova.feature.tasks.common.ListSheet
import com.nova.feature.tasks.common.NotesSheet
import com.nova.feature.tasks.common.PrioritySheet
import com.nova.feature.tasks.common.PropertyEditor
import com.nova.feature.tasks.common.ReminderSheet
import com.nova.feature.tasks.common.ReminderValue
import com.nova.feature.tasks.common.TagsSheet
import kotlinx.coroutines.launch

/** Screen #4 — modal bottom sheet composer (§10.1). */
@Composable
fun TaskComposerRoute(
    onSaved: (Long) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    taskId: Long? = null,
    presetListId: Long? = null,
    presetDueAt: Long? = null,
    viewModel: TaskComposerViewModel = hiltViewModel(),
) {
    LaunchedEffect(taskId, presetListId, presetDueAt) {
        taskId?.let(viewModel::loadTask)
        presetListId?.let(viewModel::presetList)
        presetDueAt?.let(viewModel::presetDue)
    }

    val draft by viewModel.draft.collectAsState()
    val lists by viewModel.lists.collectAsState()
    val tags by viewModel.tags.collectAsState()
    val defaultStyle by viewModel.defaultReminderStyle.collectAsState()
    val scope = rememberCoroutineScope()

    TaskComposerSheet(
        draft = draft,
        lists = lists,
        allTags = tags,
        defaultReminderStyle = defaultStyle,
        onTitleChange = viewModel::updateTitle,
        onTitleCommitted = viewModel::onTitleCommitted,
        onPriorityChange = viewModel::updatePriority,
        onEffortChange = viewModel::updateEffort,
        onDurationChange = viewModel::updateDuration,
        onDueChange = viewModel::updateDue,
        onListChange = viewModel::updateList,
        onTagsChange = viewModel::updateTags,
        onReminderChange = viewModel::updateReminder,
        onNotesChange = viewModel::updateNotes,
        onUndoAi = viewModel::undoAiSuggestions,
        onRequestSuggestions = viewModel::requestSuggestions,
        // An in-flight enrichment is cancelled by saving — the UI never blocks on it (§7.2).
        onSave = { scope.launch { onSaved(viewModel.save()) } },
        onDismiss = onDismiss,
        modifier = modifier,
    )
}

@Composable
fun TaskComposerSheet(
    draft: TaskDraft,
    lists: List<com.nova.core.model.TaskList>,
    allTags: List<com.nova.core.model.Tag>,
    defaultReminderStyle: ReminderStyle,
    onTitleChange: (String) -> Unit,
    onTitleCommitted: () -> Unit,
    onPriorityChange: (com.nova.core.model.Priority?) -> Unit,
    onEffortChange: (com.nova.core.model.Effort?) -> Unit,
    onDurationChange: (Int?) -> Unit,
    onDueChange: (DueValue) -> Unit,
    onListChange: (Long) -> Unit,
    onTagsChange: (List<String>) -> Unit,
    onReminderChange: (ReminderValue) -> Unit,
    onNotesChange: (String?) -> Unit,
    onUndoAi: () -> Unit,
    onRequestSuggestions: () -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var editor by remember { mutableStateOf(PropertyEditor.NONE) }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }

    val thinking = draft.aiState == AiComposerState.THINKING
    val selectedList = lists.firstOrNull { it.id == draft.listId }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 24.dp, vertical = 20.dp),
    ) {
        // Grab handle.
        Box(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .width(36.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(MaterialTheme.colorScheme.outline),
        )

        TextField(
            value = draft.title,
            onValueChange = onTitleChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp)
                .focusRequester(focusRequester)
                .onFocusChanged { if (!it.isFocused) onTitleCommitted() },
            placeholder = {
                Text("What needs doing?", style = MaterialTheme.typography.headlineSmall)
            },
            textStyle = MaterialTheme.typography.headlineSmall,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                focusedIndicatorColor = MaterialTheme.colorScheme.primary,
                unfocusedIndicatorColor = MaterialTheme.colorScheme.outline,
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onTitleCommitted() }),
        )

        // §7.2 "Thinking" — a shimmer over the chip row. Never a spinner, never a dialog,
        // and never blocking: every chip below stays fully interactive while it runs.
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 20.dp)
                .clip(MaterialTheme.shapes.large)
                .aiShimmer(thinking)
                .padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PropertyChip(
                label = draft.dueAt?.let { TaskFormat.dueLabel(it, draft.dueHasTime) } ?: "Due date",
                semanticLabel = draft.dueAt?.let { "Due ${TaskFormat.dueLabel(it, draft.dueHasTime)}" } ?: "Due date",
                icon = Icons.Outlined.Event,
                isAiSuggested = TaskField.DUE_AT in draft.lastAiAppliedFields,
                isGhost = draft.dueAt == null,
                onClick = { editor = PropertyEditor.DUE },
                onLongClick = { onDueChange(DueValue(null, false)) },
            )
            PropertyChip(
                label = draft.priority?.let { TaskFormat.priorityLabel(it) } ?: "Priority",
                semanticLabel = draft.priority?.let { "${TaskFormat.priorityLabel(it)} priority" } ?: "Priority",
                icon = Icons.Outlined.Flag,
                accent = draft.priority?.let { priorityColor(it) } ?: Color.Unspecified,
                isAiSuggested = TaskField.PRIORITY in draft.lastAiAppliedFields,
                isGhost = draft.priority == null,
                onClick = { editor = PropertyEditor.PRIORITY },
                onLongClick = { onPriorityChange(null) },
            )
            PropertyChip(
                label = draft.effort?.let { TaskFormat.effortLabel(it) } ?: "Effort",
                semanticLabel = draft.effort?.let { TaskFormat.effortDescription(it) } ?: "Effort",
                icon = Icons.Outlined.Bolt,
                accent = draft.effort?.let { effortColor(it) } ?: Color.Unspecified,
                isAiSuggested = TaskField.EFFORT in draft.lastAiAppliedFields,
                isGhost = draft.effort == null,
                onClick = { editor = PropertyEditor.EFFORT },
                onLongClick = { onEffortChange(null) },
            )
            PropertyChip(
                label = draft.estimatedDurationMinutes?.let { TaskFormat.durationLabel(it) } ?: "Duration",
                semanticLabel = draft.estimatedDurationMinutes
                    ?.let { "Takes ${TaskFormat.durationDescription(it)}" } ?: "Duration",
                icon = Icons.Outlined.Schedule,
                isAiSuggested = TaskField.DURATION in draft.lastAiAppliedFields,
                isGhost = draft.estimatedDurationMinutes == null,
                onClick = { editor = PropertyEditor.DURATION },
                onLongClick = { onDurationChange(null) },
            )
            draft.tags.forEach { tag ->
                PropertyChip(
                    label = "#$tag",
                    semanticLabel = "Tagged $tag",
                    isAiSuggested = TaskField.TAGS in draft.lastAiAppliedFields,
                    isGhost = false,
                    onClick = { editor = PropertyEditor.TAGS },
                    onLongClick = { onTagsChange(draft.tags - tag) },
                )
            }
            if (draft.tags.isEmpty()) {
                PropertyChip(
                    label = "Tags",
                    isAiSuggested = false,
                    isGhost = true,
                    onClick = { editor = PropertyEditor.TAGS },
                )
            }
            PropertyChip(
                label = selectedList?.name ?: "List",
                semanticLabel = selectedList?.let { "In list ${it.name}" } ?: "List",
                accent = selectedList?.let { Color(it.accentColor) } ?: Color.Unspecified,
                isAiSuggested = TaskField.LIST in draft.lastAiAppliedFields,
                isGhost = selectedList == null,
                onClick = { editor = PropertyEditor.LIST },
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = { editor = PropertyEditor.NOTES }) {
                Icon(Icons.AutoMirrored.Outlined.Notes, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (draft.notes.isNullOrBlank()) "Notes" else "Notes ✓")
            }
            TextButton(onClick = { editor = PropertyEditor.REMINDER }) {
                Icon(
                    imageVector = if (draft.reminderStyle == ReminderStyle.ALARM) {
                        Icons.Outlined.Alarm
                    } else {
                        Icons.Outlined.Notifications
                    },
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = draft.reminderTriggerAt
                        ?.let { TaskFormat.dateTimeLabel(it) }
                        ?: "Reminder",
                )
            }
        }

        // §7.4 — one undo affordance for the whole last enrichment.
        AnimatedVisibility(
            visible = draft.aiEnabled && draft.lastAiAppliedFields.isNotEmpty(),
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            TextButton(onClick = onUndoAi) {
                Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Undo AI suggestions")
            }
        }

        // §6.5 — after the per-session cap, offer a manual trigger instead of auto-firing.
        AnimatedVisibility(visible = draft.aiEnabled && draft.quotaExhausted, enter = fadeIn(), exit = fadeOut()) {
            TextButton(onClick = onRequestSuggestions) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Suggest details")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onDismiss) { Text("Cancel") }
            Spacer(Modifier.width(8.dp))
            GradientButton(
                text = if (draft.taskId == null) "Save" else "Update",
                onClick = onSave,
                enabled = draft.canSave,
            )
        }
    }

    when (editor) {
        PropertyEditor.NONE -> Unit
        PropertyEditor.PRIORITY -> PrioritySheet(
            selected = draft.priority,
            onSelect = onPriorityChange,
            onDismiss = { editor = PropertyEditor.NONE },
        )
        PropertyEditor.EFFORT -> EffortSheet(
            selected = draft.effort,
            onSelect = onEffortChange,
            onDismiss = { editor = PropertyEditor.NONE },
        )
        PropertyEditor.DURATION -> DurationSheet(
            selected = draft.estimatedDurationMinutes,
            onSelect = onDurationChange,
            onDismiss = { editor = PropertyEditor.NONE },
        )
        PropertyEditor.DUE -> DueSheet(
            value = DueValue(draft.dueAt, draft.dueHasTime),
            onSelect = onDueChange,
            onDismiss = { editor = PropertyEditor.NONE },
        )
        PropertyEditor.LIST -> ListSheet(
            lists = lists,
            selectedId = draft.listId,
            onSelect = onListChange,
            onDismiss = { editor = PropertyEditor.NONE },
        )
        PropertyEditor.TAGS -> TagsSheet(
            allTags = allTags,
            selected = draft.tags,
            onSelect = onTagsChange,
            onDismiss = { editor = PropertyEditor.NONE },
        )
        PropertyEditor.REMINDER -> ReminderSheet(
            value = ReminderValue(
                triggerAt = draft.reminderTriggerAt,
                style = draft.reminderStyle ?: defaultReminderStyle,
                recurrence = draft.reminderRecurrence,
                endCondition = draft.reminderEndCondition,
            ),
            defaultStyle = defaultReminderStyle,
            onSelect = onReminderChange,
            onDismiss = { editor = PropertyEditor.NONE },
        )
        PropertyEditor.NOTES -> NotesSheet(
            value = draft.notes,
            onSelect = onNotesChange,
            onDismiss = { editor = PropertyEditor.NONE },
        )
    }
}
