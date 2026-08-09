package com.nova.feature.tasks.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.nova.core.designsystem.component.ColorDot
import com.nova.core.designsystem.component.ListIcons
import com.nova.core.designsystem.component.NovaFilterChip
import com.nova.core.designsystem.format.TaskFormat
import com.nova.core.designsystem.theme.effortColor
import com.nova.core.designsystem.theme.priorityColor
import com.nova.core.model.Effort
import com.nova.core.model.EndCondition
import com.nova.core.model.MonthDayPolicy
import com.nova.core.model.Priority
import com.nova.core.model.Recurrence
import com.nova.core.model.RecurrenceFrequency
import com.nova.core.model.ReminderStyle
import com.nova.core.model.Tag
import com.nova.core.model.TaskList
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

/**
 * Which property sheet is open. Every editable task property in §10.1 has exactly one entry,
 * so the composer and the task detail screen share the same editors and therefore the same
 * wording, validation and accessibility behaviour.
 */
enum class PropertyEditor { NONE, PRIORITY, EFFORT, DURATION, DUE, LIST, TAGS, REMINDER, NOTES }

/** A due date/time pair — `hasTime` distinguishes "due on a day" from "due at a moment" (§4.2). */
data class DueValue(val epochMillis: Long?, val hasTime: Boolean)

/** Everything the reminder editor round-trips, including its recurrence (§4.3). */
data class ReminderValue(
    val triggerAt: Long?,
    val style: ReminderStyle = ReminderStyle.NOTIFICATION,
    val recurrence: Recurrence? = null,
    val endCondition: EndCondition? = null,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditorSheet(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp)) { content() }
    }
}

@Composable
private fun SheetTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.padding(bottom = 16.dp),
    )
}

@Composable
private fun ClearRow(label: String, onClear: () -> Unit) {
    TextButton(onClick = onClear, modifier = Modifier.padding(top = 8.dp)) { Text(label) }
}

// ---------------------------------------------------------------------------------------------
// Priority / Effort
// ---------------------------------------------------------------------------------------------

@Composable
fun PrioritySheet(selected: Priority?, onSelect: (Priority?) -> Unit, onDismiss: () -> Unit) {
    EditorSheet(onDismiss) {
        SheetTitle("Priority")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Priority.entries.forEach { priority ->
                NovaFilterChip(
                    label = "${TaskFormat.priorityGlyph(priority)}  ${TaskFormat.priorityLabel(priority)}",
                    selected = selected == priority,
                    accent = priorityColor(priority),
                    onClick = { onSelect(priority); onDismiss() },
                )
            }
        }
        ClearRow("Clear priority") { onSelect(null); onDismiss() }
    }
}

@Composable
fun EffortSheet(selected: Effort?, onSelect: (Effort?) -> Unit, onDismiss: () -> Unit) {
    EditorSheet(onDismiss) {
        SheetTitle("Effort")
        Text(
            text = "How much thought it takes — independent of how long it runs.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 12.dp),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Effort.entries.forEach { effort ->
                NovaFilterChip(
                    label = TaskFormat.effortLabel(effort),
                    selected = selected == effort,
                    accent = effortColor(effort),
                    onClick = { onSelect(effort); onDismiss() },
                )
            }
        }
        ClearRow("Clear effort") { onSelect(null); onDismiss() }
    }
}

// ---------------------------------------------------------------------------------------------
// Duration
// ---------------------------------------------------------------------------------------------

private val DURATION_PRESETS = listOf(5, 15, 30, 45, 60, 90, 120, 240, 480)

