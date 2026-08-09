package com.nova.app

import android.app.KeyguardManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nova.core.database.repository.TaskRepository
import com.nova.core.datastore.UserPreferencesRepository
import com.nova.core.designsystem.component.AuroraBackground
import com.nova.core.designsystem.component.GradientButton
import com.nova.core.designsystem.format.TaskFormat
import com.nova.core.designsystem.theme.Canvas
import com.nova.core.designsystem.theme.NovaTheme
import com.nova.core.designsystem.theme.Outline
import com.nova.core.designsystem.theme.TextSecondary
import com.nova.core.reminders.AlarmForegroundService
import com.nova.core.reminders.ReminderActionReceiver
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class AlarmRingUiState(
    val title: String = "Reminder",
    val notes: String? = null,
    val dueLabel: String? = null,
    val snoozeMinutes: Int = 10,
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@HiltViewModel
class AlarmRingViewModel @Inject constructor(
    taskRepository: TaskRepository,
    preferencesRepository: UserPreferencesRepository,
) : ViewModel() {

    private val taskId = MutableStateFlow<Long?>(null)

    val uiState: StateFlow<AlarmRingUiState> = combine(
        taskId.flatMapLatest { id -> if (id == null) flowOf(null) else taskRepository.observeTask(id) },
        preferencesRepository.preferences.map { it.defaultSnoozeMinutes },
    ) { task, snoozeMinutes ->
        AlarmRingUiState(
            title = task?.title ?: "Reminder",
            notes = task?.notes,
            dueLabel = task?.dueAt?.let { TaskFormat.dueLabel(it, task.dueHasTime) },
            snoozeMinutes = snoozeMinutes,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AlarmRingUiState())

    fun load(id: Long) {
        taskId.value = id
    }
}

/**
 * Screen #9 — full-screen, over the lockscreen: task title with huge Snooze / Dismiss /
 * Complete targets (§10 row 9).
 *
 * Every action is routed through [ReminderActionReceiver] so the alarm screen and the
 * notification actions share one code path — snoozing from either place behaves identically
 * and neither disturbs the recurrence series.
 */
@AndroidEntryPoint
class AlarmRingActivity : ComponentActivity() {

    private val viewModel: AlarmRingViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showOverLockscreen()

        val reminderId = intent.getLongExtra(EXTRA_REMINDER_ID, -1L)
        val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
        if (taskId >= 0) viewModel.load(taskId)

        setContent {
            NovaTheme {
                val uiState by viewModel.uiState.collectAsState()
                AlarmRingScreen(
                    uiState = uiState,
                    onSnooze = { finishWith(ReminderActionReceiver.ACTION_SNOOZE, reminderId, taskId) },
                    onComplete = { finishWith(ReminderActionReceiver.ACTION_COMPLETE, reminderId, taskId) },
                    onDismiss = { dismiss() },
                )
            }
        }
    }

    private fun showOverLockscreen() {
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        getSystemService(KeyguardManager::class.java)?.requestDismissKeyguard(this, null)
    }

    private fun finishWith(action: String, reminderId: Long, taskId: Long) {
        if (reminderId >= 0 && taskId >= 0) {
            ReminderActionReceiver.send(this, action, reminderId, taskId)
        }
        dismiss()
    }

    private fun dismiss() {
        AlarmForegroundService.stop(this)
        finish()
    }

    companion object {
        const val EXTRA_REMINDER_ID = "extra_reminder_id"
        const val EXTRA_TASK_ID = "extra_task_id"
    }
}

@Composable
private fun AlarmRingScreen(
    uiState: AlarmRingUiState,
    onSnooze: () -> Unit,
    onComplete: () -> Unit,
    onDismiss: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize().background(Canvas)) {
        AuroraBackground(modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 28.dp, vertical = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(1f))

            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.Alarm,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp),
                )
            }

            Text(
                text = uiState.title,
                style = MaterialTheme.typography.displaySmall,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(top = 28.dp)
                    .semantics { contentDescription = "Alarm for ${uiState.title}" },
            )
            uiState.dueLabel?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            uiState.notes?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 16.dp),
                )
            }

            Spacer(Modifier.weight(1f))

            // Deliberately oversized: this screen is used half-awake, in the dark.
            GradientButton(
                text = "Complete",
                onClick = onComplete,
                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
            )
            Spacer(Modifier.padding(top = 12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SecondaryAlarmButton(
                    text = "Snooze ${uiState.snoozeMinutes}m",
                    onClick = onSnooze,
                    modifier = Modifier.weight(1f),
                )
                SecondaryAlarmButton(
                    text = "Dismiss",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun SecondaryAlarmButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .heightIn(min = 64.dp)
            .clip(MaterialTheme.shapes.extraLarge)
            .background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, Outline, MaterialTheme.shapes.extraLarge)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, style = MaterialTheme.typography.titleMedium)
    }
}
