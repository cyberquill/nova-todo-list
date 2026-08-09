package com.nova.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.nova.core.designsystem.theme.AccentSuccess
import com.nova.core.designsystem.theme.Contrast
import com.nova.core.designsystem.theme.LocalReduceMotion
import com.nova.core.designsystem.theme.Outline
import kotlin.math.cos
import kotlin.math.sin

/**
 * §9.2 — "Completion is a *moment*: strike-through + colour drain + a brief particle or ripple
 * burst in the list's accent, with haptic confirmation."
 *
 * The burst is 12 particles thrown outward on a single [Animatable], plus an expanding ring.
 * Reduce-motion degrades it to a plain cross-fade with no burst at all (§9.2, §11).
 * The 48dp touch target is met by the outer box, not the 24dp visual (§11).
 */
@Composable
fun CompletionToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = AccentSuccess,
    contentDescriptionText: String = "Mark complete",
) {
    val reduceMotion = LocalReduceMotion.current
    val haptics = LocalHapticFeedback.current
    val burst = remember { Animatable(if (checked) 1f else 0f) }

    LaunchedEffect(checked) {
        if (checked) {
            burst.snapTo(0f)
            burst.animateTo(1f, tween(if (reduceMotion) 150 else 620))
        } else {
            burst.snapTo(0f)
        }
    }

    Box(
        modifier = modifier
            .size(48.dp)
            .toggleable(
                value = checked,
                role = Role.Checkbox,
                onValueChange = {
                    if (it) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    onCheckedChange(it)
                },
            )
            .semantics { contentDescription = contentDescriptionText },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .drawBehind {
                    val p = burst.value
                    if (!checked || reduceMotion || p <= 0f || p >= 1f) return@drawBehind

                    // Expanding ring.
                    val ringRadius = size.minDimension * (0.5f + p * 1.1f)
                    drawCircle(
                        color = accent.copy(alpha = (1f - p) * 0.5f),
                        radius = ringRadius,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx() * (1f - p)),
                    )

                    // Particles.
                    val center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f)
                    repeat(12) { i ->
                        val angle = (i / 12f) * 2f * Math.PI.toFloat()
                        val distance = size.minDimension * (0.45f + p * 1.0f)
                        drawCircle(
                            color = accent.copy(alpha = (1f - p) * 0.9f),
                            radius = 2.dp.toPx() * (1f - p),
                            center = androidx.compose.ui.geometry.Offset(
                                center.x + cos(angle) * distance,
                                center.y + sin(angle) * distance,
                            ),
                        )
                    }
                }
                .scale(if (checked && !reduceMotion) 1f + 0.18f * (1f - burst.value) else 1f)
                .clip(CircleShape)
                .background(if (checked) accent else Color.Transparent)
                .border(2.dp, if (checked) accent else Outline, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    // The accent is user-chosen per list, so the tick has to be measured, not assumed.
                    tint = Contrast.onColor(accent),
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}
