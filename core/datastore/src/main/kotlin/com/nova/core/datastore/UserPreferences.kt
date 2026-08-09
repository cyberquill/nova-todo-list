package com.nova.core.datastore

import com.nova.core.model.AiProviderId
import com.nova.core.model.ReminderStyle

enum class LaunchView { TODAY, CALENDAR, LISTS }

data class UserPreferences(
    // §8.1 — AI
    val aiMasterEnabled: Boolean = true,
    val aiPreferredProvider: AiProviderId = AiProviderId.ON_DEVICE,

    // §8.2 — Reminders
    val defaultReminderStyle: ReminderStyle = ReminderStyle.NOTIFICATION,
    val defaultSnoozeMinutes: Int = 10,
    /** `null` = the system default alarm tone. */
    val alarmToneUri: String? = null,
    val alarmVolume: Float = 1f,
    val alarmVibrate: Boolean = true,

    // §8.2 — Appearance
    val accentPaletteId: String = "aurora",
    val reduceMotion: Boolean = false,
    val compactDensity: Boolean = false,
    val dynamicColorEnabled: Boolean = false,

    // §8.2 — Tasks
    val defaultListId: Long? = null,
    val keepCompletedVisible: Boolean = true,
    val weekStartIsoDayNumber: Int = 1, // Monday
    val defaultLaunchView: LaunchView = LaunchView.TODAY,
)
