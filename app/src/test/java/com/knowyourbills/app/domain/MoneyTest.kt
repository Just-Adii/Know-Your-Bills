package com.knowyourbills.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyTest {
    @Test fun formatsWithIndianGrouping() {
        assertEquals("₹0", Money.format(0))
        assertEquals("₹250", Money.format(25_000))
        assertEquals("₹250.50", Money.format(25_050))
        assertEquals("₹1,000", Money.format(1_000_00))
        assertEquals("₹1,00,000", Money.format(1_00_000_00))
        assertEquals("₹12,34,56,789", Money.format(12_34_56_789_00))
        assertEquals("-₹1,500", Money.format(-1_500_00))
    }

    @Test fun parsesUserInput() {
        assertEquals(25_000L, Money.parse("250"))
        assertEquals(25_050L, Money.parse("250.5"))
        assertEquals(25_005L, Money.parse("250.05"))
        assertEquals(50L, Money.parse(".5"))
        assertEquals(25_000L, Money.parse("250."))
        assertNull(Money.parse(""))
        assertNull(Money.parse("0"))
        assertNull(Money.parse("1.234"))
        assertNull(Money.parse("1.2.3"))
        assertNull(Money.parse("abc"))
    }

    @Test fun toInputRoundTrips() {
        for (p in listOf(1L, 99L, 100L, 25_050L, 1_00_000_00L)) {
            assertEquals(p, Money.parse(Money.toInput(p)))
        }
    }
}
