package com.knowyourbills.app.ui

import android.app.Activity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.knowyourbills.app.ui.theme.headerBottom
import com.knowyourbills.app.ui.theme.headerTop
import com.knowyourbills.app.ui.theme.isLight
import com.knowyourbills.app.ui.theme.sheet

/*
 * The page design every screen but Add shares, after the "Expense Summary" concept: a violet
 * header (menu, a big italic title, a line under it and a small drawn picture), then a white
 * sheet with rounded top corners that slides up over the header and holds the page.
 */

/**
 * A full page: violet header, then [content] on the white sheet. [header] adds things under the
 * title (a month switcher, a big number). [bottomAction] floats one button at the bottom.
 */
@Composable
fun SheetPage(
    title: String,
    subtitle: String,
    onMenu: () -> Unit,
    art: (@Composable () -> Unit)? = null,
    state: LazyListState = rememberLazyListState(),
    header: @Composable ColumnScope.() -> Unit = {},
    bottomAction: (@Composable () -> Unit)? = null,
    content: LazyListScope.() -> Unit,
) {
    WhiteStatusBarIcons()
    val colors = MaterialTheme.colorScheme
    // Once the header has scrolled away, a violet strip stays behind the status bar so its white
    // icons never sit on top of the sheet.
    val scrolledPast by remember(state) { derivedStateOf { state.firstVisibleItemIndex > 0 } }
    Box(Modifier.fillMaxSize().background(colors.sheet)) {
        LazyColumn(state = state, contentPadding = PaddingValues(bottom = if (bottomAction != null) 104.dp else 28.dp)) {
            item(key = "header") {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(colors.headerTop, colors.headerBottom)))
                        .drawBehind {
                            drawCircle(Color.White.copy(alpha = 0.07f), radius = size.width * 0.42f, center = Offset(size.width * 1.0f, 0f))
                            drawCircle(Color.White.copy(alpha = 0.05f), radius = size.width * 0.16f, center = Offset(size.width * 0.12f, size.height * 0.22f))
                        },
                ) {
                    if (art != null) {
                        Box(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 46.dp, end = 18.dp)) { art() }
                    }
                    Column(Modifier.statusBarsPadding().padding(bottom = 40.dp)) {
                        Row(Modifier.height(52.dp).padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            MenuButton(onMenu, color = Color.White)
                        }
                        Column(Modifier.padding(horizontal = 22.dp)) {
                            Text(
                                title,
                                style = MaterialTheme.typography.headlineLarge,
                                fontStyle = FontStyle.Italic,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                            )
                            Text(
                                subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                fontStyle = FontStyle.Italic,
                                color = Color.White.copy(alpha = 0.8f),
                                // Wrap before reaching the picture in the corner.
                                modifier = Modifier.padding(end = if (art != null) 110.dp else 0.dp),
                            )
                            header()
                        }
                    }
                }
            }
            // The sheet's rounded top edge, cut out of the header's last colour.
            item(key = "sheet-top") {
                Box(Modifier.fillMaxWidth().background(colors.headerBottom)) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(30.dp)
                            .clip(RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp))
                            .background(colors.sheet),
                    )
                }
            }
            content()
        }
        if (scrolledPast) {
            Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(colors.headerBottom))
        }
        if (bottomAction != null) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(colors.sheet.copy(alpha = 0f), colors.sheet)))
                    .padding(start = 20.dp, end = 20.dp, top = 26.dp, bottom = 14.dp),
            ) { bottomAction() }
        }
    }
}

/** Puts a sheet item on the page's side margins. */
fun LazyListScope.sheetItem(key: Any? = null, content: @Composable () -> Unit) {
    item(key = key) { Box(Modifier.padding(horizontal = 20.dp)) { content() } }
}

/** The big violet pill at the bottom of a page, like "Submit Expense". */
@Composable
fun SheetButton(text: String, glyph: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        shape = CircleShape,
        modifier = Modifier.fillMaxWidth().height(58.dp).soft(CircleShape, 14.dp),
    ) {
        Glyph(glyph, size = 20.dp)
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.titleMedium, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Bold)
    }
}

/** Status bar icons turn white while a violet header is on screen, and back when you leave. */
@Composable
fun WhiteStatusBarIcons() {
    val view = LocalView.current
    val light = MaterialTheme.colorScheme.isLight
    DisposableEffect(view, light) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.isAppearanceLightStatusBars = false
        onDispose { controller?.isAppearanceLightStatusBars = light }
    }
}

