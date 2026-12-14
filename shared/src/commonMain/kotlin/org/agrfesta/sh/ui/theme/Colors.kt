package org.agrfesta.sh.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

internal val LightColors = colorsOf(
    base = lightColorScheme(),
    background = Color(0xFFFFFFFF),
    raised = Color(0xFFFFFFFF),
    neutral = Color(0xFFEEEEEE),
    text = Color(0xFF111111),
    secondaryText = Color(0xFF666666),
    line = Color(0xFFE2E2E2),
    heating = Color(0xFFC24A00),
    problem = Color(0xFFB3261E),
)

internal val DarkColors = colorsOf(
    base = darkColorScheme(),
    background = Color(0xFF121212),
    raised = Color(0xFF1E1E1E),
    neutral = Color(0xFF2E2E2E),
    text = Color(0xFFF5F5F5),
    secondaryText = Color(0xFFA3A3A3),
    line = Color(0xFF2E2E2E),
    heating = Color(0xFFFF8B4D),
    problem = Color(0xFFFF9A94),
)

/** Marks heating values: `error` is reserved for problems (warnings and alerts). */
internal val ColorScheme.heating: Color get() = tertiary

/**
 * Black and white, with one colour for heating and one for problems. Every role that a Material component
 * can pick is set, so that none falls back to the Material purple.
 *
 * @param raised what stands above the screen, such as a dialog
 * @param neutral the inactive part of a control, such as the track of a progress bar
 */
private fun colorsOf(
    base: ColorScheme,
    background: Color,
    raised: Color,
    neutral: Color,
    text: Color,
    secondaryText: Color,
    line: Color,
    heating: Color,
    problem: Color,
) = base.copy(
    primary = text,
    onPrimary = background,
    primaryContainer = neutral,
    onPrimaryContainer = text,
    inversePrimary = background,
    secondary = text,
    onSecondary = background,
    secondaryContainer = neutral,
    onSecondaryContainer = text,
    tertiary = heating,
    onTertiary = background,
    tertiaryContainer = background,
    onTertiaryContainer = heating,
    background = background,
    onBackground = text,
    surface = background,
    onSurface = text,
    surfaceVariant = neutral,
    onSurfaceVariant = secondaryText,
    surfaceTint = text,
    inverseSurface = text,
    inverseOnSurface = background,
    error = problem,
    onError = background,
    errorContainer = neutral,
    onErrorContainer = problem,
    outline = secondaryText,
    outlineVariant = line,
    surfaceBright = raised,
    surfaceDim = background,
    surfaceContainerLowest = background,
    surfaceContainerLow = raised,
    surfaceContainer = raised,
    surfaceContainerHigh = raised,
    surfaceContainerHighest = neutral,
)
