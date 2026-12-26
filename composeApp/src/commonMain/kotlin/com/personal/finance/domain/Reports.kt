package com.personal.finance.domain

import com.personal.finance.data.CategoryEntity
import com.personal.finance.data.EntryEntity
import com.personal.finance.data.EntryType
import com.personal.finance.money.Money
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/** One bar in a report chart: a day (month view) or a budget month (year view). */
data class ReportBar(
    val start: LocalDate,
    val endExclusive: LocalDate,
    val spent: Money,
) {
    operator fun contains(date: LocalDate): Boolean = date >= start && date < endExclusive
}

/** One category's spending in the report span, next to the span it is compared with. */
data class CategoryLine(
    val categoryId: Long,
    val spent: Money,
    val previous: Money,
    /** After [Reports.byMainCategory]: what each subcategory (and the main one itself) took, biggest first. */
    val subs: List<CategoryLine> = emptyList(),
)

data class Report(
    val start: LocalDate,
    val endExclusive: LocalDate,
    val spent: Money,
    /** What the comparison span cost: the whole previous month, or the same dates last year. */
    val previousSpent: Money,
    val bars: List<ReportBar>,
    /** Even spending per bar that lands exactly on budget, or null if no budget is set. */
    val pacePerBar: Money?,
    /** Biggest first. Only categories with spending in this span. */
    val categories: List<CategoryLine>,
) {
    val change: Int? get() = Reports.changePercent(spent, previousSpent)
}

/**
 * The numbers behind the Reports tab. Spending means expenses only, as everywhere else in the app.
 */
object Reports {

    /** One budget month, a bar per day, compared with the whole budget month before it. */
    fun month(
        entries: List<EntryEntity>,
        period: BudgetPeriod,
        monthStartDay: Int,
        budget: Money?,
        timeZone: TimeZone,
    ): Report {
        val previous = previousPeriod(period, monthStartDay)
        val byDate = expensesByDate(entries, timeZone)
        val bars = (0 until period.days).map { i ->
            val day = period.start.plus(i, DateTimeUnit.DAY)
            ReportBar(day, day.plus(1, DateTimeUnit.DAY), byDate[day].orZero())
        }
        return build(
            byDate = byDate,
            start = period.start,
            endExclusive = period.endExclusive,
            previousStart = previous.start,
            previousEndExclusive = previous.endExclusive,
            bars = bars,
            pacePerBar = budget?.let { Money(it.fen / period.days) },
            entries = entries,
            timeZone = timeZone,
        )
    }

    /**
     * Twelve budget months whose last day falls in [year], a bar per month.
     * The current year is compared with the same dates a year earlier, so a half-finished year
     * is not set against a whole one; a past year is compared with the whole year before it.
     */
    fun year(
        entries: List<EntryEntity>,
        year: Int,
        monthStartDay: Int,
        budget: Money?,
        today: LocalDate,
        timeZone: TimeZone,
    ): Report {
        val periods = monthsOfYear(year, monthStartDay)
        val start = periods.first().start
        val endExclusive = periods.last().endExclusive
        val byDate = expensesByDate(entries, timeZone)
        val bars = periods.map { p -> ReportBar(p.start, p.endExclusive, sumBetween(byDate, p.start, p.endExclusive)) }

        val comparedEnd = if (today < endExclusive && today >= start) today.plus(1, DateTimeUnit.DAY) else endExclusive
        return build(
            byDate = byDate,
            start = start,
            endExclusive = endExclusive,
            previousStart = start.minus(1, DateTimeUnit.YEAR),
            previousEndExclusive = comparedEnd.minus(1, DateTimeUnit.YEAR),
            bars = bars,
            pacePerBar = budget,
            entries = entries,
            timeZone = timeZone,
        )
    }

    /** The budget months labelled January to December of [year] (each named after the month its last day is in). */
    fun monthsOfYear(year: Int, monthStartDay: Int): List<BudgetPeriod> =
        (1..12).map { m -> BudgetPeriod.containing(LocalDate(year, m, 1), monthStartDay) }

