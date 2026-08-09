package com.nova.core.ai

import com.nova.core.model.Effort
import com.nova.core.model.Priority
import com.nova.core.model.TaskSuggestion
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.time.Duration.Companion.minutes

/**
 * §6.3 — "Post-validation is mandatory": schema-valid does not mean semantically valid.
 * Every rule below mirrors a bullet in that section.
 */
object TaskSuggestionValidator {

    const val CONFIDENCE_THRESHOLD = 0.35f
    private const val MIN_DURATION_MINUTES = 1
    private const val MAX_DURATION_MINUTES = 2880
    private val PAST_DUE_GRACE = 5.minutes

    fun validate(
        raw: TaskSuggestion,
        availableLists: List<String>,
        timeZone: TimeZone = TimeZone.currentSystemDefault(),
        now: Instant = kotlinx.datetime.Clock.System.now(),
    ): TaskSuggestion? {
        if (raw.confidence < CONFIDENCE_THRESHOLD) return null

        val listName = raw.listName?.takeIf { name -> availableLists.any { it.equals(name, ignoreCase = true) } }

        val dueAtInstant = raw.dueAtLocalIso?.let { parseLocalIso(it, timeZone) }
        val validDueAt = dueAtInstant?.takeIf { it >= now - PAST_DUE_GRACE }

        val duration = raw.estimatedDurationMinutes?.coerceIn(MIN_DURATION_MINUTES, MAX_DURATION_MINUTES)

        val reminder = raw.reminder?.let { reminder ->
            val triggerInstant = parseLocalIso(reminder.triggerAtLocalIso, timeZone)
            if (triggerInstant != null && triggerInstant >= now - PAST_DUE_GRACE) reminder else null
        }

        return raw.copy(
            listName = listName,
            priority = raw.priority?.let { runCatching { Priority.valueOf(it.name) }.getOrNull() },
            effort = raw.effort?.let { runCatching { Effort.valueOf(it.name) }.getOrNull() },
            estimatedDurationMinutes = duration,
            dueAtLocalIso = if (validDueAt != null) raw.dueAtLocalIso else null,
            dueHasTime = if (validDueAt != null) raw.dueHasTime else false,
            reminder = reminder,
            tags = raw.tags.take(4),
        )
    }

    private fun parseLocalIso(iso: String, timeZone: TimeZone): Instant? = runCatching {
        LocalDateTime.parse(iso).toInstant(timeZone)
    }.getOrNull()
}
