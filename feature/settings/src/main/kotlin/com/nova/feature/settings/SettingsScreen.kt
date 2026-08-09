package com.nova.feature.settings

import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BatteryAlert
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.nova.core.designsystem.component.AuroraBackground
import com.nova.core.designsystem.component.NovaFilterChip
import com.nova.core.designsystem.theme.AccentPalette
import com.nova.core.designsystem.theme.AccentSuccess
import com.nova.core.designsystem.theme.Outline
import com.nova.core.designsystem.theme.Overdue
import com.nova.core.designsystem.theme.TextSecondary
import com.nova.core.designsystem.theme.brush
import com.nova.core.datastore.LaunchView
import com.nova.core.model.AiAvailability
import com.nova.core.model.AiProviderId
import com.nova.core.model.ReminderStyle
import com.nova.core.reminders.ReminderPermissionState
import com.nova.core.reminders.ReminderPermissions
import kotlinx.coroutines.flow.collectLatest

/** Screen #8 (§8) — AI section first, per spec. */
@Composable
fun SettingsRoute(
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }.getOrNull()?.let { viewModel.onAction(SettingsAction.Import(it)) }
    }

    LaunchedEffect(Unit) {
        viewModel.effects.collectLatest { effect ->
            when (effect) {
                is SettingsEffect.Message -> snackbarHostState.showSnackbar(effect.text)
                is SettingsEffect.ExportReady -> {
                    // Handed to the system share sheet rather than written to disk, which keeps
                    // Nova out of the storage-permission business entirely.
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "application/json"
                        putExtra(Intent.EXTRA_TITLE, "nova-export.json")
                        putExtra(Intent.EXTRA_TEXT, effect.json)
                    }
                    runCatching { context.startActivity(Intent.createChooser(share, "Export Nova data")) }
                }
            }
        }
    }

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        SettingsScreen(
            uiState = uiState,
            onAction = viewModel::onAction,
            onPickImportFile = { importLauncher.launch("application/json") },
            modifier = Modifier.padding(padding),
        )
    }
}

@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onAction: (SettingsAction) -> Unit,
    onPickImportFile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var permissionState by remember { mutableStateOf(ReminderPermissions.currentState(context)) }
    var confirmDeleteAll by remember { mutableStateOf(false) }
    var confirmClearCompleted by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            AuroraBackground(modifier = Modifier.matchParentSize(), intensity = 0.6f)
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 20.dp, vertical = 20.dp),
            )
        }

        SmartDetailsSection(uiState, onAction)
        RemindersSection(uiState, permissionState, onAction, onRefreshPermissions = {
            permissionState = ReminderPermissions.currentState(context)
        })
        AppearanceSection(uiState, onAction)
        TasksSection(uiState, onAction)
        DataSection(
            onExport = { onAction(SettingsAction.Export) },
            onImport = onPickImportFile,
            onClearCompleted = { confirmClearCompleted = true },
            onDeleteAll = { confirmDeleteAll = true },
        )
        Spacer(Modifier.heightIn(min = 120.dp))
    }

    if (confirmClearCompleted) {
        ConfirmDialog(
            title = "Clear completed tasks?",
            body = "Every task you've ticked off will be permanently removed.",
            confirmLabel = "Clear",
            onConfirm = {
                onAction(SettingsAction.ClearCompleted)
                confirmClearCompleted = false
            },
            onDismiss = { confirmClearCompleted = false },
        )
    }
    if (confirmDeleteAll) {
        ConfirmDialog(
            title = "Delete everything?",
            body = "All tasks, lists, tags and reminders are removed. Export first if you might want them back.",
            confirmLabel = "Delete everything",
            onConfirm = {
                onAction(SettingsAction.DeleteEverything)
                confirmDeleteAll = false
            },
            onDismiss = { confirmDeleteAll = false },
        )
    }
}

// ---------------------------------------------------------------------------------------------
// §8.1 — Smart details
// ---------------------------------------------------------------------------------------------

