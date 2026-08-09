package com.nova.core.reminders

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.getSystemService
import com.nova.core.datastore.UserPreferencesRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * §5.2 step 3 — the `ALARM` style ring experience: tone + vibration + a full-screen-intent
 * notification pointing at `AlarmRingActivity` (owned by `:app`, see [AlarmRingIntentProvider]).
 *
 * `specialUse` is the honest foreground-service type here: this is not media playback, it is an
 * alarm clock ringing, which is exactly what the declared subtype says in the manifest.
 * When `canUseFullScreenIntent()` is false the notification simply degrades to a heads-up
 * high-importance notification, which is the graceful path required by §5.3.
 */
@AndroidEntryPoint
class AlarmForegroundService : Service() {

    @Inject lateinit var alarmRingIntentProvider: AlarmRingIntentProvider

    @Inject lateinit var preferencesRepository: UserPreferencesRepository

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val reminderId = intent?.getLongExtra(EXTRA_REMINDER_ID, -1L) ?: -1L
        val taskId = intent?.getLongExtra(EXTRA_TASK_ID, -1L) ?: -1L
        val title = intent?.getStringExtra(EXTRA_TITLE) ?: "Alarm"
        if (reminderId < 0) {
            stopSelf()
            return START_NOT_STICKY
        }

        val ringActivityIntent = alarmRingIntentProvider.createIntent(reminderId, taskId)
        val fullScreenPendingIntent = PendingIntent.getActivity(
            this,
            reminderId.toRequestCode(),
            ringActivityIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            buildNotification(title, fullScreenPendingIntent, reminderId, taskId),
            android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
        )

        scope.launch { startRinging() }
        return START_NOT_STICKY
    }

    private fun buildNotification(
        title: String,
        fullScreenPendingIntent: PendingIntent,
        reminderId: Long,
        taskId: Long,
    ): Notification =
        NotificationCompat.Builder(this, NotificationChannels.CHANNEL_ALARMS)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText("Alarm")
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .setContentIntent(fullScreenPendingIntent)
            .addAction(0, "Snooze", ReminderActionReceiver.snoozeIntent(this, reminderId, taskId))
            .addAction(0, "Complete", ReminderActionReceiver.completeIntent(this, reminderId, taskId))
            .setOngoing(true)
            .build()

    private suspend fun startRinging() {
        val prefs = preferencesRepository.preferences.first()

        if (prefs.alarmVolume > 0f) {
            val alarmUri = prefs.alarmToneUri?.let(android.net.Uri::parse)
                ?: RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            runCatching {
                mediaPlayer = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    )
                    setDataSource(this@AlarmForegroundService, alarmUri)
                    isLooping = true
                    setVolume(prefs.alarmVolume, prefs.alarmVolume)
                    prepare()
                    start()
                }
            }
        }

        if (prefs.alarmVibrate) {
            vibrator = getSystemService<VibratorManager>()?.defaultVibrator
            vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 500, 500), 0))
        }
    }

    private fun stopRinging() {
        mediaPlayer?.runCatching { stop() }
        mediaPlayer?.release()
        mediaPlayer = null
        vibrator?.cancel()
        vibrator = null
    }

    override fun onDestroy() {
        stopRinging()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val NOTIFICATION_ID = 42
        const val EXTRA_REMINDER_ID = "extra_reminder_id"
        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_TITLE = "extra_title"

        fun start(context: Context, reminderId: Long, taskId: Long, title: String) {
            val intent = Intent(context, AlarmForegroundService::class.java)
                .putExtra(EXTRA_REMINDER_ID, reminderId)
                .putExtra(EXTRA_TASK_ID, taskId)
                .putExtra(EXTRA_TITLE, title)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, AlarmForegroundService::class.java))
        }
    }
}
