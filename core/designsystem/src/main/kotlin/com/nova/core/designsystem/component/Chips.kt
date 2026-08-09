package com.nova.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.nova.core.designsystem.theme.LocalAccentPalette
import com.nova.core.designsystem.theme.LocalReduceMotion
import com.nova.core.designsystem.theme.NovaMotion
import com.nova.core.designsystem.theme.Outline
import com.nova.core.designsystem.theme.PillShape
import com.nova.core.designsystem.theme.TextSecondary

/** The "✦" provenance marker from §10.1. */
const val AI_MARKER = "✦"

/**
 * The composer's property chip (§10.1).
 *
 * - Tap edits the field, long-press clears it — both lock the field per §7.3.
 * - `isAiSuggested` renders the ✦ marker and a brief accent glow on arrival (§7.2 "Applied").
 * - Unset properties render as ghost chips (outlined, dimmed).
 * - Accessible name follows §11: "High priority, suggested by AI, double tap to change".
 */
@Composable
fun PropertyChip(
    label: String,
    isAiSuggested: Boolean,
    isGhost: Boolean,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accent: Color = Color.Unspecified,
    /** Spoken instead of [label]; the AI/edit affordances are appended automatically. */
    semanticLabel: String = label,
    onClick: () -> Unit = {},
    onLongClick: (() -> Unit)? = null,
) {
    val reduceMotion = LocalReduceMotion.current
    val palette = LocalAccentPalette.current
    val haptics = LocalHapticFeedback.current

    // "Applied" state: chips animate in with a brief accent glow (§7.2).
    var glowing by remember { mutableStateOf(false) }
    LaunchedEffect(isAiSuggested, label) {
        if (isAiSuggested) {
            glowing = true
            kotlinx.coroutines.delay(900)
            glowing = false
        }
    }
    val glow by animateFloatAsState(
        targetValue = if (glowing && !reduceMotion) 1f else 0f,
        animationSpec = NovaMotion.smooth(reduceMotion),
        label = "chip-glow",
    )

    val resolvedAccent = if (accent != Color.Unspecified) accent else palette.secondary
    val container by animateColorAsState(
        targetValue = when {
            isGhost -> Color.Transparent
            isAiSuggested -> resolvedAccent.copy(alpha = 0.16f)
            else -> MaterialTheme.colorScheme.surfaceVariant
        },
        animationSpec = NovaMotion.quick(reduceMotion),
        label = "chip-container",
    )
    val borderColor = when {
        isGhost -> Outline
        else -> resolvedAccent.copy(alpha = 0.30f + 0.55f * glow)
    }
    val contentColor = when {
        isGhost -> TextSecondary
        isAiSuggested -> resolvedAccent
        else -> MaterialTheme.colorScheme.onSurface
    }

    val description = buildString {
        append(semanticLabel)
        if (isGhost) append(", not set")
        if (isAiSuggested) append(", suggested by AI")
        append(", double tap to change")
        if (onLongClick != null && !isGhost) append(", long press to clear")
    }

    Row(
        modifier = modifier
            // §11 — every interactive target is at least 48dp in its primary axis.
            .defaultMinSize(minHeight = 48.dp)
            .clip(PillShape)
            .background(container)
            .border(1.dp, borderColor, PillShape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick?.let {
                    {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        it()
                    }
                },
            )
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .semantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (isAiSuggested) {
            Text(text = AI_MARKER, color = resolvedAccent, style = MaterialTheme.typography.labelMedium)
        }
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(16.dp))
        }
        Text(text = label, color = contentColor, style = MaterialTheme.typography.labelLarge)
    }
}

/**
 * Filter-bar chip (§10.3): "active filters are filled with the accent, inactive are outlined."
 * Colour is never the only carrier of meaning — the label always says what the filter is, and
 * the accessible state says whether it is on.
 */
@Composable
fun NovaFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    accent: Color = Color.Unspecified,
    count: Int? = null,
) {
    val reduceMotion = LocalReduceMotion.current
    val palette = LocalAccentPalette.current
    val resolved = if (accent != Color.Unspecified) accent else palette.primaryStart

    val container by animateColorAsState(
        targetValue = if (selected) resolved.copy(alpha = 0.24f) else Color.Transparent,
        animationSpec = NovaMotion.quick(reduceMotion),
        label = "filter-chip-container",
    )
    val content = if (selected) resolved else TextSecondary

    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(PillShape)
            .background(container)
            .border(1.dp, if (selected) resolved else Outline, PillShape)
            .combinedClickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .semantics {
                contentDescription = "$label filter, ${if (selected) "on" else "off"}"
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, tint = content, modifier = Modifier.size(16.dp))
        }
        Text(text = label, color = content, style = MaterialTheme.typography.labelLarge)
        if (count != null && count > 0) {
            Text(text = count.toString(), color = content, style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** A small colour-coded dot that always sits next to a text label (§11: colour is never alone). */
@Composable
fun ColorDot(color: Color, modifier: Modifier = Modifier, size: androidx.compose.ui.unit.Dp = 8.dp) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(color),
    )
}

/**
 * §7.2 "Thinking" — a subtle animated shimmer over the property chip row.
 * Not a spinner, not a dialog. Frozen to a flat wash when reduce-motion is on.
 */
@Composable
fun Modifier.aiShimmer(active: Boolean): Modifier {
    val reduceMotion = LocalReduceMotion.current
    val palette = LocalAccentPalette.current
    if (!active) return this

    val transition = rememberInfiniteTransition(label = "ai-shimmer")
    val translate by transition.animateFloat(
        initialValue = -600f,
        targetValue = 1400f,
        animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart),
        label = "ai-shimmer-translate",
    )
    val brush = if (reduceMotion) {
        Brush.horizontalGradient(listOf(palette.secondary.copy(alpha = 0.10f), palette.secondary.copy(alpha = 0.10f)))
    } else {
        Brush.horizontalGradient(
            colors = listOf(Color.Transparent, palette.secondary.copy(alpha = 0.22f), Color.Transparent),
            startX = translate,
            endX = translate + 480f,
        )
    }
    return this.background(brush)
}

/** Dims content while an AI request is in flight, without ever blocking input (§7.2). */
@Composable
fun Modifier.thinkingAlpha(active: Boolean): Modifier {
    val alpha by animateFloatAsState(
        targetValue = if (active) 0.75f else 1f,
        animationSpec = NovaMotion.quick(LocalReduceMotion.current),
        label = "thinking-alpha",
    )
    return this.alpha(alpha)
}
