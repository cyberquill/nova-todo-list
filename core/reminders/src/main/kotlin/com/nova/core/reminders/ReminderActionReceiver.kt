package com.nova.core.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.nova.core.database.repository.ReminderRepository
import com.nova.core.database.repository.TaskRepository
import com.nova.core.datastore.UserPreferencesRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Handles the "Complete" / "Snooze" notification and alarm-screen actions (§5.2). */
@AndroidEntryPoint
class ReminderActionReceiver : BroadcastReceiver() {

    @Inject lateinit var taskRepository: TaskRepository

    @Inject lateinit var reminderRepository: ReminderRepository

    @Inject lateinit var preferencesRepository: UserPreferencesRepository

    @Inject lateinit var reminderScheduler: ReminderScheduler

    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getLongExtra(EXTRA_REMINDER_ID, -1L)
        val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
        if (reminderId < 0 || taskId < 0) return

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                when (intent.action) {
                    ACTION_COMPLETE -> taskRepository.setCompleted(taskId, isCompleted = true, System.currentTimeMillis())
                    ACTION_SNOOZE -> snooze(reminderId)
                }
                // Completing a task with a repeating reminder does not delete the reminder;
                // it was already advanced when it fired (§4.3).
                AlarmForegroundService.stop(context)
                NotificationManagerCompat.from(context).cancel(reminderId.toRequestCode())
            } finally {
                pendingResult.finish()
            }
        }
    }

    /**
     * Snoozing must never disturb the recurrence series: it arms a *transient* alarm at
     * now + snooze without touching `anchorAt` or `occurrenceIndex`, so the next real
     * occurrence still lands on its original wall-clock slot (§4.3).
     */
    private suspend fun snooze(reminderId: Long) {
        val reminder = reminderRepository.getById(reminderId) ?: return
        val minutes = preferencesRepository.preferences.first().defaultSnoozeMinutes
        val snoozed = reminder.copy(triggerAt = System.currentTimeMillis() + minutes * 60_000L, isEnabled = true)
        reminderRepository.upsert(snoozed)
        reminderScheduler.schedule(snoozed)
    }

    companion object {
        const val ACTION_COMPLETE = "com.nova.core.reminders.action.COMPLETE"
        const val ACTION_SNOOZE = "com.nova.core.reminders.action.SNOOZE"
        const val EXTRA_REMINDER_ID = "extra_reminder_id"
        const val EXTRA_TASK_ID = "extra_task_id"

        fun completeIntent(context: Context, reminderId: Long, taskId: Long) =
            android.app.PendingIntent.getBroadcast(
                context,
                reminderId.toRequestCode() + 1,
                Intent(context, ReminderActionReceiver::class.java).setAction(ACTION_COMPLETE)
                    .putExtra(EXTRA_REMINDER_ID, reminderId)
                    .putExtra(EXTRA_TASK_ID, taskId),
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE,
            )

        fun snoozeIntent(context: Context, reminderId: Long, taskId: Long) =
            android.app.PendingIntent.getBroadcast(
                context,
                reminderId.toRequestCode() + 2,
                Intent(context, ReminderActionReceiver::class.java).setAction(ACTION_SNOOZE)
                    .putExtra(EXTRA_REMINDER_ID, reminderId)
                    .putExtra(EXTRA_TASK_ID, taskId),
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE,
            )

        /** Direct (non-PendingIntent) dispatch, used by the alarm ring screen's buttons. */
        fun send(context: Context, action: String, reminderId: Long, taskId: Long) {
            context.sendBroadcast(
                Intent(context, ReminderActionReceiver::class.java).setAction(action)
                    .setPackage(context.packageName)
                    .putExtra(EXTRA_REMINDER_ID, reminderId)
                    .putExtra(EXTRA_TASK_ID, taskId),
            )
        }
    }
}
