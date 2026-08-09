package com.nova.feature.tasks.filter

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.nova.core.designsystem.component.NovaFilterChip
import com.nova.core.designsystem.format.TaskFormat
import com.nova.core.designsystem.theme.TextSecondary
import com.nova.core.designsystem.theme.effortColor
import com.nova.core.designsystem.theme.priorityColor
import com.nova.core.model.CompletionFilter
import com.nova.core.model.DueRange
import com.nova.core.model.DueRangeKind
import com.nova.core.model.Effort
import com.nova.core.model.Priority
import com.nova.core.model.Tag
import com.nova.core.model.TagMatchMode
import com.nova.core.model.TaskFilter

/**
 * §10.3 — one `TaskFilter` value object drives list detail, calendar and search, rendered as a
 * horizontally scrolling chip bar. Active filters are filled with the accent, inactive are
 * outlined, and an "n filters" pill opens the full sheet.
 *
 * Only the most-reached-for facets are promoted to the bar; everything else lives in the sheet,
 * which keeps the bar scannable at a glance rather than becoming a second settings screen.
 */
@Composable
fun TaskFilterBar(
    filter: TaskFilter,
    onFilterChange: (TaskFilter) -> Unit,
    modifier: Modifier = Modifier,
    tags: List<Tag> = emptyList(),
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp),
) {
    var sheetOpen by remember { mutableStateOf(false) }
    val activeCount = filter.activeFacetCount()

    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        item {
            NovaFilterChip(
                label = if (activeCount == 0) "Filters" else "$activeCount filter${if (activeCount == 1) "" else "s"}",
                leadingIcon = Icons.Outlined.FilterList,
                selected = activeCount > 0,
                onClick = { sheetOpen = true },
            )
        }
        item {
            NovaFilterChip(
                label = "Overdue",
                selected = filter.dueRange?.kind == DueRangeKind.OVERDUE,
                onClick = { onFilterChange(filter.toggleDue(DueRangeKind.OVERDUE)) },
            )
        }
        item {
            NovaFilterChip(
                label = "Today",
                selected = filter.dueRange?.kind == DueRangeKind.TODAY,
                onClick = { onFilterChange(filter.toggleDue(DueRangeKind.TODAY)) },
            )
        }
        item {
            NovaFilterChip(
                label = "This week",
                selected = filter.dueRange?.kind == DueRangeKind.WEEK,
                onClick = { onFilterChange(filter.toggleDue(DueRangeKind.WEEK)) },
            )
        }
        items(Priority.entries.size) { index ->
            val priority = Priority.entries[index]
            NovaFilterChip(
                label = TaskFormat.priorityLabel(priority),
                selected = priority in filter.priorities,
                accent = priorityColor(priority),
                onClick = { onFilterChange(filter.togglePriority(priority)) },
            )
        }
        item {
            NovaFilterChip(
                label = "Done",
                selected = filter.completion != CompletionFilter.OPEN,
                onClick = {
                    onFilterChange(
                        filter.copy(
                            completion = if (filter.completion == CompletionFilter.OPEN) {
                                CompletionFilter.ALL
                            } else {
                                CompletionFilter.OPEN
                            },
                        ),
                    )
                },
            )
        }
    }

    if (sheetOpen) {
        TaskFilterSheet(
            filter = filter,
            tags = tags,
            onFilterChange = onFilterChange,
            onDismiss = { sheetOpen = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaskFilterSheet(
    filter: TaskFilter,
    tags: List<Tag>,
    onFilterChange: (TaskFilter) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Filters", style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = { onFilterChange(TaskFilter(completion = filter.completion)) }) {
                    Text("Reset")
                }
            }

            FilterGroup("Due") {
                DueRangeKind.entries.forEach { kind ->
                    NovaFilterChip(
                        label = when (kind) {
                            DueRangeKind.OVERDUE -> "Overdue"
                            DueRangeKind.TODAY -> "Today"
                            DueRangeKind.WEEK -> "Next 7 days"
                            DueRangeKind.CUSTOM -> "Custom range"
                            DueRangeKind.NONE -> "No due date"
                        },
                        selected = filter.dueRange?.kind == kind,
                        // A custom range is only meaningful once a calendar selection exists,
                        // so it is set from the calendar screen rather than here.
                        onClick = { if (kind != DueRangeKind.CUSTOM) onFilterChange(filter.toggleDue(kind)) },
                    )
                }
            }

            FilterGroup("Priority") {
                Priority.entries.forEach { priority ->
                    NovaFilterChip(
                        label = "${TaskFormat.priorityGlyph(priority)} ${TaskFormat.priorityLabel(priority)}",
                        selected = priority in filter.priorities,
                        accent = priorityColor(priority),
                        onClick = { onFilterChange(filter.togglePriority(priority)) },
                    )
                }
            }

            FilterGroup("Effort") {
                Effort.entries.forEach { effort ->
                    NovaFilterChip(
                        label = TaskFormat.effortLabel(effort),
                        selected = effort in filter.efforts,
                        accent = effortColor(effort),
                        onClick = { onFilterChange(filter.toggleEffort(effort)) },
                    )
                }
            }

            FilterGroup("Duration") {
                DurationBand.entries.forEach { band ->
                    NovaFilterChip(
                        label = band.label,
                        selected = filter.durationRange == band.range,
                        onClick = {
                            onFilterChange(
                                filter.copy(
                                    durationRange = if (filter.durationRange == band.range) null else band.range,
                                ),
                            )
                        },
                    )
                }
            }

            if (tags.isNotEmpty()) {
                FilterGroup("Tags") {
                    tags.forEach { tag ->
                        NovaFilterChip(
                            label = "#${tag.name}",
                            selected = tag.id in filter.tagIds,
                            accent = Color(tag.color),
                            onClick = { onFilterChange(filter.toggleTag(tag.id)) },
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    NovaFilterChip(
                        label = "Match any",
                        selected = filter.tagMode == TagMatchMode.ANY,
                        onClick = { onFilterChange(filter.copy(tagMode = TagMatchMode.ANY)) },
                    )
                    NovaFilterChip(
                        label = "Match all",
                        selected = filter.tagMode == TagMatchMode.ALL,
                        onClick = { onFilterChange(filter.copy(tagMode = TagMatchMode.ALL)) },
                    )
                }
            }

            FilterGroup("Show") {
                CompletionFilter.entries.forEach { completion ->
                    NovaFilterChip(
                        label = when (completion) {
                            CompletionFilter.OPEN -> "Open"
                            CompletionFilter.COMPLETED -> "Completed"
                            CompletionFilter.ALL -> "Everything"
                        },
                        selected = filter.completion == completion,
                        onClick = { onFilterChange(filter.copy(completion = completion)) },
                    )
                }
            }

            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth().padding(top = 24.dp).heightIn(min = 48.dp),
            ) { Text("Done") }
        }
    }
}

