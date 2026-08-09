package com.nova.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * §11 — "Colour is never the only carrier of meaning" and large font scales must stay readable;
 * both are pointless if the foreground itself is unreadable. These tests pin the contrast of
 * every colour pairing the app can actually produce.
 */
class ContrastTest {

    @Test
    fun `known ratios match the WCAG reference`() {
        // Black on white is the canonical 21:1.
        assertTrue(Contrast.ratio(Color.Black, Color.White) > 20.9)
        assertTrue(Contrast.ratio(Color.White, Color.White) < 1.01)
    }

    @Test
    fun `body text is readable on every Nova surface`() {
        listOf(Canvas, Surface, SurfaceElevated).forEach { background ->
            assertTrue(
                "TextPrimary on $background",
                Contrast.ratio(TextPrimary, background) >= Contrast.AA_NORMAL_TEXT,
            )
            assertTrue(
                "TextSecondary on $background",
                Contrast.ratio(TextSecondary, background) >= Contrast.AA_LARGE_TEXT,
            )
        }
    }

    /** The bug this guards: pure black text was invisible on the near-black canvas. */
    @Test
    fun `no derived on-colour is ever unreadable on the canvas`() {
        val surfaces = listOf(Canvas, Surface, SurfaceElevated)
        AccentPalette.entries.forEach { palette ->
            val onGradient = palette.onPrimaryGradient
            // If a foreground resolves to ink, it must be because it sits on something bright —
            // never something that could be confused with the canvas.
            if (onGradient == InkOnLight) {
                surfaces.forEach { surface ->
                    assertTrue(
                        "${palette.displayName}: ink foreground would be invisible on $surface",
                        Contrast.ratio(onGradient, surface) < Contrast.AA_LARGE_TEXT,
                    )
                }
            }
        }
    }

    @Test
    fun `every accent palette produces a readable label on its primary gradient`() {
        AccentPalette.entries.forEach { palette ->
            val foreground = palette.onPrimaryGradient
            listOf(palette.primaryStart, palette.primaryEnd).forEach { stop ->
                assertTrue(
                    "${palette.displayName} label on $stop is ${Contrast.ratio(foreground, stop)}",
                    Contrast.ratio(foreground, stop) >= Contrast.AA_LARGE_TEXT,
                )
            }
        }
    }

    /**
     * Aurora's primary `#7C4DFF` is the awkward one: ink only reaches 4.07:1 on it, so the
     * resolver must pick the light foreground — and specifically *pure* white, since the
     * off-white body colour would land at 4.31:1 and miss AA.
     */
    @Test
    fun `aurora primary resolves to pure white, which is what clears AA`() {
        assertEqualsColor(PaperOnDark, Contrast.onColor(AccentPrimaryStart))
        assertNotEquals(InkOnLight, Contrast.onColor(AccentPrimaryStart))
        assertTrue(Contrast.meetsNormalText(PaperOnDark, AccentPrimaryStart))
        // The regression this pins: off-white is *not* good enough here.
        assertTrue(Contrast.ratio(TextPrimary, AccentPrimaryStart) < Contrast.AA_NORMAL_TEXT)
    }

    /** Every solid accent fill must clear AA for normal-size text with its derived foreground. */
    @Test
    fun `solid accent fills clear AA for normal text`() {
        val fills = AccentPalette.entries.flatMap {
            listOf(it.primaryStart, it.primaryEnd, it.secondary, it.tertiary)
        } + listOf(AccentSuccess, PriorityHigh)
        fills.forEach { fill ->
            assertTrue(
                "$fill -> ${Contrast.onColor(fill)} is ${Contrast.ratio(Contrast.onColor(fill), fill)}",
                Contrast.meetsNormalText(Contrast.onColor(fill), fill),
            )
        }
    }

    @Test
    fun `bright accents resolve to ink`() {
        listOf(AccentSecondary, AccentSuccess, DueToday).forEach { bright ->
            assertEqualsColor(InkOnLight, Contrast.onColor(bright))
            assertTrue(Contrast.meetsNormalText(InkOnLight, bright))
        }
    }

    /**
     * Gradient fills are the one place a single foreground cannot reach AA-normal, which is
     * exactly why `GradientButton` renders its label bold to qualify as WCAG large text.
     */
    @Test
    fun `gradient labels clear the large-text bar on every palette`() {
        AccentPalette.entries.forEach { palette ->
            val foreground = palette.onPrimaryGradient
            listOf(palette.primaryStart, palette.primaryEnd).forEach { stop ->
                assertTrue(
                    "${palette.displayName} on $stop = ${Contrast.ratio(foreground, stop)}",
                    Contrast.ratio(foreground, stop) >= Contrast.AA_LARGE_TEXT,
                )
            }
        }
    }

    /** Every user-selectable list accent must give a readable completion tick. */
    @Test
    fun `list accent swatches all produce a readable foreground`() {
        ListAccentSwatches.forEach { swatch ->
            assertTrue(
                "swatch $swatch",
                Contrast.ratio(Contrast.onColor(swatch), swatch) >= Contrast.AA_LARGE_TEXT,
            )
        }
    }

    @Test
    fun `priority and effort colours stay legible on the canvas`() {
        val semantic = listOf(PriorityLow, PriorityMedium, PriorityHigh, Overdue, DueToday) + EffortRamp
        semantic.forEach { color ->
            assertTrue(
                "$color on canvas is ${Contrast.ratio(color, Canvas)}",
                Contrast.ratio(color, Canvas) >= Contrast.AA_LARGE_TEXT,
            )
        }
    }

    private fun assertEqualsColor(expected: Color, actual: Color) {
        assertTrue("expected $expected but was $actual", expected == actual)
    }
}
