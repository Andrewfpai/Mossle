package com.personal.finance.domain

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class BudgetPeriodTest {

    @Test
    fun calendarMonthWhenStartingOnThe1st() {
        val p = BudgetPeriod.containing(LocalDate(2026, 12, 24), startDay = 1)
        assertEquals(LocalDate(2026, 12, 1), p.start)
        assertEquals(LocalDate(2027, 1, 1), p.endExclusive)
        assertEquals(31, p.days)
        assertEquals(24, p.dayNumber(LocalDate(2026, 12, 24)))
    }

    @Test
    fun customStartDay() {
        // Month starts on the 25th: 24 Dec belongs to 25 Nov – 24 Dec, 25 Dec starts the next one.
        val before = BudgetPeriod.containing(LocalDate(2026, 12, 24), startDay = 25)
        assertEquals(LocalDate(2026, 11, 25), before.start)
        assertEquals(LocalDate(2026, 12, 25), before.endExclusive)

        val after = BudgetPeriod.containing(LocalDate(2026, 12, 25), startDay = 25)
        assertEquals(LocalDate(2026, 12, 25), after.start)
        assertEquals(LocalDate(2027, 1, 25), after.endExclusive)
    }

    @Test
    fun startDayInShortMonthsMovesToTheLastDay() {
        // Start day 31 in February 2027 (28 days) starts on the 28th.
        val p = BudgetPeriod.containing(LocalDate(2027, 3, 5), startDay = 31)
        assertEquals(LocalDate(2027, 2, 28), p.start)
        assertEquals(LocalDate(2027, 3, 31), p.endExclusive)
    }

    @Test
    fun weeksMatchTheHomeDesign() {
        val p = BudgetPeriod.containing(LocalDate(2026, 12, 24), startDay = 1)
        assertEquals(listOf("1–6", "7–13", "14–20", "21–27", "28–31"), p.weeks().map { it.label })
    }

    @Test
    fun rejectsImpossibleStartDay() {
        assertFailsWith<IllegalArgumentException> { BudgetPeriod.containing(LocalDate(2026, 12, 1), startDay = 0) }
        assertFailsWith<IllegalArgumentException> { BudgetPeriod.containing(LocalDate(2026, 12, 1), startDay = 32) }
    }

    @Test
    fun fourSlicesAndTenDayPages() {
        val dec = BudgetPeriod.containing(LocalDate(2026, 12, 24), 1)
        assertEquals(listOf("1–7", "8–14", "15–21", "22–31"), dec.fourSlices().map { it.label })
        assertEquals(listOf("1–10", "11–20", "21–31"), dec.tenDayPages().map { it.label })

        val feb = BudgetPeriod.containing(LocalDate(2027, 2, 10), 1)
        assertEquals(listOf("22–28"), feb.fourSlices().drop(3).map { it.label })
        assertEquals(listOf("1–10", "11–20", "21–28"), feb.tenDayPages().map { it.label })

        // A month starting on the 25th: slices follow the budget month, not the calendar.
        val p = BudgetPeriod.containing(LocalDate(2026, 12, 24), 25)
        assertEquals(listOf("25–4", "5–14", "15–24"), p.tenDayPages().map { it.label })
    }
}