@Composable
fun DurationSheet(selected: Int?, onSelect: (Int?) -> Unit, onDismiss: () -> Unit) {
    var custom by remember { mutableStateOf(selected?.toString().orEmpty()) }
    EditorSheet(onDismiss) {
        SheetTitle("Estimated duration")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            DURATION_PRESETS.forEach { minutes ->
                NovaFilterChip(
                    label = TaskFormat.durationLabel(minutes),
                    selected = selected == minutes,
                    onClick = { onSelect(minutes); onDismiss() },
                )
            }
        }
        OutlinedTextField(
            value = custom,
            onValueChange = { input -> custom = input.filter(Char::isDigit).take(4) },
            label = { Text("Custom (minutes)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
            TextButton(onClick = { onSelect(null); onDismiss() }) { Text("Clear") }
            Button(
                onClick = {
                    // Clamped to the same sane band the AI post-validator uses (§6.3).
                    custom.toIntOrNull()?.coerceIn(1, 2880)?.let(onSelect)
                    onDismiss()
                },
                enabled = custom.toIntOrNull() != null,
            ) { Text("Set") }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Due date
// ---------------------------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DueSheet(
    value: DueValue,
    onSelect: (DueValue) -> Unit,
    onDismiss: () -> Unit,
    timeZone: TimeZone = TimeZone.currentSystemDefault(),
) {
    val existing = value.epochMillis?.let { Instant.fromEpochMilliseconds(it).toLocalDateTime(timeZone) }
    // The Material date picker works in UTC-midnight millis, so the local date is projected
    // into UTC on the way in and re-anchored to the user's zone on the way out.
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = existing?.date?.atStartOfDayIn(TimeZone.UTC)?.toEpochMilliseconds(),
    )
    var includeTime by remember { mutableStateOf(value.hasTime) }
    val timePickerState = rememberTimePickerState(
        initialHour = existing?.hour ?: 9,
        initialMinute = existing?.minute ?: 0,
    )

    EditorSheet(onDismiss) {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            SheetTitle("Due date")
            QuickDueRow(timeZone = timeZone, onPick = { onSelect(it); onDismiss() })
            DatePicker(state = datePickerState, showModeToggle = false, title = null, headline = null)

            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Set a time", style = MaterialTheme.typography.bodyLarge)
                Switch(checked = includeTime, onCheckedChange = { includeTime = it })
            }
            if (includeTime) {
                TimePicker(state = timePickerState)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                TextButton(onClick = { onSelect(DueValue(null, false)); onDismiss() }) { Text("Clear") }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = {
                        val utcMillis = datePickerState.selectedDateMillis
                        if (utcMillis == null) {
                            onDismiss()
                            return@Button
                        }
                        val date = Instant.fromEpochMilliseconds(utcMillis).toLocalDateTime(TimeZone.UTC).date
                        val epoch = if (includeTime) {
                            LocalDateTime(date, LocalTime(timePickerState.hour, timePickerState.minute))
                                .toInstant(timeZone).toEpochMilliseconds()
                        } else {
                            date.atStartOfDayIn(timeZone).toEpochMilliseconds()
                        }
                        onSelect(DueValue(epoch, includeTime))
                        onDismiss()
                    },
                    enabled = datePickerState.selectedDateMillis != null,
                ) { Text("Set") }
            }
        }
    }
}

@Composable
private fun QuickDueRow(timeZone: TimeZone, onPick: (DueValue) -> Unit) {
    val today = Clock.System.now().toLocalDateTime(timeZone).date
    val options = listOf(
        "Today" to today,
        "Tomorrow" to today.plusDays(1),
        "Next week" to today.plusDays(7),
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(bottom = 12.dp),
    ) {
        options.forEach { (label, date) ->
            NovaFilterChip(
                label = label,
                selected = false,
                onClick = { onPick(DueValue(date.atStartOfDayIn(timeZone).toEpochMilliseconds(), hasTime = false)) },
            )
        }
    }
}

private fun LocalDate.plusDays(days: Int): LocalDate = plus(days, DateTimeUnit.DAY)

// ---------------------------------------------------------------------------------------------
// List
// ---------------------------------------------------------------------------------------------

