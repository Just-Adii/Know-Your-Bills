package com.knowyourbills.app.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * What kind of spending a category is. This is how the coach weighs things: stationery is
 * important (never scolded), food matters but should be kept in check, snacks are where
 * cravings show up.
 */
enum class Nature(val glyph: String, val label: String, val blurb: String) {
    NEED("brick", "Need", "Important. Never counted against you."),
    CONTROL("scale", "Keep in check", "Necessary, but easy to overdo (food, travel)."),
    TREAT("candy", "Treat", "Wants and cravings. Where saving is easiest."),
    FIXED("pin", "Fixed", "Same every month (subscriptions, rent)."),
    SAVING("leaf", "Saving", "Money set aside for you. Always good."),
    PEOPLE("people", "People", "Lending and paying back. Not judged as a habit."),
    ;

    companion object {
        /** The types you can pick in Settings (People is set automatically for Lent / Paid back). */
        val choosable = listOf(NEED, CONTROL, TREAT, FIXED, SAVING)

        /** A sensible default from the category's name, used until you pick one in Settings. */
        fun guess(name: String, hasPersonFlow: Boolean): Nature {
            if (hasPersonFlow) return PEOPLE
            val n = name.lowercase()
            fun has(vararg words: String) = words.any { it in n }
            return when {
                has("sip", "invest", "saving", "mutual", "fd", "gold") -> SAVING
                has("subscri", "netflix", "spotify", "prime", "recharge", "rent", "emi", "wifi", "internet") -> FIXED
                has("stationer", "book", "health", "medic", "doctor", "pharma", "fee", "educat", "course", "bill") -> NEED
                has("food", "grocer", "meal", "travel", "fuel", "petrol", "cab", "bus", "metro", "commute", "transport") -> CONTROL
                else -> TREAT // snacks, social, shopping, other, coffee, games…
            }
        }
    }
}

/** How a line of advice should feel. Shown with its own glyph and colour, never colour alone. */
enum class Tone { PRAISE, NEUTRAL, WARN, ALERT }

/** One observation, written like a person would say it. [savePaise] > 0 when it's a saving tip. */
data class Insight(
    val tone: Tone,
    /** A glyph key (see ui/Glyphs.kt). */
    val glyph: String,
    val title: String,
    val body: String,
    val savePaise: Long = 0,
)

/** The full read on a period: how money split across natures, the tips, and what was savable. */
data class Advice(
    /** Spending per nature (People excluded: lending isn't a habit). */
    val split: Map<Nature, Long>,
    val inPaise: Long,
    val insights: List<Insight>,
) {
    /** The total of every saving tip, i.e. "you could have saved about ₹X". */
    val couldSavePaise: Long get() = insights.sumOf { it.savePaise }
    val tips: List<Insight> get() = insights.filter { it.savePaise > 0 }.sortedByDescending { it.savePaise }
}

/** Everything the coach looks at. Built by the screen from the report data. */
data class AdviceInput(
    val summary: MonthSummary,
    /** This period's SPENT entries (with timestamps, for craving patterns). */
    val entries: List<Entry>,
    /** Each category's usual monthly spend (average of recent months), or empty if there's no history. */
    val usual: Map<Long, Long>,
    val natures: Map<Long, Nature>,
    val limits: Map<Long, Long>,
    /** "Snacks" for each category id. */
    val names: Map<Long, String>,
    /** How many months the period covers (1 for a month, more for all time). */
    val months: Int = 1,
    /** For the current month: days gone so far and days in the month, to project the month's end. */
    val dayOfMonth: Int? = null,
    val daysInMonth: Int? = null,
    val zone: ZoneId = ZoneId.systemDefault(),
)

/**
 * The money coach. Turns a period's numbers into weighed, specific advice.
 *
 * The savings it suggests are deliberately modest and always explained: getting back to your
 * own usual, staying inside your own limit, or halving small craving buys. Never "spend
 * nothing", and never on needs.
 */
object Advisor {
    /** Guidelines from the 50/30/20 rule: about half on needs, under a third on wants, a fifth kept. */
    const val NEEDS_SHARE = 0.50f
    const val WANTS_SHARE = 0.30f
    const val SAVE_SHARE = 0.20f

    /** Ignore differences smaller than this: nobody needs advice about ₹50. */
    private const val NOISE_PAISE = 200_00L

