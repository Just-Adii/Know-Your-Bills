package com.knowyourbills.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = Color(0xFF4804F1),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCDEFDC),
    onPrimaryContainer = Color(0xFF00391F),
    secondary = Color(0xFFE2703A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE1D1),
    onSecondaryContainer = Color(0xFF4A1E00),
    background = Color(0xFFF6F5F1),
    onBackground = Color(0xFF1B1C1A),
    surface = Color(0xFFF6F5F1),
    onSurface = Color(0xFF1B1C1A),
    surfaceVariant = Color(0xFFE8E6E0),
    onSurfaceVariant = Color(0xFF5D5F5A),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFBFAF7),
    surfaceContainer = Color(0xFFEFEDE8),
    surfaceContainerHigh = Color(0xFFE9E7E1),
    surfaceContainerHighest = Color(0xFFE3E1DB),
    outlineVariant = Color(0xFFD5D3CC),
    error = Color(0xFFC6362F),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF5EDB9E),
    onPrimary = Color(0xFF003920),
    primaryContainer = Color(0xFF16452F),
    onPrimaryContainer = Color(0xFFCDEFDC),
    secondary = Color(0xFFFFA779),
    onSecondary = Color(0xFF4A1E00),
    secondaryContainer = Color(0xFF5A2E14),
    onSecondaryContainer = Color(0xFFFFE1D1),
    background = Color(0xFF101412),
    onBackground = Color(0xFFE3E3DE),
    surface = Color(0xFF101412),
    onSurface = Color(0xFFE3E3DE),
    surfaceVariant = Color(0xFF262B28),
    onSurfaceVariant = Color(0xFFA9ADA7),
    surfaceContainerLowest = Color(0xFF0B0E0C),
    surfaceContainerLow = Color(0xFF151A17),
    surfaceContainer = Color(0xFF1A1F1C),
    surfaceContainerHigh = Color(0xFF232926),
    surfaceContainerHighest = Color(0xFF2D3330),
    outlineVariant = Color(0xFF3A403C),
    error = Color(0xFFFF8A80),
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
)

/** Soft colours for category tiles, picked by Category.colorIndex. */
val CategoryPalette = listOf(
    Color(0xFFFFB74D), Color(0xFFF06292), Color(0xFF64B5F6), Color(0xFFBA68C8), Color(0xFF4DB6AC),
    Color(0xFF81C784), Color(0xFFFF8A65), Color(0xFF9575CD), Color(0xFF4FC3F7), Color(0xFFAED581),
)

fun categoryColor(index: Int): Color = CategoryPalette[Math.floorMod(index, CategoryPalette.size)]

/** Green → amber → red as a budget fills up. */
@Composable
@ReadOnlyComposable
fun budgetColor(usedFraction: Float): Color = when {
    usedFraction >= 1f -> MaterialTheme.colorScheme.error
    usedFraction >= 0.8f -> Color(0xFFE0A100)
    else -> MaterialTheme.colorScheme.primary
}

/** The app is dark by design. Pass darkTheme = false to see the light palette (e.g. in a preview). */
@Composable
fun KnowTheme(darkTheme: Boolean = true, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        shapes = AppShapes,
        content = content,
    )
}
