package com.knowyourbills.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.knowyourbills.app.domain.Insights
import com.knowyourbills.app.domain.Money
import com.knowyourbills.app.ui.Glyph
import com.knowyourbills.app.ui.GlyphBadge
import com.knowyourbills.app.ui.HistoryData
import com.knowyourbills.app.ui.SectionHead
import com.knowyourbills.app.ui.SheetButton
import com.knowyourbills.app.ui.SheetPage
import com.knowyourbills.app.ui.sheetItem
import com.knowyourbills.app.ui.theme.CardInk
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontStyle
import com.knowyourbills.app.ui.theme.heroBrush
import com.knowyourbills.app.ui.theme.positive
import com.knowyourbills.app.ui.theme.warning
import com.knowyourbills.app.ui.PreviewData
import com.knowyourbills.app.ui.TextDialog
import com.knowyourbills.app.ui.UiState
import com.knowyourbills.app.ui.soft
import com.knowyourbills.app.ui.theme.KnowTheme
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

/** You: your name, how long you've been tracking, and a few all-time numbers. */
@Composable
fun ProfileScreen(state: UiState, history: HistoryData, name: String, onName: (String) -> Unit, onOpenReport: () -> Unit, onMenu: () -> Unit = {}) {
    var editing by remember { mutableStateOf(false) }
    ProfileLayout(state, history, name, onEditName = { editing = true }, onOpenReport = onOpenReport, onMenu = onMenu)
    if (editing) {
        TextDialog(
            title = "Your name",
            initial = name,
            label = "e.g. Riya",
            onDismiss = { editing = false },
            onSave = {
                onName(it)
                editing = false
            },
        )
    }
}

/** Initials for the avatar: "Riya Sharma" → "RS", blank → "" (callers show a glyph instead). */
fun initials(name: String): String =
    name.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }

@Composable
private fun ProfileLayout(
    state: UiState,
    history: HistoryData,
    name: String,
    onEditName: () -> Unit,
    onOpenReport: () -> Unit,
    onMenu: () -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    val first = history.firstMonth
    val stats = remember(history, state.month) { profileStats(history, state.month) }
    SheetPage(
        title = name.ifBlank { "Your profile" },
        subtitle = first?.let { "Tracking since ${it.month.getDisplayName(TextStyle.FULL, Locale.getDefault())} ${it.year}" } ?: "Just getting started",
        onMenu = onMenu,
        art = {
            // Your initials on a glowing ring, in place of a picture.
            Box(
                Modifier
                    .size(84.dp)
                    .border(3.dp, Brush.sweepGradient(listOf(Color(0xFFFFC46B), Color(0xFFFF7AAE), Color(0xFF8FD9CC), Color(0xFFFFC46B))), CircleShape)
                    .padding(6.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center,
            ) {
                if (name.isBlank()) Glyph("profile", tint = Color.White, size = 38.dp)
                else Text(initials(name), fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        },
        header = {
            Surface(onClick = onEditName, shape = CircleShape, color = Color.White.copy(alpha = 0.18f), modifier = Modifier.padding(top = 14.dp)) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Glyph("edit", tint = Color.White, size = 16.dp)
                    Spacer(Modifier.width(6.dp))
                    Text(if (name.isBlank()) "Add your name" else "Edit name", style = MaterialTheme.typography.labelLarge, color = Color.White)
                }
            }
        },
        bottomAction = { SheetButton("See this month's performance", "report", onOpenReport) },
    ) {
        // The streak gets the spotlight: it's the habit that makes the rest work.
        sheetItem { StreakHero(stats.streak) }
        sheetItem { SectionHead("star", "Your numbers") }
        sheetItem {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile("history", colors.primary, stats.entries.toString(), "entries", Modifier.weight(1f))
                    StatTile("calendar", colors.tertiary, stats.months.toString(), if (stats.months == 1) "month" else "months", Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile("coins", colors.positive, Money.format(stats.keptPaise), "kept, all time", Modifier.weight(1f))
                    StatTile("arrowOut", colors.secondary, Money.format(stats.spentPaise), "spent, all time", Modifier.weight(1f))
                }
            }
        }
        stats.best?.let { (month, rate) ->
            sheetItem { SectionHead("trophy", "Best month") }
            sheetItem {
                Surface(shape = MaterialTheme.shapes.large, color = Color.Transparent, modifier = Modifier.fillMaxWidth().soft()) {
                    Row(
                        Modifier.background(Brush.linearGradient(listOf(Color(0xFFFFE3A8), Color(0xFFFFC9DD)))).padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GlyphBadge("trophy", tint = CardInk, background = Color.White.copy(alpha = 0.6f), size = 52.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "${month.month.getDisplayName(TextStyle.FULL, Locale.getDefault())} ${month.year}",
                                style = MaterialTheme.typography.titleLarge,
                                fontStyle = FontStyle.Italic,
                                fontWeight = FontWeight.ExtraBold,
                                color = CardInk,
                            )
                            Text("You kept ${(rate * 100).roundToInt()}% of your money", style = MaterialTheme.typography.bodyMedium, color = CardInk.copy(alpha = 0.75f))
                        }
                    }
                }
            }
        }
    }
}

