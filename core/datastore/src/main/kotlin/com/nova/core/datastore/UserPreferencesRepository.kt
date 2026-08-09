package com.nova.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.nova.core.model.AiProviderId
import com.nova.core.model.ReminderStyle
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "nova_user_prefs")

private object Keys {
    val AI_MASTER_ENABLED = booleanPreferencesKey("ai_master_enabled")
    val AI_PROVIDER = stringPreferencesKey("ai_provider")
    val DEFAULT_REMINDER_STYLE = stringPreferencesKey("default_reminder_style")
    val DEFAULT_SNOOZE_MINUTES = intPreferencesKey("default_snooze_minutes")
    val ALARM_TONE_URI = stringPreferencesKey("alarm_tone_uri")
    val ALARM_VOLUME = floatPreferencesKey("alarm_volume")
    val ALARM_VIBRATE = booleanPreferencesKey("alarm_vibrate")
    val ACCENT_PALETTE_ID = stringPreferencesKey("accent_palette_id")
    val REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
    val COMPACT_DENSITY = booleanPreferencesKey("compact_density")
    val DYNAMIC_COLOR_ENABLED = booleanPreferencesKey("dynamic_color_enabled")
    val DEFAULT_LIST_ID = longPreferencesKey("default_list_id")
    val KEEP_COMPLETED_VISIBLE = booleanPreferencesKey("keep_completed_visible")
    val WEEK_START_ISO_DAY = intPreferencesKey("week_start_iso_day")
    val DEFAULT_LAUNCH_VIEW = stringPreferencesKey("default_launch_view")
}

interface UserPreferencesRepository {
    val preferences: Flow<UserPreferences>
    suspend fun setAiMasterEnabled(enabled: Boolean)
    suspend fun setAiPreferredProvider(provider: AiProviderId)
    suspend fun setDefaultReminderStyle(style: ReminderStyle)
    suspend fun setDefaultSnoozeMinutes(minutes: Int)
    suspend fun setAlarmToneUri(uri: String?)
    suspend fun setAlarmVolume(volume: Float)
    suspend fun setAlarmVibrate(enabled: Boolean)
    suspend fun setAccentPaletteId(id: String)
    suspend fun setReduceMotion(enabled: Boolean)
    suspend fun setCompactDensity(enabled: Boolean)
    suspend fun setDynamicColorEnabled(enabled: Boolean)
    suspend fun setDefaultListId(listId: Long?)
    suspend fun setKeepCompletedVisible(enabled: Boolean)
    suspend fun setWeekStartIsoDayNumber(isoDayNumber: Int)
    suspend fun setDefaultLaunchView(view: LaunchView)
}

@Singleton
class UserPreferencesRepositoryImpl @Inject constructor(
    @ApplicationContext context: Context,
) : UserPreferencesRepository {
    private val dataStore = context.dataStore

    override val preferences: Flow<UserPreferences> = dataStore.data.map { prefs ->
        UserPreferences(
            aiMasterEnabled = prefs[Keys.AI_MASTER_ENABLED] ?: true,
            aiPreferredProvider = prefs[Keys.AI_PROVIDER]?.let { runCatching { AiProviderId.valueOf(it) }.getOrNull() }
                ?: AiProviderId.ON_DEVICE,
            defaultReminderStyle = prefs[Keys.DEFAULT_REMINDER_STYLE]?.let { runCatching { ReminderStyle.valueOf(it) }.getOrNull() }
                ?: ReminderStyle.NOTIFICATION,
            defaultSnoozeMinutes = prefs[Keys.DEFAULT_SNOOZE_MINUTES] ?: 10,
            alarmToneUri = prefs[Keys.ALARM_TONE_URI],
            alarmVolume = prefs[Keys.ALARM_VOLUME] ?: 1f,
            alarmVibrate = prefs[Keys.ALARM_VIBRATE] ?: true,
            accentPaletteId = prefs[Keys.ACCENT_PALETTE_ID] ?: "aurora",
            reduceMotion = prefs[Keys.REDUCE_MOTION] ?: false,
            compactDensity = prefs[Keys.COMPACT_DENSITY] ?: false,
            dynamicColorEnabled = prefs[Keys.DYNAMIC_COLOR_ENABLED] ?: false,
            defaultListId = prefs[Keys.DEFAULT_LIST_ID],
            keepCompletedVisible = prefs[Keys.KEEP_COMPLETED_VISIBLE] ?: true,
            weekStartIsoDayNumber = prefs[Keys.WEEK_START_ISO_DAY] ?: 1,
            defaultLaunchView = prefs[Keys.DEFAULT_LAUNCH_VIEW]?.let { runCatching { LaunchView.valueOf(it) }.getOrNull() }
                ?: LaunchView.TODAY,
        )
    }

    override suspend fun setAiMasterEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.AI_MASTER_ENABLED] = enabled }
    }

    override suspend fun setAiPreferredProvider(provider: AiProviderId) {
        dataStore.edit { it[Keys.AI_PROVIDER] = provider.name }
    }

    override suspend fun setDefaultReminderStyle(style: ReminderStyle) {
        dataStore.edit { it[Keys.DEFAULT_REMINDER_STYLE] = style.name }
    }

    override suspend fun setDefaultSnoozeMinutes(minutes: Int) {
        dataStore.edit { it[Keys.DEFAULT_SNOOZE_MINUTES] = minutes }
    }

    override suspend fun setAlarmToneUri(uri: String?) {
        dataStore.edit { prefs -> if (uri == null) prefs.remove(Keys.ALARM_TONE_URI) else prefs[Keys.ALARM_TONE_URI] = uri }
    }

    override suspend fun setAlarmVolume(volume: Float) {
        dataStore.edit { it[Keys.ALARM_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    override suspend fun setAlarmVibrate(enabled: Boolean) {
        dataStore.edit { it[Keys.ALARM_VIBRATE] = enabled }
    }

    override suspend fun setAccentPaletteId(id: String) {
        dataStore.edit { it[Keys.ACCENT_PALETTE_ID] = id }
    }

    override suspend fun setReduceMotion(enabled: Boolean) {
        dataStore.edit { it[Keys.REDUCE_MOTION] = enabled }
    }

    override suspend fun setCompactDensity(enabled: Boolean) {
        dataStore.edit { it[Keys.COMPACT_DENSITY] = enabled }
    }

    override suspend fun setDynamicColorEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.DYNAMIC_COLOR_ENABLED] = enabled }
    }

    override suspend fun setDefaultListId(listId: Long?) {
        dataStore.edit { prefs ->
            if (listId == null) prefs.remove(Keys.DEFAULT_LIST_ID) else prefs[Keys.DEFAULT_LIST_ID] = listId
        }
    }

    override suspend fun setKeepCompletedVisible(enabled: Boolean) {
        dataStore.edit { it[Keys.KEEP_COMPLETED_VISIBLE] = enabled }
    }

    override suspend fun setWeekStartIsoDayNumber(isoDayNumber: Int) {
        dataStore.edit { it[Keys.WEEK_START_ISO_DAY] = isoDayNumber }
    }

    override suspend fun setDefaultLaunchView(view: LaunchView) {
        dataStore.edit { it[Keys.DEFAULT_LAUNCH_VIEW] = view.name }
    }
}
