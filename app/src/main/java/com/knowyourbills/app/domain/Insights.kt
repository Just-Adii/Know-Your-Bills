package com.knowyourbills.app.domain

import java.time.YearMonth

/**
 * The money maths behind the Performance screen. Plain Kotlin with no Android in it, so every
 * rule here is checked by InsightsTest.
 */

/** How an entry counts: money you spent, your own money in, or borrowed money (kept apart). */
enum class EntryKind { SPENT, MONEY_IN, DEBT }

/** One logged entry, boiled down to what the maths needs. Skipped auto-cuts are left out before this. */
data class Entry(
    val month: YearMonth,
    val categoryId: Long,
    val paise: Long,
    val kind: EntryKind,
    val timestamp: Long = 0,
)

data class MonthSummary(
    val month: YearMonth,
    /** The regular monthly income that applied this month. */
    val incomePaise: Long,
    /** Extra money in ("Got money"), debt not included. */
    val extraInPaise: Long,
    val spentPaise: Long,
    /** Spent per category, biggest first. */
    val byCategory: List<Pair<Long, Long>>,
) {
    val inPaise: Long get() = incomePaise + extraInPaise
    val savedPaise: Long get() = inPaise - spentPaise
    /** Share of money in that you kept, e.g. 0.25 = kept a quarter. Null when nothing came in. */
    val savingsRate: Float? get() = if (inPaise > 0) savedPaise.toFloat() / inPaise else null
}

/** A category that went past its monthly limit. */
data class Overspend(val categoryId: Long, val limitPaise: Long, val spentPaise: Long) {
    val overPaise: Long get() = spentPaise - limitPaise
}

/** The one-word read on a month. Shown with a glyph and a label, never colour alone. */
enum class Verdict(val glyph: String, val title: String) {
    GREAT("star", "Great month"),
    ON_TRACK("checkCircle", "On track"),
    TIGHT("warn", "Cutting it close"),
    OVER("alert", "Spent more than you had"),
    QUIET("leaf", "Nothing logged"),
}

object Insights {
    /**
     * The income for [month]: its own entry if set, otherwise the latest earlier one (income
     * carries over), otherwise 0.
     */
    fun incomeFor(month: YearMonth, incomes: Map<YearMonth, Long>): Long =
        incomes[month] ?: incomes.filterKeys { it < month }.maxByOrNull { it.key }?.value ?: 0

    fun summarize(month: YearMonth, entries: List<Entry>, incomes: Map<YearMonth, Long>): MonthSummary {
        val mine = entries.filter { it.month == month }
        val spent = mine.filter { it.kind == EntryKind.SPENT }
        return MonthSummary(
            month = month,
            incomePaise = incomeFor(month, incomes),
            extraInPaise = mine.filter { it.kind == EntryKind.MONEY_IN }.sumOf { it.paise },
            spentPaise = spent.sumOf { it.paise },
            byCategory = spent.groupBy { it.categoryId }
                .map { (id, list) -> id to list.sumOf { it.paise } }
                .sortedByDescending { it.second },
        )
    }

    /**
     * Many months rolled into one, for the "All time" report: income, money in and spending all
     * added up, categories merged. [MonthSummary.month] is the latest month in the set.
     */
    fun combine(summaries: List<MonthSummary>): MonthSummary {
        require(summaries.isNotEmpty())
        return MonthSummary(
            month = summaries.maxOf { it.month },
            incomePaise = summaries.sumOf { it.incomePaise },
            extraInPaise = summaries.sumOf { it.extraInPaise },
            spentPaise = summaries.sumOf { it.spentPaise },
            byCategory = summaries.flatMap { it.byCategory }
                .groupBy({ it.first }, { it.second })
                .map { (id, amounts) -> id to amounts.sum() }
                .sortedByDescending { it.second },
        )
    }

    /** Categories over their limit, worst first. [limits] are today's limits (past limits aren't stored). */
    fun overspends(summary: MonthSummary, limits: Map<Long, Long>): List<Overspend> =
        summary.byCategory.mapNotNull { (id, spent) ->
            val limit = limits[id] ?: return@mapNotNull null
            if (spent > limit) Overspend(id, limit, spent) else null
        }.sortedByDescending { it.overPaise }

    /** In how many of [summaries] did [categoryId] go over [limitPaise]? */
    fun timesOver(categoryId: Long, limitPaise: Long, summaries: List<MonthSummary>): Int =
        summaries.count { s -> (s.byCategory.firstOrNull { it.first == categoryId }?.second ?: 0) > limitPaise }

    fun verdict(summary: MonthSummary, overspends: List<Overspend>): Verdict {
        val rate = summary.savingsRate
        return when {
            summary.spentPaise == 0L && summary.extraInPaise == 0L -> Verdict.QUIET
            summary.spentPaise > summary.inPaise -> Verdict.OVER
            overspends.isNotEmpty() || (rate != null && rate < 0.10f) -> Verdict.TIGHT
            rate != null && rate >= 0.30f -> Verdict.GREAT
            else -> Verdict.ON_TRACK
        }
    }

    /** Every month from [first] to [last], inclusive. */
    fun monthsBetween(first: YearMonth, last: YearMonth): List<YearMonth> =
        generateSequence(first) { it.plusMonths(1) }.takeWhile { it <= last }.toList()

    /**
     * Percentage change from [before] to [now], e.g. 0.18 = 18% more. Null when [before] is 0
     * (nothing to compare against).
     */
    fun change(before: Long, now: Long): Float? = if (before > 0) (now - before).toFloat() / before else null
}