    fun advise(input: AdviceInput): Advice {
        val s = input.summary
        val natureOf = { id: Long -> input.natures[id] ?: Nature.TREAT }
        val split = s.byCategory.groupBy({ natureOf(it.first) }, { it.second })
            .mapValues { (_, v) -> v.sum() }
            .filterKeys { it != Nature.PEOPLE }

        // For the current month, project to the month's end before comparing with "usual".
        // Too early in the month (first week) the projection is noise, so compare nothing.
        val projecting = input.dayOfMonth != null && input.daysInMonth != null
        val factor = if (projecting) input.daysInMonth!!.toFloat() / input.dayOfMonth!! else 1f
        val canCompare = !projecting || input.dayOfMonth!! >= 7

        val out = mutableListOf<Insight>()
        out += splitInsights(split, s, input.months)
        if (projecting) paceInsight(s, factor, input.dayOfMonth!!)?.let { out += it }

        for ((id, spent) in s.byCategory) {
            val name = input.names[id] ?: "Something"
            val usual = input.usual[id]?.takeIf { canCompare && it > 0 }
            val limit = input.limits[id]?.let { it * input.months }
            val catEntries = input.entries.filter { it.categoryId == id }
            when (natureOf(id)) {
                Nature.CONTROL -> out += controlInsight(name, spent, usual, limit, input)
                Nature.TREAT -> out += treatInsights(name, spent, usual, limit, catEntries, split, input)
                else -> Unit
            }
        }
        needsInsight(s, natureOf, input)?.let { out += it }
        fixedInsight(s, natureOf, input)?.let { out += it }
        savingInsight(split, s)?.let { out += it }
        peopleInsight(s, natureOf)?.let { out += it }

        // Alerts first, then warnings, then the rest; within a tone, the bigger saving first.
        val order = listOf(Tone.ALERT, Tone.WARN, Tone.NEUTRAL, Tone.PRAISE)
        return Advice(split, s.inPaise, out.sortedWith(compareBy<Insight> { order.indexOf(it.tone) }.thenByDescending { it.savePaise }))
    }

    /** Advice talks in whole rupees: "about ₹480", never "₹479.36". */
    private fun r(paise: Long): Long = (paise + 50) / 100 * 100

    private fun pct(part: Long, whole: Long) = if (whole > 0) (100f * part / whole).roundToInt() else 0

    /** How the money divided up, weighed against 50/30/20. */
    private fun splitInsights(split: Map<Nature, Long>, s: MonthSummary, months: Int): List<Insight> {
        if (s.inPaise <= 0 || s.spentPaise <= 0) return emptyList()
        val wants = split[Nature.TREAT] ?: 0
        val needs = (split[Nature.NEED] ?: 0) + (split[Nature.CONTROL] ?: 0) + (split[Nature.FIXED] ?: 0)
        val kept = (split[Nature.SAVING] ?: 0) + maxOf(s.savedPaise, 0)
        val wantsPct = pct(wants, s.inPaise)
        val out = mutableListOf<Insight>()
        when {
            wants > s.inPaise * WANTS_SHARE -> out += Insight(
                Tone.WARN, "candy", "Treats took $wantsPct% of your money",
                "A healthy ceiling is about 30%. Treats aren't bad, but beyond that they start eating into " +
                    "what you keep. The treat lines in this list show where it went.",
            )
            wants > 0 -> out += Insight(
                Tone.PRAISE, "candy", "Treats stayed at $wantsPct% of your money",
                "Under the ~30% guideline. You enjoyed things without letting them run the month.",
            )
        }
        if (needs > s.inPaise * NEEDS_SHARE && needs > 0) {
            out += Insight(
                Tone.NEUTRAL, "brick", "Needs and essentials took ${pct(needs, s.inPaise)}%",
                "That's above the usual ~50%. Not wrong (some months are just expensive), but it leaves less room " +
                    "for anything else" + if (months == 1) "." else " over time.",
            )
        }
        val keptPct = pct(kept, s.inPaise)
        out += when {
            s.savedPaise < 0 -> Insight(
                Tone.ALERT, "alert", "You spent ${Money.format(-s.savedPaise)} more than you had",
                "That gap gets covered by savings or borrowing. Start with the biggest saving above: it's the quickest way back.",
            )
            kept >= s.inPaise * SAVE_SHARE -> Insight(
                Tone.PRAISE, "coins", "You kept $keptPct% of your money",
                "The goal is 20% or more, and you're there. That's what makes future plans possible.",
            )
            else -> Insight(
                Tone.WARN, "coins", "You kept only $keptPct% of your money",
                "Aim for about 20% (${Money.format(r((s.inPaise * SAVE_SHARE).roundToLong()))}). The savings tips above would get you most of the way.",
            )
        }
        return out
    }

    /** Current month only: where you'll land if you keep going like this. */
    private fun paceInsight(s: MonthSummary, factor: Float, day: Int): Insight? {
        // Already past what came in? The "spent more than you had" alert says it; don't repeat it.
        if (day < 5 || s.inPaise <= 0 || s.spentPaise <= 0 || s.savedPaise < 0) return null
        val projected = (s.spentPaise * factor).roundToLong()
        return if (projected > s.inPaise) {
            Insight(
                Tone.ALERT, "compass", "On pace to overspend by about ${Money.format(r(projected - s.inPaise))}",
                "At this rate the month ends around ${Money.format(r(projected))} against ${Money.format(s.inPaise)} coming in. " +
                    "Slowing down now, while there's time, matters more than any single tip.",
            )
        } else {
            Insight(
                Tone.PRAISE, "compass", "On pace to keep about ${Money.format(r(s.inPaise - projected))}",
                "If the rest of the month looks like the first $day days, you'll finish around ${Money.format(r(projected))} spent.",
            )
        }
    }

