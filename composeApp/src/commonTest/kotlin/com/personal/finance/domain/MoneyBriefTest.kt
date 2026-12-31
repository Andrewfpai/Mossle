package com.personal.finance.domain

import com.personal.finance.data.AccountEntity
import com.personal.finance.data.AccountKind
import com.personal.finance.data.CategoryEntity
import com.personal.finance.data.EntryEntity
import com.personal.finance.data.EntryType
import com.personal.finance.money.Money
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MoneyBriefTest {
    private val tz = TimeZone.of("Asia/Shanghai")
    private var nextId = 1L

    private val accounts = listOf(
        AccountEntity(id = 1, name = "WeChat Pay", kind = AccountKind.WECHAT, openingBalanceFen = 50_000),
        AccountEntity(id = 2, name = "Bank card", kind = AccountKind.BANK, openingBalanceFen = 0),
    )
    private val categories = listOf(
        CategoryEntity(id = 1, name = "Jajan", iconKey = "jajan", kind = EntryType.EXPENSE),
        CategoryEntity(id = 2, name = "Transport", iconKey = "transport", kind = EntryType.EXPENSE),
        CategoryEntity(id = 3, name = "Allowance", iconKey = "allowance", kind = EntryType.INCOME),
    )

    private fun entry(type: EntryType, fen: Long, at: LocalDateTime, category: Long? = 1, note: String = "", to: Long? = null) = EntryEntity(
        id = nextId++, type = type, amountFen = fen, categoryId = category, accountId = 1, toAccountId = to,
        note = note, occurredAt = at.toInstant(tz).toEpochMilliseconds(), createdAt = 0, updatedAt = 0,
    )

    private fun brief(entries: List<EntryEntity>, budget: Money?, notes: List<String> = emptyList()) = MoneyBrief.build(
        entries, accounts, categories, budget, monthStartDay = 1, today = LocalDate(2026, 12, 24), timeZone = tz, notes = notes,
    )

    @Test
    fun givesExactBudgetFiguresAndSkipsTransfers() {
        val text = brief(
            listOf(
                entry(EntryType.EXPENSE, 1650, LocalDateTime(2026, 12, 23, 1, 10), category = 2, note = "Didi home"),
                entry(EntryType.EXPENSE, 2000, LocalDateTime(2026, 12, 2, 15, 0)),
                entry(EntryType.TRANSFER, 10_000, LocalDateTime(2026, 12, 5, 9, 0), category = null, to = 2),
                entry(EntryType.INCOME, 80_000, LocalDateTime(2026, 12, 1, 9, 0), category = 3),
            ),
            budget = Money.yuan(3100),
        )
        // ¥16.50 + ¥20.00; the ¥100 transfer is not spending.
        assertTrue("Spent so far: ¥36.50" in text, text)
        assertTrue("Monthly budget: ¥3,100.00" in text)
        // Day 24 of 31: ¥3,100 × 24 / 31 = ¥2,400 by the end of today, so ¥2,363.50 under.
        assertTrue("Today is day 24 of 31; 8 days left including today." in text)
        assertTrue("would be ¥2,400.00 by the end of today. Spending is ¥2,363.50 under that pace." in text, text)
        assertTrue("Income this month: ¥800.00" in text)
        assertTrue("- Wed 23 Dec 01:10 | expense ¥16.50 | Transport | WeChat Pay | note: \"Didi home\"" in text, text)
        assertTrue("transfer ¥100.00 | WeChat Pay → Bank card" in text)
        // Balance: 500 + 800 - 16.50 - 20 - 100 = 1,163.50
        assertTrue("- WeChat Pay (WeChat Pay, CNY): ¥1,163.50" in text, text)
    }

    @Test
    fun comparesCategoriesWithEarlierMonths() {
        val text = brief(
            listOf(
                entry(EntryType.EXPENSE, 4500, LocalDateTime(2026, 12, 10, 12, 0)),
                entry(EntryType.EXPENSE, 3000, LocalDateTime(2026, 11, 10, 12, 0)),
                entry(EntryType.EXPENSE, 1000, LocalDateTime(2026, 9, 10, 12, 0), category = 2),
            ),
            budget = null,
        )
        assertTrue("No monthly budget is set." in text)
        assertTrue("Columns: this month (1 Dec 2026 – 31 Dec 2026) | 1 Nov 2026 – 30 Nov 2026 | 1 Oct 2026 – 31 Oct 2026 | 1 Sep 2026 – 30 Sep 2026" in text, text)
        assertTrue("- Jajan: ¥45.00 | ¥30.00 | ¥0.00 | ¥0.00" in text, text)
        assertTrue("- Transport: ¥0.00 | ¥0.00 | ¥0.00 | ¥10.00" in text, text)
        assertTrue("ENTRIES LAST MONTH (1 Nov 2026 – 30 Nov 2026)" in text)
    }

    @Test
    fun listsWhatTheUserSaidBefore() {
        assertTrue("- Nothing yet." in brief(emptyList(), null))
        val text = brief(emptyList(), null, notes = listOf("The Didi on 23 Dec was needed: the metro had stopped."))
        assertTrue("- The Didi on 23 Dec was needed: the metro had stopped." in text)
        assertFalse("Nothing yet" in text)
    }
}
