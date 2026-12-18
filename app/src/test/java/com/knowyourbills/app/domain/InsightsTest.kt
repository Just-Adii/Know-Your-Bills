package com.knowyourbills.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.YearMonth

class InsightsTest {
    private val nov = YearMonth.of(2026, 11)
    private val dec = YearMonth.of(2026, 12)
    private val food = 1L
    private val travel = 2L

    @Test fun incomeCarriesOverFromAnEarlierMonth() {
        val incomes = mapOf(YearMonth.of(2026, 9) to 5_000_00L)
        assertEquals(5_000_00L, Insights.incomeFor(dec, incomes))
        assertEquals(0L, Insights.incomeFor(YearMonth.of(2026, 8), incomes))
    }

    @Test fun debtIsNotYourMoneyIn() {
        val s = Insights.summarize(
            dec,
            listOf(
                Entry(dec, food, 1_000_00, EntryKind.SPENT),
                Entry(dec, 9, 500_00, EntryKind.MONEY_IN),
                Entry(dec, 10, 2_000_00, EntryKind.DEBT),
                Entry(nov, food, 9_999_00, EntryKind.SPENT), // other month: ignored
            ),
            mapOf(dec to 10_000_00L),
        )
        assertEquals(10_500_00L, s.inPaise)
        assertEquals(1_000_00L, s.spentPaise)
        assertEquals(9_500_00L, s.savedPaise)
    }

    @Test fun overspendsAreWorstFirstAndOnlyWithALimit() {
        val s = Insights.summarize(
            dec,
            listOf(
                Entry(dec, food, 6_300_00, EntryKind.SPENT),
                Entry(dec, travel, 3_000_00, EntryKind.SPENT),
                Entry(dec, 3, 50_000_00, EntryKind.SPENT), // no limit: never "over"
            ),
            emptyMap(),
        )
        val over = Insights.overspends(s, mapOf(food to 6_000_00L, travel to 2_000_00L))
        assertEquals(listOf(travel, food), over.map { it.categoryId })
        assertEquals(1_000_00L, over.first().overPaise)
    }

    @Test fun timesOverCountsMonthsPastTheLimit() {
        val months = listOf(nov, dec).map { m ->
            Insights.summarize(m, listOf(Entry(m, food, if (m == nov) 7_000_00 else 100_00, EntryKind.SPENT)), emptyMap())
        }
        assertEquals(1, Insights.timesOver(food, 6_000_00, months))
    }

    @Test fun verdicts() {
        fun v(spent: Long, income: Long, over: Boolean = false): Verdict {
            val s = Insights.summarize(dec, listOf(Entry(dec, food, spent, EntryKind.SPENT)), mapOf(dec to income))
            return Insights.verdict(s, if (over) listOf(Overspend(food, 1, spent)) else emptyList())
        }
        assertEquals(Verdict.OVER, v(spent = 11_000, income = 10_000))
        assertEquals(Verdict.TIGHT, v(spent = 9_500, income = 10_000)) // kept only 5%
        assertEquals(Verdict.TIGHT, v(spent = 1_000, income = 10_000, over = true))
        assertEquals(Verdict.ON_TRACK, v(spent = 8_000, income = 10_000))
        assertEquals(Verdict.GREAT, v(spent = 5_000, income = 10_000))
    }

    @Test fun monthsBetweenCrossesTheYear() {
        val months = Insights.monthsBetween(nov, YearMonth.of(2027, 2))
        assertEquals(listOf(nov, dec, YearMonth.of(2027, 1), YearMonth.of(2027, 2)), months)
    }

    @Test fun allTimeAddsUpEveryMonthAcrossYears() {
        val jan27 = YearMonth.of(2027, 1)
        val entries = listOf(
            Entry(nov, food, 1_000_00, EntryKind.SPENT),
            Entry(dec, food, 2_000_00, EntryKind.SPENT),
            Entry(jan27, travel, 500_00, EntryKind.SPENT),
            Entry(jan27, 9, 300_00, EntryKind.MONEY_IN),
        )
        val incomes = mapOf(nov to 10_000_00L) // carries over to Dec and Jan
        val all = Insights.combine(Insights.monthsBetween(nov, jan27).map { Insights.summarize(it, entries, incomes) })
        assertEquals(jan27, all.month)
        assertEquals(30_300_00L, all.inPaise)
        assertEquals(3_500_00L, all.spentPaise)
        assertEquals(listOf(food to 3_000_00L, travel to 500_00L), all.byCategory)
    }

    @Test fun changeIsNullWithNothingBefore() {
        assertNull(Insights.change(0, 500))
        assertEquals(0.5f, Insights.change(1_000, 1_500)!!, 0.0001f)
    }
}
