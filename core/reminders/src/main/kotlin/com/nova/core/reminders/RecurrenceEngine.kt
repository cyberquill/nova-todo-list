package com.nova.core.reminders

import com.nova.core.model.MonthDayPolicy
import com.nova.core.model.Recurrence
import com.nova.core.model.RecurrenceFrequency
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/**
 * Computes the Nth occurrence of a [Recurrence], counting the anchor itself as occurrence 0.
 * All maths runs in wall-clock [LocalDateTime] (spec §4.3) — converting to an [kotlinx.datetime.Instant]
 * at the caller's timezone is what makes a 9:00 AM daily reminder stay 9:00 AM across a DST boundary,
 * since the same local time is simply re-resolved against the (possibly different) UTC offset.
 */
object RecurrenceEngine {

    fun occurrenceAt(anchor: LocalDateTime, recurrence: Recurrence, occurrenceIndex: Int): LocalDateTime {
        require(occurrenceIndex >= 0) { "occurrenceIndex must be >= 0" }
        val date = when (recurrence.frequency) {
            RecurrenceFrequency.DAILY -> anchor.date.plus(occurrenceIndex * recurrence.interval, DateTimeUnit.DAY)
            RecurrenceFrequency.WEEKLY -> weeklyOccurrenceDate(anchor.date, recurrence, occurrenceIndex)
            RecurrenceFrequency.MONTHLY -> monthlyOccurrenceDate(anchor.date, recurrence, occurrenceIndex)
        }
        return LocalDateTime(date, anchor.time)
    }

    /** Convenience for the scheduler: the occurrence right after [currentOccurrenceIndex]. */
    fun nextAfter(anchor: LocalDateTime, recurrence: Recurrence, currentOccurrenceIndex: Int): LocalDateTime =
        occurrenceAt(anchor, recurrence, currentOccurrenceIndex + 1)

    // ---- WEEKLY ----------------------------------------------------------

    private fun weeklyOccurrenceDate(anchorDate: LocalDate, recurrence: Recurrence, occurrenceIndex: Int): LocalDate {
        val days = recurrence.daysOfWeek.takeIf { it.isNotEmpty() }?.map { it.isoDayNumber }?.sorted()
            ?: listOf(anchorDate.dayOfWeek.isoDayNumber)

        // Monday of the anchor's own week, used as the origin for every future cycle.
        val weekStart = anchorDate.minus(anchorDate.dayOfWeek.isoDayNumber - 1, DateTimeUnit.DAY)

        var cycle = 0
        var found = 0
        // occurrenceIndex is always small in practice (a reminder is only ever advanced by 1 at a time).
        while (true) {
            for (isoDay in days) {
                val candidate = weekStart.plus(cycle * recurrence.interval * 7 + (isoDay - 1), DateTimeUnit.DAY)
                if (candidate < anchorDate) continue
                if (found == occurrenceIndex) return candidate
                found++
            }
            cycle++
        }
    }

    // ---- MONTHLY -----------------------------------------------------------

    private fun monthlyOccurrenceDate(anchorDate: LocalDate, recurrence: Recurrence, occurrenceIndex: Int): LocalDate {
        val monthsToAdd = occurrenceIndex * recurrence.interval
        val (targetYear, targetMonth) = addMonths(anchorDate.year, anchorDate.monthNumber, monthsToAdd)

        return when (recurrence.monthDayPolicy) {
            MonthDayPolicy.SAME_DAY_OF_MONTH -> {
                val lastDay = daysInMonth(targetYear, targetMonth)
                LocalDate(targetYear, targetMonth, minOf(anchorDate.dayOfMonth, lastDay))
            }
            MonthDayPolicy.LAST_DAY_OF_MONTH -> LocalDate(targetYear, targetMonth, daysInMonth(targetYear, targetMonth))
            MonthDayPolicy.SAME_WEEKDAY_OF_MONTH -> sameWeekdayOfMonth(anchorDate, targetYear, targetMonth)
        }
    }

    private fun sameWeekdayOfMonth(anchorDate: LocalDate, targetYear: Int, targetMonth: Int): LocalDate {
        val weekday = anchorDate.dayOfWeek
        val ordinal = (anchorDate.dayOfMonth - 1) / 7 + 1 // 1st, 2nd, 3rd... occurrence of this weekday

        val firstOfMonth = LocalDate(targetYear, targetMonth, 1)
        val firstWeekdayOffset = (weekday.isoDayNumber - firstOfMonth.dayOfWeek.isoDayNumber + 7) % 7
        val firstOccurrenceDay = 1 + firstWeekdayOffset
        val candidateDay = firstOccurrenceDay + (ordinal - 1) * 7
        val lastDay = daysInMonth(targetYear, targetMonth)

        val resolvedDay = if (candidateDay <= lastDay) {
            candidateDay
        } else {
            // The nth weekday doesn't exist this month (e.g. a 5th Friday) — fall back to the last one.
            var lastOccurrenceDay = firstOccurrenceDay
            while (lastOccurrenceDay + 7 <= lastDay) lastOccurrenceDay += 7
            lastOccurrenceDay
        }
        return LocalDate(targetYear, targetMonth, resolvedDay)
    }

    private fun addMonths(year: Int, month: Int, monthsToAdd: Int): Pair<Int, Int> {
        val zeroBased = (year * 12 + (month - 1)) + monthsToAdd
        val targetYear = Math.floorDiv(zeroBased, 12)
        val targetMonth = Math.floorMod(zeroBased, 12) + 1
        return targetYear to targetMonth
    }

    private fun daysInMonth(year: Int, month: Int): Int {
        val isLeap = (year % 4 == 0 && year % 100 != 0) || year % 400 == 0
        return when (month) {
            1, 3, 5, 7, 8, 10, 12 -> 31
            4, 6, 9, 11 -> 30
            2 -> if (isLeap) 29 else 28
            else -> error("Invalid month $month")
        }
    }
}
