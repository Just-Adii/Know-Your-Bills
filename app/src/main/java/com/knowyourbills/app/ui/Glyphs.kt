package com.knowyourbills.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.knowyourbills.app.data.Category
import com.knowyourbills.app.domain.PersonFlow
import com.knowyourbills.app.ui.theme.categoryColor
import com.knowyourbills.app.ui.theme.categoryInk

/**
 * The app's own symbols, drawn here instead of using emoji (which look different on every phone
 * and a bit cheap). Every glyph is on a 24 × 24 grid: rounded 1.8-unit lines, plus an optional
 * soft fill (paths starting with "f:") that gives them a two-tone look in whatever colour they're
 * tinted.
 *
 * The path strings are SVG path data: M = move to, L/H/V = line to, C/S = curve, A = arc, Z = close.
 * Lowercase letters are relative to the previous point. To add a glyph, add one line to [paths].
 */
object Glyphs {
    private val paths: Map<String, List<String>> = mapOf(
        // ---- spending ----
        "food" to listOf("f:M4 12h16a8 8 0 0 1-16 0z", "M4 12h16a8 8 0 0 1-16 0z", "M9 8.5c0-1.6 1.2-1.8 1.2-3.5", "M13.8 8.5c0-1.6 1.2-1.8 1.2-3.5"),
        "snack" to listOf("f:M20 12a8 8 0 1 1-16 0a8 8 0 1 1 16 0z", "M20 12a8 8 0 1 1-16 0a8 8 0 1 1 16 0z", "M9 9.5h.01", "M14.5 8.5h.01", "M15.5 14h.01", "M10 15h.01", "M12 12h.01"),
        "social" to listOf("f:M4 20l4.2-11.5 7.3 7.3z", "M4 20l4.2-11.5 7.3 7.3z", "M14 3.5v2.5", "M19.5 5l-2 2", "M20.5 10h-2.5", "M12.5 9.5l3.5-3.5"),
        "travel" to listOf("f:M4 17v-4.5L6.5 7h11l2.5 5.5V17z", "M4 17v-4.5L6.5 7h11l2.5 5.5V17z", "M4 12.5h16", "M7 17v2", "M17 17v2", "M7.5 14.8h.01", "M16.5 14.8h.01"),
        "shopping" to listOf("f:M5 8h14l-1.2 12H6.2z", "M5 8h14l-1.2 12H6.2z", "M9 10V7a3 3 0 0 1 6 0v3"),
        "subscription" to listOf("f:M5 5h14a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2z", "M5 5h14a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2z", "M10.5 9v5l4-2.5z", "M9 21h6"),
        "invest" to listOf("f:M3 17l6-6 4 4 8-8v13H3z", "M3 17l6-6 4 4 8-8", "M15 7h6v6"),
        "lent" to listOf("f:M18 14.5A7 7 0 1 1 9.5 6l8.5 8.5z", "M18 14.5A7 7 0 1 1 9.5 6", "M14 4h6v6", "M20 4l-8 8"),
        "gotback" to listOf("f:M18 14.5A7 7 0 1 1 9.5 6l8.5 8.5z", "M18 14.5A7 7 0 1 1 9.5 6", "M12 6v6h6", "M20 4l-8 8"),
        "paidback" to listOf("f:M3 10.5h18V17a1.5 1.5 0 0 1-1.5 1.5h-15A1.5 1.5 0 0 1 3 17z", "M4.5 5.5h15A1.5 1.5 0 0 1 21 7v10a1.5 1.5 0 0 1-1.5 1.5h-15A1.5 1.5 0 0 1 3 17V7a1.5 1.5 0 0 1 1.5-1.5z", "M3 10.5h18", "M7 14.8h3"),
        "health" to listOf("f:M12 20s-7.5-4.6-7.5-10.2A4.2 4.2 0 0 1 12 7.2a4.2 4.2 0 0 1 7.5 2.6C19.5 15.4 12 20 12 20z", "M12 20s-7.5-4.6-7.5-10.2A4.2 4.2 0 0 1 12 7.2a4.2 4.2 0 0 1 7.5 2.6C19.5 15.4 12 20 12 20z", "M8 12.5h2l1-2 2 4 1-2h2"),
        "stationery" to listOf("f:M4 20v-4.5L14.5 5 19 9.5 8.5 20z", "M4 20v-4.5L14.5 5 19 9.5 8.5 20z", "M12.5 7l4.5 4.5", "M4 20h16"),
        "other" to listOf("f:M12 3c.7 5 2.5 7.4 8 9-5.5 1.6-7.3 4-8 9-.7-5-2.5-7.4-8-9 5.5-1.6 7.3-4 8-9z", "M12 3c.7 5 2.5 7.4 8 9-5.5 1.6-7.3 4-8 9-.7-5-2.5-7.4-8-9 5.5-1.6 7.3-4 8-9z"),
        "coffee" to listOf("f:M5 9h11v5a5 5 0 0 1-5 5h-1a5 5 0 0 1-5-5z", "M5 9h11v5a5 5 0 0 1-5 5h-1a5 5 0 0 1-5-5z", "M16 10.5h1.5a2.5 2.5 0 0 1 0 5H16", "M9 3.5v2.5", "M12.5 3.5v2.5"),
        "pizza" to listOf("f:M12 21L3.5 6.5a14 14 0 0 1 17 0z", "M12 21L3.5 6.5a14 14 0 0 1 17 0z", "M5.5 9.8a10 10 0 0 1 13 0", "M10 12.5h.01", "M13.5 15h.01"),
        "drink" to listOf("f:M6.5 8h11l-1 3.5a4.5 4.5 0 0 1-9 0z", "M6 4h12l-1.5 7a4.5 4.5 0 0 1-9 0z", "M12 15.5V20", "M8.5 20h7"),
        "fuel" to listOf("f:M6 4h7a1 1 0 0 1 1 1v15H5V5a1 1 0 0 1 1-1z", "M6 4h7a1 1 0 0 1 1 1v15H5V5a1 1 0 0 1 1-1z", "M4 20h11", "M7.5 8h4", "M14 10h2a1 1 0 0 1 1 1v5a1.5 1.5 0 0 0 3 0V8.5L18 6.5"),
        "bill" to listOf("f:M6 3h12v18l-2-1.5-2 1.5-2-1.5-2 1.5-2-1.5L6 21z", "M6 3h12v18l-2-1.5-2 1.5-2-1.5-2 1.5-2-1.5L6 21z", "M9 8h6", "M9 12h6", "M9 16h3"),
        "home" to listOf("f:M4 11l8-7 8 7v9H4z", "M4 11l8-7 8 7v9H4z", "M10 20v-5h4v5"),
        "phone" to listOf("f:M8 3h8a1 1 0 0 1 1 1v16a1 1 0 0 1-1 1H8a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1z", "M8 3h8a1 1 0 0 1 1 1v16a1 1 0 0 1-1 1H8a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1z", "M11 18h2"),
        "game" to listOf("f:M7 8h10a4 4 0 0 1 4 4v1.2a2.8 2.8 0 0 1-5 1.7L14.6 13H9.4L8 14.9a2.8 2.8 0 0 1-5-1.7V12a4 4 0 0 1 4-4z", "M7 8h10a4 4 0 0 1 4 4v1.2a2.8 2.8 0 0 1-5 1.7L14.6 13H9.4L8 14.9a2.8 2.8 0 0 1-5-1.7V12a4 4 0 0 1 4-4z", "M7.5 9.5v3", "M6 11h3", "M16 10.5h.01", "M17.5 12h.01"),
        "ticket" to listOf("f:M4 7h16v3a2 2 0 0 0 0 4v3H4v-3a2 2 0 0 0 0-4z", "M4 7h16v3a2 2 0 0 0 0 4v3H4v-3a2 2 0 0 0 0-4z", "M14.5 7v1.5", "M14.5 11.2v1.6", "M14.5 15.5V17"),
        "book" to listOf("f:M4 5a1 1 0 0 1 1-1h5a2 2 0 0 1 2 2v14a2 2 0 0 0-2-2H4z", "M4 5a1 1 0 0 1 1-1h5a2 2 0 0 1 2 2v14a2 2 0 0 0-2-2H4z", "M20 5a1 1 0 0 0-1-1h-5a2 2 0 0 0-2 2v14a2 2 0 0 1 2-2h6z"),
        "trip" to listOf("f:M12 4c2.5 2.5 2.5 13.5 0 16-2.5-2.5-2.5-13.5 0-16z", "M20 12a8 8 0 1 1-16 0a8 8 0 1 1 16 0z", "M4 12h16", "M12 4c2.5 2.5 2.5 13.5 0 16-2.5-2.5-2.5-13.5 0-16z"),
        "fitness" to listOf("f:M9 10h6v4H9z", "M5.5 8.5v7", "M9 6v12", "M15 6v12", "M18.5 8.5v7", "M9 12h6", "M3 12h2.5", "M18.5 12H21"),
        "clothes" to listOf("f:M8 4l-5 3 2 4 2-1v10h10V10l2 1 2-4-5-3a4 4 0 0 1-8 0z", "M8 4l-5 3 2 4 2-1v10h10V10l2 1 2-4-5-3a4 4 0 0 1-8 0z"),
        "bolt" to listOf("f:M13 3L5 13h6l-1 8 8-10h-6z", "M13 3L5 13h6l-1 8 8-10h-6z"),
        "school" to listOf("f:M2.5 9L12 4.5 21.5 9 12 13.5z", "M2.5 9L12 4.5 21.5 9 12 13.5z", "M6.5 11v5c3 2.5 8 2.5 11 0v-5", "M21.5 9v5"),
        "heart" to listOf("f:M12 20s-7.5-4.6-7.5-10.2A4.2 4.2 0 0 1 12 7.2a4.2 4.2 0 0 1 7.5 2.6C19.5 15.4 12 20 12 20z", "M12 20s-7.5-4.6-7.5-10.2A4.2 4.2 0 0 1 12 7.2a4.2 4.2 0 0 1 7.5 2.6C19.5 15.4 12 20 12 20z"),
        "cart" to listOf("f:M6.2 7H20l-2.5 8h-10z", "M3 4h2l2.5 11h10L20 7H6.2", "M9 19.5h.01", "M17 19.5h.01"),

        // ---- money in ----
        "income" to listOf("f:M4 8h16v11H4z", "M4 8h16v11H4z", "M9 8V5h6v3", "M4 13h16"),
        "debt" to listOf("f:M4 14h4.5l1 2h5l1-2H20v4a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2z", "M4 14v4a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-4", "M4 14h4.5l1 2h5l1-2H20", "M12 3.5v8", "M8.5 8.5L12 12l3.5-3.5"),
        "gift" to listOf("f:M4 10h16v10H4z", "M4 10h16v10H4z", "M3 7h18v3H3z", "M12 7v13", "M12 7c-1-3-5-3.2-4-.2", "M12 7c1-3 5-3.2 4-.2"),
        "wallet" to listOf("f:M4 7v10a2 2 0 0 0 2 2h14V9H6a2 2 0 0 1-2-2z", "M4 7a2 2 0 0 1 2-2h11v4", "M4 7v10a2 2 0 0 0 2 2h14V9H6a2 2 0 0 1-2-2z", "M16.5 14h.01"),
        "coins" to listOf("f:M4 7c0-1.7 3.6-3 8-3s8 1.3 8 3-3.6 3-8 3-8-1.3-8-3z", "M4 7c0-1.7 3.6-3 8-3s8 1.3 8 3-3.6 3-8 3-8-1.3-8-3z", "M4 7v5c0 1.7 3.6 3 8 3s8-1.3 8-3V7", "M4 12v5c0 1.7 3.6 3 8 3s8-1.3 8-3v-5"),

        // ---- kinds of spending (the coach) ----
        "brick" to listOf("f:M4 6h16v6H4z", "M4 6h16v12H4z", "M4 12h16", "M10 6v6", "M14 12v6"),
        "scale" to listOf("f:M2.5 13h5a2.5 2.5 0 0 1-5 0zM16.5 13h5a2.5 2.5 0 0 1-5 0z", "M12 4v16", "M8 20h8", "M5 7h14", "M5 7l-2.5 6h5z", "M19 7l-2.5 6h5z"),
        "candy" to listOf("f:M8.5 12a3.5 3.5 0 1 0 7 0a3.5 3.5 0 1 0-7 0z", "M8.5 12a3.5 3.5 0 1 0 7 0a3.5 3.5 0 1 0-7 0z", "M8.5 12L4 8.5v7z", "M15.5 12l4.5-3.5v7z"),
        "pin" to listOf("f:M8 4h8l-1 6 3 3v2H6v-2l3-3z", "M8 4h8l-1 6 3 3v2H6v-2l3-3z", "M12 15v6"),
        "leaf" to listOf("f:M6 19c0-8 5-14 14-14 0 9.5-5.5 14.5-14 14z", "M6 19c0-8 5-14 14-14 0 9.5-5.5 14.5-14 14z", "M4 21l9-9"),

        // ---- navigation & interface ----
        "add" to listOf("M12 5v14", "M5 12h14"),
        "budgets" to listOf("f:M4 16a8 8 0 1 1 16 0z", "M4 16a8 8 0 1 1 16 0", "M12 16l3.5-4.5", "M4 19.5h16"),
        "history" to listOf("f:M3 5h3v3H3zM3 10.5h3v3H3zM3 16h3v3H3z", "M10 6.5h11", "M10 12h11", "M10 17.5h7", "M3 5h3v3H3z", "M3 10.5h3v3H3z", "M3 16h3v3H3z"),
        "people" to listOf("f:M9 11a3.5 3.5 0 1 0 0-7a3.5 3.5 0 0 0 0 7z", "M9 11a3.5 3.5 0 1 0 0-7a3.5 3.5 0 0 0 0 7z", "M3 20a6 6 0 0 1 12 0", "M15.5 4.3a3.5 3.5 0 0 1 0 6.4", "M18 14.4a6 6 0 0 1 3 5.6"),
        "report" to listOf("f:M5 13h3v7H5zM10.5 7h3v13h-3zM16 10h3v10h-3z", "M5 13h3v7H5z", "M10.5 7h3v13h-3z", "M16 10h3v10h-3z"),
        "profile" to listOf("f:M12 12a4 4 0 1 0 0-8a4 4 0 0 0 0 8z", "M12 12a4 4 0 1 0 0-8a4 4 0 0 0 0 8z", "M4 21a8 8 0 0 1 16 0"),
        "settings" to listOf("M4 7h9", "M18 7h2", "M4 17h3", "M12 17h8", "f:M13 4.5h5v5h-5zM7 14.5h5v5H7z", "M13 4.5h5v5h-5z", "M7 14.5h5v5H7z"),
        "check" to listOf("M5 12.5l4.5 4.5L19 7.5"),
        "checkCircle" to listOf("f:M21 12a9 9 0 1 1-18 0a9 9 0 1 1 18 0z", "M21 12a9 9 0 1 1-18 0a9 9 0 1 1 18 0z", "M8 12.3l2.8 2.8L16.2 9.5"),
        "warn" to listOf("f:M12 4l9 16H3z", "M12 4l9 16H3z", "M12 10v4", "M12 17h.01"),
        "alert" to listOf("f:M21 12a9 9 0 1 1-18 0a9 9 0 1 1 18 0z", "M21 12a9 9 0 1 1-18 0a9 9 0 1 1 18 0z", "M12 7.5v5.5", "M12 16.5h.01"),
        "repeat" to listOf("M4 12a8 8 0 0 1 13.7-5.6L20 9", "M20 4v5h-5", "M20 12a8 8 0 0 1-13.7 5.6L4 15", "M4 20v-5h5"),
        "skip" to listOf("f:M6 6l8 6-8 6z", "M6 6l8 6-8 6z", "M18 6v12"),
        "note" to listOf("f:M5 4h10l4 4v12H5z", "M5 4h10l4 4v12H5z", "M15 4v4h4", "M8 13h8", "M8 17h5"),
        "calendar" to listOf("f:M4 6h16v4H4z", "M4 6h16v14H4z", "M4 10h16", "M8 3v4", "M16 3v4"),
        "flame" to listOf("f:M12 3c1 3 5 5 5 10a5 5 0 0 1-10 0c0-2.5 1.5-4 2.5-5 .5 2 1.5 3 2.5 3 0-3-1-5 0-8z", "M12 3c1 3 5 5 5 10a5 5 0 0 1-10 0c0-2.5 1.5-4 2.5-5 .5 2 1.5 3 2.5 3 0-3-1-5 0-8z"),
        "trophy" to listOf("f:M8 4h8v5a4 4 0 0 1-8 0z", "M8 4h8v5a4 4 0 0 1-8 0z", "M8 6H5a3 3 0 0 0 3 4", "M16 6h3a3 3 0 0 1-3 4", "M12 13v4", "M9 20.5h6", "M10 17h4v3.5h-4z"),
        "star" to listOf("f:M12 3.5l2.6 5.4 5.9.8-4.3 4.1 1 5.9L12 16.9l-5.2 2.8 1-5.9-4.3-4.1 5.9-.8z", "M12 3.5l2.6 5.4 5.9.8-4.3 4.1 1 5.9L12 16.9l-5.2 2.8 1-5.9-4.3-4.1 5.9-.8z"),
        "trendUp" to listOf("M3 17l6-6 4 4 8-8", "M15 7h6v6"),
        "trendDown" to listOf("M3 7l6 6 4-4 8 8", "M15 17h6v-6"),
        "compass" to listOf("f:M15.5 8.5l-2 5-5 2 2-5z", "M21 12a9 9 0 1 1-18 0a9 9 0 1 1 18 0z", "M15.5 8.5l-2 5-5 2 2-5z"),
        "clock" to listOf("f:M21 12a9 9 0 1 1-18 0a9 9 0 1 1 18 0z", "M21 12a9 9 0 1 1-18 0a9 9 0 1 1 18 0z", "M12 7v5l3.5 2"),
        "infinity" to listOf("M12 12c-2-3-7-3.5-7 0s5 3 7 0 7-3.5 7 0-5 3-7 0z"),
        "backspace" to listOf("f:M8.5 5H20a1 1 0 0 1 1 1v12a1 1 0 0 1-1 1H8.5L2.5 12z", "M8.5 5H20a1 1 0 0 1 1 1v12a1 1 0 0 1-1 1H8.5L2.5 12z", "M11.5 9.5l5 5", "M16.5 9.5l-5 5"),
        "caretDown" to listOf("M7 10l5 5 5-5"),
        "chevLeft" to listOf("M15 5l-7 7 7 7"),
        "chevRight" to listOf("M9 5l7 7-7 7"),
        "arrowOut" to listOf("M7 17L17 7", "M9 7h8v8"),
        "arrowIn" to listOf("M17 7L7 17", "M15 17H7V9"),
        "minus" to listOf("M5 12h14"),
        "moon" to listOf("f:M20 14.5A8 8 0 0 1 9.5 4a8 8 0 1 0 10.5 10.5z", "M20 14.5A8 8 0 0 1 9.5 4a8 8 0 1 0 10.5 10.5z"),
        "smile" to listOf("f:M21 12a9 9 0 1 1-18 0a9 9 0 1 1 18 0z", "M21 12a9 9 0 1 1-18 0a9 9 0 1 1 18 0z", "M8.5 14.5a4.5 4.5 0 0 0 7 0", "M9 9.5h.01", "M15 9.5h.01"),
        "edit" to listOf("M4 20v-4.5L14.5 5 19 9.5 8.5 20z", "M12.5 7l4.5 4.5"),
    )

