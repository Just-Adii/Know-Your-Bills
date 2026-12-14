package com.knowyourbills.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class RecurringScheduleTest {
    @Test fun dueDateIsTheDayItself() =
        assertEquals(LocalDate.of(2026, 12, 5), RecurringSchedule.dueDate(5, YearMonth.of(2026, 12)))

    @Test fun day31FallsOnLastDayOfShortMonths() {
        assertEquals(LocalDate.of(2027, 2, 28), RecurringSchedule.dueDate(31, YearMonth.of(2027, 2)))
        assertEquals(LocalDate.of(2028, 2, 29), RecurringSchedule.dueDate(31, YearMonth.of(2028, 2)))
        assertEquals(LocalDate.of(2026, 11, 30), RecurringSchedule.dueDate(31, YearMonth.of(2026, 11)))
    }

    @Test fun dueOnAndAfterTheDayOnly() {
        assertFalse(RecurringSchedule.isDue(10, LocalDate.of(2026, 12, 9)))
        assertTrue(RecurringSchedule.isDue(10, LocalDate.of(2026, 12, 10)))
        assertTrue(RecurringSchedule.isDue(10, LocalDate.of(2026, 12, 25)))
        assertTrue(RecurringSchedule.isDue(31, LocalDate.of(2027, 2, 28)))
    }

    @Test fun ruleAppliesFromItsStartMonth() {
        assertFalse(RecurringSchedule.appliesTo("2027-01", YearMonth.of(2026, 12)))
        assertTrue(RecurringSchedule.appliesTo("2026-12", YearMonth.of(2026, 12)))
        assertTrue(RecurringSchedule.appliesTo("2026-03", YearMonth.of(2027, 1)))
    }
}
