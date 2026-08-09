package com.nova.core.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.content.getSystemService
import com.nova.core.database.repository.ReminderRepository
import com.nova.core.model.EndCondition
import com.nova.core.model.Reminder
import com.nova.core.model.ReminderStyle
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReminderSchedulerImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val reminderRepository: ReminderRepository,
) : ReminderScheduler {

    private val alarmManager: AlarmManager? get() = context.getSystemService()

    override fun schedule(reminder: Reminder) {
        if (!reminder.isEnabled) {
            cancel(reminder.id)
            return
        }
        val manager = alarmManager ?: return
        val pendingIntent = firingPendingIntent(reminder.id)

        when (reminder.style) {
            ReminderStyle.ALARM -> manager.setAlarmClock(
                AlarmManager.AlarmClockInfo(reminder.triggerAt, pendingIntent),
                pendingIntent,
            )
            ReminderStyle.NOTIFICATION -> manager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                reminder.triggerAt,
                pendingIntent,
            )
        }
    }

    override fun cancel(reminderId: Long) {
        val manager = alarmManager ?: return
        manager.cancel(firingPendingIntent(reminderId))
    }

    /**
     * §5.2 step 4. Critical: the reminder that just fired still carries the *past* trigger time,
     * so re-arming it as-is would make `AlarmManager` fire again immediately, forever. A
     * repeating reminder is advanced past "now"; anything else is retired.
     */
    override suspend fun armNextOccurrence(reminder: Reminder) {
        val timeZone = TimeZone.currentSystemDefault()

        if (reminder.recurrence == null) {
            // One-shot: it has done its job. Retire it so `rescheduleAll()` won't resurrect it.
            reminderRepository.upsert(reminder.copy(isEnabled = false))
            cancel(reminder.id)
            return
        }

        val advanced = advancePast(reminder, System.currentTimeMillis(), timeZone)
        reminderRepository.upsert(advanced)
        if (advanced.isEnabled) schedule(advanced) else cancel(advanced.id)
    }

    override suspend fun rescheduleAll() {
        val timeZone = TimeZone.currentSystemDefault()
        val now = System.currentTimeMillis()
        reminderRepository.getAllEnabled().forEach { reminder ->
            val armed = armNextIfDue(reminder, now, timeZone)
            if (armed.isEnabled) schedule(armed) else cancel(armed.id)
        }
    }

    /** If [reminder]'s triggerAt is already in the past, advance it before re-arming (self-heal path). */
    private suspend fun armNextIfDue(reminder: Reminder, now: Long, timeZone: TimeZone): Reminder {
        if (reminder.triggerAt > now) return reminder
        if (reminder.recurrence == null) {
            // A missed one-shot alarm: fire-and-forget semantics, so retire rather than spam.
            val retired = reminder.copy(isEnabled = false)
            reminderRepository.upsert(retired)
            return retired
        }
        val advanced = advancePast(reminder, now, timeZone)
        if (advanced != reminder) reminderRepository.upsert(advanced)
        return advanced
    }

    /** Walks the series forward until it is strictly in the future, or the end condition bites. */
    private fun advancePast(reminder: Reminder, now: Long, timeZone: TimeZone): Reminder {
        var current = reminder
        // Bounded so a pathological anchor can never spin forever on a background thread.
        var guard = 0
        while (current.triggerAt <= now && guard++ < MAX_ADVANCE_STEPS) {
            val next = advanceOccurrence(current, timeZone) ?: return current.copy(isEnabled = false)
            current = next
        }
        return if (current.triggerAt <= now) current.copy(isEnabled = false) else current
    }

    private fun advanceOccurrence(reminder: Reminder, timeZone: TimeZone): Reminder? {
        val recurrence = reminder.recurrence ?: return null
        val nextIndex = reminder.occurrenceIndex + 1

        val anchorLocal = Instant.fromEpochMilliseconds(reminder.anchorAt).toLocalDateTime(timeZone)
        val nextLocal = RecurrenceEngine.occurrenceAt(anchorLocal, recurrence, nextIndex)
        val nextInstantMillis = nextLocal.toInstant(timeZone).toEpochMilliseconds()

        if (isEndConditionMet(reminder.endCondition, nextIndex, nextInstantMillis)) return null

        return reminder.copy(triggerAt = nextInstantMillis, occurrenceIndex = nextIndex)
    }

    private fun isEndConditionMet(endCondition: EndCondition?, nextOccurrenceIndex: Int, nextTriggerAt: Long): Boolean =
        when (endCondition) {
            null, EndCondition.Never -> false
            is EndCondition.OnDate -> nextTriggerAt > endCondition.epochMillis
            is EndCondition.AfterOccurrences -> nextOccurrenceIndex >= endCondition.count
        }

    private fun firingPendingIntent(reminderId: Long): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_FIRE
            putExtra(AlarmReceiver.EXTRA_REMINDER_ID, reminderId)
        }
        // Deterministic request code derived from the reminder id (spec §5.1).
        return PendingIntent.getBroadcast(
            context,
            reminderId.toRequestCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

private const val MAX_ADVANCE_STEPS = 10_000

internal fun Long.toRequestCode(): Int = (this xor (this ushr 32)).toInt()
