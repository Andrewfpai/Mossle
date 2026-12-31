package com.personal.finance.domain

import com.personal.finance.data.AccountEntity
import com.personal.finance.data.AccountKind
import com.personal.finance.data.CategoryEntity
import com.personal.finance.data.EntryEntity
import com.personal.finance.data.EntryType
import com.personal.finance.money.Money
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus

/**
 * The money summary the Consultant reads before it answers.
 *
 * Code works out every figure here exactly (product rule: code computes, Claude explains), so Claude
 * never has to add anything up itself. Plain text keeps it cheap to send and easy for Claude to read.
 */
object MoneyBrief {

    /** Earlier budget months shown next to this one in the category table. */
    const val EARLIER_MONTHS = 3

    /** Entries listed one by one, per month. Beyond this only the newest are listed. */
    const val MAX_ENTRIES_LISTED = 400

    fun build(
        entries: List<EntryEntity>,
        accounts: List<AccountEntity>,
        categories: List<CategoryEntity>,
        budget: Money?,
        monthStartDay: Int,
        today: LocalDate,
        timeZone: TimeZone,
        notes: List<String>,
        fx: Fx = Fx.single(),
    ): String {
        val period = BudgetPeriod.containing(today, monthStartDay)
        val earlier = generateSequence(period) { BudgetPeriod.containing(it.start.minus(1, DateTimeUnit.DAY), monthStartDay) }
            .drop(1).take(EARLIER_MONTHS).toList()
        // Listed as logged (in each account's currency); totalled in the main currency, at each entry's day's rate.
        val byPeriodRaw = (listOf(period) + earlier).associateWith { p -> entries.filter { it.localDateTime(timeZone).date in p } }
        val byPeriod = byPeriodRaw.mapValues { (_, list) -> fx.inMain(list) }
        val thisMonth = byPeriod.getValue(period)
        val byId = categories.associateBy { it.id }
        // Entries name the subcategory too ("Transport · Taxi"); the table totals main categories.
        val categoryName = categories.associate { it.id to CategoryTree.label(it.id, byId) }
        val accountName = accounts.associate { it.id to it.name }

        return buildString {
            appendLine("MONEY SUMMARY. Worked out by the app from everything logged; the figures are exact, so use them as given.")
            appendLine("Today: ${today.label()}. Main currency: ${fx.main.name} (${fx.main.code}); every total and the budget are in it.")
            if (!fx.isSingleCurrency) {
                appendLine("Some accounts hold other currencies. Their entries are converted at the exchange rate of the entry's day; balances at today's rate.")
            }
            appendLine()

            appendLine("THIS BUDGET MONTH")
            val day = period.dayNumber(today)
            val daysLeft = period.days - day + 1
            appendLine("Runs ${period.label()}. Today is day $day of ${period.days}; $daysLeft ${plural(daysLeft, "day")} left including today.")
            val spent = Ledger.spent(thisMonth)
            if (budget != null) {
                val status = Ledger.budgetStatus(budget, spent, period, today)
                appendLine("Monthly budget: ${budget.format()}")
                appendLine("Spent so far: ${spent.format()} (expenses only; income and transfers between accounts never count as spending)")
                if (status.left.fen >= 0) {
                    appendLine("Left to spend: ${status.left.format()}, which is ${status.perDay.format()} a day for the days left")
                } else {
                    appendLine("Over budget by ${(-status.left).format()}")
                }
                val pace = status.overPace
                val paceText = when {
                    pace.fen > 0 -> "${pace.format()} over that pace"
                    pace.fen < 0 -> "${(-pace).format()} under that pace"
                    else -> "exactly on that pace"
                }
                appendLine("Spending evenly, it would be ${status.expectedByToday.format()} by the end of today. Spending is $paceText.")
            } else {
                appendLine("No monthly budget is set.")
                appendLine("Spent so far: ${spent.format()} (expenses only; income and transfers between accounts never count as spending)")
            }
            appendLine("Income this month: ${Money(thisMonth.filter { it.type == EntryType.INCOME }.sumOf { it.amountFen }).format()}")
            appendLine()

            appendLine("WEEKS THIS MONTH (Monday to Sunday)")
            val weeks = period.weeks()
            weeks.zip(Ledger.spentPerWeek(thisMonth, weeks, timeZone)).forEach { (week, amount) ->
                val note = when {
                    today in week -> " (this week)"
                    week.start > today -> " (not started)"
                    else -> ""
                }
                appendLine("- ${week.start.dayMonth()}–${week.endInclusive.dayMonth()}: ${amount.format()}$note")
            }
            appendLine()

            appendLine("SPENDING BY CATEGORY")
            val columns = listOf(period) + earlier
            appendLine("Columns: " + columns.mapIndexed { i, p -> if (i == 0) "this month (${p.label()})" else p.label() }.joinToString(" | "))
            val spentByCategory = columns.map { p ->
                byPeriod.getValue(p).filter { it.type == EntryType.EXPENSE }
                    .groupBy { e -> e.categoryId?.let { CategoryTree.mainId(it, byId) } }
                    .mapValues { (_, list) -> list.sumOf { it.amountFen } }
            }
            val usedCategories = spentByCategory.flatMap { it.keys }.distinct()
                .sortedByDescending { id -> spentByCategory.sumOf { it[id] ?: 0L } }
            if (usedCategories.isEmpty()) appendLine("- No spending logged in these months.")
            usedCategories.forEach { id ->
                val name = id?.let(categoryName::get) ?: "Uncategorised"
                appendLine("- $name: " + spentByCategory.joinToString(" | ") { Money(it[id] ?: 0L).format() })
            }
            appendLine("- Total: " + spentByCategory.joinToString(" | ") { Money(it.values.sum()).format() })
            appendLine()

            appendLine("ACCOUNTS (balance right now)")
            val balances = accounts.map { it to Ledger.balance(it, entries) }
            balances.forEach { (account, balance) ->
                val hidden = if (account.archived) ", hidden" else ""
                val currency = fx.currencyOf(account)
                val inMain = if (currency.code == fx.main.code) "" else
                    fx.convertNow(balance.fen, currency, fx.main, today)?.let { " (about ${Money(it).format(fx.main)})" } ?: " (no exchange rate yet)"
                appendLine("- ${account.name} (${account.kind.label()}, ${currency.code}$hidden): ${balance.format(currency)}$inMain")
            }
            appendLine("- Total: ${fx.total(balances, today).format(fx.main)}")
            appendLine()

            appendEntries("ENTRIES THIS MONTH", byPeriodRaw.getValue(period), timeZone, categoryName, accountName, fx)
            earlier.firstOrNull()?.let { last ->
                appendLine()
                appendEntries("ENTRIES LAST MONTH (${last.label()})", byPeriodRaw.getValue(last), timeZone, categoryName, accountName, fx)
            }
            appendLine()

            appendLine("WHAT THE USER TOLD YOU BEFORE")
            if (notes.isEmpty()) appendLine("- Nothing yet.")
            notes.forEach { appendLine("- $it") }
        }.trimEnd()
    }

