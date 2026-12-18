package com.knowyourbills.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Colours for charts only. Category tiles use softer pastels, but those look too alike in a
 * chart (they fail a colourblind-safety check), so slices use this validated set instead, in
 * this fixed order: biggest slice = first colour. Neutral grey is reserved for "Rest".
 */
val ChartPalette = listOf(
    Color(0xFF338CED), // blue
    Color(0xFFE76624), // orange
    Color(0xFF00A888), // aqua
    Color(0xFFD28E05), // yellow
    Color(0xFFE24D8B), // magenta
    Color(0xFF0AAC23), // green
    Color(0xFF9887EF), // violet
)
val ChartRest = Color(0xFF6B706D)

/** The "hamburger" menu button that opens the side drawer. Drawn, so no icon library is needed. */
@Composable
fun MenuButton(onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurface) {
    IconButton(onClick = onClick, modifier = modifier.semantics { contentDescription = "Open menu" }) {
        Canvas(Modifier.size(20.dp, 14.dp)) {
            val stroke = 2.dp.toPx()
            listOf(0f, size.height / 2, size.height).forEachIndexed { i, y ->
                // Middle line a touch shorter: a small detail that makes it feel designed.
                val end = if (i == 1) size.width * 0.72f else size.width
                drawLine(color, Offset(0f, y), Offset(end, y), strokeWidth = stroke, cap = StrokeCap.Round)
            }
        }
    }
}

/**
 * The bar at the top of every screen: the menu button on the left, the title, and optional extra on the right.
 * Same height everywhere, so the menu button never jumps when you switch tabs.
 */
@Composable
fun TopBar(title: String, onMenu: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().height(52.dp).padding(start = 4.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MenuButton(onMenu)
        Text(
            title,
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(start = 2.dp).weight(1f),
            maxLines = 1,
        )
        trailing()
    }
}

/**
 * The signature meter: a row of thin rounded ticks, filled left to right. Filled ticks fade from
 * [from] to [to]; the rest show [track]. Easier to read at a glance than a plain bar, and it
 * animates when the value changes.
 */
@Composable
fun TickMeter(
    fraction: Float,
    from: Color,
    to: Color,
    track: Color,
    modifier: Modifier = Modifier,
    height: Dp = 18.dp,
    tick: Dp = 3.dp,
    gap: Dp = 2.6.dp,
) {
    val shown by androidx.compose.animation.core.animateFloatAsState(
        fraction.coerceIn(0f, 1f), tween(600), label = "meter",
    )
    Canvas(modifier.fillMaxWidth().height(height)) {
        val w = tick.toPx()
        val g = gap.toPx()
        val count = ((size.width + g) / (w + g)).toInt().coerceAtLeast(1)
        // Spread leftover space evenly so the last tick ends exactly at the right edge.
        val step = if (count > 1) (size.width - w) / (count - 1) else 0f
        val filled = (count * shown).roundToInt()
        val r = CornerRadius(w / 2)
        for (i in 0 until count) {
            val color = if (i < filled) {
                androidx.compose.ui.graphics.lerp(from, to, if (count > 1) i / (count - 1f) else 0f)
            } else track
            drawRoundRect(color, Offset(i * step, 0f), Size(w, size.height), r)
        }
    }
}

/** One slice: its share and colour. */
data class Slice(val paise: Long, val color: Color)

/**
 * A donut chart (a pie chart with a hole). Slices sweep in from 12 o'clock when it appears,
 * with a small gap between them so neighbours never blur together. [center] fills the hole.
 */
@Composable
fun Donut(
    slices: List<Slice>,
    modifier: Modifier = Modifier,
    thickness: Dp = 22.dp,
    center: @Composable () -> Unit = {},
) {
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val progress = remember(slices) { Animatable(0f) }
    LaunchedEffect(slices) { progress.animateTo(1f, tween(700)) }
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = thickness.toPx()
            val diameter = size.minDimension - stroke
            val topLeft = Offset((size.width - diameter) / 2, (size.height - diameter) / 2)
            val arcSize = Size(diameter, diameter)
            drawArc(track, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
            val total = slices.sumOf { it.paise }.toFloat()
            if (total <= 0f) return@Canvas
            // A 2dp gap, converted to degrees at this radius.
            val gap = if (slices.size > 1) Math.toDegrees((2.dp.toPx() / (diameter / 2)).toDouble()).toFloat() else 0f
            var start = -90f
            val visible = 360f * progress.value
            for (s in slices) {
                val sweep = 360f * s.paise / total
                val drawn = (minOf(start + sweep, -90f + visible) - start - gap).coerceAtLeast(0f)
                if (drawn > 0f) drawArc(s.color, start + gap / 2, drawn, false, topLeft, arcSize, style = Stroke(stroke))
                start += sweep
            }
        }
        center()
    }
}

/** One month's column in the trend chart. */
data class MonthBar(val label: String, val spentPaise: Long, val inPaise: Long)

/**
 * Spending per month as bars, with a thin tick marking what came in that month: a bar poking
 * above its tick is a month you spent more than you had. One scale for both, since both are ₹.
 * Tap a column to pick that month.
 */
@Composable
fun MonthBars(
    bars: List<MonthBar>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val barColor = colors.primary
    val faded = barColor.copy(alpha = 0.38f)
    val tick = colors.onSurface
    val grid = colors.outlineVariant
    Column(modifier) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(120.dp)
                .pointerInput(bars.size) {
                    detectTapGestures { pos ->
                        val i = (pos.x / (size.width / bars.size.toFloat())).toInt().coerceIn(0, bars.lastIndex)
                        onSelect(i)
                    }
                },
        ) {
            val max = bars.maxOfOrNull { maxOf(it.spentPaise, it.inPaise) }?.takeIf { it > 0 } ?: 1L
            val slot = size.width / bars.size
            val barW = minOf(slot * 0.46f, 28.dp.toPx())
            val radius = 4.dp.toPx()
            drawLine(grid, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
            bars.forEachIndexed { i, b ->
                val cx = slot * i + slot / 2
                val h = size.height * b.spentPaise / max
                if (h > 0f) {
                    val color = if (i == selected) barColor else faded
                    // One shape with rounded top corners and a square base, so a see-through
                    // colour is never painted twice (which would leave a darker strip).
                    val r = CornerRadius(minOf(radius, h))
                    val bar = RoundRect(
                        Rect(cx - barW / 2, size.height - h, cx + barW / 2, size.height),
                        topLeft = r, topRight = r, bottomRight = CornerRadius.Zero, bottomLeft = CornerRadius.Zero,
                    )
                    drawPath(Path().apply { addRoundRect(bar) }, color)
                }
                if (b.inPaise > 0) {
                    val y = size.height - size.height * b.inPaise / max
                    drawLine(tick, Offset(cx - barW * 0.75f, y), Offset(cx + barW * 0.75f, y), 2.dp.toPx(), StrokeCap.Round)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            bars.forEachIndexed { i, b ->
                Text(
                    b.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (i == selected) FontWeight.Bold else FontWeight.Normal,
                    color = if (i == selected) colors.onSurface else colors.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
    }
}
