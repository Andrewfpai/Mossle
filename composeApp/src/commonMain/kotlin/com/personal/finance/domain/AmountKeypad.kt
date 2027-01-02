package com.personal.finance.domain

import com.personal.finance.money.Currencies
import com.personal.finance.money.Currency
import com.personal.finance.money.Money
import com.personal.finance.money.groupThousands

/**
 * The Add screen's number pad. The typed amount is kept as text ("25", "25.5") so the
 * display can show exactly what was typed; it is only turned into [Money] when saved.
 *
 * It is also a small calculator: "12+8.5*3" (shown as 12 + 8.5 × 3) saves its total.
 * Operators are stored as + - * / and × ÷ come before + −.
 */
object AmountKeypad {
    /** Up to ¥999,999,999. */
    const val MAX_WHOLE_DIGITS = 9

    /** Currencies without decimals have bigger numbers: up to Rp999,999,999,999. */
    const val MAX_WHOLE_DIGITS_NO_DECIMALS = 12

    /** A long sum is fine, an endless one isn't. */
    private const val MAX_LENGTH = 80

    private const val OPERATORS = "+-*/"

    fun press(input: String, key: Char, currency: Currency = Currencies.CNY): String {
        val op = operatorFor(key)
        if (op != null) {
            return when {
                input.isEmpty() -> input // nothing to add to yet
                input.last() in OPERATORS -> input.dropLast(1) + op // changed their mind
                input.length >= MAX_LENGTH -> input
                else -> input.removeSuffix(".") + op
            }
        }
        if (key != '.' && key !in '0'..'9') return input
        // The digit and dot rules are about the number being typed: the text after the last operator.
        val start = input.indexOfLast { it in OPERATORS } + 1
        val before = input.substring(0, start)
        val number = input.substring(start)
        if (input.length >= MAX_LENGTH) return input
        return before + pressNumber(number, key, currency)
    }

    private fun pressNumber(input: String, key: Char, currency: Currency): String {
        val dot = input.indexOf('.')
        val maxDigits = if (currency.decimals == 0) MAX_WHOLE_DIGITS_NO_DECIMALS else MAX_WHOLE_DIGITS
        return when (key) {
            '.' -> when {
                currency.decimals == 0 -> input // no small coins: rupiah, yen, won
                dot >= 0 -> input
                input.isEmpty() -> "0."
                else -> "$input."
            }
            else -> when {
                dot >= 0 -> if (input.length - dot - 1 >= 2) input else input + key // 2 decimals max
                input == "0" -> key.toString() // no leading zeros
                input.length >= maxDigits -> input
                else -> input + key
            }
        }
    }

    private fun operatorFor(key: Char): Char? = when (key) {
        '+' -> '+'
        '-', '−' -> '-'
        '*', '×' -> '*'
        '/', '÷' -> '/'
        else -> null
    }

    fun backspace(input: String): String = input.dropLast(1)

    fun hasOperator(input: String): Boolean = input.any { it in OPERATORS }

    /** What gets saved: the total of what was typed, or zero when it can't be worked out. */
    fun amount(input: String, currency: Currency = Currencies.CNY): Money =
        when (val r = evaluate(input, currency)) {
            is Result.Total -> if (r.fen < 0 || r.fen > maxFen(currency)) Money.ZERO else Money(r.fen)
            else -> Money.ZERO
        }

    /** Why the sum can't be saved, or null when it can. */
    fun problem(input: String, currency: Currency = Currencies.CNY): String? =
        when (val r = evaluate(input, currency)) {
            Result.DivideByZero -> "Can't divide by zero"
            Result.TooLarge -> "Too large"
            is Result.Total -> when {
                r.fen < 0 -> "The total is below zero"
                r.fen > maxFen(currency) -> "Too large"
                else -> null
            }
            Result.Empty -> null
        }

    /** Drops the decimals from every number, for an account whose currency has none. */
    fun dropDecimals(input: String): String = input.replace(Regex("\\.[0-9]*"), "")

