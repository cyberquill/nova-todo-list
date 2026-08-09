package com.nova.core.ai

import com.nova.core.model.Effort
import com.nova.core.model.Priority
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * §6.4 — the on-device path may not be able to enforce a JSON schema, so "the parser must
 * tolerate code fences and leading/trailing prose. A parse failure is a normal, expected
 * outcome."
 */
class TaskSuggestionParsingTest {

    @Test
    fun `parses a bare json object`() {
        val json = """
            {"listName":"Work","priority":"HIGH","effort":"M","estimatedDurationMinutes":45,
             "dueAtLocal":"2026-06-02T09:00","dueHasTime":true,"tags":["bills"],"confidence":0.8}
        """.trimIndent()

        val parsed = parseTaskSuggestionJson(json)
        assertEquals("Work", parsed?.listName)
        assertEquals(Priority.HIGH, parsed?.priority)
        assertEquals(Effort.M, parsed?.effort)
        assertEquals(45, parsed?.estimatedDurationMinutes)
        assertEquals(true, parsed?.dueHasTime)
        assertEquals(listOf("bills"), parsed?.tags)
        assertEquals(0.8f, parsed?.confidence)
    }

    @Test
    fun `tolerates code fences and surrounding prose`() {
        val json = """
            Sure! Here's the JSON:
            ```json
            {"priority":"LOW","dueHasTime":false,"tags":[],"confidence":0.55}
            ```
            Let me know if you'd like changes.
        """.trimIndent()

        val parsed = parseTaskSuggestionJson(json)
        assertEquals(Priority.LOW, parsed?.priority)
        assertEquals(0.55f, parsed?.confidence)
    }

    @Test
    fun `returns null rather than throwing on unparseable output`() {
        assertNull(parseTaskSuggestionJson("I couldn't work that one out, sorry."))
        assertNull(parseTaskSuggestionJson(""))
    }

    @Test
    fun `caps tags at four during parsing`() {
        val json = """{"tags":["a","b","c","d","e"],"dueHasTime":false,"confidence":0.9}"""
        assertEquals(4, parseTaskSuggestionJson(json)?.tags?.size)
    }
}
