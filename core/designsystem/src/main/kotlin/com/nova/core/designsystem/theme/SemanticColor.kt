package com.nova.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import com.nova.core.model.Effort
import com.nova.core.model.Priority

fun priorityColor(priority: Priority): Color = when (priority) {
    Priority.LOW -> PriorityLow
    Priority.MEDIUM -> PriorityMedium
    Priority.HIGH -> PriorityHigh
}

fun effortColor(effort: Effort): Color = EffortRamp[effort.ordinal]
