package com.knowyourbills.app.ui

import com.knowyourbills.app.data.DefaultCategories
import com.knowyourbills.app.data.Person
import com.knowyourbills.app.data.Txn
import java.time.YearMonth

/**
 * Fake data for @Preview functions. Previews can't open the real database,
 * so they draw the UI from this sample state instead.
 */
internal object PreviewData {
    /** The default categories, given ids, with limits on Food and Social. */
    val categories = (DefaultCategories.expense + DefaultCategories.income).mapIndexed { i, c ->
        val id = i + 1L
        when (c.name) {
            "Food" -> c.copy(id = id, monthlyLimitPaise = 6_000_00)
            "Social" -> c.copy(id = id, monthlyLimitPaise = 3_000_00)
            else -> c.copy(id = id)
        }
    }

    /** Food: ₹4,200 of ₹6,000 (70%, green). Social: ₹3,400 of ₹3,000 (over, red). */
    private val spentByCategory = mapOf(1L to 4_200_00L, 2L to 3_400_00L, 3L to 800_00L)

    private fun cat(name: String) = categories.first { it.name == name }.id
    private const val DAY = 86_400_000L
    private const val NOW = 1_797_000_000_000L // mid-December 2026

    private fun entry(personId: Long, category: String, paise: Long, daysAgo: Int, note: String? = null) = Txn(
        id = personId * 100 + daysAgo, amountPaise = paise, categoryId = cat(category),
        timestamp = NOW - daysAgo * DAY, yearMonth = "2026-12", note = note, personId = personId,
    )

    /** Rahul owes you ₹300, you owe Priya ₹600, you and Aman are square. */
    val people = listOf(
        PersonDues(
            Person(1, "Rahul"), 300_00,
            listOf(entry(1, "Got back", 200_00, 2), entry(1, "Lent", 500_00, 9, "movie tickets")),
        ),
        PersonDues(
            Person(2, "Priya"), -600_00,
            listOf(entry(2, "Paid back", 400_00, 1), entry(2, "Debt", 1_000_00, 20)),
        ),
        PersonDues(Person(3, "Aman"), 0, listOf(entry(3, "Got back", 150_00, 5), entry(3, "Lent", 150_00, 12))),
    )

    val state = UiState(
        loaded = true,
        month = YearMonth.of(2026, 12),
        incomePaise = 30_000_00,
        spentPaise = spentByCategory.values.sum(),
        committedPaise = 5_000_00,
        extraIncomePaise = 2_000_00,
        quickCategories = categories.filter { !it.isIncome },
        incomeCategories = categories.filter { it.isIncome },
        activeCategories = categories,
        categoryById = categories.associateBy { it.id },
        stats = categories.filter { !it.isIncome }.associate { it.id to CategoryStat(it, spentByCategory[it.id] ?: 0) },
        people = people,
        personById = people.associate { it.person.id to it.person },
    )

    /**
     * Four months of made-up spending for the Performance and Profile previews. Social goes over
     * its ₹3,000 limit in two of them; September is the thrifty one.
     */
    val history: HistoryData = run {
        val dec = YearMonth.of(2026, 12)
        val perMonth = listOf(
            // Food, Snacks, Social, Travel, Shopping, Subscriptions, Health
            listOf(5_200_00L, 900_00L, 3_600_00L, 1_400_00L, 2_500_00L, 649_00L, 0L),
            listOf(4_100_00L, 600_00L, 2_200_00L, 900_00L, 0L, 649_00L, 1_200_00L),
            listOf(6_300_00L, 1_100_00L, 3_900_00L, 2_200_00L, 4_800_00L, 649_00L, 300_00L),
            listOf(4_200_00L, 800_00L, 3_400_00L, 800_00L, 1_500_00L, 649_00L, 0L),
        )
        val names = listOf("Food", "Snacks", "Social", "Travel", "Shopping", "Subscriptions", "Health")
        val entries = perMonth.flatMapIndexed { i, amounts ->
            val m = dec.minusMonths(3L - i)
            amounts.mapIndexedNotNull { j, p ->
                if (p == 0L) null
                else com.knowyourbills.app.domain.Entry(m, cat(names[j]), p, com.knowyourbills.app.domain.EntryKind.SPENT, NOW - (3 - i) * 30 * DAY - j * DAY)
            }
        }
        HistoryData(loaded = true, entries = entries, incomes = mapOf(dec.minusMonths(3) to 20_000_00L))
    }

    /** What a brand-new user sees: no income set yet. */
    val firstRunState = state.copy(
        incomePaise = 0, extraIncomePaise = 0, spentPaise = 0, committedPaise = 0,
        people = emptyList(), personById = emptyMap(),
    )
}