@Composable
private fun SmartDetailsSection(uiState: SettingsUiState, onAction: (SettingsAction) -> Unit) {
    val active = uiState.activeAiProvider
    val onDeviceSelectable = active?.isOnDeviceSelectable ?: false
    val preferred = uiState.preferences.aiPreferredProvider

    SettingsCard(title = "Smart details") {
        SwitchRow(
            title = "Fill task details automatically",
            subtitle = "Nova reads your task title and suggests a due date, priority, effort and tags.",
            checked = uiState.preferences.aiMasterEnabled,
            onCheckedChange = { onAction(SettingsAction.SetAiMasterEnabled(it)) },
        )

        AnimatedVisibility(visible = uiState.preferences.aiMasterEnabled) {
            Column {
                Text(
                    text = "Provider",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .border(1.dp, Outline, MaterialTheme.shapes.medium),
                ) {
                    SegmentedOption(
                        label = "On this device",
                        selected = preferred == AiProviderId.ON_DEVICE,
                        enabled = onDeviceSelectable,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (onDeviceSelectable) {
                                onAction(SettingsAction.SetAiProvider(AiProviderId.ON_DEVICE))
                            } else {
                                onAction(SettingsAction.ExplainDisabledProvider)
                            }
                        },
                    )
                    SegmentedOption(
                        label = "Cloud",
                        selected = preferred == AiProviderId.CLOUD,
                        enabled = true,
                        modifier = Modifier.weight(1f),
                        onClick = { onAction(SettingsAction.SetAiProvider(AiProviderId.CLOUD)) },
                    )
                }

                active?.let { provider ->
                    Row(
                        modifier = Modifier.padding(top = 14.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp).padding(top = 2.dp),
                        )
                        Column {
                            Text(
                                text = "Active: ${provider.providerId.displayName()}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                            Text(
                                text = provider.statusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                            if (provider.onDeviceAvailability == AiAvailability.DOWNLOADING) {
                                val percent = ((provider.onDeviceDownloadProgress ?: 0f) * 100).toInt()
                                Text(
                                    text = "Preparing on-device model — $percent%",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun AiProviderId?.displayName(): String = when (this) {
    AiProviderId.ON_DEVICE -> "On this device · Gemini Nano"
    AiProviderId.CLOUD -> "Cloud · Gemini Flash-Lite"
    null -> "None"
}

@Composable
private fun SegmentedOption(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = com.nova.core.designsystem.theme.LocalAccentPalette.current
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .background(if (selected) palette.primaryStart.copy(alpha = 0.24f) else Color.Transparent)
            // A disabled option is still clickable — tapping it explains why (§8.1).
            .clickable(onClick = onClick)
            .alpha(if (enabled) 1f else 0.45f)
            .semantics {
                contentDescription = buildString {
                    append(label)
                    append(if (selected) ", selected" else ", not selected")
                    if (!enabled) append(", unavailable on this device")
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) palette.primaryStart else TextSecondary,
            modifier = Modifier.padding(vertical = 12.dp),
        )
    }
}

// ---------------------------------------------------------------------------------------------
// §8.2 — Reminders
// ---------------------------------------------------------------------------------------------

@Composable
private fun RemindersSection(
    uiState: SettingsUiState,
    permissionState: ReminderPermissionState,
    onAction: (SettingsAction) -> Unit,
    onRefreshPermissions: () -> Unit,
) {
    val context = LocalContext.current

    SettingsCard(title = "Reminders") {
        PermissionRow(
            label = "Notifications",
            granted = permissionState.notificationsGranted,
            fixLabel = "Allow",
            onFix = {
                runCatching { context.startActivity(ReminderPermissions.notificationSettingsIntent(context)) }
                onRefreshPermissions()
            },
        )
        PermissionRow(
            label = "Exact alarms",
            granted = permissionState.exactAlarmsAllowed,
            fixLabel = "Allow",
            onFix = {
                runCatching { context.startActivity(ReminderPermissions.exactAlarmSettingsIntent(context)) }
                onRefreshPermissions()
            },
        )
        PermissionRow(
            label = "Full-screen alarms",
            granted = permissionState.fullScreenIntentAllowed,
            fixLabel = "Allow",
            onFix = {
                runCatching { context.startActivity(ReminderPermissions.fullScreenIntentSettingsIntent(context)) }
                onRefreshPermissions()
            },
        )
        // §5.4 — offered from Settings only, never on first launch.
        PermissionRow(
            label = "Ignore battery optimisation",
            granted = permissionState.batteryOptimizationExempt,
            fixLabel = "Open",
            icon = Icons.Outlined.BatteryAlert,
            optional = true,
            onFix = {
                runCatching { context.startActivity(ReminderPermissions.batteryOptimizationSettingsIntent()) }
                onRefreshPermissions()
            },
        )

        SubHeading("Default reminder style")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ReminderStyle.entries.forEach { style ->
                NovaFilterChip(
                    label = if (style == ReminderStyle.ALARM) "Alarm" else "Notification",
                    selected = uiState.preferences.defaultReminderStyle == style,
                    onClick = { onAction(SettingsAction.SetDefaultReminderStyle(style)) },
                )
            }
        }

        SubHeading("Snooze length")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(5, 10, 15, 30, 60).forEach { minutes ->
                NovaFilterChip(
                    label = "${minutes}m",
                    selected = uiState.preferences.defaultSnoozeMinutes == minutes,
                    onClick = { onAction(SettingsAction.SetSnoozeMinutes(minutes)) },
                )
            }
        }

        SubHeading("Alarm tone")
        val tonePicker = rememberLauncherForActivityResult(
            ActivityResultContracts.StartActivityForResult(),
        ) { result ->
            if (result.resultCode == android.app.Activity.RESULT_OK) {
                val uri = result.data
                    ?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
                onAction(SettingsAction.SetAlarmTone(uri?.toString()))
            }
        }
        val currentTone = uiState.preferences.alarmToneUri
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = currentTone?.let { toneTitle(context, it) } ?: "System default alarm",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = {
                    val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Nova alarm tone")
                        .putExtra(
                            RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,
                            currentTone?.let(Uri::parse),
                        )
                    runCatching { tonePicker.launch(intent) }
                },
            ) { Text("Change") }
            if (currentTone != null) {
                TextButton(onClick = { onAction(SettingsAction.SetAlarmTone(null)) }) { Text("Reset") }
            }
        }

        SubHeading("Alarm volume")
        Slider(
            value = uiState.preferences.alarmVolume,
            onValueChange = { onAction(SettingsAction.SetAlarmVolume(it)) },
            modifier = Modifier.semantics {
                contentDescription = "Alarm volume, ${(uiState.preferences.alarmVolume * 100).toInt()} percent"
            },
        )

        SwitchRow(
            title = "Vibrate on alarm",
            subtitle = null,
            checked = uiState.preferences.alarmVibrate,
            onCheckedChange = { onAction(SettingsAction.SetAlarmVibrate(it)) },
        )

        TextButton(onClick = { onAction(SettingsAction.RescheduleAll) }) {
            Text("Re-arm all reminders")
        }
    }
}

/** Best-effort human name for a tone URI; falls back to the raw value if it can't be read. */
private fun toneTitle(context: android.content.Context, uri: String): String =
    runCatching { RingtoneManager.getRingtone(context, Uri.parse(uri)).getTitle(context) }
        .getOrNull() ?: "Custom tone"

@Composable
private fun PermissionRow(
    label: String,
    granted: Boolean,
    fixLabel: String,
    onFix: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    optional: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .semantics {
                contentDescription = "$label, ${if (granted) "allowed" else "not allowed"}"
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon ?: if (granted) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
            contentDescription = null,
            tint = when {
                granted -> AccentSuccess
                optional -> TextSecondary
                else -> Overdue
            },
            modifier = Modifier.size(18.dp),
        )
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        if (!granted) {
            TextButton(onClick = onFix) { Text(fixLabel) }
        } else {
            Text("On", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// §8.2 — Appearance / Tasks / Data
// ---------------------------------------------------------------------------------------------

@Composable
private fun AppearanceSection(uiState: SettingsUiState, onAction: (SettingsAction) -> Unit) {
    SettingsCard(title = "Appearance") {
        SubHeading("Accent palette")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AccentPalette.entries.forEach { palette ->
                val selected = uiState.preferences.accentPaletteId == palette.id
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.medium)
                        .clickable { onAction(SettingsAction.SetAccentPalette(palette.id)) }
                        .padding(8.dp)
                        .semantics {
                            contentDescription = "${palette.displayName} palette${if (selected) ", selected" else ""}"
                        },
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(palette.brush)
                            .border(
                                width = if (selected) 3.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.onSurface else Outline,
                                shape = CircleShape,
                            ),
                    )
                    Text(
                        text = palette.displayName,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) MaterialTheme.colorScheme.onSurface else TextSecondary,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }

        SwitchRow(
            title = "Reduce motion",
            subtitle = "Swaps springs and the aurora animation for quiet cross-fades.",
            checked = uiState.preferences.reduceMotion,
            onCheckedChange = { onAction(SettingsAction.SetReduceMotion(it)) },
        )
        SwitchRow(
            title = "Compact density",
            subtitle = "Tightens vertical spacing in lists.",
            checked = uiState.preferences.compactDensity,
            onCheckedChange = { onAction(SettingsAction.SetCompactDensity(it)) },
        )
        SwitchRow(
            title = "Use system colours",
            subtitle = "Material You tinting. Off by default so Nova keeps its own palette.",
            checked = uiState.preferences.dynamicColorEnabled,
            onCheckedChange = { onAction(SettingsAction.SetDynamicColor(it)) },
        )
    }
}

@Composable
private fun TasksSection(uiState: SettingsUiState, onAction: (SettingsAction) -> Unit) {
    SettingsCard(title = "Tasks") {
        SubHeading("Default list for new tasks")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            uiState.lists.forEach { list ->
                NovaFilterChip(
                    label = list.name,
                    selected = uiState.preferences.defaultListId == list.id,
                    accent = Color(list.accentColor),
                    onClick = { onAction(SettingsAction.SetDefaultList(list.id)) },
                )
            }
        }

        SwitchRow(
            title = "Keep completed tasks visible",
            subtitle = null,
            checked = uiState.preferences.keepCompletedVisible,
            onCheckedChange = { onAction(SettingsAction.SetKeepCompletedVisible(it)) },
        )

        SubHeading("Week starts on")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1 to "Monday", 7 to "Sunday", 6 to "Saturday").forEach { (iso, label) ->
                NovaFilterChip(
                    label = label,
                    selected = uiState.preferences.weekStartIsoDayNumber == iso,
                    onClick = { onAction(SettingsAction.SetWeekStart(iso)) },
                )
            }
        }

        SubHeading("Open Nova on")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LaunchView.entries.forEach { view ->
                NovaFilterChip(
                    label = view.name.lowercase().replaceFirstChar { it.uppercase() },
                    selected = uiState.preferences.defaultLaunchView == view,
                    onClick = { onAction(SettingsAction.SetLaunchView(view)) },
                )
            }
        }
    }
}

@Composable
private fun DataSection(
    onExport: () -> Unit,
    onImport: () -> Unit,
    onClearCompleted: () -> Unit,
    onDeleteAll: () -> Unit,
) {
    SettingsCard(title = "Data") {
        Text(
            text = "Everything lives on this device. Export writes a plain JSON archive you can keep anywhere.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onExport) { Text("Export JSON") }
            TextButton(onClick = onImport) { Text("Import JSON") }
        }
        TextButton(onClick = onClearCompleted) { Text("Clear completed tasks") }
        TextButton(onClick = onDeleteAll) {
            Text("Delete everything", color = Overdue)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Shared building blocks
// ---------------------------------------------------------------------------------------------

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, Outline, MaterialTheme.shapes.large)
            .padding(16.dp),
    ) {
        Text(text = title, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.heightIn(min = 8.dp))
        content()
    }
}

@Composable
private fun SubHeading(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = TextSecondary,
        modifier = Modifier.padding(top = 18.dp, bottom = 8.dp),
    )
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ConfirmDialog(
    title: String,
    body: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirmLabel) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
