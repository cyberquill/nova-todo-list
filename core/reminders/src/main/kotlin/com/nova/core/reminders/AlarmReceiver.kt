package com.nova.core.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.nova.core.database.repository.ReminderRepository
import com.nova.core.database.repository.TaskRepository
import com.nova.core.datastore.UserPreferencesRepository
import com.nova.core.model.ReminderStyle
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * §5.2 — never does work inline; hands off immediately via `goAsync()`.
 */
@AndroidEntryPoint
class AlarmReceiver : BroadcastReceiver() {

    @Inject lateinit var reminderRepository: ReminderRepository

    @Inject lateinit var taskRepository: TaskRepository

    @Inject lateinit var preferencesRepository: UserPreferencesRepository

    @Inject lateinit var reminderScheduler: ReminderScheduler

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_FIRE) return
        val reminderId = intent.getLongExtra(EXTRA_REMINDER_ID, -1L)
        if (reminderId < 0) return

        val pendingResult = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        scope.launch {
            try {
                fire(context, reminderId)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun fire(context: Context, reminderId: Long) {
        val reminder = reminderRepository.getById(reminderId) ?: return
        val task = taskRepository.getTask(reminder.taskId)
        val title = task?.title ?: "Task reminder"

        when (reminder.style) {
            ReminderStyle.NOTIFICATION -> postReminderNotification(context, reminderId, reminder.taskId, title)
            ReminderStyle.ALARM -> AlarmForegroundService.start(context, reminderId, reminder.taskId, title)
        }

        val fired = reminder.copy(lastFiredAt = System.currentTimeMillis())
        reminderRepository.upsert(fired)

        // §5.2 step 4 — arm the following occurrence, or retire the series if it has ended.
        // Passing `fired` back to `schedule()` unchanged would re-arm a *past* time and loop.
        reminderScheduler.armNextOccurrence(fired)
    }

    private suspend fun postReminderNotification(context: Context, reminderId: Long, taskId: Long, title: String) {
        val snoozeMinutes = preferencesRepository.preferences.first().defaultSnoozeMinutes
        val completeIntent = ReminderActionReceiver.completeIntent(context, reminderId, taskId)
        val snoozeIntent = ReminderActionReceiver.snoozeIntent(context, reminderId, taskId)

        val notification = NotificationCompat.Builder(context, NotificationChannels.CHANNEL_REMINDERS)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText("Reminder")
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .addAction(0, "Complete", completeIntent)
            .addAction(0, "Snooze ${snoozeMinutes}m", snoozeIntent)
            .setAutoCancel(true)
            .build()

        // Posting without POST_NOTIFICATIONS throws; the permission state is surfaced as a
        // persistent banner (§5.3) rather than being handled here.
        runCatching {
            NotificationManagerCompat.from(context).notify(reminderId.toRequestCode(), notification)
        }
    }

    companion object {
        const val ACTION_FIRE = "com.nova.core.reminders.action.FIRE"
        const val EXTRA_REMINDER_ID = "extra_reminder_id"
    }
}