/** The day streak, big, with a flame and a week of dots. */
@Composable
private fun StreakHero(streak: Int) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.large, color = Color.Transparent, modifier = Modifier.fillMaxWidth().soft()) {
        Row(
            Modifier.background(Brush.linearGradient(listOf(Color(0xFFFFB48A), Color(0xFFFF7AAE)))).padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("DAY STREAK", style = MaterialTheme.typography.labelMedium, letterSpacing = 1.5.sp, color = Color.White.copy(alpha = 0.85f))
                Text(streak.toString(), style = MaterialTheme.typography.displayMedium, fontStyle = FontStyle.Italic, fontWeight = FontWeight.ExtraBold, color = Color.White)
                Text(
                    when {
                        streak == 0 -> "Log something today to start one."
                        streak < 7 -> "${7 - streak} more ${if (7 - streak == 1) "day" else "days"} to a full week."
                        else -> "A full week and counting. Keep it going."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.9f),
                )
                Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(7) { i ->
                        Box(Modifier.size(14.dp).clip(CircleShape).background(if (i < minOf(streak, 7)) Color.White else Color.White.copy(alpha = 0.3f)))
                    }
                }
            }
            Box(Modifier.size(84.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) {
                Glyph("flame", tint = Color.White, size = 48.dp)
            }
        }
    }
}

@Composable
private fun StatTile(glyph: String, accent: androidx.compose.ui.graphics.Color, value: String, label: String, modifier: Modifier) {
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerLowest, modifier = modifier.soft(MaterialTheme.shapes.medium, 6.dp)) {
        Column(Modifier.padding(14.dp)) {
            GlyphBadge(glyph, tint = accent, size = 32.dp)
            Spacer(Modifier.height(10.dp))
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private data class ProfileStats(
    val entries: Int,
    /** Days in a row, up to today (or yesterday), with at least one entry you logged yourself. */
    val streak: Int,
    val months: Int,
    val spentPaise: Long,
    val keptPaise: Long,
    /** The month you kept the biggest share of your money, and that share. Finished months only. */
    val best: Pair<YearMonth, Float>?,
)

private fun profileStats(history: HistoryData, current: YearMonth): ProfileStats {
    val first = history.firstMonth ?: return ProfileStats(0, 0, 0, 0, 0, null)
    val months = Insights.monthsBetween(first, current)
    val summaries = months.map { Insights.summarize(it, history.entries, history.incomes) }

    val zone = ZoneId.systemDefault()
    val days = history.txns.filter { it.recurringId == null }
        .mapTo(HashSet()) { Instant.ofEpochMilli(it.timestamp).atZone(zone).toLocalDate() }
    var day = LocalDate.now().let { if (it in days) it else it.minusDays(1) }
    var streak = 0
    while (day in days) { streak++; day = day.minusDays(1) }

    return ProfileStats(
        entries = history.txns.size,
        streak = streak,
        months = months.size,
        spentPaise = summaries.sumOf { it.spentPaise },
        keptPaise = summaries.sumOf { it.savedPaise },
        best = summaries.filter { it.month < current }
            .mapNotNull { s -> s.savingsRate?.let { s.month to it } }
            .maxByOrNull { it.second },
    )
}

@Preview(name = "Profile", showBackground = true, widthDp = 400, heightDp = 860)
@Composable
private fun ProfilePreview() {
    KnowTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            ProfileLayout(PreviewData.state, PreviewData.history, "Riya Sharma", {}, {})
        }
    }
}
