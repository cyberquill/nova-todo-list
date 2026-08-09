package com.nova.core.designsystem.theme

import androidx.compose.ui.graphics.Color

// §9.1 — Foundation
val Canvas = Color(0xFF08080C)
val Surface = Color(0xFF111119)
val SurfaceElevated = Color(0xFF191922)
val SurfaceGlass = Color(0x0FFFFFFF) // white @ 6% over a blurred backdrop
val Outline = Color(0xFF2A2A38)
val TextPrimary = Color(0xFFF2F2F7)
val TextSecondary = Color(0xFF9A9AAE)

// §9.1 — Accent ramp ("Aurora" default palette)
val AccentPrimaryStart = Color(0xFF7C4DFF)
val AccentPrimaryEnd = Color(0xFFB388FF)
val AccentSecondary = Color(0xFF00E5FF)
val AccentTertiary = Color(0xFFFF2D95)
val AccentSuccess = Color(0xFF00E58B)

// §9.1 — Semantic colour
val PriorityLow = Color(0xFF22D3EE)
val PriorityMedium = Color(0xFFFBBF24)
val PriorityHigh = Color(0xFFFF3D71)

/** Effort XS → XL, cool (small) to violet (large). */
val EffortRamp = listOf(
    Color(0xFF00E5FF),
    Color(0xFF4DB8FF),
    Color(0xFF7C8CFF),
    Color(0xFFAA66FF),
    Color(0xFF7C4DFF),
)

val Overdue = Color(0xFFFF3D71)
val DueToday = Color(0xFFFFC400)

/** Alternate accent palettes offered in Settings (§9.1). */
enum class AccentPalette(
    val id: String,
    val displayName: String,
    val primaryStart: Color,
    val primaryEnd: Color,
    val secondary: Color,
    val tertiary: Color,
) {
    AURORA("aurora", "Aurora", AccentPrimaryStart, AccentPrimaryEnd, AccentSecondary, AccentTertiary),
    EMBER("ember", "Ember", Color(0xFFFF7A45), Color(0xFFFFC069), Color(0xFFFF2D95), Color(0xFFFFC400)),
    KELP("kelp", "Kelp", Color(0xFF00B8A9), Color(0xFF00E58B), Color(0xFF22D3EE), Color(0xFF7C4DFF));

    companion object {
        fun fromId(id: String): AccentPalette = entries.firstOrNull { it.id == id } ?: AURORA
    }
}

/** Palette offered when creating a list (§2.1) — each list carries its own accent (§9.1). */
val ListAccentSwatches: List<Color> = listOf(
    AccentPrimaryStart,
    AccentSecondary,
    AccentTertiary,
    AccentSuccess,
    Color(0xFFFF7A45),
    Color(0xFFFBBF24),
    Color(0xFF22D3EE),
    Color(0xFFB388FF),
)
