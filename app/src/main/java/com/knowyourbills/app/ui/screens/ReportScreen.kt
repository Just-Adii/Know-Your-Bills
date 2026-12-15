package com.knowyourbills.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.knowyourbills.app.data.Category
import com.knowyourbills.app.domain.EntryKind
import com.knowyourbills.app.domain.Insights
import com.knowyourbills.app.domain.MonthSummary
import com.knowyourbills.app.domain.Money
import com.knowyourbills.app.domain.Overspend
import com.knowyourbills.app.domain.Verdict
import com.knowyourbills.app.ui.ChartPalette
import com.knowyourbills.app.ui.ChartRest
import com.knowyourbills.app.ui.Donut
import com.knowyourbills.app.ui.EmptyState
import com.knowyourbills.app.ui.HistoryData
import com.knowyourbills.app.ui.MonthBar
import com.knowyourbills.app.ui.MonthBars
import com.knowyourbills.app.ui.PreviewData
import com.knowyourbills.app.ui.Slice
import com.knowyourbills.app.ui.UiState
import com.knowyourbills.app.ui.theme.KnowTheme
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** At most this many named slices; the rest fold into one grey "Rest" slice. */
private const val MAX_SLICES = 6

/**
 * Performance: how a month went. A verdict, where the money went (donut), which limits broke and
 * how often, the last six months side by side, and a few plain-English habits.
 */
@Composable
fun ReportScreen(state: UiState, history: HistoryData) {
    var monthText by rememberSaveable { mutableStateOf(state.month.toString()) }
    val month = YearMonth.parse(monthText)
    val first = history.firstMonth
    if (!history.loaded) return
    if (first == null) {
        EmptyState("📊", "Your report starts here", "Log a few spends on ➕ Add and your month's story shows up here.")
        return
    }
    ReportLayout(state, history, month, first, onMonth = { monthText = it.toString() })
}

@Composable
private fun ReportLayout(
    state: UiState,
    history: HistoryData,
    month: YearMonth,
    first: YearMonth,
    onMonth: (YearMonth) -> Unit,
) {
    val limits = remember(state.categoryById) {
        state.categoryById.values.mapNotNull { c -> c.monthlyLimitPaise?.let { c.id to it } }.toMap()
    }
    // Six months ending at the chosen one (fewer if you started recently).
    val months = remember(month, first) { Insights.monthsBetween(maxOf(first, month.minusMonths(5)), month) }
    val summaries = remember(history, months) { months.map { Insights.summarize(it, history.entries, history.incomes) } }
    val summary = summaries.last()
    val previous = remember(history, month) {
        if (month > first) Insights.summarize(month.minusMonths(1), history.entries, history.incomes) else null
    }
    val overspends = remember(summary, limits) { Insights.overspends(summary, limits) }
    val verdict = Insights.verdict(summary, overspends)
    val isCurrent = month == state.month

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { MonthSwitcher(month, canBack = month > first, canForward = month < state.month, onMonth) }
        item { VerdictCard(verdict, summary, isCurrent) }
        if (summary.spentPaise > 0) item { WhereItWent(summary, state.categoryById) }
        item { LimitsCard(overspends, limits.isNotEmpty(), state.categoryById, summaries) }
        if (summaries.size > 1) {
            item {
                TrendCard(summaries, selected = summaries.lastIndex) { i -> onMonth(summaries[i].month) }
            }
        }
        val habits = habits(summary, previous, history, state.categoryById, isCurrent)
        if (habits.isNotEmpty()) item { HabitsCard(habits) }
    }
}

@Composable
private fun MonthSwitcher(month: YearMonth, canBack: Boolean, canForward: Boolean, onMonth: (YearMonth) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = { onMonth(month.minusMonths(1)) }, enabled = canBack) { Text("‹", style = MaterialTheme.typography.titleLarge) }
        Text(
            "${month.month.getDisplayName(TextStyle.FULL, Locale.getDefault())} ${month.year}",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        TextButton(onClick = { onMonth(month.plusMonths(1)) }, enabled = canForward) { Text("›", style = MaterialTheme.typography.titleLarge) }
    }
}

@Composable
private fun ReportCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier.fillMaxWidth(),
    ) { Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content) }
}