    /** Glyphs you can pick for a category in Settings, in picker order. */
    val categoryChoices = listOf(
        "food", "snack", "coffee", "pizza", "drink", "social", "travel", "fuel", "trip",
        "shopping", "clothes", "cart", "subscription", "phone", "bill", "bolt", "home", "invest",
        "health", "fitness", "stationery", "book", "school", "game", "ticket", "gift", "heart",
        "lent", "paidback", "gotback", "debt", "income", "wallet", "coins", "other",
    )

    private val cache = HashMap<String, ImageVector>()

    /** The vector for [key], or the "other" sparkle if there's no such glyph. */
    fun vector(key: String): ImageVector = cache.getOrPut(key) {
        val d = paths[key] ?: paths.getValue("other")
        ImageVector.Builder(name = key, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .apply {
                d.forEach { p ->
                    if (p.startsWith("f:")) {
                        addPath(addPathNodes(p.removePrefix("f:")), fill = SolidColor(Color.Black), fillAlpha = 0.2f)
                    } else {
                        addPath(
                            addPathNodes(p),
                            stroke = SolidColor(Color.Black),
                            strokeLineWidth = 1.8f,
                            strokeLineCap = StrokeCap.Round,
                            strokeLineJoin = StrokeJoin.Round,
                        )
                    }
                }
            }
            .build()
    }

    fun exists(key: String) = key in paths

    /**
     * Categories made before the glyphs existed stored an emoji. They keep working: each old
     * emoji maps to its glyph here, so no database change is needed.
     */
    private val fromEmoji = mapOf(
        "🍔" to "food", "🍿" to "snack", "🎉" to "social", "🚕" to "travel", "🛍" to "shopping",
        "📺" to "subscription", "🧾" to "bill", "📈" to "invest", "💳" to "paidback", "💊" to "health",
        "✏" to "stationery", "✨" to "other", "💼" to "income", "📥" to "debt", "🎁" to "gift",
        "💰" to "wallet", "☕" to "coffee", "🍕" to "pizza", "🍻" to "drink", "⛽" to "fuel",
        "🏠" to "home", "📱" to "phone", "🎮" to "game", "🎬" to "ticket", "📚" to "book",
        "✈" to "trip", "💪" to "fitness", "🐶" to "heart", "👕" to "clothes", "🔁" to "repeat",
    )

    /** A glyph for a category: its own key, else its person flow, else its old emoji, else its name. */
    fun forCategory(c: Category): String {
        val stored = c.emoji.replace("️", "").trim()
        if (exists(stored)) return stored
        when (c.personFlow) {
            PersonFlow.LENT -> return "lent"
            PersonFlow.GOT_BACK -> return "gotback"
            PersonFlow.BORROWED -> return "debt"
            PersonFlow.REPAID -> return "paidback"
            null -> Unit
        }
        fromEmoji[stored]?.let { return it }
        val n = c.name.lowercase()
        fun has(vararg w: String) = w.any { it in n }
        return when {
            has("food", "meal", "grocer") -> "food"
            has("snack") -> "snack"
            has("coffee", "tea", "chai") -> "coffee"
            has("travel", "cab", "taxi", "uber", "metro", "bus") -> "travel"
            has("fuel", "petrol") -> "fuel"
            has("shop") -> "shopping"
            has("subscri", "netflix", "spotify") -> "subscription"
            has("sip", "invest", "mutual") -> "invest"
            has("health", "medic", "doctor") -> "health"
            has("rent", "home", "house") -> "home"
            has("bill", "electric") -> "bill"
            has("gift") -> "gift"
            has("income", "salary") -> "income"
            else -> if (c.isIncome) "wallet" else "other"
        }
    }
}

/** A glyph by key, tinted [tint] (defaults to the surrounding text colour). */
@Composable
fun Glyph(key: String, modifier: Modifier = Modifier, tint: Color = LocalContentColor.current, size: Dp = 22.dp) {
    Icon(Glyphs.vector(key), contentDescription = null, tint = tint, modifier = modifier.size(size))
}

/** A category's glyph on a soft square of its own colour: the app's standard category badge. */
@Composable
fun CategoryBadge(category: Category?, size: Dp = 40.dp, strong: Boolean = false) {
    val index = category?.colorIndex ?: 0
    GlyphBadge(
        key = category?.let(Glyphs::forCategory) ?: "other",
        tint = categoryInk(index),
        background = categoryColor(index).copy(alpha = if (strong) 0.26f else 0.16f),
        size = size,
    )
}

/** Any glyph on a soft rounded square. */
@Composable
fun GlyphBadge(key: String, tint: Color, background: Color = tint.copy(alpha = 0.14f), size: Dp = 40.dp) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size * 0.32f)).background(background),
        contentAlignment = Alignment.Center,
    ) {
        Glyph(key, tint = tint, size = size * 0.56f)
    }
}
