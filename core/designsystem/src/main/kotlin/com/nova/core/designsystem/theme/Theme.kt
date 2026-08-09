package com.nova.core.designsystem.theme

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val NovaDarkColorScheme = darkColorScheme(
    primary = AccentPrimaryStart,
    onPrimary = Contrast.onColor(AccentPrimaryStart),
    primaryContainer = AccentPrimaryStart.copy(alpha = 0.22f),
    onPrimaryContainer = TextPrimary,
    secondary = AccentSecondary,
    onSecondary = Contrast.onColor(AccentSecondary),
    secondaryContainer = AccentSecondary.copy(alpha = 0.18f),
    onSecondaryContainer = TextPrimary,
    tertiary = AccentTertiary,
    onTertiary = Contrast.onColor(AccentTertiary),
    background = Canvas,
    onBackground = TextPrimary,
    surface = Surface,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainer = SurfaceElevated,
    surfaceContainerHigh = SurfaceElevated,
    surfaceContainerLow = Surface,
    outline = Outline,
    outlineVariant = Outline,
    error = PriorityHigh,
    onError = Contrast.onColor(PriorityHigh),
    scrim = Color.Black,
)

/** Nova is dark-only in v1 (§9.1) — no light theme is offered. */
val LocalReduceMotion = staticCompositionLocalOf { false }

/** §8.2 Appearance — compact density shrinks vertical rhythm across list rows and sections. */
val LocalCompactDensity = staticCompositionLocalOf { false }

/** The live accent palette, so components can build gradients without threading params. */
val LocalAccentPalette = staticCompositionLocalOf { AccentPalette.AURORA }

/** §9.1 — the primary gradient used by the FAB, active nav and progress rings. */
val AccentPalette.brush: Brush
    get() = Brush.linearGradient(listOf(primaryStart, primaryEnd))

@Composable
fun NovaTheme(
    reduceMotion: Boolean = false,
    compactDensity: Boolean = false,
    accentPalette: AccentPalette = AccentPalette.AURORA,
    /** §9.1 — Material You is off by default so the brand palette survives; opt-in in Settings. */
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    // The system light/dark setting is deliberately ignored: v1 is dark-only (§9.1). Even the
    // dynamic scheme is taken from the *dark* variant for the same reason.
    val colorScheme = if (dynamicColor) {
        dynamicDarkColorScheme(LocalContext.current).withAccessibleOnColors().copy(
            background = Canvas,
            onBackground = TextPrimary,
            surface = Surface,
            onSurface = TextPrimary,
        )
    } else {
        NovaDarkColorScheme.forPalette(accentPalette)
    }

    CompositionLocalProvider(
        LocalReduceMotion provides reduceMotion,
        LocalCompactDensity provides compactDensity,
        LocalAccentPalette provides accentPalette,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NovaTypography,
            shapes = NovaShapes,
        ) {
            // Load-bearing: without a Surface (or an explicit LocalContentColor), Material3
            // falls back to Color.Black for every Text that doesn't set a colour, which is
            // invisible on Nova's near-black canvas. This is the app-wide guarantee that
            // "unstyled text" still means "readable text".
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = colorScheme.background,
                contentColor = colorScheme.onBackground,
                content = content,
            )
        }
    }
}

/** Applies the user's accent choice, recomputing each `on*` colour for contrast (§8.2, §11). */
private fun ColorScheme.forPalette(palette: AccentPalette): ColorScheme = copy(
    primary = palette.primaryStart,
    onPrimary = Contrast.onColor(palette.primaryStart),
    primaryContainer = palette.primaryStart.copy(alpha = 0.22f),
    secondary = palette.secondary,
    onSecondary = Contrast.onColor(palette.secondary),
    secondaryContainer = palette.secondary.copy(alpha = 0.18f),
    tertiary = palette.tertiary,
    onTertiary = Contrast.onColor(palette.tertiary),
)

/** Material You picks its own `on*` colours for a light-ish scheme; re-derive them for ours. */
private fun ColorScheme.withAccessibleOnColors(): ColorScheme = copy(
    onPrimary = Contrast.onColor(primary),
    onSecondary = Contrast.onColor(secondary),
    onTertiary = Contrast.onColor(tertiary),
    onError = Contrast.onColor(error),
)
