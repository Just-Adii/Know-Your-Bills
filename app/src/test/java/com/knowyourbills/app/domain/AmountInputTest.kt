package com.knowyourbills.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class AmountInputTest {
    private fun type(keys: String) = keys.fold("") { acc, k -> AmountInput.press(acc, k) }

    @Test fun typesDigits() = assertEquals("250", type("250"))
    @Test fun noLeadingZeros() = assertEquals("5", type("005"))
    @Test fun dotStartsWithZero() = assertEquals("0.5", type(".5"))
    @Test fun singleDot() = assertEquals("1.5", type("1..5"))
    @Test fun maxTwoDecimals() = assertEquals("1.25", type("1.259"))
    @Test fun maxEightWholeDigits() = assertEquals("12345678", type("123456789"))
    @Test fun backspace() = assertEquals("25", type("250<"))
    @Test fun backspaceOnEmpty() = assertEquals("", type("<<"))
}
