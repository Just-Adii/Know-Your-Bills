package com.knowyourbills.app.domain

/** Pure key-press logic for the on-screen number pad. */
object AmountInput {
    const val BACKSPACE = '<'
    private const val MAX_WHOLE_DIGITS = 8 // up to ₹9,99,99,999

    fun press(current: String, key: Char): String = when {
        key == BACKSPACE -> current.dropLast(1)
        key == '.' -> when {
            '.' in current -> current
            current.isEmpty() -> "0."
            else -> "$current."
        }
        key.isDigit() -> {
            val dot = current.indexOf('.')
            when {
                dot >= 0 && current.length - dot > 2 -> current       // already has 2 decimals
                dot < 0 && current.length >= MAX_WHOLE_DIGITS -> current
                current == "0" -> key.toString()                      // no leading zeros
                else -> current + key
            }
        }
        else -> current
    }
}