@Composable
fun ListSheet(
    lists: List<TaskList>,
    selectedId: Long?,
    onSelect: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    EditorSheet(onDismiss) {
        SheetTitle("List")
        Column(modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
            lists.forEach { list ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(
                            if (list.id == selectedId) Color(list.accentColor).copy(alpha = 0.18f) else Color.Transparent,
                        )
                        .clickable { onSelect(list.id); onDismiss() }
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                        .semantics { if (list.id == selectedId) selected = true },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color(list.accentColor).copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = ListIcons.forKey(list.iconKey),
                            contentDescription = null,
                            tint = Color(list.accentColor),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Text(text = list.name, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Tags
// ---------------------------------------------------------------------------------------------

@Composable
fun TagsSheet(
    allTags: List<Tag>,
    selected: List<String>,
    onSelect: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    var working by remember { mutableStateOf(selected) }
    var newTag by remember { mutableStateOf("") }

    EditorSheet(onDismiss) {
        SheetTitle("Tags")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val known = (allTags.map { it.name } + working).distinct()
            known.forEach { name ->
                val isSelected = working.any { it.equals(name, ignoreCase = true) }
                NovaFilterChip(
                    label = "#$name",
                    selected = isSelected,
                    onClick = {
                        working = if (isSelected) {
                            working.filterNot { it.equals(name, ignoreCase = true) }
                        } else {
                            working + name
                        }
                    },
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = newTag,
                onValueChange = { newTag = it.trimStart().replace(" ", "-") },
                label = { Text("New tag") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = {
                    val name = newTag.trim().removePrefix("#")
                    if (name.isNotBlank() && working.none { it.equals(name, ignoreCase = true) }) {
                        working = working + name
                    }
                    newTag = ""
                },
                enabled = newTag.isNotBlank(),
            ) { Text("Add") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
            TextButton(onClick = { onSelect(emptyList()); onDismiss() }) { Text("Clear all") }
            Spacer(Modifier.weight(1f))
            Button(onClick = { onSelect(working); onDismiss() }) { Text("Done") }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Notes
// ---------------------------------------------------------------------------------------------

@Composable
fun NotesSheet(value: String?, onSelect: (String?) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(value.orEmpty()) }
    EditorSheet(onDismiss) {
        SheetTitle("Notes")
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth().height(200.dp),
            placeholder = { Text("Anything worth remembering…") },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 12.dp)) {
            TextButton(onClick = { onSelect(null); onDismiss() }) { Text("Clear") }
            Spacer(Modifier.weight(1f))
            Button(onClick = { onSelect(text.takeIf { it.isNotBlank() }); onDismiss() }) { Text("Save") }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Reminder + recurrence (M3)
// ---------------------------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderSheet(
    value: ReminderValue,
    defaultStyle: ReminderStyle,
    onSelect: (ReminderValue) -> Unit,
    onDismiss: () -> Unit,
    timeZone: TimeZone = TimeZone.currentSystemDefault(),
) {
    val existing = value.triggerAt?.let { Instant.fromEpochMilliseconds(it).toLocalDateTime(timeZone) }
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = (existing?.date ?: Clock.System.now().toLocalDateTime(timeZone).date)
            .atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds(),
    )
    val timePickerState = rememberTimePickerState(
        initialHour = existing?.hour ?: 9,
        initialMinute = existing?.minute ?: 0,
    )
    var style by remember { mutableStateOf(value.style.takeIf { value.triggerAt != null } ?: defaultStyle) }
    var repeats by remember { mutableStateOf(value.recurrence != null) }
    var recurrence by remember {
        mutableStateOf(value.recurrence ?: Recurrence(RecurrenceFrequency.DAILY, interval = 1))
    }
    var endCondition by remember { mutableStateOf(value.endCondition ?: EndCondition.Never) }

    EditorSheet(onDismiss) {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            SheetTitle("Reminder")

            Text("Style", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                NovaFilterChip(
                    label = "Notification",
                    leadingIcon = Icons.Outlined.Notifications,
                    selected = style == ReminderStyle.NOTIFICATION,
                    onClick = { style = ReminderStyle.NOTIFICATION },
                )
                NovaFilterChip(
                    label = "Alarm",
                    leadingIcon = Icons.Outlined.Alarm,
                    selected = style == ReminderStyle.ALARM,
                    onClick = { style = ReminderStyle.ALARM },
                )
            }
            Text(
                text = if (style == ReminderStyle.ALARM) {
                    "Takes over the screen and rings, even in Do Not Disturb."
                } else {
                    "A normal notification with Complete and Snooze."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            DatePicker(state = datePickerState, showModeToggle = false, title = null, headline = null)
            TimePicker(state = timePickerState)

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Repeat", style = MaterialTheme.typography.titleMedium)
                Switch(checked = repeats, onCheckedChange = { repeats = it })
            }

            if (repeats) {
                RecurrenceEditor(
                    recurrence = recurrence,
                    endCondition = endCondition,
                    onRecurrenceChange = { recurrence = it },
                    onEndConditionChange = { endCondition = it },
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 16.dp)) {
                TextButton(onClick = { onSelect(ReminderValue(null)); onDismiss() }) { Text("Remove") }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = {
                        val utcMillis = datePickerState.selectedDateMillis ?: return@Button
                        val date = Instant.fromEpochMilliseconds(utcMillis).toLocalDateTime(TimeZone.UTC).date
                        val trigger = LocalDateTime(date, LocalTime(timePickerState.hour, timePickerState.minute))
                            .toInstant(timeZone).toEpochMilliseconds()
                        onSelect(
                            ReminderValue(
                                triggerAt = trigger,
                                style = style,
                                recurrence = recurrence.takeIf { repeats },
                                endCondition = endCondition.takeIf { repeats },
                            ),
                        )
                        onDismiss()
                    },
                ) { Text("Set") }
            }
        }
    }
}

/**
 * §4.3 — the deliberately small RRULE subset: frequency, interval, weekly day-set, monthly
 * day policy, and an end condition. Nothing here should grow towards full iCalendar.
 */
@Composable
fun RecurrenceEditor(
    recurrence: Recurrence,
    endCondition: EndCondition,
    onRecurrenceChange: (Recurrence) -> Unit,
    onEndConditionChange: (EndCondition) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.padding(top = 8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RecurrenceFrequency.entries.forEach { frequency ->
                NovaFilterChip(
                    label = frequency.name.lowercase().replaceFirstChar { it.uppercase() },
                    selected = recurrence.frequency == frequency,
                    onClick = { onRecurrenceChange(recurrence.copy(frequency = frequency)) },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Every", style = MaterialTheme.typography.bodyLarge)
            OutlinedTextField(
                value = recurrence.interval.toString(),
                onValueChange = { input ->
                    val interval = input.filter(Char::isDigit).toIntOrNull()?.coerceIn(1, 99) ?: 1
                    onRecurrenceChange(recurrence.copy(interval = interval))
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.size(width = 96.dp, height = 60.dp),
            )
            Text(
                text = when (recurrence.frequency) {
                    RecurrenceFrequency.DAILY -> if (recurrence.interval == 1) "day" else "days"
                    RecurrenceFrequency.WEEKLY -> if (recurrence.interval == 1) "week" else "weeks"
                    RecurrenceFrequency.MONTHLY -> if (recurrence.interval == 1) "month" else "months"
                },
                style = MaterialTheme.typography.bodyLarge,
            )
        }

        if (recurrence.frequency == RecurrenceFrequency.WEEKLY) {
            Text("On", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
                DayOfWeek.entries.forEach { day ->
                    val selected = day in recurrence.daysOfWeek
                    NovaFilterChip(
                        label = TaskFormat.weekdayShort(day),
                        selected = selected,
                        onClick = {
                            val days = if (selected) recurrence.daysOfWeek - day else recurrence.daysOfWeek + day
                            onRecurrenceChange(recurrence.copy(daysOfWeek = days))
                        },
                    )
                }
            }
            Text(
                text = "No days selected repeats on the same weekday as the first reminder.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
        }

        if (recurrence.frequency == RecurrenceFrequency.MONTHLY) {
            Text("Which day", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                MonthDayPolicy.entries.forEach { policy ->
                    NovaFilterChip(
                        label = when (policy) {
                            MonthDayPolicy.SAME_DAY_OF_MONTH -> "Same date"
                            MonthDayPolicy.LAST_DAY_OF_MONTH -> "Last day"
                            MonthDayPolicy.SAME_WEEKDAY_OF_MONTH -> "Same weekday"
                        },
                        selected = recurrence.monthDayPolicy == policy,
                        onClick = { onRecurrenceChange(recurrence.copy(monthDayPolicy = policy)) },
                    )
                }
            }
            if (recurrence.monthDayPolicy == MonthDayPolicy.SAME_DAY_OF_MONTH) {
                Text(
                    text = "Short months clamp to their last day, then snap back — Jan 31 → Feb 28 → Mar 31.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }

        Text("Ends", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 16.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
            NovaFilterChip(
                label = "Never",
                selected = endCondition is EndCondition.Never,
                onClick = { onEndConditionChange(EndCondition.Never) },
            )
            NovaFilterChip(
                label = "After 10",
                selected = endCondition is EndCondition.AfterOccurrences,
                onClick = { onEndConditionChange(EndCondition.AfterOccurrences(10)) },
            )
        }
        if (endCondition is EndCondition.AfterOccurrences) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("After", style = MaterialTheme.typography.bodyLarge)
                OutlinedTextField(
                    value = endCondition.count.toString(),
                    onValueChange = { input ->
                        val count = input.filter(Char::isDigit).toIntOrNull()?.coerceIn(1, 999) ?: 1
                        onEndConditionChange(EndCondition.AfterOccurrences(count))
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.size(width = 110.dp, height = 60.dp),
                )
                Text("times", style = MaterialTheme.typography.bodyLarge)
            }
        }

        Text(
            text = TaskFormat.recurrenceLabel(recurrence),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.padding(top = 12.dp),
        )
    }
}

/** Small legend used in task detail to show a tag as a coloured pill. */
@Composable
fun TagPill(tag: Tag, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .background(Color(tag.color).copy(alpha = 0.16f))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ColorDot(color = Color(tag.color))
        Text(text = "#${tag.name}", style = MaterialTheme.typography.labelMedium)
    }
}