@Composable
private fun FilterGroup(title: String, content: @Composable () -> Unit) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = TextSecondary,
        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) { content() }
    Spacer(Modifier.padding(top = 4.dp))
}

private enum class DurationBand(val label: String, val range: IntRange) {
    QUICK("Under 15m", 1..15),
    SHORT("15–60m", 15..60),
    MEDIUM("1–3h", 60..180),
    LONG("3h+", 180..2880),
}

// ---- TaskFilter helpers -------------------------------------------------------------------

fun TaskFilter.activeFacetCount(): Int = listOf(
    tagIds.isNotEmpty(),
    priorities.isNotEmpty(),
    efforts.isNotEmpty(),
    durationRange != null,
    dueRange != null,
    completion != CompletionFilter.OPEN,
    !query.isNullOrBlank(),
).count { it }

fun TaskFilter.toggleDue(kind: DueRangeKind): TaskFilter =
    if (dueRange?.kind == kind) copy(dueRange = null) else copy(dueRange = DueRange(kind))

fun TaskFilter.togglePriority(priority: Priority): TaskFilter =
    copy(priorities = if (priority in priorities) priorities - priority else priorities + priority)

fun TaskFilter.toggleEffort(effort: Effort): TaskFilter =
    copy(efforts = if (effort in efforts) efforts - effort else efforts + effort)

fun TaskFilter.toggleTag(tagId: Long): TaskFilter =
    copy(tagIds = if (tagId in tagIds) tagIds - tagId else tagIds + tagId)
