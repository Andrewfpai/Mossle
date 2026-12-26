package com.personal.finance.domain

import com.personal.finance.data.Repeat
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/** When a repeating entry comes round. Pure date maths, so it is easy to test. */
object RepeatSchedule {

    /**
     * The [k]th time (0 = the first) a rule that started on [start] comes round. Monthly and yearly
     * ones keep the start's day of the month, or use the month's last day when it is shorter
     * (started 31 Jan → 28 Feb → 31 Mar).
     */
    fun occurrence(start: LocalDate, repeat: Repeat, k: Int): LocalDate = when (repeat) {
        Repeat.DAILY -> start.plus(k, DateTimeUnit.DAY)
        Repeat.WEEKLY -> start.plus(k * 7, DateTimeUnit.DAY)
        Repeat.MONTHLY -> addMonths(start, k)
        Repeat.YEARLY -> addMonths(start, 12 * k)
    }

    /** The first time it comes round after [date] (or [start] itself, if [date] is before it). */
    fun nextAfter(start: LocalDate, repeat: Repeat, date: LocalDate): LocalDate {
        if (date < start) return start
        var k = when (repeat) {
            Repeat.DAILY -> start.daysUntil(date) + 1
            Repeat.WEEKLY -> start.daysUntil(date) / 7 + 1
            Repeat.MONTHLY -> (date.year - start.year) * 12 + (date.monthNumber - start.monthNumber)
            Repeat.YEARLY -> date.year - start.year
        }
        while (occurrence(start, repeat, k) <= date) k++
        while (k > 1 && occurrence(start, repeat, k - 1) > date) k--
        return occurrence(start, repeat, k)
    }

    /** The days from [next] up to and including [today] that still need an entry, at most [limit]. */
    fun dueDates(start: LocalDate, repeat: Repeat, next: LocalDate, today: LocalDate, limit: Int = 400): List<LocalDate> {
        val days = mutableListOf<LocalDate>()
        var day = next
        while (day <= today && days.size < limit) {
            days += day
            day = nextAfter(start, repeat, day)
        }
        return days
    }

    fun label(repeat: Repeat): String = when (repeat) {
        Repeat.DAILY -> "Every day"
        Repeat.WEEKLY -> "Every week"
        Repeat.MONTHLY -> "Every month"
        Repeat.YEARLY -> "Every year"
    }

    private fun addMonths(start: LocalDate, months: Int): LocalDate {
        val first = LocalDate(start.year, start.monthNumber, 1).plus(months, DateTimeUnit.MONTH)
        val lastDay = first.plus(1, DateTimeUnit.MONTH).minus(1, DateTimeUnit.DAY).dayOfMonth
        return LocalDate(first.year, first.monthNumber, minOf(start.dayOfMonth, lastDay))
    }
}
