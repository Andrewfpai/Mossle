package com.personal.finance.domain

import com.personal.finance.data.AccountEntity
import com.personal.finance.data.EntryEntity
import com.personal.finance.data.EntryType
import com.personal.finance.money.Money
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * All the app's numbers. Code computes them exactly; the Consultant only explains them.
 * Spending counts expenses only: income and transfers between accounts never count as spending.
 */
object Ledger {

    fun spent(entries: Iterable<EntryEntity>): Money =
        Money(entries.filter { it.type == EntryType.EXPENSE }.sumOf { it.amountFen })

    fun balance(account: AccountEntity, entries: Iterable<EntryEntity>): Money =
        Money(account.openingBalanceFen + movement(account.id, entries))

    /**
     * The opening balance that makes [account] hold [current] today, given the entries already logged.
     * This is how "set the balance" works: the entries stay as they are and only the starting point moves.
     */
    fun openingBalanceFor(accountId: Long, entries: Iterable<EntryEntity>, current: Money): Long =
        current.fen - movement(accountId, entries)

    /** Money in minus money out for one account, across all logged entries. */
    private fun movement(accountId: Long, entries: Iterable<EntryEntity>): Long {
        var fen = 0L
        for (e in entries) {
            when (e.type) {
                EntryType.EXPENSE -> if (e.accountId == accountId) fen -= e.amountFen
                EntryType.INCOME -> if (e.accountId == accountId) fen += e.amountFen
                EntryType.TRANSFER -> {
                    if (e.accountId == accountId) fen -= e.amountFen
                    if (e.toAccountId == accountId) fen += e.receivedFen
                }
            }
        }
        return fen
    }

    /**
     * Groups entries by local day, newest day first, keeping each day's entries newest first.
     * [inMain] gives an entry's amount in the main currency, for the day's total.
     */
    fun groupByDay(entries: List<EntryEntity>, timeZone: TimeZone, inMain: (EntryEntity) -> Long = { it.amountFen }): List<DayGroup> =
        entries
            .sortedWith(compareByDescending<EntryEntity> { it.occurredAt }.thenByDescending { it.id })
            .groupBy { it.localDateTime(timeZone).date }
            .map { (date, dayEntries) -> DayGroup(date, dayEntries, Money(dayEntries.filter { it.type == EntryType.EXPENSE }.sumOf(inMain))) }

    fun spentPerWeek(entries: List<EntryEntity>, weeks: List<Week>, timeZone: TimeZone): List<Money> {
        val byDate = entries.filter { it.type == EntryType.EXPENSE }.groupBy { it.localDateTime(timeZone).date }
        return weeks.map { week -> Money(byDate.filterKeys { it in week }.values.flatten().sumOf { it.amountFen }) }
    }

    fun budgetStatus(budget: Money, spent: Money, period: BudgetPeriod, today: LocalDate): BudgetStatus {
        val day = period.dayNumber(today).coerceIn(1, period.days)
        val daysLeft = period.days - day + 1 // today counts as a day you can still spend
        val expectedByToday = Money(budget.fen * day / period.days)
        val left = budget - spent
        val perDay = if (left.fen > 0) Money(left.fen / daysLeft) else Money.ZERO
        return BudgetStatus(
            budget = budget,
            spent = spent,
            left = left,
            daysLeft = daysLeft,
            perDay = perDay,
            expectedByToday = expectedByToday,
            overPace = spent - expectedByToday,
        )
    }
}

data class DayGroup(val date: LocalDate, val entries: List<EntryEntity>, val spent: Money)

data class BudgetStatus(
    val budget: Money,
    val spent: Money,
    val left: Money,
    val daysLeft: Int,
    /** What can be spent per remaining day (today included) to land on budget. */
    val perDay: Money,
    /** Where spending "should" be today if spread evenly over the period. */
    val expectedByToday: Money,
    /** Positive: spent more than the even pace. Negative: under pace. */
    val overPace: Money,
)

fun EntryEntity.localDateTime(timeZone: TimeZone): LocalDateTime =
    Instant.fromEpochMilliseconds(occurredAt).toLocalDateTime(timeZone)
