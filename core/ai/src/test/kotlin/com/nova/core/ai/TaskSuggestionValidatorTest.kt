package com.nova.core.ai

import com.nova.core.model.Priority
import com.nova.core.model.ReminderStyle
import com.nova.core.model.ReminderSuggestion
import com.nova.core.model.TaskSuggestion
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** §6.3 — "Post-validation is mandatory: schema-valid does not mean semantically valid." */
class TaskSuggestionValidatorTest {

    private val zone = TimeZone.UTC
    private val now = Instant.parse("2026-06-01T12:00:00Z")
    private val lists = listOf("Inbox", "Work")

    private fun localIso(offsetHours: Long) =
        now.plus(kotlin.time.Duration.parse("${offsetHours}h")).toLocalDateTime(zone).toString()

    @Test
    fun `discards the whole suggestion below the confidence threshold`() {
        val raw = TaskSuggestion(priority = Priority.HIGH, confidence = 0.2f)
        assertNull(TaskSuggestionValidator.validate(raw, lists, zone, now))
    }

    @Test
    fun `drops a list name that does not match an existing list`() {
        val raw = TaskSuggestion(listName = "Groceries", confidence = 0.9f)
        val validated = TaskSuggestionValidator.validate(raw, lists, zone, now)
        assertNull(validated?.listName)
    }

    @Test
    fun `keeps a list name that matches case-insensitively`() {
        val raw = TaskSuggestion(listName = "work", confidence = 0.9f)
        val validated = TaskSuggestionValidator.validate(raw, lists, zone, now)
        assertEquals("work", validated?.listName)
    }

    @Test
    fun `rejects a due date well in the past`() {
        val raw = TaskSuggestion(dueAtLocalIso = localIso(-48), dueHasTime = true, confidence = 0.9f)
        val validated = TaskSuggestionValidator.validate(raw, lists, zone, now)
        assertNull(validated?.dueAtLocalIso)
        assertEquals(false, validated?.dueHasTime)
    }

    @Test
    fun `clamps duration into a sane band`() {
        val tooLong = TaskSuggestion(estimatedDurationMinutes = 99_999, confidence = 0.9f)
        assertEquals(2880, TaskSuggestionValidator.validate(tooLong, lists, zone, now)?.estimatedDurationMinutes)

        val tooShort = TaskSuggestion(estimatedDurationMinutes = 0, confidence = 0.9f)
        assertEquals(1, TaskSuggestionValidator.validate(tooShort, lists, zone, now)?.estimatedDurationMinutes)
    }

    @Test
    fun `caps tags at four`() {
        val raw = TaskSuggestion(tags = listOf("a", "b", "c", "d", "e", "f"), confidence = 0.9f)
        assertEquals(4, TaskSuggestionValidator.validate(raw, lists, zone, now)?.tags?.size)
    }

    @Test
    fun `drops a reminder scheduled in the past`() {
        val raw = TaskSuggestion(
            reminder = ReminderSuggestion(localIso(-5), ReminderStyle.ALARM),
            confidence = 0.9f,
        )
        assertNull(TaskSuggestionValidator.validate(raw, lists, zone, now)?.reminder)
    }

    @Test
    fun `keeps a reminder scheduled in the future`() {
        val raw = TaskSuggestion(
            reminder = ReminderSuggestion(localIso(5), ReminderStyle.ALARM),
            confidence = 0.9f,
        )
        assertTrue(TaskSuggestionValidator.validate(raw, lists, zone, now)?.reminder != null)
    }
}
