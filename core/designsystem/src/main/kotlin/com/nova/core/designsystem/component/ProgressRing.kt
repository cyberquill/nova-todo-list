package com.nova.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nova.core.designsystem.theme.LocalAccentPalette
import com.nova.core.designsystem.theme.LocalReduceMotion
import com.nova.core.designsystem.theme.NovaMotion
import com.nova.core.designsystem.theme.Outline
import kotlin.math.roundToInt

/**
 * Gradient progress ring used by the Today hero and every list card (§10 rows 1-2).
 * Animates on a spring; the caller owns the accessible label, so the ring itself is
 * cleared from the semantics tree to avoid double announcements (§11).
 */
@Composable
fun ProgressRing(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    strokeWidth: Dp = 6.dp,
    gradient: Brush? = null,
    trackColor: Color = Outline,
    showLabel: Boolean = true,
) {
    val reduceMotion = LocalReduceMotion.current
    val palette = LocalAccentPalette.current
    val target = progress.coerceIn(0f, 1f)
    val animated by animateFloatAsState(
        targetValue = target,
        animationSpec = NovaMotion.smooth(reduceMotion),
        label = "progress-ring",
    )
    val brush = gradient ?: Brush.sweepGradient(
        listOf(palette.primaryStart, palette.secondary, palette.primaryEnd, palette.primaryStart),
    )

    Box(
        modifier = modifier
            .size(size)
            .clearAndSetSemantics { }
            .drawBehind {
                val stroke = strokeWidth.toPx()
                val inset = stroke / 2f
                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                    size = androidx.compose.ui.geometry.Size(
                        this.size.width - stroke,
                        this.size.height - stroke,
                    ),
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
                if (animated > 0f) {
                    drawArc(
                        brush = brush,
                        startAngle = -90f,
                        sweepAngle = 360f * animated,
                        useCenter = false,
                        topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                        size = androidx.compose.ui.geometry.Size(
                            this.size.width - stroke,
                            this.size.height - stroke,
                        ),
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (showLabel) {
            Text(
                text = "${(target * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
