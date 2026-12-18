package com.knowyourbills.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.knowyourbills.app.data.Category
import com.knowyourbills.app.domain.Advice
import com.knowyourbills.app.domain.AdviceInput
import com.knowyourbills.app.domain.Advisor
import com.knowyourbills.app.domain.EntryKind
import com.knowyourbills.app.domain.Insight
import com.knowyourbills.app.domain.Insights
import com.knowyourbills.app.domain.Money
import com.knowyourbills.app.domain.MonthSummary
import com.knowyourbills.app.domain.Nature
import com.knowyourbills.app.domain.Tone
import com.knowyourbills.app.domain.Verdict
import com.knowyourbills.app.ui.AppCard
import com.knowyourbills.app.ui.CategoryBadge
import com.knowyourbills.app.ui.ChartPalette
import com.knowyourbills.app.ui.ChartRest
import com.knowyourbills.app.ui.Donut
import com.knowyourbills.app.ui.EmptyState
import com.knowyourbills.app.ui.Glyph
import com.knowyourbills.app.ui.GlyphBadge
import com.knowyourbills.app.ui.Glyphs
import com.knowyourbills.app.ui.HistoryData
import com.knowyourbills.app.ui.MonthBar
import com.knowyourbills.app.ui.MonthBars
import com.knowyourbills.app.ui.MonthControls
import com.knowyourbills.app.ui.MonthPickerSheet
import com.knowyourbills.app.ui.Pill
import com.knowyourbills.app.ui.PreviewData
import com.knowyourbills.app.ui.ReportArt
import com.knowyourbills.app.ui.SectionHead
import com.knowyourbills.app.ui.SheetButton
import com.knowyourbills.app.ui.SheetPage
import com.knowyourbills.app.ui.Slice
import com.knowyourbills.app.ui.TickMeter
import com.knowyourbills.app.ui.UiState
import com.knowyourbills.app.ui.confetti
import com.knowyourbills.app.ui.label
import com.knowyourbills.app.ui.sheetItem
import com.knowyourbills.app.ui.soft
import com.knowyourbills.app.ui.theme.CardInk
import com.knowyourbills.app.ui.theme.KnowTheme
import com.knowyourbills.app.ui.theme.budgetColor
import com.knowyourbills.app.ui.theme.categoryCard
import com.knowyourbills.app.ui.theme.isLight
import com.knowyourbills.app.ui.theme.positive
import com.knowyourbills.app.ui.theme.warning
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** At most this many named slices; the rest fold into one grey "Rest" slice. */
private const val MAX_SLICES = 6
private const val ALL = "all"

/** The three views of a report, switched by the pill tabs under the summary. */
private enum class ReportTab(val label: String) { OVERVIEW("Overview"), COACH("Coach"), LIMITS("Limits") }

private val periodDate = DateTimeFormatter.ofPattern("d MMM yyyy")

/** Everything one report shows, worked out once per month (or for all time). */
private class ReportData(
    val title: String,
    val period: String,
    val month: YearMonth?,
    val summary: MonthSummary,
    /** Null for all time: a verdict is about one month. */
    val verdict: Verdict?,
    val isCurrent: Boolean,
    val advice: Advice,
    val limits: Map<Long, Long>,
    val summaries: List<MonthSummary>,
    val habits: List<Pair<String, String>>,
    val trend: List<MonthSummary>,
    val trendHint: String,
    /** The red number on the Limits tab: categories over their limit. */
    val overCount: Int,
    /** Spent on each day of the month (1..31). Empty for all time. */
    val byDay: Map<Int, Long>,
    /** Spent per weekday, Monday first. */
    val byWeekday: List<Long>,
) {
    val allTime: Boolean get() = month == null
    val spentById: Map<Long, Long> get() = summary.byCategory.toMap()
}

/**
 * Performance, laid out like an expense summary: the violet header with the month, then the
 * white sheet: the total card, pill tabs, and the story of the month in soft, colourful cards.
 */