    /** How far a category ran past your usual or its limit, what's realistically savable, and why. */
    private data class Excess(val save: Long, val why: String)

    /**
     * A finished month: the excess is simply what you spent above your usual (or limit).
     *
     * The current month is different: money already spent can't be saved any more, and a few big
     * days early on make a straight projection wild. So the question becomes "if you go back to
     * your usual pace for the days that are left, how much less do you spend?"
     */
    private fun excess(spent: Long, usual: Long?, limit: Long?, input: AdviceInput): Excess? {
        val day = input.dayOfMonth
        val dim = input.daysInMonth
        val candidates = mutableListOf<Excess>()
        if (day == null || dim == null) {
            usual?.let { u ->
                val over = spent - u
                if (over > NOISE_PAISE && spent > u * 1.15f) {
                    candidates += Excess(over, "${Money.format(spent)} against your usual ${Money.format(u)}")
                }
            }
            limit?.let { l ->
                if (spent > l) candidates += Excess(spent - l, "${Money.format(spent)} against a ${Money.format(l)} limit")
            }
        } else {
            val left = dim - day
            val future = r(spent * left / day) // the rest of the month, at this month's pace so far
            usual?.let { u ->
                val usualByNow = r(u * day / dim)
                if (spent > usualByNow * 1.15f && spent - usualByNow > NOISE_PAISE) {
                    val save = r(future - u * left / dim)
                    if (save > 0) {
                        candidates += Excess(
                            save,
                            "${Money.format(spent)} in $day days, when your usual by now is about ${Money.format(usualByNow)}. " +
                                "Going back to your usual pace for the last $left days saves about ${Money.format(save)}",
                        )
                    }
                }
            }
            limit?.let { l ->
                when {
                    spent > l && future > 0 -> candidates += Excess(
                        future,
                        "already ${Money.format(spent - l)} past its ${Money.format(l)} limit, so every rupee from here adds to the overspend",
                    )
                    spent + future > l -> candidates += Excess(
                        spent + future - l,
                        "at this pace it ends near ${Money.format(spent + future)} against a ${Money.format(l)} limit",
                    )
                }
            }
        }
        return candidates.maxByOrNull { it.save }
    }

    /** Food, travel: necessary, so the bar is "your own usual", not zero. */
    private fun controlInsight(name: String, spent: Long, usual: Long?, limit: Long?, input: AdviceInput): Insight {
        val e = excess(spent, usual, limit, input)
        return when {
            e != null -> Insight(
                Tone.WARN, "scale", if (input.dayOfMonth != null) "$name is running ahead" else "$name drifted up",
                "$name: ${e.why}. It's a need, but it's also the easiest big one to steer: " +
                    "a few more home-cooked or planned days gets you back on track.",
                savePaise = e.save,
            )
            usual != null -> Insight(
                Tone.PRAISE, "scale", "$name stayed in control",
                "${Money.format(spent)}, in line with your usual ${Money.format(usual)}" +
                    (if (input.dayOfMonth != null) " for this point of the month" else "") +
                    ". This is the hardest one to hold, so that's genuinely good.",
            )
            else -> Insight(
                Tone.NEUTRAL, "scale", "$name: ${Money.format(spent)}",
                "A need, so no guilt. Once there's a month or two of history, you'll see whether it's creeping up.",
            )
        }
    }