    /**
     * The sum as typed, for the line above the total: "12+1250.5*3" → "12 + 1,250.5 × 3".
     * Null while there's no operator, so a plain amount looks as it always did.
     */
    fun expression(input: String): String? {
        if (!hasOperator(input)) return null
        return buildString {
            var number = StringBuilder()
            fun flush() {
                if (number.isEmpty()) return
                val text = number.toString()
                val whole = text.substringBefore('.')
                append(groupThousands(if (whole.isEmpty()) 0 else whole.toLong()))
                if ('.' in text) append('.').append(text.substringAfter('.'))
                number = StringBuilder()
            }
            input.forEach { ch ->
                if (ch in OPERATORS) {
                    flush()
                    append(
                        when (ch) {
                            '+' -> " + "
                            '-' -> " − "
                            '*' -> " × "
                            else -> " ÷ "
                        },
                    )
                } else {
                    number.append(ch)
                }
            }
            flush()
        }.trimEnd()
    }

    /**
     * What to show: the typed part in full colour and a dimmed hint after it.
     * "" → ("", "¥0.00"), "25" → ("¥25", ".00"), "25.5" → ("¥25.5", "0"), "2500" → ("¥2,500", ".00").
     * With an operator it shows the live total instead: "12+8" → ("¥20.00", "").
     */
    fun display(input: String, currency: Currency = Currencies.CNY): AmountDisplay {
        val symbol = currency.symbol
        val zeroHint = if (currency.decimals == 0) "0" else "0.00"
        if (input.isEmpty()) return AmountDisplay(typed = "", hint = symbol + zeroHint)
        if (hasOperator(input)) {
            return when (val r = evaluate(input, currency)) {
                is Result.Total -> AmountDisplay(typed = Money(r.fen).format(currency), hint = "")
                else -> AmountDisplay(typed = "", hint = symbol + zeroHint)
            }
        }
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

    private fun maxFen(currency: Currency): Long =
        if (currency.decimals == 0) 999_999_999_999_00L else 999_999_999_99L

    private sealed interface Result {
        data class Total(val fen: Long) : Result
        data object DivideByZero : Result
        data object TooLarge : Result
        data object Empty : Result
    }

    /** Works out the sum in whole hundredths, × and ÷ first, each step rounded half up. */
    private fun evaluate(input: String, currency: Currency): Result {
        val text = input.trimEnd { it in OPERATORS } // a trailing operator waits for its number
        if (text.isEmpty()) return Result.Empty
        val numbers = mutableListOf<Long>()
        val ops = mutableListOf<Char>()
        var start = 0
        for (i in text.indices) {
            if (text[i] in OPERATORS) {
                numbers += Money.parse(text.substring(start, i))?.fen ?: return Result.Empty
                ops += text[i]
                start = i + 1
            }
        }
        numbers += Money.parse(text.substring(start))?.fen ?: return Result.Empty

        var total = 0L
        var term = numbers[0]
        var sign = 1L
        for (i in ops.indices) {
            val next = numbers[i + 1]
            when (ops[i]) {
                '*' -> term = times(term, next) ?: return Result.TooLarge
                '/' -> {
                    if (next == 0L) return Result.DivideByZero
                    term = divide(term, next) ?: return Result.TooLarge
                }
                else -> {
                    total = plus(total, sign * term) ?: return Result.TooLarge
                    sign = if (ops[i] == '-') -1L else 1L
                    term = next
                }
            }
        }
        total = plus(total, sign * term) ?: return Result.TooLarge
        // Rupiah and yen have no small coins: a sum like Rp10,000 ÷ 3 rounds to the whole rupiah.
        if (currency.decimals == 0) total = if (total >= 0) (total + 50) / 100 * 100 else -((-total + 50) / 100 * 100)
        return Result.Total(total)
    }

    // Safe far beyond any real amount; null means the numbers got absurdly large.
    private const val LIMIT = 1_000_000_000_000_000L

    private fun times(a: Long, b: Long): Long? {
        if (b != 0L && a > LIMIT / b) return null
        return (a * b + 50) / 100
    }

    private fun divide(a: Long, b: Long): Long? {
        if (a > LIMIT / 100) return null
        return (a * 100 + b / 2) / b
    }

    private fun plus(a: Long, b: Long): Long? {
        val sum = a + b
        return if (sum > LIMIT || sum < -LIMIT) null else sum
    }
}

data class AmountDisplay(val typed: String, val hint: String)
