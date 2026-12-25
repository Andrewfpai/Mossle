package com.personal.finance.domain

import com.personal.finance.data.AccountEntity
import com.personal.finance.data.AccountKind
import com.personal.finance.data.EntryEntity
import com.personal.finance.data.EntryType
import com.personal.finance.money.Money
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals

class LedgerTest {
    private val tz = TimeZone.of("Asia/Shanghai")
    private var nextId = 1L

    private fun entry(
        type: EntryType,
        yuan: Long,
        at: LocalDateTime = LocalDateTime(2026, 12, 24, 12, 0),
        account: Long = 1,
        to: Long? = null,
    ) = EntryEntity(
        id = nextId++,
        type = type,
        amountFen = yuan * 100,
        categoryId = if (type == EntryType.TRANSFER) null else 1,
        accountId = account,
        toAccountId = to,
        note = "",
        occurredAt = at.toInstant(tz).toEpochMilliseconds(),
        createdAt = 0,
        updatedAt = 0,
    )

    @Test
    fun spendingCountsExpensesOnly() {
        val entries = listOf(
            entry(EntryType.EXPENSE, 16),
            entry(EntryType.EXPENSE, 18),
            entry(EntryType.INCOME, 1000),
            entry(EntryType.TRANSFER, 200, account = 4, to = 1),
        )
        assertEquals(Money.yuan(34), Ledger.spent(entries))
    }

    @Test
    fun balancesFollowEveryKindOfEntry() {
        val wechat = AccountEntity(id = 1, name = "WeChat Pay", kind = AccountKind.WECHAT, openingBalanceFen = 50_000)
        val bank = AccountEntity(id = 4, name = "Bank card", kind = AccountKind.BANK, openingBalanceFen = 100_000)
        val entries = listOf(
            entry(EntryType.EXPENSE, 16, account = 1),
            entry(EntryType.INCOME, 300, account = 1),
            entry(EntryType.TRANSFER, 200, account = 4, to = 1),
            entry(EntryType.EXPENSE, 50, account = 4),
        )
        assertEquals(Money.yuan(500 - 16 + 300 + 200), Ledger.balance(wechat, entries))
        assertEquals(Money.yuan(1000 - 200 - 50), Ledger.balance(bank, entries))
    }

    @Test
    fun settingTheBalanceMovesOnlyTheStartingPoint() {
        val entries = listOf(
            entry(EntryType.EXPENSE, 16, account = 1),
            entry(EntryType.INCOME, 300, account = 1),
            entry(EntryType.TRANSFER, 200, account = 4, to = 1),
            entry(EntryType.EXPENSE, 50, account = 4), // other account, ignored
        )
        // The app says WeChat holds ¥484; the user says it really holds ¥1,240.50.
        val opening = Ledger.openingBalanceFor(accountId = 1, entries = entries, current = Money(124_050))
        assertEquals(124_050L - (300 + 200 - 16) * 100, opening)
        val wechat = AccountEntity(id = 1, name = "WeChat Pay", kind = AccountKind.WECHAT, openingBalanceFen = opening)
        assertEquals(Money(124_050), Ledger.balance(wechat, entries))
        // Below zero works too (e.g. a credit card).
        val owing = AccountEntity(id = 4, name = "Card", kind = AccountKind.BANK, openingBalanceFen = Ledger.openingBalanceFor(4, entries, Money(-3_000)))
        assertEquals(Money(-3_000), Ledger.balance(owing, entries))
    }

    @Test
    fun budgetStatusMatchesTheHomeDesign() {
        // Design: ¥2,420 spent of ¥3,000 on Thu 24 Dec → ¥580 left, 8 days left, about ¥72 a day, ¥97 over pace.
        val period = BudgetPeriod.containing(LocalDate(2026, 12, 24), startDay = 1)
        val s = Ledger.budgetStatus(Money.yuan(3000), Money.yuan(2420), period, LocalDate(2026, 12, 24))
        assertEquals(Money.yuan(580), s.left)
        assertEquals(8, s.daysLeft)
        assertEquals("¥72", s.perDay.formatWhole())
        assertEquals("¥97", s.overPace.formatWhole())
    }

    @Test
    fun overBudgetLeavesNothingPerDay() {
        val period = BudgetPeriod.containing(LocalDate(2026, 12, 24), startDay = 1)
        val s = Ledger.budgetStatus(Money.yuan(3000), Money.yuan(3100), period, LocalDate(2026, 12, 24))
        assertEquals(Money.yuan(-100), s.left)
        assertEquals(Money.ZERO, s.perDay)
        assertEquals("−¥100", s.left.formatWhole())
    }

    @Test
    fun groupsByLocalDayNewestFirst() {
        val late = entry(EntryType.EXPENSE, 24, at = LocalDateTime(2026, 12, 23, 22, 10))
        val lunch = entry(EntryType.EXPENSE, 18, at = LocalDateTime(2026, 12, 24, 12, 10))
        val tea = entry(EntryType.EXPENSE, 16, at = LocalDateTime(2026, 12, 24, 12, 42))
        val days = Ledger.groupByDay(listOf(late, lunch, tea), tz)
        assertEquals(listOf(LocalDate(2026, 12, 24), LocalDate(2026, 12, 23)), days.map { it.date })
        assertEquals(listOf(tea.id, lunch.id), days[0].entries.map { it.id })
        assertEquals(Money.yuan(34), days[0].spent)
    }

    @Test
    fun spendsPerWeek() {
        val period = BudgetPeriod.containing(LocalDate(2026, 12, 10), startDay = 1)
        val entries = listOf(
            entry(EntryType.EXPENSE, 10, at = LocalDateTime(2026, 12, 6, 23, 59)), // week 1–6
            entry(EntryType.EXPENSE, 20, at = LocalDateTime(2026, 12, 7, 0, 1)), // week 7–13
            entry(EntryType.INCOME, 999, at = LocalDateTime(2026, 12, 8, 9, 0)), // not spending
        )
        val perWeek = Ledger.spentPerWeek(entries, period.weeks(), tz)
        assertEquals(listOf(10L, 20L, 0L, 0L, 0L).map(Money::yuan), perWeek)
    }
}