@Composable
fun ReportScreen(state: UiState, history: HistoryData, onMenu: () -> Unit = {}, onAdd: () -> Unit = {}) {
    // "2026-12" for a month, or "all" for the all-time report. Text, so it survives rotation.
    var choice by rememberSaveable { mutableStateOf(state.month.toString()) }
    var tab by rememberSaveable { mutableStateOf(ReportTab.OVERVIEW) }
    var picking by remember { mutableStateOf(false) }
    val first = history.firstMonth
    val month = if (choice == ALL) null else YearMonth.parse(choice)
    val limits = remember(state.categoryById) { limitsOf(state) }
    val data = remember(history, month, first, state.categoryById, state.month) {
        when {
            first == null -> null
            month == null -> allTimeData(state, history, first, limits)
            else -> monthData(state, history, month, first, limits)
        }
    }
    val showMonth: (YearMonth) -> Unit = { choice = it.toString() }

    SheetPage(
        title = "Performance",
        subtitle = "Your month, told in pictures.",
        onMenu = onMenu,
        art = { ReportArt() },
        header = {
            if (first != null) {
                MonthControls(
                    text = month?.label() ?: "All time",
                    canBack = month != null && month > first,
                    canForward = month != null && month < state.month,
                    onBack = { month?.let { showMonth(it.minusMonths(1)) } },
                    onForward = { month?.let { showMonth(it.plusMonths(1)) } },
                    onPick = { picking = true },
                )
            }
        },
        bottomAction = { SheetButton("Add an entry", "add", onAdd) },
    ) {
        if (data == null) {
            if (history.loaded) {
                sheetItem { EmptyState("report", "Your report starts here", "Log a few spends on Add and your month's story shows up here.") }
            }
            return@SheetPage
        }
        sheetItem { TotalCard(data) }
        sheetItem {
            Tabs(tab, onTab = { tab = it }, coachCount = data.advice.tips.size, limitsCount = data.overCount, Modifier.padding(top = 18.dp))
        }
        when (tab) {
            ReportTab.OVERVIEW -> overviewItems(data, state.categoryById, onMonth = showMonth)
            ReportTab.COACH -> coachItems(data)
            ReportTab.LIMITS -> limitItems(data, state.categoryById)
        }
    }
    if (picking && first != null) {
        MonthPickerSheet(
            first = first,
            last = state.month,
            selected = month,
            monthsWithEntries = history.monthsWithEntries,
            onPick = {
                choice = it.toString()
                picking = false
            },
            onDismiss = { picking = false },
            onAllTime = {
                choice = ALL
                picking = false
            },
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Working out the report
// ---------------------------------------------------------------------------------------------

private fun limitsOf(state: UiState): Map<Long, Long> =
    state.categoryById.values.mapNotNull { c -> c.monthlyLimitPaise?.let { c.id to it } }.toMap()

private fun weekdays(entries: List<com.knowyourbills.app.domain.Entry>, zone: ZoneId): List<Long> {
    val out = LongArray(7)
    entries.forEach { out[Instant.ofEpochMilli(it.timestamp).atZone(zone).dayOfWeek.value - 1] += it.paise }
    return out.toList()
}

private fun monthData(state: UiState, history: HistoryData, month: YearMonth, first: YearMonth, limits: Map<Long, Long>): ReportData {
    val zone = ZoneId.systemDefault()
    // Six months ending at the chosen one (fewer if you started recently).
    val months = Insights.monthsBetween(maxOf(first, month.minusMonths(5)), month)
    val summaries = months.map { Insights.summarize(it, history.entries, history.incomes) }
    val summary = summaries.last()
    val previous = if (month > first) Insights.summarize(month.minusMonths(1), history.entries, history.incomes) else null
    val overspends = Insights.overspends(summary, limits)
    val isCurrent = month == state.month
    val spent = history.entries.filter { it.month == month && it.kind == EntryKind.SPENT }
    // The coach: weighs each category by what kind of spending it is, against your own usual.
    val advice = Advisor.advise(
        adviceInput(
            state, summary, spent,
            usual = Advisor.usual(summaries.dropLast(1)), limits = limits,
            dayOfMonth = if (isCurrent) LocalDate.now().dayOfMonth else null,
            daysInMonth = if (isCurrent) month.lengthOfMonth() else null,
        ),
    )
    return ReportData(
        title = if (isCurrent) "Spent this month" else "Spent in ${month.month.getDisplayName(TextStyle.FULL, Locale.getDefault())}",
        period = "${month.atDay(1).format(periodDate)} – ${month.atEndOfMonth().format(periodDate)}",
        month = month,
        summary = summary,
        verdict = Insights.verdict(summary, overspends),
        isCurrent = isCurrent,
        advice = advice,
        limits = limits,
        summaries = summaries,
        habits = habits(summary, previous, history, state.categoryById, isCurrent),
        trend = summaries,
        trendHint = "Tap a bar to open that month",
        overCount = overspends.size,
        byDay = spent.groupBy { Instant.ofEpochMilli(it.timestamp).atZone(zone).dayOfMonth }.mapValues { (_, l) -> l.sumOf { it.paise } },
        byWeekday = weekdays(spent, zone),
    )
}

private fun allTimeData(state: UiState, history: HistoryData, first: YearMonth, limits: Map<Long, Long>): ReportData {
    val months = Insights.monthsBetween(first, state.month)
    val summaries = months.map { Insights.summarize(it, history.entries, history.incomes) }
    val all = Insights.combine(summaries)
    val spent = history.entries.filter { it.kind == EntryKind.SPENT }
    val advice = Advisor.advise(adviceInput(state, all, spent, usual = emptyMap(), limits = limits, months = months.size))
    return ReportData(
        title = "Spent, all time",
        period = "${first.label()} – ${state.month.label()} · ${months.size} ${if (months.size == 1) "month" else "months"}",
        month = null,
        summary = all,
        verdict = null,
        isCurrent = false,
        advice = advice,
        limits = limits,
        summaries = summaries,
        habits = allTimeHabits(summaries, state.categoryById),
        // The last 12 months fit comfortably as bars; older months are still in the totals.
        trend = summaries.takeLast(12),
        trendHint = "Tap a bar to open that month",
        overCount = limits.count { (id, limit) -> Insights.timesOver(id, limit, summaries) > 0 },
        byDay = emptyMap(),
        byWeekday = weekdays(spent, ZoneId.systemDefault()),
    )
}

/** The coach's input from what the report already has. */
private fun adviceInput(
    state: UiState,
    summary: MonthSummary,
    entries: List<com.knowyourbills.app.domain.Entry>,
    usual: Map<Long, Long>,
    limits: Map<Long, Long>,
    months: Int = 1,
    dayOfMonth: Int? = null,
    daysInMonth: Int? = null,
) = AdviceInput(
    summary = summary,
    entries = entries,
    usual = usual,
    natures = state.categoryById.mapValues { it.value.effectiveNature },
    limits = limits,
    names = state.categoryById.mapValues { it.value.name },
    months = months,
    dayOfMonth = dayOfMonth,
    daysInMonth = daysInMonth,
)

// ---------------------------------------------------------------------------------------------
// Top of the sheet: the total card and the tabs
// ---------------------------------------------------------------------------------------------

@Composable
private fun verdictColor(v: Verdict): Color = when (v) {
    Verdict.GREAT, Verdict.ON_TRACK -> MaterialTheme.colorScheme.positive
    Verdict.TIGHT -> MaterialTheme.colorScheme.warning
    Verdict.OVER -> MaterialTheme.colorScheme.error
    Verdict.QUIET -> MaterialTheme.colorScheme.onSurfaceVariant
}

/** Like "Total Expense": the period, three soft number chips, the meter and the verdict. */
@Composable
private fun TotalCard(data: ReportData) {
    val colors = MaterialTheme.colorScheme
    val s = data.summary
    val kept = s.savedPaise
    AppCard(spacing = 14.dp) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(data.title, style = MaterialTheme.typography.titleLarge, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Bold)
                Text(
                    "Period ${data.period}",
                    style = MaterialTheme.typography.bodySmall,
                    fontStyle = FontStyle.Italic,
                    color = colors.onSurfaceVariant,
                )
            }
            val v = data.verdict
            if (v != null && v != Verdict.QUIET) GlyphBadge(v.glyph, tint = verdictColor(v), size = 40.dp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatChip("Spent", s.spentPaise, colors.primary, diamond = true, Modifier.weight(1f))
            StatChip("Came in", s.inPaise, colors.positive, diamond = false, Modifier.weight(1f))
            StatChip(if (kept >= 0) "Kept" else "Over", abs(kept), if (kept >= 0) colors.secondary else colors.error, diamond = false, Modifier.weight(1f))
        }
        if (s.inPaise > 0) {
            TickMeter(
                fraction = s.spentPaise.toFloat() / s.inPaise,
                from = colors.primary,
                to = if (kept < 0) colors.error else colors.tertiary,
                track = colors.surfaceContainerHigh,
                height = 16.dp,
            )
        }
        val v = data.verdict
        when {
            v != null && v != Verdict.QUIET -> Pill(v.title + if (data.isCurrent) " so far" else "", verdictColor(v), glyph = v.glyph)
            data.allTime -> {
                val perMonth = (s.spentPaise / data.summaries.size.coerceAtLeast(1) + 50) / 100 * 100
                val rate = s.savingsRate?.takeIf { kept > 0 }?.let { " · kept ${(it * 100).roundToInt()}%" }.orEmpty()
                Pill("About ${Money.format(perMonth)} a month$rate", colors.primary, glyph = "calendar")
            }
        }
    }
}

/** One soft chip: a marker (a diamond for the total, dots for the rest), a label, the amount. */
@Composable
private fun StatChip(label: String, paise: Long, color: Color, diamond: Boolean, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier
            .clip(MaterialTheme.shapes.medium)
            .background(colors.surfaceContainerLow)
            .border(1.dp, colors.outlineVariant, MaterialTheme.shapes.medium)
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(8.dp)
                    .then(if (diamond) Modifier.rotate(45f).clip(MaterialTheme.shapes.extraSmall) else Modifier.clip(CircleShape))
                    .background(color),
            )
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, fontStyle = FontStyle.Italic, color = colors.onSurfaceVariant, maxLines = 1)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            Money.format(paise),
            style = MaterialTheme.typography.titleMedium,
            fontStyle = FontStyle.Italic,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Overview / Coach / Limits, as pills. Counts sit in small badges (red when limits broke). */
