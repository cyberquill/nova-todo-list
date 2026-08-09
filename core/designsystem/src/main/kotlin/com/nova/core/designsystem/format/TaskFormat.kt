package com.nova.core.designsystem.format

import com.nova.core.model.Effort
import com.nova.core.model.MonthDayPolicy
import com.nova.core.model.Priority
import com.nova.core.model.Recurrence
import com.nova.core.model.RecurrenceFrequency
import com.nova.core.model.ReminderStyle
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
import kotlinx.datetime.todayIn
import kotlinx.datetime.toLocalDateTime

/**
 * All user-facing formatting of task metadata lives here so the same wording is used by the
 * composer chips, task rows, calendar agenda and TalkBack labels (§11 requires the visible
 * label and the spoken label to agree).
 *
 * `dueAt` + `dueHasTime` models "due on a day" vs "due at a moment": a date-only due date must
 * never produce a time-of-day in the UI (§4.2).
 */
object TaskFormat {

    fun priorityLabel(priority: Priority): String = when (priority) {
        Priority.LOW -> "Low"
        Priority.MEDIUM -> "Medium"
        Priority.HIGH -> "High"
    }

    /** Colour is never the only carrier of meaning (§11) — every priority also has a glyph. */
    fun priorityGlyph(priority: Priority): String = when (priority) {
        Priority.LOW -> "▁"
        Priority.MEDIUM -> "▄"
        Priority.HIGH -> "█"
    }

    fun effortLabel(effort: Effort): String = effort.name

    fun effortDescription(effort: Effort): String = when (effort) {
        Effort.XS -> "Extra small effort"
        Effort.S -> "Small effort"
        Effort.M -> "Medium effort"
        Effort.L -> "Large effort"
        Effort.XL -> "Extra large effort"
    }

    fun durationLabel(minutes: Int): String = when {
        minutes < 60 -> "${minutes}m"
        minutes % 60 == 0 -> "${minutes / 60}h"
        else -> "${minutes / 60}h ${minutes % 60}m"
    }

    fun durationDescription(minutes: Int): String = when {
        minutes < 60 -> "$minutes minutes"
        minutes % 60 == 0 -> "${minutes / 60} hours"
        else -> "${minutes / 60} hours ${minutes % 60} minutes"
    }

    fun reminderStyleLabel(style: ReminderStyle): String = when (style) {
        ReminderStyle.NOTIFICATION -> "Notification"
        ReminderStyle.ALARM -> "Alarm"
    }

    // ---- Dates -------------------------------------------------------------------------

    fun timeLabel(time: LocalTime): String {
        val hour12 = when (time.hour % 12) {
            0 -> 12
            else -> time.hour % 12
        }
        val suffix = if (time.hour < 12) "AM" else "PM"
        return "$hour12:${time.minute.toString().padStart(2, '0')} $suffix"
    }

    fun dayLabel(
        date: LocalDate,
        timeZone: TimeZone = TimeZone.currentSystemDefault(),
        today: LocalDate = Clock.System.todayIn(timeZone),
    ): String = when (date) {
        today -> "Today"
        today.plus(1, DateTimeUnit.DAY) -> "Tomorrow"
        today.plus(-1, DateTimeUnit.DAY) -> "Yesterday"
        else -> {
            val month = monthShort(date.monthNumber)
            if (date.year == today.year) "$month ${date.dayOfMonth}" else "$month ${date.dayOfMonth}, ${date.year}"
        }
    }

    /** "Tomorrow 9:00 AM" or just "Tomorrow" when the due date carries no time (§4.2). */
    fun dueLabel(
        epochMillis: Long,
        hasTime: Boolean,
        timeZone: TimeZone = TimeZone.currentSystemDefault(),
    ): String {
        val local = Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(timeZone)
        val day = dayLabel(local.date, timeZone)
        return if (hasTime) "$day ${timeLabel(local.time)}" else day
    }

    fun dateTimeLabel(epochMillis: Long, timeZone: TimeZone = TimeZone.currentSystemDefault()): String =
        dueLabel(epochMillis, hasTime = true, timeZone = timeZone)

    fun monthTitle(date: LocalDate): String = "${monthLong(date.monthNumber)} ${date.year}"

    fun monthShort(monthNumber: Int): String = listOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
    )[monthNumber - 1]

    fun monthLong(monthNumber: Int): String = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December",
    )[monthNumber - 1]

    fun weekdayShort(day: DayOfWeek): String = when (day) {
        DayOfWeek.MONDAY -> "Mon"
        DayOfWeek.TUESDAY -> "Tue"
        DayOfWeek.WEDNESDAY -> "Wed"
        DayOfWeek.THURSDAY -> "Thu"
        DayOfWeek.FRIDAY -> "Fri"
        DayOfWeek.SATURDAY -> "Sat"
        DayOfWeek.SUNDAY -> "Sun"
    }

    fun weekdayInitial(day: DayOfWeek): String = weekdayShort(day).take(1)

    fun isOverdue(
        epochMillis: Long,
        hasTime: Boolean,
        timeZone: TimeZone = TimeZone.currentSystemDefault(),
        now: Instant = Clock.System.now(),
    ): Boolean {
        // A date-only due date is only overdue once the whole day has passed.
        if (!hasTime) {
            val date = Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(timeZone).date
            return date.plus(1, DateTimeUnit.DAY).atStartOfDayIn(timeZone) <= now
        }
        return epochMillis <= now.toEpochMilliseconds()
    }

    fun isDueToday(
        epochMillis: Long,
        timeZone: TimeZone = TimeZone.currentSystemDefault(),
        today: LocalDate = Clock.System.todayIn(timeZone),
    ): Boolean = Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(timeZone).date == today

    // ---- Recurrence ---------------------------------------------------------------------

    /** Human summary of a [Recurrence], e.g. "Every 2 weeks on Mon, Thu". */
    fun recurrenceLabel(recurrence: Recurrence, anchor: LocalDateTime? = null): String {
        val every = when {
            recurrence.interval == 1 -> "Every"
            else -> "Every ${recurrence.interval}"
        }
        return when (recurrence.frequency) {
            RecurrenceFrequency.DAILY ->
                if (recurrence.interval == 1) "Every day" else "$every days"

            RecurrenceFrequency.WEEKLY -> {
                val unit = if (recurrence.interval == 1) "week" else "weeks"
                val days = recurrence.daysOfWeek.takeIf { it.isNotEmpty() }
                    ?.sortedBy { it.ordinal }
                    ?.joinToString(", ") { weekdayShort(it) }
                    ?: anchor?.date?.dayOfWeek?.let { weekdayShort(it) }
                if (days != null) "$every $unit on $days" else "$every $unit"
            }

            RecurrenceFrequency.MONTHLY -> {
                val unit = if (recurrence.interval == 1) "month" else "months"
                val policy = when (recurrence.monthDayPolicy) {
                    MonthDayPolicy.SAME_DAY_OF_MONTH -> anchor?.let { " on day ${it.date.dayOfMonth}" }.orEmpty()
                    MonthDayPolicy.LAST_DAY_OF_MONTH -> " on the last day"
                    MonthDayPolicy.SAME_WEEKDAY_OF_MONTH ->
                        anchor?.date?.let { " on the ${ordinal((it.dayOfMonth - 1) / 7 + 1)} ${weekdayShort(it.dayOfWeek)}" }.orEmpty()
                }
                "$every $unit$policy"
            }
        }
    }

    private fun ordinal(n: Int): String = when (n) {
        1 -> "1st"
        2 -> "2nd"
        3 -> "3rd"
        4 -> "4th"
        else -> "${n}th"
    }
}
