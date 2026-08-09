package com.nova.feature.tasks.composer

import com.nova.core.model.Effort
import com.nova.core.model.EndCondition
import com.nova.core.model.Priority
import com.nova.core.model.Recurrence
import com.nova.core.model.ReminderStyle
import com.nova.core.model.TaskField

enum class AiComposerState { IDLE, THINKING, APPLIED, FAILED }

/** In-progress task state for the composer (§7 / §10.1). */
data class TaskDraft(
    val taskId: Long? = null,
    val title: String = "",
    val notes: String? = null,
    val listId: Long? = null,
    val priority: Priority? = null,
    val effort: Effort? = null,
    val estimatedDurationMinutes: Int? = null,
    val dueAt: Long? = null,
    val dueHasTime: Boolean = false,
    val tags: List<String> = emptyList(),
    val reminderId: Long? = null,
    val reminderTriggerAt: Long? = null,
    val reminderStyle: ReminderStyle? = null,
    val reminderRecurrence: Recurrence? = null,
    val reminderEndCondition: EndCondition? = null,
    /** Fields the user has explicitly touched — permanently locked for this draft's lifetime (§7.3). */
    val userEditedFields: Set<TaskField> = emptySet(),
    /** Fields the *last* enrichment touched — what "Undo AI suggestions" reverts (§7.4). */
    val lastAiAppliedFields: Set<TaskField> = emptySet(),
    val aiState: AiComposerState = AiComposerState.IDLE,
    val lastEnrichedTitle: String? = null,
    val enrichmentCallCount: Int = 0,
    /**
     * True once the per-session cloud quota is spent (§6.5): auto-firing stops and a manual
     * "Suggest details" button is offered instead.
     */
    val quotaExhausted: Boolean = false,
    val aiEnabled: Boolean = true,
    val isSaving: Boolean = false,
) {
    fun isLocked(field: TaskField) = field in userEditedFields

    val canSave: Boolean get() = title.isNotBlank() && !isSaving

    val hasReminder: Boolean get() = reminderTriggerAt != null && reminderStyle != null
}
