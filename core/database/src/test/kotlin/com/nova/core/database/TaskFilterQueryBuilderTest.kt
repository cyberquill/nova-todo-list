package com.nova.core.database

import com.nova.core.model.CompletionFilter
import com.nova.core.model.DueRange
import com.nova.core.model.DueRangeKind
import com.nova.core.model.Effort
import com.nova.core.model.Priority
import com.nova.core.model.TagMatchMode
import com.nova.core.model.TaskFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** §10.3 — "Filtering happens in SQL, not in Kotlin. Empty sets mean 'no constraint'." */
class TaskFilterQueryBuilderTest {

    @Test
    fun `an empty filter constrains nothing but completion`() {
        val query = TaskFilterQueryBuilder.build(TaskFilter())
        assertTrue(query.sql.contains("t.isCompleted = 0"))
        assertFalse(query.sql.contains("t.listId IN"))
        assertFalse(query.sql.contains("t.priority IN"))
        assertFalse(query.sql.contains("task_tag_cross_ref"))
    }

    @Test
    fun `CompletionFilter ALL adds no completion clause at all`() {
        val query = TaskFilterQueryBuilder.build(TaskFilter(completion = CompletionFilter.ALL))
        assertFalse(query.sql.contains("isCompleted ="))
    }

    @Test
    fun `tag mode ANY does not require every tag`() {
        val query = TaskFilterQueryBuilder.build(
            TaskFilter(tagIds = setOf(1L, 2L), tagMode = TagMatchMode.ANY),
        )
        assertTrue(query.sql.contains("task_tag_cross_ref"))
        assertFalse(query.sql.contains("HAVING"))
    }

    @Test
    fun `tag mode ALL requires a match on every selected tag`() {
        val query = TaskFilterQueryBuilder.build(
            TaskFilter(tagIds = setOf(1L, 2L, 3L), tagMode = TagMatchMode.ALL),
        )
        assertTrue(query.sql.contains("HAVING COUNT(DISTINCT tagId) = 3"))
    }

    /** Values must always be bound, never interpolated — this is the injection guard. */
    @Test
    fun `every user supplied value is bound as an argument`() {
        val query = TaskFilterQueryBuilder.build(
            TaskFilter(
                listIds = setOf(4L),
                priorities = setOf(Priority.HIGH),
                efforts = setOf(Effort.L),
                durationRange = 15..60,
                query = "'; DROP TABLE tasks; --",
                dueRange = DueRange(DueRangeKind.TODAY),
            ),
        )
        assertFalse(query.sql.contains("DROP TABLE"))
        // 1 list + 1 priority + 1 effort + 2 duration bounds + 2 due bounds + 2 LIKE = 9.
        assertEquals(9, query.argCount)
    }

    /**
     * Regression: a date-only task due today has `dueAt` at local midnight, which is already in
     * the past, so a naive `dueAt < now` put it in Overdue *and* Today at the same time.
     */
    @Test
    fun `overdue distinguishes timed tasks from date-only ones`() {
        val query = TaskFilterQueryBuilder.build(
            TaskFilter(dueRange = DueRange(DueRangeKind.OVERDUE)),
        )
        assertTrue(query.sql.contains("t.dueHasTime = 1 AND t.dueAt < ?"))
        assertTrue(query.sql.contains("t.dueHasTime = 0 AND t.dueAt < ?"))
        // now + start-of-today.
        assertEquals(2, query.argCount)
    }

    @Test
    fun `undated tasks sort last`() {
        val query = TaskFilterQueryBuilder.build(TaskFilter())
        assertTrue(query.sql.contains("ORDER BY t.dueAt IS NULL"))
    }
}
