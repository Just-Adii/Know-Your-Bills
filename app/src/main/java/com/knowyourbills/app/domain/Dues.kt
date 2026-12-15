package com.knowyourbills.app.domain

/**
 * How an entry moves money between you and another person. A category with a flow (e.g. "Lent")
 * asks "who?" when you log it, and every entry then nudges that person's running balance.
 *
 * [sign] is the direction of that nudge: +1 means "they owe you more", -1 means "they owe you
 * less" (or "you owe them more", which is the same thing once the balance goes below zero).
 */
enum class PersonFlow(val sign: Int, val moneyIn: Boolean, val label: String) {
    /** You gave them money. They owe you more. */
    LENT(+1, moneyIn = false, label = "Lent (you gave)"),

    /** You paid back money you'd borrowed. You owe them less. */
    REPAID(+1, moneyIn = false, label = "Paid back (you gave)"),

    /** They returned money you'd lent. They owe you less. */
    GOT_BACK(-1, moneyIn = true, label = "Got back (they gave)"),

    /**
     * They gave you money ("Debt"). You owe them more. It's their money, so it is never added to
     * your month's income or "left": the app shows it separately as debt taken this month.
     */
    BORROWED(-1, moneyIn = true, label = "Debt (they gave)"),
}

/** One entry's effect on a person's balance. */
data class DueEntry(val personId: Long, val flow: PersonFlow, val amountPaise: Long)

object Dues {
    /**
     * Each person's balance in paise. Positive: they owe you. Negative: you owe them. Zero: settled.
     *
     * Example: lend Rahul ₹500 (+500), he pays back ₹200 (−200) → Rahul's balance is +300,
     * meaning he still owes you ₹300.
     */
    fun balances(entries: List<DueEntry>): Map<Long, Long> =
        entries.groupBy { it.personId }
            .mapValues { (_, list) -> list.sumOf { it.flow.sign * it.amountPaise } }
}
