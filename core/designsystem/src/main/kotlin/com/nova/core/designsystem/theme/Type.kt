package com.nova.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp

/**
 * Geometric/variable display sans + neutral body sans (§9.3). Falls back to the system
 * default family; drop bundled variable font resources in and swap [DisplayFamily] to match
 * the spec's mood exactly. Display styles are large and tight-tracked per §9.3.
 */
private val DisplayFamily = FontFamily.Default
private val BodyFamily = FontFamily.Default

/** §9.3 — numerals must be tabular in the calendar and duration fields. */
val TabularNumbers = androidx.compose.ui.text.TextStyle(
    fontFeatureSettings = "tnum",
)

/** Never clip text at large font scales (§11) — trim only the flat parts of the line box. */
private val NovaLineHeightStyle = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.None,
)

private fun display(size: Int, weight: FontWeight, tracking: Double) = TextStyle(
    fontFamily = DisplayFamily,
    fontWeight = weight,
    fontSize = size.sp,
    letterSpacing = tracking.sp,
    lineHeightStyle = NovaLineHeightStyle,
)

private fun body(size: Int, weight: FontWeight) = TextStyle(
    fontFamily = BodyFamily,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeightStyle = NovaLineHeightStyle,
)

val NovaTypography = Typography(
    displayLarge = display(57, FontWeight.Bold, -1.0),
    displayMedium = display(45, FontWeight.Bold, -0.8),
    displaySmall = display(36, FontWeight.Bold, -0.5),
    headlineLarge = display(32, FontWeight.SemiBold, -0.5),
    headlineMedium = display(28, FontWeight.SemiBold, -0.4),
    headlineSmall = display(24, FontWeight.SemiBold, -0.3),
    titleLarge = display(22, FontWeight.SemiBold, -0.2),
    titleMedium = body(16, FontWeight.SemiBold),
    titleSmall = body(14, FontWeight.SemiBold),
    bodyLarge = body(16, FontWeight.Normal),
    bodyMedium = body(14, FontWeight.Normal),
    bodySmall = body(12, FontWeight.Normal),
    labelLarge = body(14, FontWeight.Medium),
    labelMedium = body(12, FontWeight.Medium),
    labelSmall = body(11, FontWeight.Medium),
)
