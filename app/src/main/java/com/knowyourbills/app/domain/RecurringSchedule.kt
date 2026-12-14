package com.knowyourbills.app.domain

import java.time.LocalDate
import java.time.YearMonth

object RecurringSchedule {

    /** Day 31 in a 30-day month (or 29+ in February) falls on that month's last day. */
    fun dueDate(dayOfMonth: Int, month: YearMonth): LocalDate =
        month.atDay(dayOfMonth.coerceIn(1, month.lengthOfMonth()))

    /** True once [today] has reached this month's due date. */
    fun isDue(dayOfMonth: Int, today: LocalDate): Boolean =
        !today.isBefore(dueDate(dayOfMonth, YearMonth.from(today)))

    /** A rule applies to [month] if it started on or before it. Months are "yyyy-MM" strings. */
    fun appliesTo(startMonth: String, month: YearMonth): Boolean =
        startMonth <= month.toString()
}