@Composable
private fun Tabs(tab: ReportTab, onTab: (ReportTab) -> Unit, coachCount: Int, limitsCount: Int, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(CircleShape)
            .background(colors.surfaceContainer)
            .padding(4.dp),
    ) {
        ReportTab.entries.forEach { t ->
            val on = t == tab
            val bg by animateColorAsState(if (on) colors.primary else Color.Transparent, label = "tab")
            val count = when (t) {
                ReportTab.OVERVIEW -> 0
                ReportTab.COACH -> coachCount
                ReportTab.LIMITS -> limitsCount
            }
            Row(
                Modifier.weight(1f).fillMaxHeight().clip(CircleShape).background(bg).clickable { onTab(t) },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    t.label,
                    style = MaterialTheme.typography.labelLarge,
                    fontStyle = FontStyle.Italic,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                    color = if (on) colors.onPrimary else colors.onSurfaceVariant,
                )
                if (count > 0) {
                    val (badgeBg, badgeFg) = when {
                        t == ReportTab.LIMITS -> colors.error to Color.White
                        on -> Color.White to colors.primary
                        else -> colors.primary.copy(alpha = 0.14f) to colors.primary
                    }
                    Spacer(Modifier.width(6.dp))
                    Box(Modifier.size(18.dp).clip(CircleShape).background(badgeBg), contentAlignment = Alignment.Center) {
                        Text(count.toString(), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = badgeFg)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Overview
// ---------------------------------------------------------------------------------------------

private fun LazyListScope.overviewItems(data: ReportData, categoryById: Map<Long, Category>, onMonth: (YearMonth) -> Unit) {
    val s = data.summary
    if (data.month != null && s.spentPaise > 0) {
        sheetItem { SectionHead("calendar", "Your spending rhythm", "Bigger bubble, bigger day") }
        sheetItem { RhythmCard(data.month, data.byDay, data.isCurrent) }
    } else if (data.allTime && s.spentPaise > 0) {
        sheetItem { SectionHead("calendar", "Your week, all time", "Which days the money goes") }
        sheetItem { WeekdayCard(data.byWeekday) }
    }
    if (s.spentPaise > 0) {
        sheetItem { SectionHead("report", "Where your money went", "${s.byCategory.size} ${if (s.byCategory.size == 1) "category" else "categories"}") }
        sheetItem { WhereItWent(s, categoryById) }
    }
    if (data.trend.size > 1) {
        sheetItem { SectionHead("trendUp", "Month by month", "Bars: spent · line: came in. ${data.trendHint}.") }
        sheetItem { TrendCard(data.trend) { i -> onMonth(data.trend[i].month) } }
    }
    if (data.habits.isNotEmpty()) {
        sheetItem { SectionHead("star", "Quick facts", "Swipe for more") }
        item { FactCards(data.habits) }
    }
}

/**
 * A calendar of bubbles: each day you spent gets a circle, sized by how much. Big days jump
 * out; quiet days stay small dots. Today has a ring.
 */
@Composable
private fun RhythmCard(month: YearMonth, byDay: Map<Int, Long>, isCurrent: Boolean) {
    val colors = MaterialTheme.colorScheme
    val max = byDay.values.maxOrNull()?.takeIf { it > 0 } ?: 1L
    val today = LocalDate.now()
    val lastDay = if (isCurrent) today.dayOfMonth else month.lengthOfMonth()
    val offset = month.atDay(1).dayOfWeek.value - 1 // Monday first
    val cells = offset + month.lengthOfMonth()
    AppCard(spacing = 6.dp) {
        Row {
            listOf("M", "T", "W", "T", "F", "S", "S").forEach {
                Text(it, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            }
        }
        for (row in 0 until (cells + 6) / 7) {
            Row {
                for (col in 0 until 7) {
                    val day = row * 7 + col - offset + 1
                    Box(Modifier.weight(1f).aspectRatio(1f), contentAlignment = Alignment.Center) {
                        if (day in 1..month.lengthOfMonth()) {
                            val spent = byDay[day] ?: 0L
                            val f = sqrt(spent.toFloat() / max)
                            val isToday = isCurrent && day == today.dayOfMonth
                            if (spent > 0) {
                                Box(
                                    Modifier
                                        .fillMaxSize(0.36f + 0.6f * f)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(
                                                listOf(lerp(colors.primary, colors.tertiary, f * 0.6f), lerp(colors.primary, colors.tertiary, f)),
                                            ),
                                        ),
                                )
                            }
                            if (isToday) Box(Modifier.fillMaxSize(0.92f).border(2.dp, colors.primary, CircleShape))
                            Text(
                                day.toString(),
                                fontSize = 11.sp,
                                fontWeight = if (spent > 0) FontWeight.Bold else FontWeight.Normal,
                                color = when {
                                    spent > 0 && f > 0.35f -> Color.White
                                    day > lastDay -> colors.onSurfaceVariant.copy(alpha = 0.3f)
                                    else -> colors.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }
        }
        val busiest = byDay.maxByOrNull { it.value }
        val quiet = (1..lastDay).count { (byDay[it] ?: 0L) == 0L }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (busiest != null) {
                val d = month.atDay(busiest.key)
                Pill("Busiest: ${d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())} ${busiest.key} · ${Money.format(busiest.value)}", colors.tertiary, glyph = "flame")
            }
            if (quiet > 0) Pill("$quiet no-spend ${if (quiet == 1) "day" else "days"}", colors.positive, glyph = "leaf")
        }
    }
}

/** Seven rounded columns, Monday to Sunday: where in the week the money goes. */
@Composable
private fun WeekdayCard(byWeekday: List<Long>) {
    val colors = MaterialTheme.colorScheme
    val max = byWeekday.maxOrNull()?.takeIf { it > 0 } ?: 1L
    val top = byWeekday.indexOf(byWeekday.max())
    AppCard {
        Row(Modifier.fillMaxWidth().height(150.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            byWeekday.forEachIndexed { i, p ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    val f = p.toFloat() / max
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height((14 + 110 * f).dp)
                            .clip(CircleShape)
                            .background(
                                if (i == top) Brush.verticalGradient(listOf(colors.tertiary, colors.primary))
                                else Brush.verticalGradient(listOf(colors.primary.copy(alpha = 0.35f), colors.primary.copy(alpha = 0.18f))),
                            ),
                    )
                    Text(
                        java.time.DayOfWeek.of(i + 1).getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (i == top) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }
        Pill(
            "${java.time.DayOfWeek.of(top + 1).getDisplayName(TextStyle.FULL, Locale.getDefault())}s cost the most: ${Money.format(byWeekday[top])}",
            colors.tertiary,
            glyph = "flame",
        )
    }
}

/** Donut card, then one soft two-sided box per slice, each with a bar of its share. */
@Composable
private fun WhereItWent(s: MonthSummary, categoryById: Map<Long, Category>) {
    val named = s.byCategory.take(MAX_SLICES)
    val restPaise = s.byCategory.drop(MAX_SLICES).sumOf { it.second }
    val rows = named.mapIndexed { i, (id, paise) -> Triple(categoryById[id], paise, ChartPalette[i]) } +
        if (restPaise > 0) listOf(Triple(null, restPaise, ChartRest)) else emptyList()
    val topCat = named.firstOrNull()?.let { categoryById[it.first] }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AppCard {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Donut(rows.map { Slice(it.second, it.third) }, Modifier.size(210.dp), thickness = 26.dp) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (topCat != null) CategoryBadge(topCat, size = 36.dp, strong = true)
                        Text(Money.format(s.spentPaise), style = MaterialTheme.typography.headlineSmall, fontStyle = FontStyle.Italic)
                        Text(
                            topCat?.let { "most on ${it.name}" } ?: "spent",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        rows.forEach { (c, paise, color) ->
            ShareBox(c, paise.toFloat() / s.spentPaise, Money.format(paise), color, title = c?.name ?: "Everything else")
        }
    }
}

/** "Category / Food" on the left, "34% · ₹1,000" on the right, a thin share bar underneath. */
@Composable
private fun ShareBox(c: Category?, share: Float, amount: String, color: Color, title: String) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.medium, color = colors.surfaceContainerLowest, modifier = Modifier.fillMaxWidth().soft(MaterialTheme.shapes.medium, 6.dp)) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (c != null) CategoryBadge(c, size = 38.dp) else GlyphBadge("other", tint = ChartRest, size = 38.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Category", style = MaterialTheme.typography.labelSmall, fontStyle = FontStyle.Italic, color = colors.onSurfaceVariant)
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("${(share * 100).roundToInt()}% of spend", style = MaterialTheme.typography.labelSmall, fontStyle = FontStyle.Italic, color = colors.onSurfaceVariant)
                    Text(amount, style = MaterialTheme.typography.titleSmall, fontStyle = FontStyle.Italic, fontWeight = FontWeight.ExtraBold)
                }
            }
            Box(Modifier.padding(top = 10.dp).fillMaxWidth().height(5.dp).clip(CircleShape).background(colors.surfaceContainerHigh)) {
                Box(Modifier.fillMaxWidth(share.coerceIn(0.02f, 1f)).fillMaxHeight().clip(CircleShape).background(color))
            }
        }
    }
}

@Composable
private fun TrendCard(summaries: List<MonthSummary>, onSelect: (Int) -> Unit) {
    val s = summaries.last()
    // When the bars span two years, January (and the first bar) also show the year: "Jan '27".
    val spansYears = summaries.first().month.year != summaries.last().month.year
    AppCard {
        Text(
            "${s.month.label()}: spent ${Money.format(s.spentPaise)} · in ${Money.format(s.inPaise)}",
            style = MaterialTheme.typography.labelLarge,
            fontStyle = FontStyle.Italic,
        )
        MonthBars(
            bars = summaries.mapIndexed { i, m ->
                val short = m.month.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())
                val withYear = spansYears && (i == 0 || m.month.monthValue == 1)
                MonthBar(if (withYear) "$short\n'${m.month.year % 100}" else short, m.spentPaise, m.inPaise)
            },
            selected = summaries.lastIndex,
            onSelect = onSelect,
        )
    }
}

/** Quick facts as a swipeable row of pastel story cards. */
@Composable
private fun FactCards(facts: List<Pair<String, String>>) {
    LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        itemsIndexed(facts) { i, (glyph, text) ->
            Surface(shape = MaterialTheme.shapes.large, color = categoryCard(i * 3 + 2), contentColor = CardInk, modifier = Modifier.size(168.dp, 180.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Box(Modifier.size(42.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.6f)), contentAlignment = Alignment.Center) {
                        Glyph(glyph, tint = CardInk, size = 22.dp)
                    }
                    Spacer(Modifier.weight(1f))
                    Text(text, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 5, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** A few plain-English observations about the month. Only the ones that have something to say. */
private fun habits(
    s: MonthSummary,
    previous: MonthSummary?,
    history: HistoryData,
    categoryById: Map<Long, Category>,
    isCurrent: Boolean,
): List<Pair<String, String>> {
    val out = mutableListOf<Pair<String, String>>()
    fun name(id: Long) = categoryById[id]?.name ?: "Deleted"
    s.byCategory.firstOrNull()?.let { (id, paise) ->
        out += "trophy" to "${name(id)} is your biggest spend: ${(100f * paise / s.spentPaise).roundToInt()}% of the month."
    }
    if (previous != null && previous.spentPaise > 0) {
        val prevName = previous.month.month.getDisplayName(TextStyle.FULL, Locale.getDefault())
        if (isCurrent) {
            out += "compass" to "So far ${Money.format(s.spentPaise)}, against ${Money.format(previous.spentPaise)} for all of $prevName."
        } else {
            Insights.change(previous.spentPaise, s.spentPaise)?.let { ch ->
                val pct = (abs(ch) * 100).roundToInt()
                out += if (ch > 0) "trendUp" to "You spent $pct% more than in $prevName." else "trendDown" to "You spent $pct% less than in $prevName. Nice."
            }
        }
        val before = previous.byCategory.toMap()
        s.byCategory.maxByOrNull { (id, p) -> p - (before[id] ?: 0) }?.let { (id, p) ->
            val grew = p - (before[id] ?: 0)
            if (grew > 0 && !isCurrent) out += "trendUp" to "${name(id)} grew the most: ${Money.format(grew)} more than $prevName."
        }
    }
    val days = if (isCurrent) LocalDate.now().dayOfMonth else s.month.lengthOfMonth()
    // Rounded to whole rupees: "about ₹283", not "₹283.33".
    if (s.spentPaise > 0) out += "calendar" to "About ${Money.format((s.spentPaise / days + 50) / 100 * 100)} a day."
    val zone = ZoneId.systemDefault()
    history.entries
        .filter { it.month == s.month && it.kind == EntryKind.SPENT }
        .maxByOrNull { it.paise }
        ?.let { e ->
            val day = Instant.ofEpochMilli(e.timestamp).atZone(zone).format(DateTimeFormatter.ofPattern("d MMM"))
            out += "arrowOut" to "Biggest single spend: ${Money.format(e.paise)} on ${name(e.categoryId)} ($day)."
        }
    return out
}

private fun allTimeHabits(summaries: List<MonthSummary>, categoryById: Map<Long, Category>): List<Pair<String, String>> {
    fun name(id: Long) = categoryById[id]?.name ?: "Deleted"
    val out = mutableListOf<Pair<String, String>>()
    val all = Insights.combine(summaries)
    all.byCategory.firstOrNull()?.let { (id, paise) ->
        out += "trophy" to "${name(id)} is where most money goes: ${(100f * paise / all.spentPaise).roundToInt()}% overall."
    }
    val withSpend = summaries.filter { it.spentPaise > 0 }
    if (withSpend.size > 1) {
        withSpend.maxByOrNull { it.spentPaise }?.let { out += "trendUp" to "Costliest month: ${it.month.label()} (${Money.format(it.spentPaise)})." }
        withSpend.minByOrNull { it.spentPaise }?.let { out += "leaf" to "Lightest month: ${it.month.label()} (${Money.format(it.spentPaise)})." }
        // Only months where you actually spent: an empty month trivially "keeps 100%".
        withSpend.mapNotNull { s -> s.savingsRate?.let { s to it } }.maxByOrNull { it.second }?.let { (s, rate) ->
            if (rate > 0) out += "star" to "Best month for keeping money: ${s.month.label()} (kept ${(rate * 100).roundToInt()}%)."
        }
    }
    val overMonths = summaries.count { it.spentPaise > it.inPaise && it.inPaise > 0 }
    if (overMonths > 0) out += "alert" to "You spent more than you had in $overMonths ${if (overMonths == 1) "month" else "months"}."
    return out
}

// ---------------------------------------------------------------------------------------------
// Coach
// ---------------------------------------------------------------------------------------------

private fun LazyListScope.coachItems(data: ReportData) {
    val advice = data.advice
    if (advice.split.values.sum() <= 0) {
        sheetItem { SectionHead("compass", "Your money coach") }
        sheetItem {
            AppCard {
                Text(
                    "Log a few spends and the coach weighs in here: what you could save, and how your money divided.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        return
    }
    sheetItem { SectionHead("coins", if (data.isCurrent) "What you could still save" else "What you could have saved") }
    sheetItem { CouldSaveHero(advice, data.isCurrent) }
    if (advice.inPaise > 0) {
        sheetItem { SectionHead("scale", "The 50 / 30 / 20 check", "Needs, treats and what you kept, as rings") }
        sheetItem { RingsCard(advice) }
    }
    sheetItem { SectionHead("compass", "How you're doing with money", "Weighed by what each spend is: needs are never held against you") }
    advice.insights.forEachIndexed { i, insight ->
        sheetItem(key = "insight$i") { Box(Modifier.padding(bottom = 12.dp)) { InsightCard(insight) } }
    }
}

/** Colour for each tone. Always shown with its glyph and a word, so meaning never rests on colour alone. */
@Composable
private fun toneColor(tone: Tone): Color = when (tone) {
    Tone.PRAISE -> MaterialTheme.colorScheme.positive
    Tone.NEUTRAL -> MaterialTheme.colorScheme.primary
    Tone.WARN -> MaterialTheme.colorScheme.warning
    Tone.ALERT -> MaterialTheme.colorScheme.error
}

private fun toneWord(tone: Tone) = when (tone) {
    Tone.PRAISE -> "Nice work"
    Tone.NEUTRAL -> "Good to know"
    Tone.WARN -> "Heads-up"
    Tone.ALERT -> "Act now"
}

/**
 * The headline tip on a warm peach-to-pink card, with a little stack of coins drawn in the corner.
 * When there's nothing to cut, a mint card with confetti says so.
 */
@Composable
private fun CouldSaveHero(advice: Advice, isCurrent: Boolean) {
    val light = MaterialTheme.colorScheme.isLight
    val tips = advice.tips
    val ink = if (light) CardInk else Color.White
    val bg = when {
        tips.isEmpty() && light -> listOf(Color(0xFFC9F2E5), Color(0xFFD6E6FF))
        tips.isEmpty() -> listOf(Color(0xFF173D36), Color(0xFF1D2A4D))
        light -> listOf(Color(0xFFFFD6BD), Color(0xFFFFB6D2))
        else -> listOf(Color(0xFF5A2E3E), Color(0xFF452A5C))
    }
    Box(
        Modifier
            .fillMaxWidth()
            .soft(MaterialTheme.shapes.large, 12.dp)
            .clip(MaterialTheme.shapes.large)
            .background(Brush.linearGradient(bg))
            .drawBehind {
                if (tips.isEmpty()) {
                    confetti(listOf(Color(0xFF5B3DF5), Color(0xFFFF7AAE), Color(0xFFFFC46B), Color(0xFF14B8A6)))
                } else {
                    // A stack of coins, top-right.
                    val cx = size.width - 52.dp.toPx()
                    val w = 58.dp.toPx()
                    val h = 18.dp.toPx()
                    for (i in 0 until 4) {
                        val y = 34.dp.toPx() + (3 - i) * 9.dp.toPx()
                        drawOval(Color(0xFFD9962E), Offset(cx - w / 2, y + 3.dp.toPx()), Size(w, h))
                        drawOval(Color(0xFFFFC46B), Offset(cx - w / 2, y), Size(w, h))
                    }
                    drawOval(Color.White.copy(alpha = 0.55f), Offset(cx - w * 0.3f, 34.dp.toPx() + 3.dp.toPx()), Size(w * 0.6f, h * 0.55f), style = Stroke(2.dp.toPx()))
                }
            }
            .padding(22.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (tips.isEmpty()) {
                GlyphBadge("smile", tint = ink, background = Color.White.copy(alpha = if (light) 0.6f else 0.12f), size = 52.dp)
                Text("Nothing obvious to cut", style = MaterialTheme.typography.headlineSmall, fontStyle = FontStyle.Italic, color = ink)
                Text(
                    "Your treats stayed reasonable and nothing crept above your usual. Keep doing what you're doing.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = ink.copy(alpha = 0.8f),
                )
                return@Column
            }
            Text(
                if (isCurrent) "YOU COULD STILL SAVE" else "YOU COULD HAVE SAVED",
                style = MaterialTheme.typography.labelMedium,
                letterSpacing = 1.5.sp,
                color = ink.copy(alpha = 0.7f),
            )
            Text(
                "about ${Money.format(advice.couldSavePaise)}",
                style = MaterialTheme.typography.displaySmall,
                fontStyle = FontStyle.Italic,
                fontWeight = FontWeight.ExtraBold,
                color = ink,
            )
            tips.forEach { t ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .background(Color.White.copy(alpha = if (light) 0.58f else 0.08f))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlyphBadge(t.glyph, tint = ink, background = Color.White.copy(alpha = if (light) 0.8f else 0.12f), size = 36.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(t.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = ink, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    Text(Money.format(t.savePaise), style = MaterialTheme.typography.titleMedium, fontStyle = FontStyle.Italic, fontWeight = FontWeight.ExtraBold, color = ink)
                }
            }
            Text(
                "Never on needs, never \"spend nothing\": just back to your own usual, inside your limits, or half the small cravings.",
                style = MaterialTheme.typography.bodySmall,
                color = ink.copy(alpha = 0.65f),
            )
        }
    }
}

/** Order and colour of each slice in the split bar (fixed, so a type always keeps its colour). */
private val splitOrder = listOf(Nature.NEED, Nature.CONTROL, Nature.TREAT, Nature.FIXED, Nature.SAVING)

/**
 * Three rings, like a fitness tracker: needs, treats and kept, each as a share of what came in,
 * with a small notch at the guideline. Then every rupee as one bar.
 */
@Composable
private fun RingsCard(advice: Advice) {
    val colors = MaterialTheme.colorScheme
    val total = advice.inPaise.toFloat()
    val kept = maxOf(advice.inPaise - advice.split.values.sum(), 0)
    fun pct(p: Long) = (100f * p / total).roundToInt()
    val needs = pct(listOf(Nature.NEED, Nature.CONTROL, Nature.FIXED).sumOf { advice.split[it] ?: 0 })
    val treats = pct(advice.split[Nature.TREAT] ?: 0)
    val saved = pct((advice.split[Nature.SAVING] ?: 0) + kept)
    // (label, pct, aim %, aim is a ceiling?, colour)
    val rings = listOf(
        RingSpec("Needs", needs, 50, true, colors.primary),
        RingSpec("Treats", treats, 30, true, colors.tertiary),
        RingSpec("Kept + saved", saved, 20, false, colors.positive),
    )
    AppCard(spacing = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Rings(rings, Modifier.size(140.dp))
            Spacer(Modifier.width(18.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rings.forEach { r ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(r.color))
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(r.label, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                            Text("aim ${if (r.ceiling) "≤" else "≥"} ${r.aim}%", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant.copy(alpha = 0.7f))
                        }
                        Text("${r.pct}%", style = MaterialTheme.typography.titleLarge, fontStyle = FontStyle.Italic, fontWeight = FontWeight.ExtraBold)
                        Spacer(Modifier.width(4.dp))
                        Glyph(if (r.ok) "checkCircle" else "warn", tint = if (r.ok) colors.positive else colors.warning, size = 16.dp)
                    }
                }
            }
        }
        HorizontalDivider(color = colors.outlineVariant)
        val parts = splitOrder.mapIndexedNotNull { i, n -> advice.split[n]?.takeIf { it > 0 }?.let { Triple(n.label, it, ChartPalette[i]) } } +
            listOfNotNull(kept.takeIf { it > 0 }?.let { Triple("Kept", it, ChartPalette[5]) })
        val shown = parts.sumOf { it.second }.toFloat().coerceAtLeast(total)
        Text("Every rupee that came in", style = MaterialTheme.typography.labelLarge, fontStyle = FontStyle.Italic)
        Row(Modifier.fillMaxWidth().height(16.dp).clip(CircleShape)) {
            parts.forEachIndexed { i, (_, paise, color) ->
                Box(Modifier.weight(paise / shown).fillMaxHeight().background(color))
                if (i != parts.lastIndex) Spacer(Modifier.width(3.dp))
            }
        }
        parts.forEach { (label, paise, color) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(color))
                Spacer(Modifier.width(10.dp))
                Text(label, modifier = Modifier.weight(1f))
                Text("${pct(paise)}%", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(end = 12.dp))
                Text(Money.format(paise), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

private class RingSpec(val label: String, val pct: Int, val aim: Int, val ceiling: Boolean, val color: Color) {
    val ok: Boolean get() = if (ceiling) pct <= aim else pct >= aim
}

@Composable
private fun Rings(rings: List<RingSpec>, modifier: Modifier) {
    val notch = MaterialTheme.colorScheme.onSurface
    Canvas(modifier) {
        val stroke = 12.dp.toPx()
        val gap = 5.dp.toPx()
        rings.forEachIndexed { i, r ->
            val inset = stroke / 2 + i * (stroke + gap)
            val d = size.minDimension - inset * 2
            val tl = Offset((size.width - d) / 2, (size.height - d) / 2)
            drawArc(r.color.copy(alpha = 0.15f), 0f, 360f, false, tl, Size(d, d), style = Stroke(stroke))
            val sweep = 360f * (r.pct.coerceIn(0, 100) / 100f)
            if (sweep > 0f) drawArc(r.color, -90f, sweep, false, tl, Size(d, d), style = Stroke(stroke, cap = StrokeCap.Round))
            // The guideline notch.
            val a = Math.toRadians((-90.0 + 360.0 * r.aim / 100))
            val rad = d / 2
            val c = Offset(size.width / 2, size.height / 2)
            val inner = c + Offset((Math.cos(a) * (rad - stroke / 2)).toFloat(), (Math.sin(a) * (rad - stroke / 2)).toFloat())
            val outer = c + Offset((Math.cos(a) * (rad + stroke / 2)).toFloat(), (Math.sin(a) * (rad + stroke / 2)).toFloat())
            drawLine(notch.copy(alpha = 0.55f), inner, outer, 2.dp.toPx(), StrokeCap.Round)
        }
    }
}

/** One coach note as its own card: tinted at the top in its tone, a big glyph, a word for the tone. */
@Composable
private fun InsightCard(i: Insight) {
    val tone = toneColor(i.tone)
    val colors = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.large, color = colors.surfaceContainerLowest, modifier = Modifier.fillMaxWidth().soft()) {
        Column(
            Modifier
                .background(Brush.verticalGradient(listOf(tone.copy(alpha = 0.13f), Color.Transparent)))
                .padding(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlyphBadge(i.glyph, tint = tone, background = tone.copy(alpha = 0.16f), size = 46.dp)
                Spacer(Modifier.weight(1f))
                Pill(toneWord(i.tone), tone)
            }
            Spacer(Modifier.height(12.dp))
            Text(i.title, style = MaterialTheme.typography.titleMedium, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(i.body, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            if (i.savePaise > 0) {
                Spacer(Modifier.height(12.dp))
                Pill("Could save ${Money.format(i.savePaise)}", tone, glyph = "coins", filled = true)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Limits
// ---------------------------------------------------------------------------------------------

private fun LazyListScope.limitItems(data: ReportData, categoryById: Map<Long, Category>) {
    if (data.limits.isEmpty()) {
        sheetItem { SectionHead("budgets", "Limits") }
        sheetItem {
            AppCard {
                GlyphBadge("budgets", tint = MaterialTheme.colorScheme.primary, size = 52.dp)
                Text("No limits set yet", style = MaterialTheme.typography.titleMedium, fontStyle = FontStyle.Italic)
                Text(
                    "Set one on Budgets (tap a category card) and each one gets a gauge here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        return
    }
    if (data.overCount == 0) {
        sheetItem { Box(Modifier.padding(top = 18.dp)) { Celebration(if (data.allTime) "Every limit held, every month" else "Every limit held this month") } }
    }
    if (data.allTime) {
        sheetItem { SectionHead("calendar", "Limits over time", "Each square is a month: red means it went over") }
        val rows = data.limits.entries.sortedByDescending { (id, limit) -> Insights.timesOver(id, limit, data.summaries) }
        rows.forEach { (id, limit) ->
            sheetItem(key = "streak$id") { Box(Modifier.padding(bottom = 10.dp)) { StreakCard(categoryById[id], limit, data.summaries) } }
        }
    } else {
        sheetItem { SectionHead("budgets", "Limits this month", "Fullest first") }
        val spent = data.spentById
        val rows = data.limits.entries.sortedByDescending { (id, limit) -> (spent[id] ?: 0).toFloat() / limit }
        rows.forEach { (id, limit) ->
            sheetItem(key = "gauge$id") {
                Box(Modifier.padding(bottom = 10.dp)) {
                    GaugeCard(categoryById[id], spent[id] ?: 0, limit, Insights.timesOver(id, limit, data.summaries), data.summaries.size)
                }
            }
        }
    }
}

/** A mint card with confetti: good news gets a little party. */
@Composable
private fun Celebration(text: String) {
    val light = MaterialTheme.colorScheme.isLight
    val ink = if (light) CardInk else Color.White
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(Brush.linearGradient(if (light) listOf(Color(0xFFC9F2E5), Color(0xFFE3F7C8)) else listOf(Color(0xFF173D36), Color(0xFF26391B))))
            .drawBehind { confetti(listOf(Color(0xFF5B3DF5), Color(0xFFFF7AAE), Color(0xFFFFC46B))) }
            .padding(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlyphBadge("checkCircle", tint = Color(0xFF0E9F6E), background = Color.White.copy(alpha = if (light) 0.7f else 0.12f), size = 48.dp)
        Spacer(Modifier.width(14.dp))
        Text(text, style = MaterialTheme.typography.titleMedium, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Bold, color = ink)
    }
}

/** A half-circle gauge per limit: fills green to amber to red; past the limit, a red outer arc. */
@Composable
private fun GaugeCard(c: Category?, spent: Long, limit: Long, timesOver: Int, months: Int) {
    val colors = MaterialTheme.colorScheme
    val f = spent.toFloat() / limit
    val color = budgetColor(f)
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(110.dp, 66.dp), contentAlignment = Alignment.BottomCenter) {
                val track = colors.surfaceContainerHigh
                val over = colors.error
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = 12.dp.toPx()
                    val d = size.width - stroke - 8.dp.toPx()
                    val tl = Offset((size.width - d) / 2, size.height - d / 2 - stroke / 2)
                    drawArc(track, 180f, 180f, false, tl, Size(d, d), style = Stroke(stroke, cap = StrokeCap.Round))
                    drawArc(color, 180f, 180f * f.coerceIn(0f, 1f), false, tl, Size(d, d), style = Stroke(stroke, cap = StrokeCap.Round))
                    if (f > 1f) {
                        val od = d + stroke + 6.dp.toPx()
                        val otl = Offset((size.width - od) / 2, size.height - od / 2 - stroke / 2)
                        drawArc(over, 180f, 180f * (f - 1f).coerceAtMost(1f), false, otl, Size(od, od), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                    }
                }
                Text("${(f * 100).roundToInt()}%", style = MaterialTheme.typography.titleMedium, fontStyle = FontStyle.Italic, fontWeight = FontWeight.ExtraBold)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (c != null) Glyph(Glyphs.forCategory(c), tint = colors.onSurfaceVariant, size = 16.dp)
                    Spacer(Modifier.width(6.dp))
                    Text(c?.name ?: "Deleted", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                }
                Text(
                    if (spent > limit) "${Money.format(spent - limit)} over" else "${Money.format(limit - spent)} left",
                    style = MaterialTheme.typography.titleMedium,
                    fontStyle = FontStyle.Italic,
                    fontWeight = FontWeight.Bold,
                    color = if (spent > limit) colors.error else colors.positive,
                )
                Text("${Money.format(spent)} of ${Money.format(limit)}", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                if (timesOver > 1) Pill("over in $timesOver of the last $months months", colors.error, glyph = "repeat", modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

/** A category's track record: one square per month, red when it went over its limit. */
@Composable
private fun StreakCard(c: Category?, limit: Long, summaries: List<MonthSummary>) {
    val colors = MaterialTheme.colorScheme
    val recent = summaries.takeLast(12)
    val times = Insights.timesOver(c?.id ?: -1, limit, summaries)
    AppCard(spacing = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CategoryBadge(c, size = 36.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(c?.name ?: "Deleted", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text("limit ${Money.format(limit)}", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            if (times > 0) Pill("over in $times of ${summaries.size}", colors.error, glyph = "warn")
            else Pill("always held", colors.positive, glyph = "check")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            recent.forEach { m ->
                val spent = m.byCategory.firstOrNull { it.first == c?.id }?.second ?: 0
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(MaterialTheme.shapes.extraSmall)
                            .background(if (spent > limit) colors.error else colors.positive.copy(alpha = if (spent > 0) 0.55f else 0.2f)),
                    )
                    Text(
                        m.month.month.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                        fontSize = 9.sp,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Preview(name = "Performance", showBackground = true, widthDp = 400, heightDp = 1600)
@Composable
private fun ReportPreview() {
    KnowTheme { ReportScreen(PreviewData.state, PreviewData.history) }
}