    /** Snacks, social, shopping: wants. Look for cravings, impulse buys and creep. */
    private fun treatInsights(
        name: String,
        spent: Long,
        usual: Long?,
        limit: Long?,
        entries: List<Entry>,
        split: Map<Nature, Long>,
        input: AdviceInput,
    ): List<Insight> {
        if (spent <= 0) return emptyList()
        val out = mutableListOf<Insight>()
        val count = entries.size
        val avg = if (count > 0) r(spent / count) else 0
        val perMonthCount = count.toFloat() / input.months
        val e = excess(spent, usual, limit, input)

        // 1. Lots of small buys: the classic craving pattern.
        val cravings = perMonthCount >= 6 && avg <= 300_00
        val late = entries.count { x ->
            val h = Instant.ofEpochMilli(x.timestamp).atZone(input.zone).hour
            h >= 22 || h < 4
        }
        val weekend = entries.count { x ->
            Instant.ofEpochMilli(x.timestamp).atZone(input.zone).dayOfWeek in setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
        }
        if (cravings) {
            val day = input.dayOfMonth
            val dim = input.daysInMonth
            // Finished month: half of what went on them. Current month: half of what's still to come at this pace.
            val half = r(if (day != null && dim != null) spent * (dim - day) / day / 2 else spent / 2)
            out += Insight(
                Tone.WARN, "candy", "$name: cravings are winning",
                "$count buys averaging ${Money.format(avg)} add up to ${Money.format(spent)}. Each one feels too small to matter; together they do." +
                    (if (late >= 3) " $late of them were after 10 pm: late-night cravings are the pattern." else "") +
                    (if (weekend * 2 > count && count >= 4) " Most happen on weekends." else "") +
                    (if (day != null) " Halving them for the rest of the month" else " Halving them") +
                    " saves about ${Money.format(half)} with barely any sacrifice.",
                // Exactly what the text promises: half of them.
                savePaise = half,
            )
            return out
        }

        // 2. One big buy that dominated your wants: an impulse, or a planned treat?
        val wants = split[Nature.TREAT] ?: 0
        val biggest = entries.maxByOrNull { it.paise }
        if (biggest != null && wants > 0 && biggest.paise >= 1_000_00 && biggest.paise * 4 >= wants) {
            out += Insight(
                Tone.NEUTRAL, "cart", "One ${Money.format(biggest.paise)} $name buy was ${pct(biggest.paise, wants)}% of your treats",
                "Big buys are fine when they're planned. If this one wasn't, try a 48-hour rule next time: " +
                    "if you still want it two days later, it's real.",
            )
        }

        // 3. Creeping above your usual, or over your own limit.
        if (e != null) {
            out += Insight(
                Tone.WARN, "candy", "$name is above where it should be",
                "$name: ${e.why}. It's a want, so this is the first place to trim.",
                savePaise = e.save,
            )
        }
        return out
    }

    /** Stationery, health, books: reassure, never scold. */
    private fun needsInsight(s: MonthSummary, natureOf: (Long) -> Nature, input: AdviceInput): Insight? {
        val needs = s.byCategory.filter { natureOf(it.first) == Nature.NEED }
        if (needs.isEmpty()) return null
        val names = needs.joinToString(", ") { input.names[it.first] ?: "" }
        return Insight(
            Tone.PRAISE, "brick", "${Money.format(needs.sumOf { it.second })} on things you need",
            "$names. Important spending, so there's nothing to cut here. Money well used.",
        )
    }

    /** Subscriptions and other fixed costs: show the yearly price, which is what actually hurts. */
    private fun fixedInsight(s: MonthSummary, natureOf: (Long) -> Nature, input: AdviceInput): Insight? {
        val fixed = s.byCategory.filter { natureOf(it.first) == Nature.FIXED }
        if (fixed.isEmpty()) return null
        val perMonth = fixed.sumOf { it.second } / input.months
        val names = fixed.joinToString(", ") { input.names[it.first] ?: "" }
        return Insight(
            Tone.NEUTRAL, "pin", "${Money.format(perMonth)} a month is ${Money.format(perMonth * 12)} a year",
            "$names. Fixed costs are easy to forget because they're automatic. Check you still use each one: cancelling one gives money back every month.",
        )
    }

    private fun savingInsight(split: Map<Nature, Long>, s: MonthSummary): Insight? {
        val saved = split[Nature.SAVING] ?: return null
        if (saved <= 0) return null
        return Insight(
            Tone.PRAISE, "leaf", "${Money.format(saved)} put away for future you",
            (if (s.inPaise > 0) "That's ${pct(saved, s.inPaise)}% of your money, invested before it could be spent. " else "") +
                "Paying yourself first is the habit that matters most.",
        )
    }

    private fun peopleInsight(s: MonthSummary, natureOf: (Long) -> Nature): Insight? {
        val lent = s.byCategory.filter { natureOf(it.first) == Nature.PEOPLE }.sumOf { it.second }
        if (lent <= 0) return null
        return Insight(
            Tone.NEUTRAL, "people", "${Money.format(lent)} went to lending or paying people back",
            "Left out of the habits above: it's not money you spent on yourself. Track who owes what on the People tab.",
        )
    }

    /**
     * Your usual monthly spend per category: the average of up to the last [n] months before
     * [summaries]' last one that had any spending. Empty when there's no history yet.
     */
    fun usual(previous: List<MonthSummary>, n: Int = 3): Map<Long, Long> {
        val recent = previous.filter { it.spentPaise > 0 }.takeLast(n)
        if (recent.isEmpty()) return emptyMap()
        val ids = recent.flatMap { m -> m.byCategory.map { it.first } }.toSet()
        return ids.associateWith { id -> recent.sumOf { m -> m.byCategory.firstOrNull { it.first == id }?.second ?: 0 } / recent.size }
    }
}
