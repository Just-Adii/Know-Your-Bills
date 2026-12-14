package com.knowyourbills.app.domain

import kotlin.math.abs

/** All amounts in the app are stored as paise (1 ₹ = 100 paise) in a Long, to avoid float rounding. */
object Money {

    /** 25050 -> "₹250.50", 10000000 -> "₹1,00,000" (Indian digit grouping). */
    fun format(paise: Long): String {
        val sign = if (paise < 0) "-" else ""
        val a = abs(paise)
        val rupees = groupIndian(a / 100)
        val p = a % 100
        val fraction = if (p != 0L) "." + p.toString().padStart(2, '0') else ""
        return "$sign₹$rupees$fraction"
    }

    /** "250" -> 25000, "250.5" -> 25050. Returns null for blank, invalid or zero input. */
    fun parse(input: String): Long? {
        val s = input.trim()
        if (s.isEmpty()) return null
        val parts = s.split('.')
        if (parts.size > 2) return null
        val whole = parts[0].ifEmpty { "0" }
        if (!whole.all { it.isDigit() } || whole.length > 10) return null
        val frac = parts.getOrElse(1) { "" }
        if (frac.length > 2 || !frac.all { it.isDigit() }) return null
        val total = whole.toLong() * 100 + frac.padEnd(2, '0').toLong()
        return total.takeIf { it > 0 }
    }

    /** Inverse of [parse] for pre-filling text fields: 25000 -> "250", 25050 -> "250.50". */
    fun toInput(paise: Long): String {
        val p = abs(paise) % 100
        val r = abs(paise) / 100
        return if (p == 0L) r.toString() else "$r." + p.toString().padStart(2, '0')
    }

    internal fun groupIndian(n: Long): String {
        val s = n.toString()
        if (s.length <= 3) return s
        val last3 = s.takeLast(3)
        var rest = s.dropLast(3)
        val groups = ArrayDeque<String>()
        while (rest.length > 2) {
            groups.addFirst(rest.takeLast(2))
            rest = rest.dropLast(2)
        }
        if (rest.isNotEmpty()) groups.addFirst(rest)
        return groups.joinToString(",") + "," + last3
    }
}