    private fun StringBuilder.appendEntries(
        title: String,
        entries: List<EntryEntity>,
        timeZone: TimeZone,
        categoryName: Map<Long, String>,
        accountName: Map<Long, String>,
        fx: Fx,
    ) {
        val sorted = entries.sortedWith(compareBy<EntryEntity> { it.occurredAt }.thenBy { it.id })
        val listed = sorted.takeLast(MAX_ENTRIES_LISTED)
        appendLine("$title, oldest first, local time:")
        if (listed.isEmpty()) appendLine("- None logged.")
        if (listed.size < sorted.size) appendLine("- (${sorted.size - listed.size} older entries not listed; the totals above include them)")
        listed.forEach { e ->
            val account = accountName[e.accountId] ?: "?"
            val currency = fx.currencyOf(e)
            // "Rp150,000 (about ¥68.40)" for an entry in another currency.
            val amount = e.amount.format(currency) +
                if (currency.code == fx.main.code || e.type == EntryType.TRANSFER) "" else " (about ${Money(fx.toMain(e)).format(fx.main)})"
            val what = when (e.type) {
                EntryType.EXPENSE -> "expense $amount | ${e.categoryId?.let(categoryName::get) ?: "Uncategorised"} | $account"
                EntryType.INCOME -> "income $amount | ${e.categoryId?.let(categoryName::get) ?: "Uncategorised"} | $account"
                EntryType.TRANSFER -> {
                    val to = e.toAccountId
                    val received = to?.let { fx.currencyOf(it) }?.takeIf { it.code != currency.code }
                        ?.let { " (${Money(e.receivedFen).format(it)} arrived)" }.orEmpty()
                    "transfer $amount$received | $account → ${to?.let(accountName::get) ?: "?"}"
                }
            }
            val note = if (e.note.isBlank()) "" else " | note: \"${e.note.replace('\n', ' ')}\""
            appendLine("- ${e.localDateTime(timeZone).label()} | $what$note")
        }
    }

    private fun plural(n: Int, word: String) = if (n == 1) word else word + "s"

    private fun AccountKind.label() = when (this) {
        AccountKind.WECHAT -> "WeChat Pay"
        AccountKind.ALIPAY -> "Alipay"
        AccountKind.CASH -> "cash"
        AccountKind.BANK -> "bank card"
        AccountKind.OTHER -> "other"
    }

    private fun String.titleCase() = lowercase().replaceFirstChar { it.uppercase() }

    /** "24 Dec" */
    private fun LocalDate.dayMonth() = "$dayOfMonth ${month.name.titleCase().take(3)}"

    /** "Thu 24 Dec 2026" */
    private fun LocalDate.label() = "${dayOfWeek.name.titleCase().take(3)} ${dayMonth()} $year"

    /** "Wed 23 Dec 01:10" */
    private fun LocalDateTime.label() =
        "${dayOfWeek.name.titleCase().take(3)} ${date.dayMonth()} ${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"

    /** "25 Nov 2026 – 24 Dec 2026" */
    private fun BudgetPeriod.label() = "${start.dayMonth()} ${start.year} – ${lastDay.dayMonth()} ${lastDay.year}"
}
