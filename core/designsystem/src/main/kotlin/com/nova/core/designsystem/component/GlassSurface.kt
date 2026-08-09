package com.nova.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.nova.core.designsystem.theme.Outline
import com.nova.core.designsystem.theme.SurfaceGlass

/**
 * §9.2 — the glass/blur treatment used on the bottom bar, composer sheet and filter bar.
 *
 * `Modifier.blur` cannot sample what is *behind* a composable on Android, so a real backdrop
 * blur would require a `RenderEffect`-backed hierarchy. Instead this reproduces the intended
 * look the way the platform actually supports it: a translucent white film over a darkened
 * base plus a hairline top highlight, which reads as frosted glass over the near-black canvas.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = androidx.compose.material3.MaterialTheme.shapes.large,
    tint: Color = Color.Unspecified,
    content: @Composable BoxScope.() -> Unit,
) {
    val base = if (tint.isSpecified()) tint.copy(alpha = 0.14f) else Color(0xCC13131C)
    Box(
        modifier = modifier
            .clip(shape)
            .background(base)
            .background(
                Brush.verticalGradient(
                    listOf(SurfaceGlass, Color.Transparent, SurfaceGlass.copy(alpha = 0.03f)),
                ),
            )
            .border(1.dp, Outline.copy(alpha = 0.7f), shape),
        content = content,
    )
}

private fun Color.isSpecified() = this != Color.Unspecified
