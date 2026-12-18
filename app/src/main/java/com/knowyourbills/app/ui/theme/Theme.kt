package com.knowyourbills.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * The look: a soft lavender-grey page with white cards floating on it (tinted shadow + hairline), one vivid violet accent,
 * and full-colour category cards. Dark mode keeps the same idea on deep ink.
 */

private val LightColors = lightColorScheme(
    primary = Color(0xFF5B3DF5),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE9E5FF),
    onPrimaryContainer = Color(0xFF20115E),
    secondary = Color(0xFFE0702A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE9D9),
    onSecondaryContainer = Color(0xFF4A2000),
    tertiary = Color(0xFFE23D80),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE0EC),
    onTertiaryContainer = Color(0xFF5C0A2E),
    background = Color(0xFFF5F4FA),
    onBackground = Color(0xFF15161C),
    surface = Color(0xFFF5F4FA),
    onSurface = Color(0xFF15161C),
    surfaceVariant = Color(0xFFECEAF4),
    onSurfaceVariant = Color(0xFF6E6A85),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF9F8FD),
    surfaceContainer = Color(0xFFF0EEF8),
    surfaceContainerHigh = Color(0xFFEAE7F3),
    surfaceContainerHighest = Color(0xFFE1DDEE),
    outline = Color(0xFFB9BBC7),
    outlineVariant = Color(0xFFECE9F5),
    error = Color(0xFFE0364A),
    onError = Color.White,
    errorContainer = Color(0xFFFFE1E4),
    onErrorContainer = Color(0xFF5C0010),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9584FF),
    onPrimary = Color(0xFF160B4F),
    primaryContainer = Color(0xFF2E2575),
    onPrimaryContainer = Color(0xFFE5E0FF),
    secondary = Color(0xFFFFA66B),
    onSecondary = Color(0xFF3D1A00),
    secondaryContainer = Color(0xFF4A2A14),
    onSecondaryContainer = Color(0xFFFFE3CF),
    tertiary = Color(0xFFFF7AAE),
    onTertiary = Color(0xFF4A0A26),
    tertiaryContainer = Color(0xFF5A1838),
    onTertiaryContainer = Color(0xFFFFD9E7),
    background = Color(0xFF0F1016),
    onBackground = Color(0xFFECEDF3),
    surface = Color(0xFF0F1016),
    onSurface = Color(0xFFECEDF3),
    surfaceVariant = Color(0xFF262833),
    onSurfaceVariant = Color(0xFF9A9DAD),
    // Cards sit a step lighter than the page, so they lift off it like the light theme's white cards.
    surfaceContainerLowest = Color(0xFF1A1B24),
    surfaceContainerLow = Color(0xFF16171F),
    surfaceContainer = Color(0xFF20212C),
    surfaceContainerHigh = Color(0xFF272935),
    surfaceContainerHighest = Color(0xFF313340),
    outline = Color(0xFF4A4D5C),
    outlineVariant = Color(0xFF2C2E3A),
    error = Color(0xFFFF6B7A),
    onError = Color(0xFF4A0010),
    errorContainer = Color(0xFF4A1520),
    onErrorContainer = Color(0xFFFFD9DD),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/** Big numbers are tight and heavy (money should feel solid); titles are semibold, not shouty. */
private val AppTypography = Typography().let { t ->
    t.copy(
        displaySmall = t.displaySmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-1).sp),
        headlineLarge = t.headlineLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp),
        headlineMedium = t.headlineMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp),
        headlineSmall = t.headlineSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelMedium = t.labelMedium.copy(fontWeight = FontWeight.Medium),
    )
}

val ColorScheme.isLight: Boolean get() = background.luminance() > 0.5f

/** "Good" money: money in, under budget, owed to you. Violet is the accent; green means good. */
val ColorScheme.positive: Color get() = if (isLight) Color(0xFF0E9F6E) else Color(0xFF4ADE9A)

/** Heads-up amber (80% of a limit, "keep an eye on it"). */
val ColorScheme.warning: Color get() = if (isLight) Color(0xFFD98A00) else Color(0xFFFFC14D)

/** The violet hero gradient used on the big money card, the profile header and the drawer. */
val ColorScheme.heroBrush: Brush
    get() = if (isLight) {
        Brush.linearGradient(listOf(Color(0xFF7A5CFF), Color(0xFF5B3DF5), Color(0xFF4325D6)))
    } else {
        Brush.linearGradient(listOf(Color(0xFF5E47E6), Color(0xFF4430C4), Color(0xFF2E1F96)))
    }

/** The same card when you've spent more than you have: violet slides into a warm red. */
val ColorScheme.overBrush: Brush
    get() = Brush.linearGradient(listOf(Color(0xFFE23D80), Color(0xFFD92F4A), Color(0xFFB8233C)))

/** The violet header band on every page but Add: top and bottom of its gradient. */
val ColorScheme.headerTop: Color get() = if (isLight) Color(0xFF7B5DFF) else Color(0xFF5641D8)
val ColorScheme.headerBottom: Color get() = if (isLight) Color(0xFF5B3DF5) else Color(0xFF3A2AA6)

/** The white sheet that slides up over the header and holds the page. */
val ColorScheme.sheet: Color get() = if (isLight) Color.White else Color(0xFF14151D)

/** Bright category colours, picked by Category.colorIndex. Used for glyphs and their soft tiles. */
val CategoryPalette = listOf(
    Color(0xFFF59E0B), Color(0xFFEC4899), Color(0xFF3B82F6), Color(0xFF8B5CF6), Color(0xFF14B8A6),
    Color(0xFF22C55E), Color(0xFFF97316), Color(0xFF6366F1), Color(0xFF06B6D4), Color(0xFF84CC16),
    Color(0xFFB0804A), Color(0xFFEF4444),
)

/**
 * Pastel card colours, same order as [CategoryPalette]: the full-colour stacked cards on Budgets.
 * Always paired with dark ink ([CardInk]) so they read the same in light and dark mode.
 */
val CardPalette = listOf(
    Color(0xFFFFCB7A), Color(0xFFF9A8CB), Color(0xFFA5C8FF), Color(0xFFC9B8FF), Color(0xFF93DDD0),
    Color(0xFFAEE8A6), Color(0xFFFFB48A), Color(0xFFBCC0FF), Color(0xFF9BE3F1), Color(0xFFDAEF93),
    Color(0xFFDCC5A2), Color(0xFFFF9E96),
)
val CardInk = Color(0xFF16171D)

fun categoryColor(index: Int): Color = CategoryPalette[Math.floorMod(index, CategoryPalette.size)]
fun categoryCard(index: Int): Color = CardPalette[Math.floorMod(index, CardPalette.size)]

/** A category colour strong enough for a thin line on the current background. */
@Composable
@ReadOnlyComposable
fun categoryInk(index: Int): Color {
    val c = categoryColor(index)
    return if (MaterialTheme.colorScheme.isLight) lerp(c, Color.Black, 0.18f) else lerp(c, Color.White, 0.12f)
}

/** Green → amber → red as a budget fills up. */
@Composable
@ReadOnlyComposable
fun budgetColor(usedFraction: Float): Color = when {
    usedFraction >= 1f -> MaterialTheme.colorScheme.error
    usedFraction >= 0.8f -> MaterialTheme.colorScheme.warning
    else -> MaterialTheme.colorScheme.positive
}

/** Light by default, to match the cards-on-grey look. Dark mode is a switch in the side drawer. */
@Composable
fun KnowTheme(darkTheme: Boolean = false, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        shapes = AppShapes,
        typography = AppTypography,
        content = content,
    )
}
