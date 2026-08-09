package com.nova.core.model

import kotlinx.datetime.DayOfWeek

/**
 * A deliberately small subset of RRULE. See spec §4.3 — do not extend towards full iCalendar.
 */
data class Recurrence(
    val frequency: RecurrenceFrequency,
    val interval: Int = 1,
    /** WEEKLY only; empty means "same weekday as the anchor date". */
    val daysOfWeek: Set<DayOfWeek> = emptySet(),
    /** MONTHLY only. */
    val monthDayPolicy: MonthDayPolicy = MonthDayPolicy.SAME_DAY_OF_MONTH,
) {
    init {
        require(interval >= 1) { "interval must be >= 1" }
    }
}

sealed interface EndCondition {
    data object Never : EndCondition
    data class OnDate(val epochMillis: Long) : EndCondition
    data class AfterOccurrences(val count: Int) : EndCondition
}
