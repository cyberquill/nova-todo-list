package com.nova.feature.tasks.composer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nova.core.ai.AiLog
import com.nova.core.ai.AiProviderResolver
import com.nova.core.ai.TaskSuggestionValidator
import com.nova.core.database.repository.ReminderRepository
import com.nova.core.database.repository.TagRepository
import com.nova.core.database.repository.TaskListRepository
import com.nova.core.database.repository.TaskRepository
import com.nova.core.datastore.UserPreferencesRepository
import com.nova.core.model.AiProviderId
import com.nova.core.model.Effort
import com.nova.core.model.EnrichRequest
import com.nova.core.model.INBOX_LIST_ID
import com.nova.core.model.Priority
import com.nova.core.model.Recurrence
import com.nova.core.model.Reminder
import com.nova.core.model.ReminderStyle
import com.nova.core.model.Tag
import com.nova.core.model.Task
import com.nova.core.model.TaskField
import com.nova.core.model.TaskList
import com.nova.core.model.TaskSuggestion
import com.nova.core.reminders.ReminderScheduler
import com.nova.feature.tasks.common.DueValue
import com.nova.feature.tasks.common.ReminderValue
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import javax.inject.Inject

private const val QUIET_PERIOD_MS = 2500L
private const val MIN_CHARS = 10
private const val MIN_WORDS = 2
private const val MAX_ENRICHMENT_CALLS = 5

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class TaskComposerViewModel @Inject constructor(
    private val taskRepository: TaskRepository,
    private val taskListRepository: TaskListRepository,
    private val tagRepository: TagRepository,
    private val reminderRepository: ReminderRepository,
    private val reminderScheduler: ReminderScheduler,
    private val preferencesRepository: UserPreferencesRepository,
    private val aiProviderResolver: AiProviderResolver,
) : ViewModel() {

    private val _draft = MutableStateFlow(TaskDraft())
    val draft: StateFlow<TaskDraft> = _draft

    val lists: StateFlow<List<TaskList>> = taskListRepository.observeLists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val tags: StateFlow<List<Tag>> = tagRepository.observeTags()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val defaultReminderStyle: StateFlow<ReminderStyle> = preferencesRepository.preferences
        .map { it.defaultReminderStyle }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReminderStyle.NOTIFICATION)

    private var preAiSnapshot: TaskDraft? = null

    init {
        // §7.1 — debounce(2500) -> filter(min input) -> distinctUntilChanged -> mapLatest { enrich }.
        // mapLatest cancels any in-flight call and restarts the timer the moment title changes again.
        _draft
            .map { it.title }
            .distinctUntilChanged()
            .debounce(QUIET_PERIOD_MS)
            .filter { isEligibleForEnrichment(it) }
            .mapLatest { title -> runEnrichment(title) }
            .launchIn(viewModelScope)

        // §14.5 — flipping the master toggle off must stop all calls immediately, and the
        // composer must visibly stop advertising AI affordances.
        preferencesRepository.preferences
            .map { it.aiMasterEnabled }
            .distinctUntilChanged()
            .onEach { enabled ->
                _draft.value = _draft.value.copy(
                    aiEnabled = enabled,
                    aiState = if (enabled) _draft.value.aiState else AiComposerState.IDLE,
                )
            }
            .launchIn(viewModelScope)

        viewModelScope.launch {
            val prefs = preferencesRepository.preferences.first()
            if (_draft.value.listId == null && _draft.value.taskId == null) {
                // A default list is *not* a user edit: the AI may still move the task (§7.3).
                _draft.value = _draft.value.copy(listId = prefs.defaultListId ?: INBOX_LIST_ID)
            }
        }
    }

    /** Opens the composer on an existing task, preserving its `userEditedFields` locks (§7.5). */
    fun loadTask(taskId: Long) {
        if (_draft.value.taskId == taskId) return
        viewModelScope.launch {
            val task = taskRepository.getTask(taskId) ?: return@launch
            val reminder = task.reminders.firstOrNull()
            _draft.value = _draft.value.copy(
                taskId = task.id,
                title = task.title,
                notes = task.notes,
                listId = task.listId,
                priority = task.priority,
                effort = task.effort,
                estimatedDurationMinutes = task.estimatedDurationMinutes,
                dueAt = task.dueAt,
                dueHasTime = task.dueHasTime,
                tags = task.tags.map { it.name },
                reminderId = reminder?.id,
                reminderTriggerAt = reminder?.triggerAt,
                reminderStyle = reminder?.style,
                reminderRecurrence = reminder?.recurrence,
                reminderEndCondition = reminder?.endCondition,
                userEditedFields = task.userEditedFields,
                lastEnrichedTitle = task.title,
            )
        }
    }

    /** Pre-selects the list when the composer is opened from inside a list (§10 row 3). */
    fun presetList(listId: Long) {
        if (_draft.value.taskId != null) return
        _draft.value = _draft.value.copy(listId = listId)
    }

    /** Pre-fills a due date when the composer is opened from a calendar day cell (§10.2). */
    fun presetDue(epochMillis: Long) {
        if (_draft.value.taskId != null) return
        updateDue(DueValue(epochMillis, hasTime = false))
    }

    private fun isEligibleForEnrichment(title: String): Boolean {
        val draft = _draft.value
        val trimmed = title.trim()
        val rejection = when {
            !draft.aiEnabled -> "AI master toggle is off"
            draft.quotaExhausted -> "per-session quota spent, waiting for a manual request"
            trimmed.isBlank() -> "title is blank"
            trimmed.length < MIN_CHARS -> "title is ${trimmed.length} chars, need $MIN_CHARS"
            trimmed.split(Regex("\\s+")).size < MIN_WORDS -> "title has fewer than $MIN_WORDS words"
            trimmed.equals(draft.lastEnrichedTitle?.trim(), ignoreCase = true) -> "title unchanged since last enrichment"
            else -> null
        }
        if (rejection != null) {
            AiLog.d { "trigger: skipping \"$trimmed\" — $rejection" }
            return false
        }
        AiLog.d { "trigger: \"$trimmed\" is eligible after ${QUIET_PERIOD_MS}ms quiet period" }
        return true
    }

    /** Called on focus-loss / IME action if enrichment hasn't already fired for the current text (§7.1). */
    fun onTitleCommitted() {
        val title = _draft.value.title
        if (isEligibleForEnrichment(title)) {
            viewModelScope.launch { runEnrichment(title) }
        }
    }

    /** The manual escape hatch offered once the per-session cloud cap is spent (§6.5). */
    fun requestSuggestions() {
        val title = _draft.value.title
        if (title.isBlank() || !_draft.value.aiEnabled) return
        viewModelScope.launch { runEnrichment(title, ignoreQuota = true) }
    }

    private suspend fun runEnrichment(title: String, ignoreQuota: Boolean = false) {
        val current = _draft.value
        if (!current.aiEnabled) return

        val enricher = aiProviderResolver.resolveEnricher()
        if (enricher == null) {
            // §7.2 — failure is a silent no-op. Never an error toast.
            AiLog.d { "enrich: no enricher available, giving up silently" }
            _draft.value = _draft.value.copy(aiState = AiComposerState.IDLE, lastEnrichedTitle = title)
            return
        }

        // On-device calls are exempt from the cap (§6.5).
        val countsAgainstQuota = enricher.id != AiProviderId.ON_DEVICE
        if (countsAgainstQuota && !ignoreQuota && current.enrichmentCallCount >= MAX_ENRICHMENT_CALLS) {
            AiLog.d { "enrich: hit the $MAX_ENRICHMENT_CALLS-call session cap, offering manual suggest instead" }
            _draft.value = current.copy(quotaExhausted = true, aiState = AiComposerState.IDLE)
            return
        }

        _draft.value = current.copy(aiState = AiComposerState.THINKING)

        val lists = taskListRepository.observeLists().first()
        val knownTags = tagRepository.observeTags().first().map { it.name }
        val request = EnrichRequest(
            title = title,
            nowIso = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).toString(),
            timeZoneId = TimeZone.currentSystemDefault().id,
            availableLists = lists.map { it.name },
            availableTags = knownTags,
            lockedFields = current.userEditedFields,
        )

        AiLog.d {
            "enrich: sending to ${enricher.id} (call #${current.enrichmentCallCount + 1}), " +
                "lists=${request.availableLists}, tags=${request.availableTags}, locked=${request.lockedFields}"
        }

        val result = enricher.enrich(request)
        val increment = if (countsAgainstQuota) 1 else 0

        val parsed = result.getOrNull()
        AiLog.d { "enrich: parsed suggestion = $parsed" }
        val suggestion = parsed?.let { TaskSuggestionValidator.validate(it, lists.map { l -> l.name }) }
        if (parsed != null && suggestion == null) {
            // Post-validation dropped it wholesale — almost always a low confidence score (§6.3).
            AiLog.d {
                "enrich: post-validation rejected the suggestion " +
                    "(confidence ${parsed.confidence} vs threshold ${TaskSuggestionValidator.CONFIDENCE_THRESHOLD})"
            }
        }
        if (suggestion == null) {
            _draft.value = _draft.value.copy(
                aiState = AiComposerState.IDLE,
                lastEnrichedTitle = title,
                enrichmentCallCount = _draft.value.enrichmentCallCount + increment,
                quotaExhausted = _draft.value.enrichmentCallCount + increment >= MAX_ENRICHMENT_CALLS && countsAgainstQuota,
            )
            return
        }

        applySuggestion(suggestion, title, increment, lists, countsAgainstQuota)
    }

    /** §7.3 — the merge policy: locked fields are never touched, even if the model proposed a value. */
    private fun applySuggestion(
        suggestion: TaskSuggestion,
        title: String,
        increment: Int,
        lists: List<TaskList>,
        countsAgainstQuota: Boolean,
    ) {
        val before = _draft.value
        preAiSnapshot = before
        var appliedFields = emptySet<TaskField>()
        var next = before

        if (!before.isLocked(TaskField.LIST) && suggestion.listName != null) {
            val matchedList = lists.firstOrNull { it.name.equals(suggestion.listName, ignoreCase = true) }
            if (matchedList != null) {
                next = next.copy(listId = matchedList.id)
                appliedFields = appliedFields + TaskField.LIST
            }
        }
        if (!before.isLocked(TaskField.PRIORITY) && suggestion.priority != null) {
            next = next.copy(priority = suggestion.priority)
            appliedFields = appliedFields + TaskField.PRIORITY
        }
        if (!before.isLocked(TaskField.EFFORT) && suggestion.effort != null) {
            next = next.copy(effort = suggestion.effort)
            appliedFields = appliedFields + TaskField.EFFORT
        }
        if (!before.isLocked(TaskField.DURATION) && suggestion.estimatedDurationMinutes != null) {
            next = next.copy(estimatedDurationMinutes = suggestion.estimatedDurationMinutes)
            appliedFields = appliedFields + TaskField.DURATION
        }
        if (!before.isLocked(TaskField.DUE_AT)) {
            suggestion.dueAtLocalIso?.let { dueAtLocalIso ->
                parseLocalIso(dueAtLocalIso)?.let { epochMillis ->
                    next = next.copy(dueAt = epochMillis, dueHasTime = suggestion.dueHasTime)
                    appliedFields = appliedFields + TaskField.DUE_AT
                }
            }
        }
        if (!before.isLocked(TaskField.TAGS) && suggestion.tags.isNotEmpty()) {
            // Tags merge additively — union with existing, never removed (§7.3).
            val merged = (before.tags + suggestion.tags)
                .distinctBy { it.lowercase() }
            next = next.copy(tags = merged)
            appliedFields = appliedFields + TaskField.TAGS
        }
        if (!before.isLocked(TaskField.REMINDER)) {
            suggestion.reminder?.let { reminder ->
                parseLocalIso(reminder.triggerAtLocalIso)?.let { epochMillis ->
                    next = next.copy(
                        reminderTriggerAt = epochMillis,
                        reminderStyle = reminder.style,
                        reminderRecurrence = reminder.recurrence?.toDomain(),
                    )
                    appliedFields = appliedFields + TaskField.REMINDER
                }
            }
        }

        val newCount = next.enrichmentCallCount + increment
        AiLog.d {
            val skipped = before.userEditedFields.intersect(
                setOfNotNull(
                    TaskField.PRIORITY.takeIf { suggestion.priority != null },
                    TaskField.EFFORT.takeIf { suggestion.effort != null },
                    TaskField.DURATION.takeIf { suggestion.estimatedDurationMinutes != null },
                    TaskField.DUE_AT.takeIf { suggestion.dueAtLocalIso != null },
                    TaskField.LIST.takeIf { suggestion.listName != null },
                    TaskField.TAGS.takeIf { suggestion.tags.isNotEmpty() },
                    TaskField.REMINDER.takeIf { suggestion.reminder != null },
                ),
            )
            "merge: applied=$appliedFields, blocked-by-user-edit=$skipped"
        }

        _draft.value = next.copy(
            aiState = if (appliedFields.isEmpty()) AiComposerState.IDLE else AiComposerState.APPLIED,
            lastAiAppliedFields = appliedFields,
            lastEnrichedTitle = title,
            enrichmentCallCount = newCount,
            quotaExhausted = countsAgainstQuota && newCount >= MAX_ENRICHMENT_CALLS,
        )
    }

    private fun parseLocalIso(iso: String): Long? = runCatching {
        LocalDateTime.parse(iso).toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds()
    }.getOrNull()

    /** §7.4 — one level of undo reverts every field the last enrichment touched, and locks nothing. */
    fun undoAiSuggestions() {
        val snapshot = preAiSnapshot ?: return
        val current = _draft.value
        var reverted = current
        for (field in current.lastAiAppliedFields) {
            reverted = when (field) {
                TaskField.LIST -> reverted.copy(listId = snapshot.listId)
                TaskField.PRIORITY -> reverted.copy(priority = snapshot.priority)
                TaskField.EFFORT -> reverted.copy(effort = snapshot.effort)
                TaskField.DURATION -> reverted.copy(estimatedDurationMinutes = snapshot.estimatedDurationMinutes)
                TaskField.DUE_AT -> reverted.copy(dueAt = snapshot.dueAt, dueHasTime = snapshot.dueHasTime)
                TaskField.TAGS -> reverted.copy(tags = snapshot.tags)
                TaskField.REMINDER -> reverted.copy(
                    reminderTriggerAt = snapshot.reminderTriggerAt,
                    reminderStyle = snapshot.reminderStyle,
                    reminderRecurrence = snapshot.reminderRecurrence,
                    reminderEndCondition = snapshot.reminderEndCondition,
                )
                TaskField.NOTES -> reverted.copy(notes = snapshot.notes)
            }
        }
        _draft.value = reverted.copy(aiState = AiComposerState.IDLE, lastAiAppliedFields = emptySet())
        preAiSnapshot = null
    }

    // ---- User edits (each permanently locks the field per §7.3) --------------------------------

    fun updateTitle(title: String) {
        _draft.value = _draft.value.copy(title = title)
    }

    fun updateNotes(notes: String?) = lockAndSet(TaskField.NOTES) { it.copy(notes = notes) }

    fun updatePriority(priority: Priority?) = lockAndSet(TaskField.PRIORITY) { it.copy(priority = priority) }

    fun updateEffort(effort: Effort?) = lockAndSet(TaskField.EFFORT) { it.copy(effort = effort) }

    fun updateDuration(minutes: Int?) = lockAndSet(TaskField.DURATION) { it.copy(estimatedDurationMinutes = minutes) }

    fun updateDue(due: DueValue) = lockAndSet(TaskField.DUE_AT) {
        it.copy(dueAt = due.epochMillis, dueHasTime = due.hasTime)
    }

    fun updateList(listId: Long?) = lockAndSet(TaskField.LIST) { it.copy(listId = listId) }

    fun updateTags(tags: List<String>) = lockAndSet(TaskField.TAGS) { it.copy(tags = tags) }

    fun updateReminder(reminder: ReminderValue) = lockAndSet(TaskField.REMINDER) {
        it.copy(
            reminderTriggerAt = reminder.triggerAt,
            reminderStyle = reminder.triggerAt?.let { _ -> reminder.style },
            reminderRecurrence = reminder.recurrence,
            reminderEndCondition = reminder.endCondition,
        )
    }

    /**
     * Locks [field] and applies [transform]. The lock is permanent for this draft's lifetime,
     * *including when the user clears the value back to empty* — clearing is an explicit
     * choice and must be respected (§7.3). AI-applied values never come through here.
     */
    private inline fun lockAndSet(field: TaskField, transform: (TaskDraft) -> TaskDraft) {
        val updated = transform(_draft.value)
        _draft.value = updated.copy(
            userEditedFields = updated.userEditedFields + field,
            lastAiAppliedFields = updated.lastAiAppliedFields - field,
        )
    }

    // ---- Save ------------------------------------------------------------------------------

    suspend fun save(): Long {
        val draft = _draft.value
        _draft.value = draft.copy(isSaving = true)
        val now = System.currentTimeMillis()

        val existing = draft.taskId?.let { taskRepository.getTask(it) }
        val task = Task(
            id = draft.taskId ?: 0,
            listId = draft.listId ?: INBOX_LIST_ID,
            title = draft.title.trim(),
            notes = draft.notes,
            priority = draft.priority,
            effort = draft.effort,
            estimatedDurationMinutes = draft.estimatedDurationMinutes,
            dueAt = draft.dueAt,
            dueHasTime = draft.dueHasTime,
            isCompleted = existing?.isCompleted ?: false,
            completedAt = existing?.completedAt,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
            sortOrder = existing?.sortOrder ?: 0,
            // Persisted so a future "re-suggest" on this task honours the same locks (§7.5).
            userEditedFields = draft.userEditedFields,
        )
        val taskId = taskRepository.save(task, draft.tags)

        syncReminder(draft, taskId)
        return taskId
    }

    private suspend fun syncReminder(draft: TaskDraft, taskId: Long) {
        val trigger = draft.reminderTriggerAt
        val style = draft.reminderStyle

        if (trigger == null || style == null) {
            draft.reminderId?.let {
                reminderScheduler.cancel(it)
                reminderRepository.delete(it)
            }
            return
        }

        val reminder = Reminder(
            id = draft.reminderId ?: 0,
            taskId = taskId,
            triggerAt = trigger,
            // Re-anchored deliberately: the user just picked this moment, so it becomes the
            // new origin the recurrence clamps against (§4.3).
            anchorAt = trigger,
            style = style,
            recurrence = draft.reminderRecurrence,
            endCondition = draft.reminderEndCondition,
        )
        val reminderId = reminderRepository.upsert(reminder)
        reminderScheduler.schedule(reminder.copy(id = reminderId))
    }
}

private fun com.nova.core.model.RecurrenceSuggestion.toDomain(): Recurrence? = runCatching {
    Recurrence(
        frequency = frequency,
        interval = interval.coerceAtLeast(1),
        daysOfWeek = daysOfWeek.mapNotNull { day ->
            runCatching { kotlinx.datetime.DayOfWeek.valueOf(day.uppercase()) }.getOrNull()
        }.toSet(),
    )
}.getOrNull()
