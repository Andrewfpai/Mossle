package com.personal.finance.domain

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/**
 * One budget month: [start] inclusive to [endExclusive].
 * With a month start day of 1 this is a calendar month; with 25 it runs from the 25th to the 24th.
 */
data class BudgetPeriod(val start: LocalDate, val endExclusive: LocalDate) {

    val days: Int get() = start.daysUntil(endExclusive)

    val lastDay: LocalDate get() = endExclusive.minus(1, DateTimeUnit.DAY)

    operator fun contains(date: LocalDate): Boolean = date >= start && date < endExclusive

    /** 1 for the first day of the period. */
    fun dayNumber(date: LocalDate): Int = start.daysUntil(date) + 1

    /** Monday-to-Sunday weeks, cut at the period's edges (Dec 2026: 1–6, 7–13, 14–20, 21–27, 28–31). */
    fun weeks(): List<Week> {
        val result = mutableListOf<Week>()
        var weekStart = start
        while (weekStart < endExclusive) {
            val toSunday = 7 - weekStart.dayOfWeek.isoDayNumber
            val sunday = weekStart.plus(toSunday, DateTimeUnit.DAY)
            val weekEnd = if (sunday < endExclusive) sunday else lastDay
            result += Week(weekStart, weekEnd)
            weekStart = weekEnd.plus(1, DateTimeUnit.DAY)
        }
        return result
    }

    /**
     * [count] runs of [size] days from the start; the last run takes every day left
     * (4 × 7 for December: 1–7, 8–14, 15–21, 22–31). Shorter periods drop runs that would be empty.
     */
    fun parts(count: Int, size: Int): List<Week> {
        require(count >= 1 && size >= 1)
        return (0 until count).mapNotNull { i ->
            val from = start.plus(i * size, DateTimeUnit.DAY)
            if (from >= endExclusive) return@mapNotNull null
            val to = if (i == count - 1) lastDay else minOf(from.plus(size - 1, DateTimeUnit.DAY), lastDay)
            Week(from, to)
        }
    }

    /** The Home card's strip: four slices, the last one longer (a month is a little over 4 weeks). */
    fun fourSlices(): List<Week> = parts(4, 7)

    /** The Home entry list's pages: days 1–10, 11–20, and 21 to the end. */
    fun tenDayPages(): List<Week> = parts(3, 10)

    companion object {
        /** The period that contains [date], for a month that starts on [startDay] (1–31). */
        fun containing(date: LocalDate, startDay: Int): BudgetPeriod {
            require(startDay in 1..31) { "Month start day must be 1–31, was $startDay" }
            val thisMonth = LocalDate(date.year, date.monthNumber, 1)
            val thisStart = startIn(thisMonth, startDay)
            val periodMonth = if (date >= thisStart) thisMonth else thisMonth.minus(1, DateTimeUnit.MONTH)
            val nextMonth = periodMonth.plus(1, DateTimeUnit.MONTH)
            return BudgetPeriod(startIn(periodMonth, startDay), startIn(nextMonth, startDay))
        }

        /** startDay in the month of [firstOfMonth], moved back to the last day in short months. */
        private fun startIn(firstOfMonth: LocalDate, startDay: Int): LocalDate {
            val length = firstOfMonth.daysUntil(firstOfMonth.plus(1, DateTimeUnit.MONTH))
            return LocalDate(firstOfMonth.year, firstOfMonth.monthNumber, minOf(startDay, length))
        }
    }
}

data class Week(val start: LocalDate, val endInclusive: LocalDate) {
    operator fun contains(date: LocalDate): Boolean = date >= start && date <= endInclusive

    /** "1–6", "28–31". */
    val label: String get() = "${start.dayOfMonth}–${endInclusive.dayOfMonth}"
}
