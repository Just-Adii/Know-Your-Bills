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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.knowyourbills.app.domain.Insights
import com.knowyourbills.app.domain.Money
import com.knowyourbills.app.ui.HistoryData
import com.knowyourbills.app.ui.PreviewData
import com.knowyourbills.app.ui.TextDialog
import com.knowyourbills.app.ui.UiState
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
fun ProfileScreen(state: UiState, history: HistoryData, name: String, onName: (String) -> Unit, onOpenReport: () -> Unit) {
    var editing by remember { mutableStateOf(false) }
    ProfileLayout(state, history, name, onEditName = { editing = true }, onOpenReport = onOpenReport)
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

/** Initials for the avatar: "Riya Sharma" → "RS", blank → "🙂". */
fun initials(name: String): String =
    name.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "🙂" }

@Composable
private fun ProfileLayout(state: UiState, history: HistoryData, name: String, onEditName: () -> Unit, onOpenReport: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val first = history.firstMonth
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header: a big avatar on a soft green glow.
        Surface(shape = MaterialTheme.shapes.large, color = colors.surfaceContainerLowest, modifier = Modifier.fillMaxWidth()) {
            Column(
                Modifier
                    .background(Brush.verticalGradient(listOf(colors.primaryContainer, colors.surfaceContainerLowest)))
                    .padding(vertical = 28.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.size(88.dp).clip(CircleShape).background(colors.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(initials(name), fontSize = 34.sp, fontWeight = FontWeight.Bold, color = colors.onPrimary)
                }
                Spacer(Modifier.height(12.dp))
                TextButton(onClick = onEditName) {
                    Text(
                        name.ifBlank { "Add your name ✏️" },
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface,
                    )
                }
                Text(
                    first?.let { "Tracking since ${it.month.getDisplayName(TextStyle.FULL, Locale.getDefault())} ${it.year}" }
                        ?: "Just getting started",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
            }
        }

        val stats = remember(history, state.month) { profileStats(history, state.month) }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile("🧾", stats.entries.toString(), "entries", Modifier.weight(1f))
            StatTile("🔥", stats.streak.toString(), "day streak", Modifier.weight(1f))
            StatTile("🗓️", stats.months.toString(), if (stats.months == 1) "month" else "months", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile("💰", Money.format(stats.keptPaise), "kept, all time", Modifier.weight(1f))
            StatTile("💸", Money.format(stats.spentPaise), "spent, all time", Modifier.weight(1f))
        }
        stats.best?.let { (month, rate) ->
            Surface(shape = MaterialTheme.shapes.large, color = colors.surfaceContainerLowest, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("🌟", fontSize = 28.sp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Best month", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                        Text(
                            "${month.month.getDisplayName(TextStyle.FULL, Locale.getDefault())} ${month.year}: kept ${(rate * 100).roundToInt()}%",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
        FilledTonalButton(onClick = onOpenReport, modifier = Modifier.fillMaxWidth()) { Text("📊  See this month's performance") }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun StatTile(emoji: String, value: String, label: String, modifier: Modifier) {
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerLowest, modifier = modifier) {
        Column(Modifier.padding(14.dp)) {
            Text(emoji, fontSize = 20.sp)
            Spacer(Modifier.height(6.dp))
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
