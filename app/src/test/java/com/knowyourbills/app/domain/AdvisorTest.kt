package com.knowyourbills.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneOffset

class AdvisorTest {
    private val dec = YearMonth.of(2026, 12)
    private val nov = YearMonth.of(2026, 11)
    private val food = 1L
    private val snacks = 2L
    private val stationery = 3L
    private val subs = 4L
    private val sip = 5L
    private val lent = 6L
    private val natures = mapOf(
        food to Nature.CONTROL, snacks to Nature.TREAT, stationery to Nature.NEED,
        subs to Nature.FIXED, sip to Nature.SAVING, lent to Nature.PEOPLE,
    )
    private val names = mapOf(food to "Food", snacks to "Snacks", stationery to "Stationery", subs to "Subs", sip to "SIP", lent to "Lent")

    private fun at(day: Int, hour: Int) = LocalDateTime.of(2026, 12, day, hour, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
    private fun spent(cat: Long, paise: Long, day: Int = 10, hour: Int = 13) = Entry(dec, cat, paise, EntryKind.SPENT, at(day, hour))

    private fun advise(entries: List<Entry>, income: Long = 10_000_00, usual: Map<Long, Long> = emptyMap(), limits: Map<Long, Long> = emptyMap()) =
        Advisor.advise(
            AdviceInput(
                summary = Insights.summarize(dec, entries, mapOf(dec to income)),
                entries = entries, usual = usual, natures = natures, limits = limits, names = names,
                zone = ZoneOffset.UTC,
            ),
        )

    @Test fun guessesNaturesFromNames() {
        assertEquals(Nature.CONTROL, Nature.guess("Food", false))
        assertEquals(Nature.TREAT, Nature.guess("Snacks", false))
        assertEquals(Nature.NEED, Nature.guess("Stationery", false))
        assertEquals(Nature.FIXED, Nature.guess("Subscriptions", false))
        assertEquals(Nature.SAVING, Nature.guess("SIP / Invest", false))
        assertEquals(Nature.PEOPLE, Nature.guess("Lent", true))
        assertEquals(Nature.TREAT, Nature.guess("Other", false))
    }

    @Test fun manySmallLateNightSnacksAreCravingsAndHalfIsSavable() {
        // 8 snack buys of ₹80, 4 of them after 10 pm.
        val entries = (1..8).map { spent(snacks, 80_00, day = it, hour = if (it % 2 == 0) 23 else 16) }
        val advice = advise(entries)
        val craving = advice.insights.first { it.title.contains("cravings") }
        assertEquals(Tone.WARN, craving.tone)
        assertEquals(320_00L, craving.savePaise) // half of ₹640
        assertTrue(craving.body.contains("after 10 pm"))
    }

    @Test fun stationeryIsNeverATip() {
        val advice = advise(listOf(spent(stationery, 3_000_00)), usual = mapOf(stationery to 500_00))
        assertTrue(advice.tips.isEmpty())
        assertNotNull(advice.insights.firstOrNull { it.tone == Tone.PRAISE && it.body.contains("Stationery") })
    }

    @Test fun foodAboveUsualSuggestsGettingBackToUsual() {
        val advice = advise(listOf(spent(food, 5_200_00)), usual = mapOf(food to 4_400_00))
        val tip = advice.tips.single()
        assertEquals(800_00L, tip.savePaise)
        assertTrue(tip.title.contains("Food"))
    }

    @Test fun currentMonthOnlyCountsWhatIsStillAhead() {
        // Day 15 of 30, Food ₹3,000 so far against a usual ₹3,000 a month (₹1,500 by now).
        // Rest of month at this pace = ₹3,000; at usual pace = ₹1,500; so ₹1,500 is still savable.
        val entries = listOf(spent(food, 3_000_00))
        val advice = Advisor.advise(
            AdviceInput(
                summary = Insights.summarize(dec, entries, mapOf(dec to 10_000_00L)),
                entries = entries, usual = mapOf(food to 3_000_00L), natures = natures, limits = emptyMap(), names = names,
                dayOfMonth = 15, daysInMonth = 30, zone = ZoneOffset.UTC,
            ),
        )
        assertEquals(1_500_00L, advice.tips.single().savePaise)
        assertTrue(advice.tips.single().title.contains("running ahead"))
    }

    @Test fun currentMonthCravingsHalveTheRestOfTheMonth() {
        // ₹80 x 8 in 10 days of 30: ₹640 so far, ₹1,280 still to come at this pace; half = ₹640.
        val entries = (1..8).map { spent(snacks, 80_00, day = it) }
        val advice = Advisor.advise(
            AdviceInput(
                summary = Insights.summarize(dec, entries, mapOf(dec to 10_000_00L)),
                entries = entries, usual = emptyMap(), natures = natures, limits = emptyMap(), names = names,
                dayOfMonth = 10, daysInMonth = 30, zone = ZoneOffset.UTC,
            ),
        )
        assertEquals(640_00L, advice.tips.single().savePaise)
    }

    @Test fun foodNearUsualIsPraised() {
        val advice = advise(listOf(spent(food, 4_500_00)), usual = mapOf(food to 4_400_00))
        assertTrue(advice.tips.isEmpty())
        assertNotNull(advice.insights.firstOrNull { it.title == "Food stayed in control" })
    }

    @Test fun lendingIsLeftOutOfTheSplit() {
        val advice = advise(listOf(spent(lent, 2_000_00), spent(food, 1_000_00)))
        assertNull(advice.split[Nature.PEOPLE])
        assertEquals(1_000_00L, advice.split[Nature.CONTROL])
    }

    @Test fun treatsOverThirtyPercentGetAWarning() {
        val advice = advise(listOf(spent(snacks, 4_000_00, hour = 13)))
        assertNotNull(advice.insights.firstOrNull { it.tone == Tone.WARN && it.title.startsWith("Treats took 40%") })
    }

    @Test fun spendingMoreThanYouHadIsAnAlertAndComesFirst() {
        val advice = advise(listOf(spent(food, 12_000_00)))
        assertEquals(Tone.ALERT, advice.insights.first().tone)
    }

    @Test fun usualIsTheAverageOfRecentMonthsWithSpending() {
        val months = listOf(
            Insights.summarize(nov.minusMonths(1), listOf(Entry(nov.minusMonths(1), food, 4_000_00, EntryKind.SPENT)), emptyMap()),
            Insights.summarize(nov, listOf(Entry(nov, food, 5_000_00, EntryKind.SPENT), Entry(nov, snacks, 600_00, EntryKind.SPENT)), emptyMap()),
        )
        val usual = Advisor.usual(months)
        assertEquals(4_500_00L, usual[food])
        assertEquals(300_00L, usual[snacks]) // 0 one month, 600 the other
    }
}