/** "<  December 2026 v  >" in white, for a header. Tapping the month opens a picker. */
@Composable
fun MonthControls(
    text: String,
    canBack: Boolean,
    canForward: Boolean,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onPick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier.padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        WhiteRound("chevLeft", canBack, onBack)
        Surface(onClick = onPick, shape = CircleShape, color = Color.White.copy(alpha = 0.18f)) {
            Row(Modifier.padding(start = 16.dp, end = 12.dp, top = 9.dp, bottom = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Glyph("calendar", tint = Color.White, size = 16.dp)
                Spacer(Modifier.width(8.dp))
                Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = Color.White)
                Spacer(Modifier.width(6.dp))
                Glyph("caretDown", tint = Color.White, size = 16.dp)
            }
        }
        WhiteRound("chevRight", canForward, onForward)
    }
}

@Composable
private fun WhiteRound(glyph: String, enabled: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = Color.White.copy(alpha = if (enabled) 0.18f else 0.06f),
        modifier = Modifier.size(38.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Glyph(glyph, tint = Color.White.copy(alpha = if (enabled) 1f else 0.35f), size = 18.dp)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Header pictures: small drawings, one per page. Each sits in a 110 × 84 box at the header's
// top-right. A soft darker copy under each shape fakes a shadow, which gives them some depth.
// ---------------------------------------------------------------------------------------------

private val Shade = Color(0xFF2A1A8C).copy(alpha = 0.28f)
private val Butter = Color(0xFFFFC46B)
private val Rose = Color(0xFFFF7AAE)
private val Mint = Color(0xFF8FD9CC)
private val Sky = Color(0xFFA5C8FF)

@Composable
private fun Art(draw: DrawScope.() -> Unit) = Canvas(Modifier.size(110.dp, 84.dp), onDraw = draw)

private fun DrawScope.card(o: Offset, s: Size, color: Color, radius: Float = 12f) {
    drawRoundRect(Shade, o + Offset(4f, 8f), s, CornerRadius(radius * density / 2))
    drawRoundRect(color, o, s, CornerRadius(radius * density / 2))
}

/** Performance: two tilted cards, the front one with a chip and a colour strip. */
@Composable
fun ReportArt() = Art {
    val w = size.width * 0.74f
    val h = size.height * 0.6f
    rotate(-14f) { card(Offset(size.width * 0.06f, size.height * 0.2f), Size(w, h), Color.White.copy(alpha = 0.28f)) }
    rotate(9f) {
        val o = Offset(size.width * 0.2f, size.height * 0.2f)
        card(o, Size(w, h), Color.White)
        drawRoundRect(Butter, Offset(o.x + w * 0.1f, o.y + h * 0.26f), Size(w * 0.18f, h * 0.24f), CornerRadius(3.dp.toPx()))
        drawRoundRect(Color(0xFF5B3DF5).copy(alpha = 0.25f), Offset(o.x + w * 0.1f, o.y + h * 0.68f), Size(w * 0.4f, h * 0.1f), CornerRadius(4.dp.toPx()))
        listOf(Rose, Butter, Mint, Sky).forEachIndexed { i, c ->
            drawRect(c, Offset(o.x + w * 0.64f + i * w * 0.075f, o.y), Size(w * 0.075f, h))
        }
    }
    sparkle(Offset(size.width * 0.12f, size.height * 0.12f), 5.dp.toPx())
}

/** Budgets: a fan of three pastel cards, like a wallet. */
@Composable
fun WalletArt() = Art {
    val w = size.width * 0.62f
    val h = size.height * 0.62f
    val pivot = Offset(size.width * 0.5f, size.height * 0.95f)
    listOf(-18f to Mint, 0f to Butter, 18f to Rose).forEach { (deg, c) ->
        rotate(deg, pivot) {
            val o = Offset(size.width * 0.19f, size.height * 0.12f)
            card(o, Size(w, h), c)
            drawRoundRect(Color.White.copy(alpha = 0.7f), o + Offset(w * 0.1f, h * 0.18f), Size(w * 0.22f, h * 0.2f), CornerRadius(3.dp.toPx()))
        }
    }
    sparkle(Offset(size.width * 0.9f, size.height * 0.12f), 5.dp.toPx())
}

/** History: a receipt with a torn edge and a few lines. */
@Composable
fun ReceiptArt() = Art {
    val left = size.width * 0.28f
    val top = size.height * 0.06f
    val w = size.width * 0.46f
    val h = size.height * 0.84f
    val teeth = 6
    fun receipt(shift: Offset) = Path().apply {
        moveTo(left + shift.x, top + shift.y)
        lineTo(left + w + shift.x, top + shift.y)
        lineTo(left + w + shift.x, top + h + shift.y)
        for (i in teeth downTo 1) {
            val x = left + w * (i - 0.5f) / teeth + shift.x
            lineTo(x, top + h - h * 0.07f + shift.y)
            lineTo(left + w * (i - 1f) / teeth + shift.x, top + h + shift.y)
        }
        close()
    }
    rotate(8f) {
        drawPath(receipt(Offset(4f, 8f)), Shade)
        drawPath(receipt(Offset.Zero), Color.White)
        listOf(0.2f to 0.7f, 0.34f to 0.5f, 0.48f to 0.62f).forEach { (y, len) ->
            drawLine(Color(0xFF5B3DF5).copy(alpha = 0.3f), Offset(left + w * 0.14f, top + h * y), Offset(left + w * (0.14f + len * 0.72f), top + h * y), 3.dp.toPx(), StrokeCap.Round)
        }
        drawLine(Rose, Offset(left + w * 0.14f, top + h * 0.68f), Offset(left + w * 0.86f, top + h * 0.68f), 4.dp.toPx(), StrokeCap.Round)
    }
    drawCircle(Butter, 9.dp.toPx(), Offset(size.width * 0.2f, size.height * 0.72f))
    drawCircle(Color.White.copy(alpha = 0.6f), 9.dp.toPx(), Offset(size.width * 0.2f, size.height * 0.72f), style = Stroke(2.dp.toPx()))
}

/** People: two friends (soft circles) and a coin passing between them. */
@Composable
fun PeopleArt() = Art {
    val r = size.height * 0.26f
    val a = Offset(size.width * 0.32f, size.height * 0.46f)
    val b = Offset(size.width * 0.7f, size.height * 0.5f)
    listOf(a to Sky, b to Rose).forEach { (c, col) ->
        drawCircle(Shade, r, c + Offset(4f, 8f))
        drawCircle(col, r, c)
        drawCircle(Color.White.copy(alpha = 0.85f), r * 0.32f, c + Offset(0f, -r * 0.18f))
        drawArc(Color.White.copy(alpha = 0.85f), 200f, 140f, false, c + Offset(-r * 0.5f, r * 0.1f), Size(r, r * 0.9f), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
    }
    val coin = Offset(size.width * 0.51f, size.height * 0.16f)
    drawCircle(Shade, 10.dp.toPx(), coin + Offset(3f, 6f))
    drawCircle(Butter, 10.dp.toPx(), coin)
    drawCircle(Color.White.copy(alpha = 0.7f), 5.dp.toPx(), coin, style = Stroke(2.dp.toPx()))
}

/** Settings: three sliders with round knobs. */
@Composable
fun SlidersArt() = Art {
    val x0 = size.width * 0.12f
    val x1 = size.width * 0.9f
    listOf(Triple(0.24f, 0.7f, Butter), Triple(0.5f, 0.35f, Mint), Triple(0.76f, 0.58f, Rose)).forEach { (y, at, c) ->
        val yy = size.height * y
        drawLine(Color.White.copy(alpha = 0.3f), Offset(x0, yy), Offset(x1, yy), 6.dp.toPx(), StrokeCap.Round)
        drawLine(Color.White, Offset(x0, yy), Offset(x0 + (x1 - x0) * at, yy), 6.dp.toPx(), StrokeCap.Round)
        val k = Offset(x0 + (x1 - x0) * at, yy)
        drawCircle(Shade, 9.dp.toPx(), k + Offset(3f, 5f))
        drawCircle(c, 9.dp.toPx(), k)
        drawCircle(Color.White, 3.5.dp.toPx(), k)
    }
}

/** A four-point twinkle. */
private fun DrawScope.sparkle(c: Offset, r: Float) {
    val p = Path().apply {
        moveTo(c.x, c.y - r)
        quadraticTo(c.x, c.y, c.x + r, c.y)
        quadraticTo(c.x, c.y, c.x, c.y + r)
        quadraticTo(c.x, c.y, c.x - r, c.y)
        quadraticTo(c.x, c.y, c.x, c.y - r)
        close()
    }
    drawPath(p, Color.White.copy(alpha = 0.9f))
}

/** A burst of tiny confetti for good-news cards. Fixed positions, so it doesn't jump around. */
fun DrawScope.confetti(colors: List<Color>) {
    // Kept to the top-right corner and the right edge, so it never lands on the words.
    val spots = listOf(
        0.6f to 0.07f, 0.7f to 0.15f, 0.78f to 0.05f, 0.86f to 0.2f, 0.94f to 0.08f,
        0.9f to 0.36f, 0.96f to 0.5f, 0.82f to 0.3f, 0.72f to 0.06f, 0.95f to 0.24f, 0.66f to 0.2f,
    )
    spots.forEachIndexed { i, (x, y) ->
        val c = colors[i % colors.size]
        val o = Offset(size.width * x, size.height * y)
        if (i % 3 == 0) {
            drawCircle(c, 3.dp.toPx(), o)
        } else {
            rotate(i * 37f, o) { drawRoundRect(c, o, Size(8.dp.toPx(), 3.dp.toPx()), CornerRadius(1.5.dp.toPx())) }
        }
    }
}
