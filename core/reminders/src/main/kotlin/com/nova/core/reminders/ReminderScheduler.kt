package com.nova.core.reminders

import com.nova.core.model.Reminder

/** §5.1 — the single entry point for all `AlarmManager` interaction. */
interface ReminderScheduler {
    /** Arms only the next occurrence of [reminder] — never the whole recurrence series. */
    fun schedule(reminder: Reminder)
    fun cancel(reminderId: Long)

    /**
     * Called by [AlarmReceiver] immediately after a reminder fires (§5.2 step 4): advances a
     * repeating reminder to its following occurrence and arms it, or marks a one-shot /
     * finished series as disabled. Persists the new state.
     */
    suspend fun armNextOccurrence(reminder: Reminder)

    /** Idempotent; safe to call repeatedly. Self-heal entry point for boot/timezone/OEM kills. */
    suspend fun rescheduleAll()
}

/** Provided by `:app`, which owns `AlarmRingActivity` (screen #9) — keeps `:core:reminders` UI-agnostic. */
interface AlarmRingIntentProvider {
    fun createIntent(reminderId: Long, taskId: Long): android.content.Intent
}
