package com.nova.core.reminders

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import androidx.core.content.getSystemService

/** §5.5 — the two Reminders channels. Created once at app startup. */
object NotificationChannels {
    const val CHANNEL_ALARMS = "alarms"
    const val CHANNEL_REMINDERS = "reminders"

    fun createAll(context: Context) {
        val manager = context.getSystemService<NotificationManager>() ?: return

        val alarmAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val alarms = NotificationChannel(CHANNEL_ALARMS, "Alarms", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Full-screen alarm-style reminders"
            setSound(android.provider.Settings.System.DEFAULT_ALARM_ALERT_URI, alarmAttributes)
            enableVibration(true)
            setBypassDnd(true)
        }

        val reminders = NotificationChannel(CHANNEL_REMINDERS, "Reminders", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Standard task reminders"
        }

        manager.createNotificationChannel(alarms)
        manager.createNotificationChannel(reminders)
    }
}
