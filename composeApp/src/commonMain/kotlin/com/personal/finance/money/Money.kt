package com.personal.finance.money

import kotlin.jvm.JvmInline

/**
 * An amount of money, stored as whole hundredths: fen for yuan (¥1 = 100 fen), cents for dollars.
 * Which currency it is in comes from its account; see [Currency].
 *
 * Whole numbers add up exactly; decimals don't (in floating point, 0.1 + 0.2 = 0.30000000000000004).
 * So every amount in the app is a Money, and Double/Float are never used for money.
 */
@JvmInline
value class Money(val fen: Long) : Comparable<Money> {

    operator fun plus(other: Money): Money = Money(fen + other.fen)
    operator fun minus(other: Money): Money = Money(fen - other.fen)
    operator fun unaryMinus(): Money = Money(-fen)
    override fun compareTo(other: Money): Int = fen.compareTo(other.fen)

    val isNegative: Boolean get() = fen < 0

    private val absFen: Long get() = if (fen < 0) -fen else fen

    /** Whole yuan with thousands separators and no sign: "2,420". */
    val yuanPart: String get() = groupThousands(absFen / 100)

    /** The fen, always two digits: "00", "50". */
    val fenPart: String get() = (absFen % 100).toString().padStart(2, '0')

    /** Whole units, rounded to the nearest: for currencies without small coins (Rp16,500). */
    val roundedPart: String get() = groupThousands((absFen + 50) / 100)

    /** In the main currency: "¥2,420.00", or "−¥16.00" for a negative amount. */
    fun format(): String = format(Currencies.main)

    /** "$2,420.00", "Rp150,000" (no decimals for rupiah, yen and won). */
    fun format(currency: Currency): String =
        if (currency.decimals == 0) {
            (if (absFen >= 50 && isNegative) "−" else "") + currency.symbol + roundedPart
        } else {
            (if (isNegative) "−" else "") + currency.symbol + yuanPart + "." + fenPart
        }

    /** Whole units only, rounded toward zero: "¥580", "−¥40". For summaries where fen are noise. */
    fun formatWhole(): String = formatWhole(Currencies.main)

    fun formatWhole(currency: Currency): String =
        if (currency.decimals == 0) format(currency) // already whole: round the same way everywhere
        else (if (fen <= -100) "−" else "") + currency.symbol + yuanPart

    override fun toString(): String = format()

    companion object {
        val ZERO = Money(0)

        fun yuan(yuan: Long): Money = Money(yuan * 100)

        /**
         * Reads what the user typed on the keypad: "25", "25.", "25.5", "25.50", ".5".
         * Returns null for anything that isn't an amount (letters, two dots, more than 2 decimals).
         */
        fun parse(text: String): Money? {
            val t = text.trim()
            val parts = t.split('.')
            if (parts.size > 2) return null
            val whole = parts[0]
            val frac = parts.getOrElse(1) { "" }
            if (whole.isEmpty() && frac.isEmpty()) return null
            if (!whole.all { it in '0'..'9' } || !frac.all { it in '0'..'9' }) return null
            if (frac.length > 2 || whole.length > 12) return null
            val yuan = if (whole.isEmpty()) 0L else whole.toLong()
            return Money(yuan * 100 + frac.padEnd(2, '0').toLong())
        }

        /** Like [parse], but also accepts a leading minus ("-", "−") for balances that are below zero. */
        fun parseSigned(text: String): Money? {
            val t = text.trim()
            val negative = t.startsWith('-') || t.startsWith('−')
            val amount = parse(if (negative) t.drop(1) else t) ?: return null
            return if (negative) -amount else amount
        }

        /** What a text field should start with when editing [amount]: "1240.5" → "1240.50", zero → "". */
        fun editText(amount: Money): String = when {
            amount.fen == 0L -> ""
            else -> (if (amount.isNegative) "-" else "") + amount.yuanPart.replace(",", "") + "." + amount.fenPart
        }
    }
}

fun Iterable<Money>.sum(): Money = Money(sumOf { it.fen })

internal fun groupThousands(n: Long): String {
    val digits = n.toString()
    return buildString {
        digits.forEachIndexed { i, c ->
            if (i > 0 && (digits.length - i) % 3 == 0) append(',')
            append(c)
        }
    }
}
