package com.nova.core.reminders

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService

/** §5.3 — backs the "Reminders need permission" persistent banner + Settings section. */
data class ReminderPermissionState(
    val notificationsGranted: Boolean = true,
    val exactAlarmsAllowed: Boolean = true,
    val fullScreenIntentAllowed: Boolean = true,
    val batteryOptimizationExempt: Boolean = true,
) {
    /**
     * Battery optimisation is deliberately excluded: it is a *quality* signal offered in
     * Settings only (§5.4), not something to nag about on the home screen.
     */
    val needsAttention: Boolean get() = !notificationsGranted || !exactAlarmsAllowed || !fullScreenIntentAllowed

    val blockingIssueCount: Int
        get() = listOf(notificationsGranted, exactAlarmsAllowed, fullScreenIntentAllowed).count { !it }

    /** The single most damaging problem, used for the one-line banner summary. */
    val headline: String?
        get() = when {
            !notificationsGranted -> "Nova can't show reminders"
            !exactAlarmsAllowed -> "Reminders may fire late"
            !fullScreenIntentAllowed -> "Alarms won't cover the screen"
            else -> null
        }

    val headlineBody: String?
        get() = when {
            !notificationsGranted -> "Notifications are blocked, so no reminder will ever reach you."
            !exactAlarmsAllowed -> "Without exact alarms, Android may delay reminders by minutes or hours."
            !fullScreenIntentAllowed -> "Alarm reminders will appear as a normal notification instead."
            else -> null
        }
}

/** Everything an app-level UI needs to check and repair reminder delivery. */
object ReminderPermissions {

    const val PERMISSION_POST_NOTIFICATIONS = android.Manifest.permission.POST_NOTIFICATIONS

    fun currentState(context: Context): ReminderPermissionState {
        val notifications = ContextCompat.checkSelfPermission(context, PERMISSION_POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

        val exactAlarms = context.getSystemService<AlarmManager>()?.canScheduleExactAlarms() ?: true

        val notificationManager = context.getSystemService<NotificationManager>()
        val fullScreenIntent = notificationManager?.canUseFullScreenIntent() ?: true

        val batteryExempt = context.getSystemService<PowerManager>()
            ?.isIgnoringBatteryOptimizations(context.packageName) ?: true

        return ReminderPermissionState(notifications, exactAlarms, fullScreenIntent, batteryExempt)
    }

    /**
     * `SCHEDULE_EXACT_ALARM` (not `USE_EXACT_ALARM`): the latter is auto-granted but Play
     * restricts it to apps whose *core* function is alarms/calendaring, which a TODO app is
     * not (§5.3).
     */
    fun exactAlarmSettingsIntent(context: Context): Intent =
        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, "package:${context.packageName}".toUri())

    fun fullScreenIntentSettingsIntent(context: Context): Intent =
        Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, "package:${context.packageName}".toUri())

    fun notificationSettingsIntent(context: Context): Intent =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)

    /** §5.4 — offered from Settings only, never on first launch. */
    fun batteryOptimizationSettingsIntent(): Intent =
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)

    private fun String.toUri(): Uri = Uri.parse(this)
}
