package com.nova.feature.tasks.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.nova.core.designsystem.theme.Overdue
import com.nova.core.designsystem.theme.TextSecondary
import com.nova.core.reminders.ReminderPermissionState
import com.nova.core.reminders.ReminderPermissions

/**
 * Re-reads the reminder permission state every time the screen resumes, which is the only way
 * to notice the user granting something in system Settings and coming back.
 */
@Composable
fun rememberReminderPermissionState(): ReminderPermissionState {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var state by remember { mutableStateOf(ReminderPermissions.currentState(context)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                state = ReminderPermissions.currentState(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return state
}

/**
 * §5.3 — "Design a dedicated 'Reminders need permission' state, surfaced as a persistent banner
 * on the home screen … not a one-shot dialog that users dismiss and forget."
 *
 * Deliberately **not** dismissible: users silently losing alarms is the worst failure mode this
 * app has, so the banner stays until the underlying permission is actually fixed.
 */
@Composable
fun ReminderPermissionBanner(
    state: ReminderPermissionState,
    onFix: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val headline = state.headline ?: return
    val body = state.headlineBody.orEmpty()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(Overdue.copy(alpha = 0.12f))
            .border(1.dp, Overdue.copy(alpha = 0.4f), MaterialTheme.shapes.medium)
            .clickable(onClick = onFix)
            .padding(14.dp)
            .semantics { contentDescription = "$headline. $body Double tap to fix in settings." },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(Overdue.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.NotificationsOff,
                contentDescription = null,
                tint = Overdue,
                modifier = Modifier.size(20.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(headline, style = MaterialTheme.typography.titleSmall, color = Overdue)
            Text(body, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            if (state.blockingIssueCount > 1) {
                Text(
                    text = "${state.blockingIssueCount} reminder settings need attention",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        Text("Fix", style = MaterialTheme.typography.labelLarge, color = Overdue)
    }
}
