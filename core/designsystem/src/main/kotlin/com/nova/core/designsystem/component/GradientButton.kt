package com.nova.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.nova.core.designsystem.theme.LocalAccentPalette
import com.nova.core.designsystem.theme.Outline
import com.nova.core.designsystem.theme.PillShape
import com.nova.core.designsystem.theme.TextSecondary
import com.nova.core.designsystem.theme.brush
import com.nova.core.designsystem.theme.onPrimaryGradient

/**
 * The primary call to action: a pill filled with the accent gradient (§9.1 "primary actions,
 * active nav, FAB gradient"). Disabled state drops to a flat outline so the gradient always
 * means "this will do something".
 */
@Composable
fun GradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    val palette = LocalAccentPalette.current
    val background: Brush = if (enabled) {
        palette.brush
    } else {
        Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
    }

    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp, minWidth = 96.dp)
            .clip(PillShape)
            .background(background)
            .then(
                if (enabled) {
                    Modifier
                } else {
                    Modifier.background(Outline.copy(alpha = 0.35f))
                },
            )
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        val contentColor = if (enabled) palette.onPrimaryGradient else TextSecondary
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(18.dp))
        }
        Text(
            text = text,
            // Bold is load-bearing, not decorative: Aurora's gradient cannot carry normal-weight
            // text at 4.5:1, but bold 14sp is WCAG "large text" where the bar is 3:1 (see
            // Contrast.onGradient).
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = contentColor,
        )
    }
}
