package com.personal.finance.money

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * A currency an account can hold. Every amount is still stored as whole hundredths ("fen"), whatever
 * the currency, so ¥16.50, $16.50 and Rp16,500 are 1650, 1650 and 1650000. [decimals] only changes
 * how an amount is shown and typed: yen, won and rupiah have no small coins in daily use.
 */
data class Currency(val code: String, val symbol: String, val name: String, val decimals: Int = 2)

/** The currencies Mossle can convert: the ones the European Central Bank publishes daily rates for. */
object Currencies {
    val CNY = Currency("CNY", "¥", "Chinese yuan")

    val all: List<Currency> = listOf(
        CNY,
        Currency("IDR", "Rp", "Indonesian rupiah", 0),
        Currency("USD", "$", "US dollar"),
        Currency("EUR", "€", "Euro"),
        Currency("HKD", "HK$", "Hong Kong dollar"),
        Currency("SGD", "S$", "Singapore dollar"),
        Currency("MYR", "RM", "Malaysian ringgit"),
        Currency("JPY", "JP¥", "Japanese yen", 0),
        Currency("KRW", "₩", "South Korean won", 0),
        Currency("THB", "฿", "Thai baht"),
        Currency("PHP", "₱", "Philippine peso"),
        Currency("INR", "₹", "Indian rupee"),
        Currency("AUD", "A$", "Australian dollar"),
        Currency("NZD", "NZ$", "New Zealand dollar"),
        Currency("GBP", "£", "British pound"),
        Currency("CHF", "CHF ", "Swiss franc"),
        Currency("CAD", "C$", "Canadian dollar"),
        Currency("MXN", "MX$", "Mexican peso"),
        Currency("BRL", "R$", "Brazilian real"),
        Currency("ZAR", "R", "South African rand"),
        Currency("TRY", "₺", "Turkish lira"),
        Currency("ILS", "₪", "Israeli shekel"),
        Currency("SEK", "SEK ", "Swedish krona"),
        Currency("NOK", "NOK ", "Norwegian krone"),
        Currency("DKK", "DKK ", "Danish krone"),
        Currency("ISK", "ISK ", "Icelandic króna", 0),
        Currency("PLN", "PLN ", "Polish złoty"),
        Currency("CZK", "CZK ", "Czech koruna"),
        Currency("HUF", "HUF ", "Hungarian forint", 0),
        Currency("RON", "RON ", "Romanian leu"),
    )

    private val byCode = all.associateBy { it.code }

    /** The currency for [code]; an unknown code (from a newer backup, say) is shown as its code. */
    fun of(code: String?): Currency = code?.let(byCode::get) ?: code?.let { Currency(it, "$it ", it) } ?: CNY

    /**
     * The main currency from Settings: totals, the budget and reports are in it.
     * Snapshot state, so every amount on screen redraws when it changes.
     */
    var main: Currency by mutableStateOf(CNY)
}
