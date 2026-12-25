package com.personal.finance.domain

import com.personal.finance.data.EntryEntity
import com.personal.finance.data.EntryType
import com.personal.finance.money.Money
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ReportsTest {
    private val tz = TimeZone.of("Asia/Shanghai")
    private var nextId = 1L

    private fun spend(yuan: Long, y: Int, m: Int, d: Int, category: Long = 1, type: EntryType = EntryType.EXPENSE) = EntryEntity(
        id = nextId++,
        type = type,
        amountFen = yuan * 100,
        categoryId = if (type == EntryType.TRANSFER) null else category,
        accountId = 1,
        toAccountId = if (type == EntryType.TRANSFER) 2 else null,
        note = "",
        occurredAt = LocalDateTime(y, m, d, 12, 0).toInstant(tz).toEpochMilliseconds(),
        createdAt = 0,
        updatedAt = 0,
    )

    @Test
    fun monthHasADailyBarAndComparesWithTheWholeMonthBefore() {
        val entries = listOf(
            spend(100, 2026, 11, 3),
            spend(100, 2026, 11, 28, category = 2),
            spend(50, 2026, 12, 1),
            spend(60, 2026, 12, 1, category = 2),
            spend(110, 2026, 12, 24),
            spend(999, 2026, 12, 24, type = EntryType.TRANSFER),
            spend(500, 2026, 12, 24, type = EntryType.INCOME),
        )
        val period = BudgetPeriod.containing(LocalDate(2026, 12, 24), 1)
        val r = Reports.month(entries, period, 1, Money.yuan(1550), tz)

        assertEquals(31, r.bars.size)
        assertEquals(Money.yuan(110), r.bars[0].spent)
        assertEquals(Money.yuan(110), r.bars[23].spent)
        assertEquals(Money.yuan(220), r.spent)
        assertEquals(Money.yuan(200), r.previousSpent)
        assertEquals(10, r.change)
        assertEquals(Money.yuan(50), r.pacePerBar)

        assertEquals(listOf(1L, 2L), r.categories.map { it.categoryId })
        assertEquals(Money.yuan(160), r.categories[0].spent)
        assertEquals(Money.yuan(100), r.categories[0].previous)
    }

    @Test
    fun monthFollowsTheBudgetStartDay() {
        val period = BudgetPeriod.containing(LocalDate(2026, 12, 24), 25)
        assertEquals(LocalDate(2026, 11, 25), period.start)
        val previous = Reports.previousPeriod(period, 25)
        assertEquals(LocalDate(2026, 10, 25), previous.start)
        assertEquals(period, Reports.nextPeriod(previous, 25))

        val entries = listOf(spend(40, 2026, 11, 24), spend(70, 2026, 11, 25))
        val r = Reports.month(entries, period, 25, null, tz)
        assertEquals(Money.yuan(70), r.spent)
        assertEquals(Money.yuan(40), r.previousSpent)
        assertNull(r.pacePerBar)
    }

    @Test
    fun currentYearIsComparedWithTheSameDatesLastYear() {
        val entries = listOf(
            spend(300, 2025, 3, 10),
            spend(900, 2025, 12, 30), // after "today" a year earlier, so not compared
            spend(200, 2026, 2, 1),
            spend(130, 2026, 12, 24),
        )
        val r = Reports.year(entries, 2026, 1, Money.yuan(1500), LocalDate(2026, 12, 24), tz)
        assertEquals(12, r.bars.size)
        assertEquals(Money.yuan(200), r.bars[1].spent)
        assertEquals(Money.yuan(330), r.spent)
        assertEquals(Money.yuan(300), r.previousSpent)
        assertEquals(Money.yuan(1500), r.pacePerBar)

        val past = Reports.year(entries, 2025, 1, null, LocalDate(2026, 12, 24), tz)
        assertEquals(Money.yuan(1200), past.spent)
    }

    @Test
    fun percentagesRound() {
        assertEquals(11, Reports.changePercent(Money.yuan(2420), Money.yuan(2180)))
        assertEquals(-9, Reports.changePercent(Money.yuan(298), Money.yuan(327)))
        assertNull(Reports.changePercent(Money.yuan(10), Money.ZERO))
        assertEquals(40, Reports.sharePercent(Money.yuan(980), Money.yuan(2420)))
        assertEquals(0, Reports.sharePercent(Money.yuan(5), Money.ZERO))
    }
}
