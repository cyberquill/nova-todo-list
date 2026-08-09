package com.nova.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nova.core.ai.ActiveAiProvider
import com.nova.core.ai.AiProviderResolver
import com.nova.core.database.export.TaskArchiveRepository
import com.nova.core.database.repository.TagRepository
import com.nova.core.database.repository.TaskListRepository
import com.nova.core.database.repository.TaskRepository
import com.nova.core.datastore.LaunchView
import com.nova.core.datastore.UserPreferences
import com.nova.core.datastore.UserPreferencesRepository
import com.nova.core.model.AiProviderId
import com.nova.core.model.ReminderStyle
import com.nova.core.model.TaskList
import com.nova.core.reminders.ReminderScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val activeAiProvider: ActiveAiProvider? = null,
    val lists: List<TaskList> = emptyList(),
)

/** One-shot UI effects — snackbars and the export payload handed to the share sheet. */
sealed interface SettingsEffect {
    data class Message(val text: String) : SettingsEffect
    data class ExportReady(val json: String) : SettingsEffect
}

sealed interface SettingsAction {
    data class SetAiMasterEnabled(val enabled: Boolean) : SettingsAction
    data class SetAiProvider(val provider: AiProviderId) : SettingsAction
    data object ExplainDisabledProvider : SettingsAction

    data class SetDefaultReminderStyle(val style: ReminderStyle) : SettingsAction
    data class SetSnoozeMinutes(val minutes: Int) : SettingsAction
    data class SetAlarmVolume(val volume: Float) : SettingsAction
    data class SetAlarmVibrate(val enabled: Boolean) : SettingsAction
    data class SetAlarmTone(val uri: String?) : SettingsAction
    data object RescheduleAll : SettingsAction

    data class SetAccentPalette(val id: String) : SettingsAction
    data class SetReduceMotion(val enabled: Boolean) : SettingsAction
    data class SetCompactDensity(val enabled: Boolean) : SettingsAction
    data class SetDynamicColor(val enabled: Boolean) : SettingsAction

    data class SetDefaultList(val listId: Long?) : SettingsAction
    data class SetKeepCompletedVisible(val enabled: Boolean) : SettingsAction
    data class SetWeekStart(val isoDayNumber: Int) : SettingsAction
    data class SetLaunchView(val view: LaunchView) : SettingsAction

    data object Export : SettingsAction
    data class Import(val json: String) : SettingsAction
    data object ClearCompleted : SettingsAction
    data object DeleteEverything : SettingsAction
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesRepository: UserPreferencesRepository,
    private val aiProviderResolver: AiProviderResolver,
    private val archiveRepository: TaskArchiveRepository,
    private val taskRepository: TaskRepository,
    private val taskListRepository: TaskListRepository,
    private val tagRepository: TagRepository,
    private val reminderScheduler: ReminderScheduler,
) : ViewModel() {

    private val effectChannel = Channel<SettingsEffect>(Channel.BUFFERED)
    val effects: Flow<SettingsEffect> = effectChannel.receiveAsFlow()

    val uiState: StateFlow<SettingsUiState> = combine(
        preferencesRepository.preferences,
        aiProviderResolver.activeProvider,
        taskListRepository.observeLists(),
    ) { prefs, active, lists ->
        SettingsUiState(preferences = prefs, activeAiProvider = active, lists = lists)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun onAction(action: SettingsAction) {
        viewModelScope.launch {
            when (action) {
                is SettingsAction.SetAiMasterEnabled -> preferencesRepository.setAiMasterEnabled(action.enabled)
                is SettingsAction.SetAiProvider -> {
                    preferencesRepository.setAiPreferredProvider(action.provider)
                    // §6.2 rule 3 — selecting on-device kicks off the one-time download.
                    if (action.provider == AiProviderId.ON_DEVICE) aiProviderResolver.requestOnDeviceDownload()
                }
                // §8.1 — "Tapping a disabled option surfaces the explanation … It must not be
                // silently inert."
                SettingsAction.ExplainDisabledProvider -> effectChannel.send(
                    SettingsEffect.Message(
                        "On-device AI isn't supported on this device, so Nova is using the cloud model instead.",
                    ),
                )

                is SettingsAction.SetDefaultReminderStyle -> preferencesRepository.setDefaultReminderStyle(action.style)
                is SettingsAction.SetSnoozeMinutes -> preferencesRepository.setDefaultSnoozeMinutes(action.minutes)
                is SettingsAction.SetAlarmVolume -> preferencesRepository.setAlarmVolume(action.volume)
                is SettingsAction.SetAlarmVibrate -> preferencesRepository.setAlarmVibrate(action.enabled)
                is SettingsAction.SetAlarmTone -> preferencesRepository.setAlarmToneUri(action.uri)
                SettingsAction.RescheduleAll -> {
                    reminderScheduler.rescheduleAll()
                    effectChannel.send(SettingsEffect.Message("Reminders re-armed."))
                }

                is SettingsAction.SetAccentPalette -> preferencesRepository.setAccentPaletteId(action.id)
                is SettingsAction.SetReduceMotion -> preferencesRepository.setReduceMotion(action.enabled)
                is SettingsAction.SetCompactDensity -> preferencesRepository.setCompactDensity(action.enabled)
                is SettingsAction.SetDynamicColor -> preferencesRepository.setDynamicColorEnabled(action.enabled)

                is SettingsAction.SetDefaultList -> preferencesRepository.setDefaultListId(action.listId)
                is SettingsAction.SetKeepCompletedVisible ->
                    preferencesRepository.setKeepCompletedVisible(action.enabled)
                is SettingsAction.SetWeekStart -> preferencesRepository.setWeekStartIsoDayNumber(action.isoDayNumber)
                is SettingsAction.SetLaunchView -> preferencesRepository.setDefaultLaunchView(action.view)

                SettingsAction.Export -> effectChannel.send(SettingsEffect.ExportReady(archiveRepository.export()))
                is SettingsAction.Import -> {
                    archiveRepository.import(action.json)
                        .onSuccess {
                            reminderScheduler.rescheduleAll()
                            effectChannel.send(SettingsEffect.Message("Imported $it tasks."))
                        }
                        .onFailure {
                            effectChannel.send(SettingsEffect.Message("That file isn't a Nova export."))
                        }
                }
                SettingsAction.ClearCompleted -> {
                    taskRepository.clearCompleted()
                    effectChannel.send(SettingsEffect.Message("Completed tasks removed."))
                }
                SettingsAction.DeleteEverything -> {
                    taskListRepository.deleteAllExceptInbox()
                    tagRepository.deleteAll()
                    reminderScheduler.rescheduleAll()
                    effectChannel.send(SettingsEffect.Message("Everything deleted."))
                }
            }
        }
    }
}
