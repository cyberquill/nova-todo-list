package com.nova.core.designsystem.theme

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.unit.IntSize

/**
 * §9.2 — "Spring-based physics for everything; no linear/ease curves on user-initiated motion."
 * Every spec here degrades to a short cross-fade-friendly tween when reduce-motion is on (§11).
 */
object NovaMotion {

    /** Snappy, for chips, checkboxes and small state flips. */
    fun <T> quick(reduceMotion: Boolean): FiniteAnimationSpec<T> =
        if (reduceMotion) tween(120) else spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow)

    /** Bouncy, for elements entering the screen. */
    fun <T> expressive(reduceMotion: Boolean): FiniteAnimationSpec<T> =
        if (reduceMotion) tween(160) else spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow)

    /** Gentle, for layout size/offset changes. */
    fun <T> smooth(reduceMotion: Boolean): FiniteAnimationSpec<T> =
        if (reduceMotion) tween(180) else spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow)

    fun sizeSpec(reduceMotion: Boolean): FiniteAnimationSpec<IntSize> = smooth(reduceMotion)
}

@Composable
@ReadOnlyComposable
fun <T> rememberQuickSpec(): AnimationSpec<T> = NovaMotion.quick(LocalReduceMotion.current)
