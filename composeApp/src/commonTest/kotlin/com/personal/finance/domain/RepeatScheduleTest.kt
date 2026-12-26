package com.personal.finance.domain

import com.personal.finance.data.Repeat
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class RepeatScheduleTest {
    private fun d(s: String) = LocalDate.parse(s)

    @Test
    fun monthlyKeepsTheDayOrUsesTheMonthsLastDay() {
        val start = d("2026-01-31")
        assertEquals(d("2026-02-28"), RepeatSchedule.nextAfter(start, Repeat.MONTHLY, start))
        assertEquals(d("2026-03-31"), RepeatSchedule.nextAfter(start, Repeat.MONTHLY, d("2026-02-28")))
        assertEquals(d("2028-02-29"), RepeatSchedule.occurrence(start, Repeat.MONTHLY, 25))
    }

    @Test
    fun dailyWeeklyAndYearlyStepFromTheStart() {
        val start = d("2026-12-26")
        assertEquals(d("2026-12-27"), RepeatSchedule.nextAfter(start, Repeat.DAILY, start))
        assertEquals(d("2027-01-02"), RepeatSchedule.nextAfter(start, Repeat.WEEKLY, d("2026-12-30")))
        assertEquals(d("2027-12-26"), RepeatSchedule.nextAfter(start, Repeat.YEARLY, d("2027-06-01")))
        // A leap day comes back on 28 Feb in other years.
        assertEquals(d("2029-02-28"), RepeatSchedule.nextAfter(d("2028-02-29"), Repeat.YEARLY, d("2028-02-29")))
    }

    @Test
    fun dueDatesFillTheGapUpToToday() {
        val start = d("2026-10-05")
        val due = RepeatSchedule.dueDates(start, Repeat.MONTHLY, next = d("2026-11-05"), today = d("2026-12-26"))
        assertEquals(listOf(d("2026-11-05"), d("2026-12-05")), due)
        assertEquals(emptyList(), RepeatSchedule.dueDates(start, Repeat.MONTHLY, next = d("2027-01-05"), today = d("2026-12-26")))
    }

    @Test
    fun beforeTheStartTheStartComesFirst() {
        assertEquals(d("2026-12-26"), RepeatSchedule.nextAfter(d("2026-12-26"), Repeat.WEEKLY, d("2026-12-01")))
    }
}
