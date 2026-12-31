package com.personal.finance.domain

import com.personal.finance.money.Currencies
import com.personal.finance.money.Currency
import com.personal.finance.money.Money
import com.personal.finance.money.groupThousands

/**
 * The Add screen's number pad. The typed amount is kept as text ("25", "25.5") so the
 * display can show exactly what was typed; it is only turned into [Money] when saved.
 */
object AmountKeypad {
    /** Up to ¥999,999,999. */
    const val MAX_WHOLE_DIGITS = 9

    /** Currencies without decimals have bigger numbers: up to Rp999,999,999,999. */
    const val MAX_WHOLE_DIGITS_NO_DECIMALS = 12

    fun press(input: String, key: Char, currency: Currency = Currencies.CNY): String {
        val dot = input.indexOf('.')
        val maxDigits = if (currency.decimals == 0) MAX_WHOLE_DIGITS_NO_DECIMALS else MAX_WHOLE_DIGITS
        return when (key) {
            '.' -> when {
                currency.decimals == 0 -> input // no small coins: rupiah, yen, won
                dot >= 0 -> input
                input.isEmpty() -> "0."
                else -> "$input."
            }
            in '0'..'9' -> when {
                dot >= 0 -> if (input.length - dot - 1 >= 2) input else input + key // 2 decimals max
                input == "0" -> key.toString() // no leading zeros
                input.length >= maxDigits -> input
                else -> input + key
            }
            else -> input
        }
    }

    fun backspace(input: String): String = input.dropLast(1)

    fun amount(input: String): Money = Money.parse(input) ?: Money.ZERO

    /**
     * What to show: the typed part in full colour and a dimmed hint after it.
     * "" → ("", "¥0.00"), "25" → ("¥25", ".00"), "25.5" → ("¥25.5", "0"), "2500" → ("¥2,500", ".00").
     */
    fun display(input: String, currency: Currency = Currencies.CNY): AmountDisplay {
        val symbol = currency.symbol
        val zeroHint = if (currency.decimals == 0) "0" else "0.00"
        if (input.isEmpty()) return AmountDisplay(typed = "", hint = symbol + zeroHint)
        val whole = input.substringBefore('.')
        val grouped = groupThousands(if (whole.isEmpty()) 0 else whole.toLong())
        return when {
            currency.decimals == 0 -> AmountDisplay(typed = "$symbol$grouped", hint = "")
            '.' in input -> {
                val decimals = input.substringAfter('.')
                AmountDisplay(typed = "$symbol$grouped.$decimals", hint = "0".repeat(2 - decimals.length))
            }
            else -> AmountDisplay(typed = "$symbol$grouped", hint = ".00")
        }
    }
}

data class AmountDisplay(val typed: String, val hint: String)
