package com.nova.core.designsystem.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.nova.core.designsystem.theme.LocalAccentPalette
import com.nova.core.designsystem.theme.LocalReduceMotion
import kotlin.math.cos
import kotlin.math.sin

/**
 * §9.2 — "Aurora mesh-gradient background on the home hero and empty states, animated slowly
 * and paused when reduce-motion is on."
 *
 * Implemented as three overlapping radial gradients whose centres orbit slowly. Drawn in a
 * [drawBehind] so it costs no extra layout pass, and hidden from TalkBack (§11): it is pure
 * decoration and carries no information.
 */
@Composable
fun AuroraBackground(
    modifier: Modifier = Modifier,
    intensity: Float = 1f,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val palette = LocalAccentPalette.current
    val reduceMotion = LocalReduceMotion.current

    // Paused on reduce-motion: a single static frame, still pretty, zero animation cost (§9.2).
    val animatedPhase by rememberInfiniteTransition(label = "aurora").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(28_000, easing = LinearEasing), RepeatMode.Restart),
        label = "aurora-phase",
    )
    val phase = if (reduceMotion) 0.35f else animatedPhase

    val blobs = listOf(
        palette.primaryStart to 0f,
        palette.secondary to 0.33f,
        palette.tertiary to 0.66f,
    )

    Box(
        modifier = modifier
            .clearAndSetSemantics { }
            .drawBehind {
                blobs.forEachIndexed { index, (color, offsetPhase) ->
                    val angle = ((phase + offsetPhase) * 2 * Math.PI).toFloat()
                    val cx = size.width * (0.5f + 0.34f * cos(angle + index))
                    val cy = size.height * (0.45f + 0.40f * sin(angle * 0.8f + index))
                    val radius = size.minDimension * (0.72f + 0.12f * sin(angle))
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(color.copy(alpha = 0.30f * intensity), Color.Transparent),
                            center = Offset(cx, cy),
                            radius = radius,
                        ),
                        radius = radius,
                        center = Offset(cx, cy),
                    )
                }
            },
        content = content,
    )
}

/** Convenience for full-bleed empty states. */
@Composable
fun AuroraScrim(modifier: Modifier = Modifier, intensity: Float = 0.6f) {
    AuroraBackground(modifier = modifier.fillMaxSize(), intensity = intensity)
}
