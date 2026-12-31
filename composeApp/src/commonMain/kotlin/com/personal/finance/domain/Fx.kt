package com.personal.finance.domain

import com.personal.finance.data.AccountEntity
import com.personal.finance.data.EntryEntity
import com.personal.finance.data.FxRateEntity
import com.personal.finance.money.Currencies
import com.personal.finance.money.Currency
import com.personal.finance.money.Money
import kotlinx.datetime.LocalDate
import kotlin.math.roundToLong

/**
 * Daily exchange rates, as units of each currency per euro. The euro is always 1.
 * A day without a rate (a weekend, a holiday, today before the bank publishes) uses the last day before it.
 */
class RateBook(rows: List<FxRateEntity>) {
    private val days: Map<String, IntArray>
    private val rates: Map<String, DoubleArray>

    init {
        val grouped = rows.groupBy { it.currency }.mapValues { (_, list) -> list.sortedBy { it.day } }
        days = grouped.mapValues { (_, list) -> IntArray(list.size) { list[it].day } }
        rates = grouped.mapValues { (_, list) -> DoubleArray(list.size) { list[it].perEur } }
    }

    fun has(code: String): Boolean = code == EUR || code in days

    /** The last day with any rate for [code], or null. */
    fun lastDay(code: String): Int? = days[code]?.lastOrNull()

    /** Units of [code] per euro on [day], or null if no rate was ever downloaded for it. */
    fun perEur(code: String, day: Int): Double? {
        if (code == EUR) return 1.0
        val d = days[code] ?: return null
        val r = rates.getValue(code)
        var lo = 0
        var hi = d.size - 1
        if (day < d[0]) return r[0] // before the first rate: the earliest is the best guess
        while (lo < hi) { // last index with d[i] <= day
            val mid = (lo + hi + 1) / 2
            if (d[mid] <= day) lo = mid else hi = mid - 1
        }
        return r[lo]
    }

    companion object {
        const val EUR = "EUR"
        val EMPTY = RateBook(emptyList())
    }
}

/**
 * Turns amounts into the main currency. Each entry uses the rate of its own day, so last month's
 * spending stays put when rates move; balances use the latest rate.
 */
class Fx(
    val main: Currency,
    private val accountCurrency: Map<Long, Currency>,
    val rates: RateBook,
    private val dayOf: (EntryEntity) -> LocalDate,
) {
    /** True when every account is in the main currency, so nothing needs converting. */
    val isSingleCurrency: Boolean = accountCurrency.values.all { it.code == main.code }

    /** Currencies in use that have no rate yet (not downloaded, or offline since they were added). */
    val missing: Set<Currency> =
        if (isSingleCurrency) emptySet() else (accountCurrency.values + main).filterNot { rates.has(it.code) }.toSet()

    fun currencyOf(accountId: Long): Currency = accountCurrency[accountId] ?: main

    fun currencyOf(entry: EntryEntity): Currency = currencyOf(entry.accountId)

    fun currencyOf(account: AccountEntity): Currency = Currencies.of(account.currency)

    /** [fen] of [from] in [to] on [day]; null if a rate is missing. */
    fun convert(fen: Long, from: Currency, to: Currency, day: LocalDate): Long? {
        if (from.code == to.code || fen == 0L) return fen
        val epochDay = day.toEpochDays()
        val fromRate = rates.perEur(from.code, epochDay) ?: return null
        val toRate = rates.perEur(to.code, epochDay) ?: return null
        return (fen.toDouble() * toRate / fromRate).roundToLong()
    }

    /** At the latest rate: for balances and what a transfer will probably bring in. */
    fun convertNow(fen: Long, from: Currency, to: Currency, today: LocalDate): Long? = convert(fen, from, to, today)

    /** An entry's amount in the main currency on its day; 0 if its rate is missing. */
    fun toMain(entry: EntryEntity): Long {
        val from = currencyOf(entry)
        if (from.code == main.code) return entry.amountFen
        return convert(entry.amountFen, from, main, dayOf(entry)) ?: 0
    }

    /**
     * Copies of [entries] with amounts in the main currency, for totals, budgets and reports.
     * Shows nothing new when everything is already in the main currency.
     */
    fun inMain(entries: List<EntryEntity>): List<EntryEntity> =
        if (isSingleCurrency) entries
        else entries.map { e -> if (currencyOf(e).code == main.code) e else e.copy(amountFen = toMain(e), toAmountFen = null) }

    /** The sum of [balances] (each in its account's currency) in the main currency, at the latest rate. */
    fun total(balances: List<Pair<AccountEntity, Money>>, today: LocalDate): Money =
        Money(balances.sumOf { (account, balance) -> convertNow(balance.fen, currencyOf(account), main, today) ?: 0 })

    companion object {
        /** Everything in one currency, for before the settings load and for tests. */
        fun single(main: Currency = Currencies.CNY): Fx = Fx(main, emptyMap(), RateBook.EMPTY) { LocalDate(1970, 1, 1) }
    }
}
