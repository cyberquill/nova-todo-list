package com.nova.core.model

/** Everything the model needs to resolve relative dates and choose among the user's real lists/tags. */
data class EnrichRequest(
    val title: String,
    val nowIso: String,
    val timeZoneId: String,
    val availableLists: List<String>,
    val availableTags: List<String>,
    val lockedFields: Set<TaskField>,
)

data class TaskSuggestion(
    val listName: String? = null,
    val priority: Priority? = null,
    val effort: Effort? = null,
    val estimatedDurationMinutes: Int? = null,
    val dueAtLocalIso: String? = null,
    val dueHasTime: Boolean = false,
    val reminder: ReminderSuggestion? = null,
    val tags: List<String> = emptyList(),
    val confidence: Float = 0f,
)

data class ReminderSuggestion(
    val triggerAtLocalIso: String,
    val style: ReminderStyle,
    val recurrence: RecurrenceSuggestion? = null,
)

data class RecurrenceSuggestion(
    val frequency: RecurrenceFrequency,
    val interval: Int = 1,
    val daysOfWeek: List<String> = emptyList(),
)
