package com.nova.feature.tasks.today

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.nova.core.designsystem.component.AuroraBackground
import com.nova.core.designsystem.component.NovaEmptyState
import com.nova.core.designsystem.component.ProgressRing
import com.nova.core.designsystem.component.SectionHeader
import com.nova.core.designsystem.format.TaskFormat
import com.nova.core.designsystem.theme.DueToday
import com.nova.core.designsystem.theme.Outline
import com.nova.core.designsystem.theme.Overdue
import com.nova.core.designsystem.theme.TextSecondary
import com.nova.core.model.Task
import com.nova.core.model.TaskList
import com.nova.core.reminders.ReminderPermissions
import com.nova.feature.tasks.common.ReminderPermissionBanner
import com.nova.feature.tasks.common.TaskRow
import com.nova.feature.tasks.common.rememberReminderPermissionState
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn

/** Screen #1 — the start destination (§10 row 1). */
@Composable
fun TodayRoute(
    onTaskClick: (Long) -> Unit,
    modifier: Modifier = Modifier,
    onOpenReminderSettings: () -> Unit = {},
    viewModel: TodayViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val permissionState = rememberReminderPermissionState()

    // §5.3 — the notification runtime prompt is the one thing we can ask for in-app; every
    // other gate is a system settings deep link.
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* State is re-read on resume, so nothing to do here. */ }

    TodayScreen(
        uiState = uiState,
        permissionState = permissionState,
        onFixPermissions = {
            when {
                !permissionState.notificationsGranted ->
                    notificationLauncher.launch(ReminderPermissions.PERMISSION_POST_NOTIFICATIONS)
                !permissionState.exactAlarmsAllowed ->
                    runCatching { context.startActivity(ReminderPermissions.exactAlarmSettingsIntent(context)) }
                else -> onOpenReminderSettings()
            }
        },
        onTaskClick = onTaskClick,
        onToggleComplete = { id, completed -> viewModel.onAction(TodayAction.ToggleComplete(id, completed)) },
        onQuickAdd = { viewModel.onAction(TodayAction.QuickAdd(it)) },
        modifier = modifier,
    )
}

@Composable
fun TodayScreen(
    uiState: TodayUiState,
    permissionState: com.nova.core.reminders.ReminderPermissionState,
    onFixPermissions: () -> Unit,
    onTaskClick: (Long) -> Unit,
    onToggleComplete: (Long, Boolean) -> Unit,
    onQuickAdd: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item(key = "hero") { TodayHero(uiState) }

        if (permissionState.needsAttention) {
            item(key = "permission-banner") {
                ReminderPermissionBanner(
                    state = permissionState,
                    onFix = onFixPermissions,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }

        item(key = "quick-add") {
            QuickAddField(
                onSubmit = onQuickAdd,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }

        if (uiState.isEmpty && !uiState.isLoading) {
            item(key = "empty") {
                NovaEmptyState(
                    icon = Icons.Outlined.WbSunny,
                    title = "Nothing due today",
                    body = "Add something above, or enjoy the quiet.",
                    modifier = Modifier.padding(16.dp),
                )
            }
        }

        taskSection("Overdue", uiState.overdue, uiState.listsById, Overdue, onTaskClick, onToggleComplete)
        taskSection("Today", uiState.today, uiState.listsById, DueToday, onTaskClick, onToggleComplete)
        taskSection("Upcoming", uiState.upcoming, uiState.listsById, Color.Unspecified, onTaskClick, onToggleComplete)
        taskSection(
            "Completed today",
            if (uiState.showCompletedSection) uiState.completedToday else emptyList(),
            uiState.listsById,
            Color.Unspecified,
            onTaskClick,
            onToggleComplete,
        )
    }
}

@Composable
private fun TodayHero(uiState: TodayUiState) {
    val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
    val remaining = uiState.today.size
    val summary = when {
        uiState.overdue.isNotEmpty() -> "${uiState.overdue.size} overdue · $remaining left today"
        remaining == 0 && uiState.completedToday.isNotEmpty() -> "All done for today"
        remaining == 0 -> "Nothing scheduled"
        else -> "$remaining task${if (remaining == 1) "" else "s"} left today"
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        AuroraBackground(modifier = Modifier.matchParentSize())
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .semantics(mergeDescendants = true) {
                    contentDescription = "${TaskFormat.weekdayShort(today.dayOfWeek)} " +
                        "${TaskFormat.monthLong(today.monthNumber)} ${today.dayOfMonth}. $summary."
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = TaskFormat.weekdayShort(today.dayOfWeek).uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Text(
                    text = "${TaskFormat.monthLong(today.monthNumber)} ${today.dayOfMonth}",
                    style = MaterialTheme.typography.headlineLarge,
                )
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            ProgressRing(progress = uiState.progress, size = 68.dp, strokeWidth = 7.dp)
        }
    }
}

@Composable
private fun QuickAddField(onSubmit: (String) -> Unit, modifier: Modifier = Modifier) {
    var text by remember { mutableStateOf("") }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, Outline, MaterialTheme.shapes.medium)
            .animateContentSize(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.weight(1f),
            placeholder = { Text("Add a task for today…") },
            singleLine = true,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(
                onDone = {
                    if (text.isNotBlank()) {
                        onSubmit(text)
                        text = ""
                    }
                },
            ),
        )
        AnimatedVisibility(visible = text.isNotBlank(), enter = fadeIn(), exit = fadeOut()) {
            IconButton(
                onClick = {
                    onSubmit(text)
                    text = ""
                },
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Add task", tint = MaterialTheme.colorScheme.primary)
            }
        }
        Spacer(Modifier.width(4.dp))
    }
}

private fun LazyListScope.taskSection(
    title: String,
    tasks: List<Task>,
    listsById: Map<Long, TaskList>,
    accent: Color,
    onTaskClick: (Long) -> Unit,
    onToggleComplete: (Long, Boolean) -> Unit,
) {
    if (tasks.isEmpty()) return
    item(key = "header-$title") {
        SectionHeader(
            title = title,
            count = tasks.size,
            accent = accent,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
    items(tasks, key = { "$title-${it.id}" }) { task ->
        TaskRow(
            task = task,
            onClick = { onTaskClick(task.id) },
            onToggleComplete = { onToggleComplete(task.id, it) },
            listAccent = listsById[task.listId]?.let { Color(it.accentColor) } ?: Color.Unspecified,
            showListChip = listsById[task.listId]?.name,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
}
