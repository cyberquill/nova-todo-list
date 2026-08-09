package com.nova.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import kotlin.math.pow

/**
 * Contrast helpers, so "what colour should text be on this surface?" is answered by measurement
 * rather than by eye.
 *
 * This matters more than usual here: list accents are **user-chosen** (§9.1) and accent palettes
 * are swappable (§8.2), so no hard-coded foreground can be correct for every background. Nova's
 * own Aurora primary `#7C4DFF` is a case in point — it is dark enough that black text on it only
 * reaches 4.36:1, below the 4.5:1 needed for normal text.
 */
object Contrast {

    /** WCAG 2.1 minimum for normal-size text. */
    const val AA_NORMAL_TEXT = 4.5

    /** WCAG 2.1 minimum for large text, icons and other non-text graphics. */
    const val AA_LARGE_TEXT = 3.0

    /** Relative luminance per WCAG 2.1. */
    fun luminance(color: Color): Double {
        fun channel(value: Float): Double {
            val c = value.toDouble()
            return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
    }

    /** WCAG contrast ratio between two opaque colours, from 1.0 to 21.0. */
    fun ratio(a: Color, b: Color): Double {
        val la = luminance(a)
        val lb = luminance(b)
        val lighter = maxOf(la, lb)
        val darker = minOf(la, lb)
        return (lighter + 0.05) / (darker + 0.05)
    }

    /**
     * The readable foreground for a filled [background], chosen by measurement.
     *
     * The two candidates are [InkOnLight] and [PaperOnDark]. Note that the light candidate is
     * *pure* white rather than the body-text off-white `TextPrimary`: on Aurora's primary
     * `#7C4DFF` that difference is 4.81:1 versus 4.31:1, i.e. the difference between passing
     * and failing AA for normal-size text. Off-white is right for long-form text on the dark
     * canvas; it is not right on a saturated fill.
     *
     * Never returns pure black, so a dark foreground can never be confused with the canvas.
     */
    fun onColor(background: Color): Color =
        if (ratio(background, InkOnLight) >= ratio(background, PaperOnDark)) InkOnLight else PaperOnDark

    /**
     * The readable foreground for a gradient fill, resolved against whichever stop is hardest to
     * read on, so a label stays legible along the entire sweep rather than only at one end.
     *
     * Aurora's `#7C4DFF → #B388FF` spans light and dark, so **no** single foreground reaches
     * 4.5:1 across it; ink manages 4.07:1. Callers must therefore render gradient labels in bold,
     * which makes them WCAG "large text" and moves the bar to [AA_LARGE_TEXT]. See
     * `GradientButton`.
     */
    fun onGradient(stops: List<Color>): Color {
        val ink = stops.minOf { ratio(it, InkOnLight) }
        val paper = stops.minOf { ratio(it, PaperOnDark) }
        return if (ink >= paper) InkOnLight else PaperOnDark
    }

    fun meetsNormalText(foreground: Color, background: Color): Boolean =
        ratio(foreground, background) >= AA_NORMAL_TEXT
}

/** Near-black used as a foreground on bright accents. Deliberately not `Color.Black`. */
val InkOnLight = Color(0xFF0B0B12)

/** Pure white, used only as a foreground on saturated fills — see [Contrast.onColor]. */
val PaperOnDark = Color(0xFFFFFFFF)

/** The accessible foreground for this palette's primary gradient. */
val AccentPalette.onPrimaryGradient: Color
    get() = Contrast.onGradient(listOf(primaryStart, primaryEnd))
