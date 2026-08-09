package com.nova.core.database

import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteQuery
import com.nova.core.model.CompletionFilter
import com.nova.core.model.DueRangeKind
import com.nova.core.model.TagMatchMode
import com.nova.core.model.TaskFilter
import kotlinx.datetime.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn

/**
 * Builds the raw SQL behind [TaskFilter]. Only column names/operators are concatenated here —
 * every user-supplied value is bound as a `?` argument, never interpolated into the SQL string.
 */
object TaskFilterQueryBuilder {

    fun build(filter: TaskFilter, timeZone: TimeZone = TimeZone.currentSystemDefault()): SupportSQLiteQuery {
        val where = StringBuilder("SELECT t.* FROM tasks t")
        val args = mutableListOf<Any?>()
        val conditions = mutableListOf<String>()

        if (filter.listIds.isNotEmpty()) {
            conditions += "t.listId IN (${placeholders(filter.listIds.size)})"
            args.addAll(filter.listIds)
        }

        // Tag matching is a correlated sub-select rather than a JOIN so the outer query never
        // fans out into duplicate task rows, and so ANY/ALL differ only by the HAVING clause.
        if (filter.tagIds.isNotEmpty()) {
            val placeholders = placeholders(filter.tagIds.size)
            conditions += when (filter.tagMode) {
                TagMatchMode.ANY ->
                    "t.id IN (SELECT taskId FROM task_tag_cross_ref WHERE tagId IN ($placeholders))"
                TagMatchMode.ALL ->
                    "t.id IN (SELECT taskId FROM task_tag_cross_ref WHERE tagId IN ($placeholders) " +
                        "GROUP BY taskId HAVING COUNT(DISTINCT tagId) = ${filter.tagIds.size})"
            }
            args.addAll(filter.tagIds)
        }

        if (filter.priorities.isNotEmpty()) {
            conditions += "t.priority IN (${placeholders(filter.priorities.size)})"
            args.addAll(filter.priorities.map { it.name })
        }

        if (filter.efforts.isNotEmpty()) {
            conditions += "t.effort IN (${placeholders(filter.efforts.size)})"
            args.addAll(filter.efforts.map { it.name })
        }

        filter.durationRange?.let { range ->
            conditions += "(t.estimatedDurationMinutes IS NOT NULL AND t.estimatedDurationMinutes BETWEEN ? AND ?)"
            args += range.first
            args += range.last
        }

        filter.dueRange?.let { due ->
            val now = Clock.System.now().toEpochMilliseconds()
            when (due.kind) {
                DueRangeKind.OVERDUE -> {
                    // A date-only task is not overdue until its whole day has passed, otherwise
                    // anything due today would show up in Overdue *and* Today simultaneously.
                    val startOfToday = Clock.System.todayIn(timeZone)
                        .atStartOfDayIn(timeZone).toEpochMilliseconds()
                    conditions += "(t.dueAt IS NOT NULL AND t.isCompleted = 0 AND " +
                        "((t.dueHasTime = 1 AND t.dueAt < ?) OR (t.dueHasTime = 0 AND t.dueAt < ?)))"
                    args += now
                    args += startOfToday
                }
                DueRangeKind.TODAY -> {
                    val today = Clock.System.todayIn(timeZone)
                    val start = today.atStartOfDayIn(timeZone).toEpochMilliseconds()
                    val end = today.plus(DatePeriod(days = 1)).atStartOfDayIn(timeZone).toEpochMilliseconds()
                    conditions += "(t.dueAt IS NOT NULL AND t.dueAt >= ? AND t.dueAt < ?)"
                    args += start
                    args += end
                }
                DueRangeKind.WEEK -> {
                    val today = Clock.System.todayIn(timeZone)
                    val start = today.atStartOfDayIn(timeZone).toEpochMilliseconds()
                    val end = today.plus(DatePeriod(days = 7)).atStartOfDayIn(timeZone).toEpochMilliseconds()
                    conditions += "(t.dueAt IS NOT NULL AND t.dueAt >= ? AND t.dueAt < ?)"
                    args += start
                    args += end
                }
                DueRangeKind.CUSTOM -> {
                    due.startEpochMillis?.let {
                        conditions += "(t.dueAt IS NOT NULL AND t.dueAt >= ?)"
                        args += it
                    }
                    due.endEpochMillis?.let {
                        conditions += "(t.dueAt IS NOT NULL AND t.dueAt <= ?)"
                        args += it
                    }
                }
                DueRangeKind.NONE -> conditions += "t.dueAt IS NULL"
            }
        }

        when (filter.completion) {
            CompletionFilter.OPEN -> conditions += "t.isCompleted = 0"
            CompletionFilter.COMPLETED -> conditions += "t.isCompleted = 1"
            CompletionFilter.ALL -> Unit
        }

        filter.query?.takeIf { it.isNotBlank() }?.let { q ->
            conditions += "(t.title LIKE ? OR t.notes LIKE ?)"
            args += "%$q%"
            args += "%$q%"
        }

        if (conditions.isNotEmpty()) {
            where.append(" WHERE ").append(conditions.joinToString(" AND "))
        }

        where.append(" ORDER BY t.dueAt IS NULL, t.dueAt ASC, t.sortOrder ASC")

        return SimpleSQLiteQuery(where.toString(), args.toTypedArray())
    }

    private fun placeholders(count: Int) = List(count) { "?" }.joinToString(",")
}
