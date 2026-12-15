package com.knowyourbills.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class DuesTest {
    private val rahul = 1L
    private val priya = 2L

    @Test fun lentThenPartlyPaidBack() {
        val b = Dues.balances(
            listOf(
                DueEntry(rahul, PersonFlow.LENT, 500_00),
                DueEntry(rahul, PersonFlow.GOT_BACK, 200_00),
            ),
        )
        assertEquals(300_00L, b[rahul]) // Rahul still owes ₹300
    }

    @Test fun borrowedThenPartlyRepaid() {
        val b = Dues.balances(
            listOf(
                DueEntry(priya, PersonFlow.BORROWED, 1_000_00),
                DueEntry(priya, PersonFlow.REPAID, 400_00),
            ),
        )
        assertEquals(-600_00L, b[priya]) // you still owe Priya ₹600
    }

    @Test fun lendingAndBorrowingWithTheSamePersonNetOut() {
        val b = Dues.balances(
            listOf(
                DueEntry(rahul, PersonFlow.LENT, 500_00),
                DueEntry(rahul, PersonFlow.BORROWED, 500_00),
            ),
        )
        assertEquals(0L, b[rahul])
    }

    @Test fun peopleAreKeptApart() {
        val b = Dues.balances(
            listOf(
                DueEntry(rahul, PersonFlow.LENT, 100_00),
                DueEntry(priya, PersonFlow.BORROWED, 50_00),
            ),
        )
        assertEquals(mapOf(rahul to 100_00L, priya to -50_00L), b)
    }
}
