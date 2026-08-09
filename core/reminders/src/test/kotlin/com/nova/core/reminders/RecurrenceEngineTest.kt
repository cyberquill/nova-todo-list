package com.nova.core.reminders

import com.nova.core.model.MonthDayPolicy
import com.nova.core.model.Recurrence
import com.nova.core.model.RecurrenceFrequency
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class RecurrenceEngineTest {

    private fun at(year: Int, month: Int, day: Int, hour: Int = 9, minute: Int = 0) =
        LocalDateTime(year, month, day, hour, minute)

    @Test
    fun `daily repeats every interval days and keeps the wall-clock time`() {
        val anchor = at(2026, 3, 1, hour = 7, minute = 30)
        val recurrence = Recurrence(RecurrenceFrequency.DAILY, interval = 3)

        assertEquals(at(2026, 3, 1, 7, 30), RecurrenceEngine.occurrenceAt(anchor, recurrence, 0))
        assertEquals(at(2026, 3, 4, 7, 30), RecurrenceEngine.occurrenceAt(anchor, recurrence, 1))
        assertEquals(at(2026, 3, 7, 7, 30), RecurrenceEngine.occurrenceAt(anchor, recurrence, 2))
    }

    @Test
    fun `weekly with an explicit day set walks the selected days in order`() {
        // Anchor is Monday 2026-01-05.
        val anchor = at(2026, 1, 5)
        val recurrence = Recurrence(
            frequency = RecurrenceFrequency.WEEKLY,
            interval = 1,
            daysOfWeek = setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY),
        )

        assertEquals(at(2026, 1, 5), RecurrenceEngine.occurrenceAt(anchor, recurrence, 0))
        assertEquals(at(2026, 1, 8), RecurrenceEngine.occurrenceAt(anchor, recurrence, 1))
        assertEquals(at(2026, 1, 12), RecurrenceEngine.occurrenceAt(anchor, recurrence, 2))
    }

    @Test
    fun `weekly with an interval skips whole weeks, not selected days`() {
        val anchor = at(2026, 1, 5) // Monday
        val recurrence = Recurrence(
            frequency = RecurrenceFrequency.WEEKLY,
            interval = 2,
            daysOfWeek = setOf(DayOfWeek.MONDAY),
        )

        assertEquals(at(2026, 1, 5), RecurrenceEngine.occurrenceAt(anchor, recurrence, 0))
        assertEquals(at(2026, 1, 19), RecurrenceEngine.occurrenceAt(anchor, recurrence, 1))
    }

    /**
     * The headline requirement from §4.3: clamping must be measured from the *original anchor*,
     * never from the previously clamped value.
     */
    @Test
    fun `monthly on the 31st clamps to short months and snaps back afterwards`() {
        val anchor = at(2026, 1, 31)
        val recurrence = Recurrence(RecurrenceFrequency.MONTHLY, interval = 1)

        assertEquals(at(2026, 1, 31), RecurrenceEngine.occurrenceAt(anchor, recurrence, 0))
        assertEquals(at(2026, 2, 28), RecurrenceEngine.occurrenceAt(anchor, recurrence, 1))
        assertEquals(at(2026, 3, 31), RecurrenceEngine.occurrenceAt(anchor, recurrence, 2))
        assertEquals(at(2026, 4, 30), RecurrenceEngine.occurrenceAt(anchor, recurrence, 3))
        assertEquals(at(2026, 5, 31), RecurrenceEngine.occurrenceAt(anchor, recurrence, 4))
    }

    @Test
    fun `monthly last-day policy tracks each month's real length`() {
        val anchor = at(2028, 1, 31)
        val recurrence = Recurrence(
            frequency = RecurrenceFrequency.MONTHLY,
            interval = 1,
            monthDayPolicy = MonthDayPolicy.LAST_DAY_OF_MONTH,
        )

        // 2028 is a leap year.
        assertEquals(at(2028, 2, 29), RecurrenceEngine.occurrenceAt(anchor, recurrence, 1))
        assertEquals(at(2028, 4, 30), RecurrenceEngine.occurrenceAt(anchor, recurrence, 3))
    }

    @Test
    fun `monthly same-weekday policy keeps the nth weekday and falls back when it doesn't exist`() {
        // 2026-01-29 is the fifth Thursday of January.
        val anchor = at(2026, 1, 29)
        val recurrence = Recurrence(
            frequency = RecurrenceFrequency.MONTHLY,
            interval = 1,
            monthDayPolicy = MonthDayPolicy.SAME_WEEKDAY_OF_MONTH,
        )

        // February 2026 has only four Thursdays, so it falls back to the last one.
        assertEquals(at(2026, 2, 26), RecurrenceEngine.occurrenceAt(anchor, recurrence, 1))
    }

    /**
     * §4.3: "DST transitions must preserve wall-clock time (a 9:00 AM daily reminder stays
     * 9:00 AM across a DST boundary)." The engine works in local time, so the proof is that
     * the same local time resolves to instants a non-24h multiple apart.
     */
    @Test
    fun `daily reminder keeps its wall-clock time across a DST boundary`() {
        val zone = TimeZone.of("America/New_York")
        // US DST starts on 2026-03-08.
        val anchor = at(2026, 3, 7, hour = 9)
        val recurrence = Recurrence(RecurrenceFrequency.DAILY, interval = 1)

        val next = RecurrenceEngine.occurrenceAt(anchor, recurrence, 1)
        assertEquals(at(2026, 3, 8, 9), next)

        val beforeInstant = anchor.toInstant(zone)
        val afterInstant = next.toInstant(zone)
        // 23 real hours elapse, but the clock still reads 9:00 AM.
        assertEquals(23 * 60 * 60 * 1000L, afterInstant.toEpochMilliseconds() - beforeInstant.toEpochMilliseconds())
        assertEquals(9, afterInstant.toLocalDateTime(zone).hour)
    }
}