@Composable
private fun CardTitle(text: String, subtitle: String? = null) {
    Column {
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (subtitle != null) {
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** The headline: one emoji + word, then the numbers behind it. */
@Composable
private fun VerdictCard(verdict: Verdict, s: MonthSummary, isCurrent: Boolean) {
    val colors = MaterialTheme.colorScheme
    val (bg, fg) = when (verdict) {
        Verdict.GREAT, Verdict.ON_TRACK -> colors.primaryContainer to colors.onPrimaryContainer
        Verdict.TIGHT -> colors.secondaryContainer to colors.onSecondaryContainer
        Verdict.OVER -> colors.errorContainer to colors.onErrorContainer
        Verdict.QUIET -> colors.surfaceContainer to colors.onSurface
    }
    Surface(shape = MaterialTheme.shapes.large, color = bg, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            Text(
                "${verdict.emoji}  ${verdict.title}" + if (isCurrent && verdict != Verdict.QUIET) " so far" else "",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = fg,
            )
            if (verdict == Verdict.QUIET) return@Column
            Spacer(Modifier.height(6.dp))
            val kept = s.savedPaise
            Text(
                buildString {
                    append("Spent ${Money.format(s.spentPaise)} of ${Money.format(s.inPaise)}. ")
                    append(if (kept >= 0) "You kept ${Money.format(kept)}" else "That's ${Money.format(-kept)} more than you had")
                    s.savingsRate?.takeIf { kept > 0 }?.let { append(" (${(it * 100).roundToInt()}%)") }
                    append(".")
                },
                style = MaterialTheme.typography.bodyMedium,
                color = fg.copy(alpha = 0.85f),
            )
            if (s.inPaise > 0) {
                Spacer(Modifier.height(12.dp))
                val used = (s.spentPaise.toFloat() / s.inPaise).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { used },
                    color = fg,
                    trackColor = fg.copy(alpha = 0.15f),
                    drawStopIndicator = {},
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                )
            }
        }
    }
}

/** Donut + a legend that names every slice (colour is never the only way to tell them apart). */
@Composable
private fun WhereItWent(s: MonthSummary, categoryById: Map<Long, Category>) {
    val named = s.byCategory.take(MAX_SLICES)
    val restPaise = s.byCategory.drop(MAX_SLICES).sumOf { it.second }
    val rows = named.mapIndexed { i, (id, paise) ->
        val c = categoryById[id]
        Triple("${c?.emoji ?: "•"} ${c?.name ?: "Deleted"}", paise, ChartPalette[i])
    } + if (restPaise > 0) listOf(Triple("Everything else", restPaise, ChartRest)) else emptyList()

    ReportCard {
        CardTitle("Where your money went")
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Donut(rows.map { Slice(it.second, it.third) }, Modifier.size(190.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(Money.format(s.spentPaise), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("spent", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        rows.forEach { (label, paise, color) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(color))
                Spacer(Modifier.width(10.dp))
                Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(
                    "${(100f * paise / s.spentPaise).roundToInt()}%",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(end = 12.dp),
                )
                Text(Money.format(paise), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** Which limits broke this month, by how much, and whether it keeps happening. */
@Composable
private fun LimitsCard(
    overspends: List<Overspend>,
    hasLimits: Boolean,
    categoryById: Map<Long, Category>,
    summaries: List<MonthSummary>,
) {
    val colors = MaterialTheme.colorScheme
    ReportCard {
        CardTitle("Limits")
        when {
            !hasLimits -> Text(
                "No limits set yet. Set one on 🎯 Budgets (tap a category) and overspending gets tracked here.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
            overspends.isEmpty() -> Text("🎉 Every limit held this month.", style = MaterialTheme.typography.bodyLarge)
            else -> overspends.forEach { o ->
                val c = categoryById[o.categoryId]
                val times = Insights.timesOver(o.categoryId, o.limitPaise, summaries)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${c?.emoji ?: ""} ${c?.name ?: ""}", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text("⚠️ ${Money.format(o.overPaise)} over", color = colors.error, fontWeight = FontWeight.SemiBold)
                    }
                    // The limit fills the track; the red tail past it is the overspend.
                    OverBar(o)
                    Text(
                        "${Money.format(o.spentPaise)} of ${Money.format(o.limitPaise)}" +
                            if (times > 1) " · over in $times of the last ${summaries.size} months" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun OverBar(o: Overspend) {
    val colors = MaterialTheme.colorScheme
    val limitShare = o.limitPaise.toFloat() / o.spentPaise
    Row(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape)) {
        Box(Modifier.weight(limitShare.coerceAtLeast(0.01f)).fillMaxHeight().background(colors.secondary))
        Spacer(Modifier.width(2.dp))
        Box(Modifier.weight((1 - limitShare).coerceAtLeast(0.01f)).fillMaxHeight().background(colors.error))
    }
}

@Composable
private fun TrendCard(summaries: List<MonthSummary>, selected: Int, onSelect: (Int) -> Unit) {
    val s = summaries[selected]
    ReportCard {
        CardTitle("Month by month", "Bars: what you spent · line: what came in. Tap a month.")
        Text(
            "${s.month.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())}: spent ${Money.format(s.spentPaise)} · in ${Money.format(s.inPaise)}",
            style = MaterialTheme.typography.labelLarge,
        )
        MonthBars(
            bars = summaries.map {
                MonthBar(it.month.month.getDisplayName(TextStyle.SHORT, Locale.getDefault()), it.spentPaise, it.inPaise)
            },
            selected = selected,
            onSelect = onSelect,
        )
    }
}

@Composable
private fun HabitsCard(lines: List<String>) {
    ReportCard {
        CardTitle("How you're doing with money")
        lines.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
    }
}

/** A few plain-English observations about the month. Only the ones that have something to say. */
private fun habits(
    s: MonthSummary,
    previous: MonthSummary?,
    history: HistoryData,
    categoryById: Map<Long, Category>,
    isCurrent: Boolean,
): List<String> {
    val out = mutableListOf<String>()
    fun name(id: Long) = categoryById[id]?.let { "${it.emoji} ${it.name}" } ?: "Deleted"

    s.byCategory.firstOrNull()?.let { (id, paise) ->
        val share = (100f * paise / s.spentPaise).roundToInt()
        out += "🏆 ${name(id)} is your biggest spend: $share% of the month."
    }
    if (previous != null && previous.spentPaise > 0) {
        val prevName = previous.month.month.getDisplayName(TextStyle.FULL, Locale.getDefault())
        if (isCurrent) {
            out += "🧭 So far ${Money.format(s.spentPaise)}, against ${Money.format(previous.spentPaise)} for all of $prevName."
        } else {
            Insights.change(previous.spentPaise, s.spentPaise)?.let { ch ->
                val pct = (abs(ch) * 100).roundToInt()
                out += if (ch > 0) "📈 You spent $pct% more than in $prevName." else "📉 You spent $pct% less than in $prevName. Nice."
            }
        }
        // The category that grew the most since last month.
        val before = previous.byCategory.toMap()
        s.byCategory.maxByOrNull { (id, p) -> p - (before[id] ?: 0) }?.let { (id, p) ->
            val grew = p - (before[id] ?: 0)
            if (grew > 0 && !isCurrent) out += "⬆️ ${name(id)} grew the most: ${Money.format(grew)} more than $prevName."
        }
    }
    val days = if (isCurrent) java.time.LocalDate.now().dayOfMonth else s.month.lengthOfMonth()
    // Rounded to whole rupees: "about ₹283", not "₹283.33".
    if (s.spentPaise > 0) out += "📅 About ${Money.format((s.spentPaise / days + 50) / 100 * 100)} a day."
    val zone = ZoneId.systemDefault()
    history.entries
        .filter { it.month == s.month && it.kind == EntryKind.SPENT }
        .maxByOrNull { it.paise }
        ?.let { e ->
            val day = Instant.ofEpochMilli(e.timestamp).atZone(zone).format(DateTimeFormatter.ofPattern("d MMM"))
            out += "💸 Biggest single spend: ${Money.format(e.paise)} on ${name(e.categoryId)} ($day)."
        }
    return out
}

@Preview(name = "Performance", showBackground = true, widthDp = 400, heightDp = 1400)
@Composable
private fun ReportPreview() {
    val s = PreviewData.state
    KnowTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            ReportLayout(s, PreviewData.history, s.month, s.month.minusMonths(3)) {}
        }
    }
}