    fun previousPeriod(period: BudgetPeriod, monthStartDay: Int): BudgetPeriod =
        BudgetPeriod.containing(period.start.minus(1, DateTimeUnit.DAY), monthStartDay)

    fun nextPeriod(period: BudgetPeriod, monthStartDay: Int): BudgetPeriod =
        BudgetPeriod.containing(period.endExclusive, monthStartDay)

    /**
     * Folds subcategory lines into their main category (Taxi and Metro into Transport), keeping the
     * split in [CategoryLine.subs] when there is one. Biggest first.
     */
    fun byMainCategory(lines: List<CategoryLine>, categories: Map<Long, CategoryEntity>): List<CategoryLine> =
        lines.groupBy { CategoryTree.mainId(it.categoryId, categories) }
            .map { (mainId, group) ->
                val split = group.size > 1 || group.single().categoryId != mainId
                CategoryLine(
                    categoryId = mainId,
                    spent = Money(group.sumOf { it.spent.fen }),
                    previous = Money(group.sumOf { it.previous.fen }),
                    subs = if (split) group.sortedWith(compareByDescending<CategoryLine> { it.spent.fen }.thenBy { it.categoryId }) else emptyList(),
                )
            }
            .sortedWith(compareByDescending<CategoryLine> { it.spent.fen }.thenBy { it.categoryId })

    /** Rounded percentage change, or null when there is nothing to compare with. */
    fun changePercent(now: Money, before: Money): Int? {
        if (before.fen <= 0L) return null
        val tenths = (now.fen - before.fen) * 1000 / before.fen
        return ((tenths + if (tenths >= 0) 5 else -5) / 10).toInt()
    }

    /** Rounded share of [part] in [total], 0–100. */
    fun sharePercent(part: Money, total: Money): Int =
        if (total.fen <= 0L) 0 else ((part.fen * 200 / total.fen + 1) / 2).toInt()

    private fun build(
        byDate: Map<LocalDate, Money>,
        start: LocalDate,
        endExclusive: LocalDate,
        previousStart: LocalDate,
        previousEndExclusive: LocalDate,
        bars: List<ReportBar>,
        pacePerBar: Money?,
        entries: List<EntryEntity>,
        timeZone: TimeZone,
    ): Report {
        val now = categoryTotals(entries, start, endExclusive, timeZone)
        val before = categoryTotals(entries, previousStart, previousEndExclusive, timeZone)
        val categories = now.entries
            .filter { it.value.fen > 0 }
            .map { (id, spent) -> CategoryLine(id, spent, before[id].orZero()) }
            .sortedWith(compareByDescending<CategoryLine> { it.spent.fen }.thenBy { it.categoryId })
        return Report(
            start = start,
            endExclusive = endExclusive,
            spent = sumBetween(byDate, start, endExclusive),
            previousSpent = sumBetween(byDate, previousStart, previousEndExclusive),
            bars = bars,
            pacePerBar = pacePerBar,
            categories = categories,
        )
    }

    private fun expensesByDate(entries: List<EntryEntity>, timeZone: TimeZone): Map<LocalDate, Money> =
        entries.filter { it.type == EntryType.EXPENSE }
            .groupBy { it.localDateTime(timeZone).date }
            .mapValues { (_, list) -> Money(list.sumOf { it.amountFen }) }

    private fun sumBetween(byDate: Map<LocalDate, Money>, start: LocalDate, endExclusive: LocalDate): Money =
        Money(byDate.filterKeys { it >= start && it < endExclusive }.values.sumOf { it.fen })

    private fun categoryTotals(
        entries: List<EntryEntity>,
        start: LocalDate,
        endExclusive: LocalDate,
        timeZone: TimeZone,
    ): Map<Long, Money> =
        entries.asSequence()
            .filter { it.type == EntryType.EXPENSE && it.categoryId != null }
            .filter { val d = it.localDateTime(timeZone).date; d >= start && d < endExclusive }
            .groupBy { it.categoryId!! }
            .mapValues { (_, list) -> Money(list.sumOf { it.amountFen }) }

    private fun Money?.orZero(): Money = this ?: Money.ZERO
}
