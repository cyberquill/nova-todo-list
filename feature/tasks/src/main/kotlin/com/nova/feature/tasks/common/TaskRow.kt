package com.nova.feature.tasks.common

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nova.core.designsystem.component.ColorDot
import com.nova.core.designsystem.component.CompletionToggle
import com.nova.core.designsystem.format.TaskFormat
import com.nova.core.designsystem.theme.DueToday
import com.nova.core.designsystem.theme.LocalCompactDensity
import com.nova.core.designsystem.theme.LocalReduceMotion
import com.nova.core.designsystem.theme.NovaMotion
import com.nova.core.designsystem.theme.Outline
import com.nova.core.designsystem.theme.Overdue
import com.nova.core.designsystem.theme.TextSecondary
import com.nova.core.designsystem.theme.effortColor
import com.nova.core.designsystem.theme.priorityColor
import com.nova.core.model.Task

/**
 * The task row used by Today, list detail, search and the calendar agenda.
 *
 * On completion the title strikes through and the whole row drains of colour (§9.2); the
 * burst and haptic live in [CompletionToggle]. The row exposes a single merged accessible
 * node so TalkBack reads "Buy milk, high priority, due tomorrow" rather than five fragments,
 * with the checkbox kept as a separate, separately-actionable target (§11).
 */
@Composable
fun TaskRow(
    task: Task,
    onClick: () -> Unit,
    onToggleComplete: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    listAccent: Color = Color.Unspecified,
    showListChip: String? = null,
) {
    val reduceMotion = LocalReduceMotion.current
    val compact = LocalCompactDensity.current
    val accent = if (listAccent != Color.Unspecified) listAccent else MaterialTheme.colorScheme.primary

    val titleColor by animateColorAsState(
        targetValue = if (task.isCompleted) TextSecondary else MaterialTheme.colorScheme.onSurface,
        animationSpec = NovaMotion.smooth(reduceMotion),
        label = "task-title-color",
    )
    val container by animateColorAsState(
        targetValue = if (task.isCompleted) Color.Transparent else MaterialTheme.colorScheme.surface,
        animationSpec = NovaMotion.smooth(reduceMotion),
        label = "task-row-container",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(container)
            .border(1.dp, if (task.isCompleted) Color.Transparent else Outline, MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = if (compact) 2.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompletionToggle(
            checked = task.isCompleted,
            onCheckedChange = onToggleComplete,
            accent = accent,
            contentDescriptionText = if (task.isCompleted) "Mark ${task.title} as not done" else "Complete ${task.title}",
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 4.dp, end = 8.dp, top = 6.dp, bottom = 6.dp)
                .semantics(mergeDescendants = true) { contentDescription = task.accessibleSummary() },
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = task.title,
                style = MaterialTheme.typography.bodyLarge,
                color = titleColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textDecoration = if (task.isCompleted) TextDecoration.LineThrough else null,
            )

            if (!task.isCompleted) {
                TaskMetaRow(task = task, listName = showListChip, accent = accent)
            }
        }

        // Priority is also carried by the leading glyph in the meta row, so this stripe is
        // pure reinforcement rather than the only signal (§11).
        task.priority?.let {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .size(width = 3.dp, height = 28.dp)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .background(if (task.isCompleted) Outline else priorityColor(it))
                    .clearAndSetSemantics { },
            )
        }
    }
}

@Composable
private fun TaskMetaRow(task: Task, listName: String?, accent: Color) {
    val hasMeta = task.dueAt != null || task.priority != null || task.effort != null ||
        task.estimatedDurationMinutes != null || task.tags.isNotEmpty() || listName != null ||
        task.reminders.isNotEmpty()
    if (!hasMeta) return

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.clearAndSetSemantics { },
    ) {
        task.dueAt?.let { due ->
            val overdue = TaskFormat.isOverdue(due, task.dueHasTime)
            val dueToday = TaskFormat.isDueToday(due)
            MetaLabel(
                text = TaskFormat.dueLabel(due, task.dueHasTime),
                color = when {
                    overdue -> Overdue
                    dueToday -> DueToday
                    else -> TextSecondary
                },
            )
        }
        task.priority?.let {
            MetaLabel(
                text = "${TaskFormat.priorityGlyph(it)} ${TaskFormat.priorityLabel(it)}",
                color = priorityColor(it),
            )
        }
        task.effort?.let {
            MetaLabel(text = TaskFormat.effortLabel(it), color = effortColor(it))
        }
        task.estimatedDurationMinutes?.let {
            MetaLabel(text = TaskFormat.durationLabel(it), color = TextSecondary, icon = Icons.Outlined.Schedule)
        }
        if (task.reminders.isNotEmpty()) {
            val hasAlarm = task.reminders.any { it.style == com.nova.core.model.ReminderStyle.ALARM }
            MetaLabel(
                text = if (task.reminders.size > 1) "${task.reminders.size}" else "",
                color = accent,
                icon = if (hasAlarm) Icons.Outlined.Alarm else Icons.Outlined.Notifications,
            )
        }
        listName?.let { MetaLabel(text = it, color = accent) }
        task.tags.take(3).forEach { tag ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                ColorDot(color = Color(tag.color), size = 6.dp)
                MetaLabel(text = "#${tag.name}", color = TextSecondary)
            }
        }
    }
}

@Composable
private fun MetaLabel(
    text: String,
    color: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(12.dp))
        }
        if (text.isNotEmpty()) {
            Text(text = text, style = MaterialTheme.typography.labelMedium, color = color)
        }
    }
}

/** One flowing sentence for TalkBack, in the order a person would say it (§11). */
fun Task.accessibleSummary(): String = buildString {
    append(title)
    if (isCompleted) append(", completed")
    priority?.let { append(", ${TaskFormat.priorityLabel(it).lowercase()} priority") }
    effort?.let { append(", ${TaskFormat.effortDescription(it).lowercase()}") }
    estimatedDurationMinutes?.let { append(", takes ${TaskFormat.durationDescription(it)}") }
    dueAt?.let {
        val overdue = TaskFormat.isOverdue(it, dueHasTime)
        append(if (overdue) ", overdue " else ", due ")
        append(TaskFormat.dueLabel(it, dueHasTime))
    }
    if (reminders.isNotEmpty()) append(", ${reminders.size} reminder${if (reminders.size == 1) "" else "s"}")
    if (tags.isNotEmpty()) append(", tagged ${tags.joinToString(", ") { it.name }}")
}
