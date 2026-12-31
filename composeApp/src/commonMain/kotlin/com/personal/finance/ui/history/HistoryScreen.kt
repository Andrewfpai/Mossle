package com.personal.finance.ui.history

import com.personal.finance.domain.CategoryTree
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.finance.data.EntryType
import com.personal.finance.data.FinanceRepository
import com.personal.finance.domain.BudgetPeriod
import com.personal.finance.domain.EntryFilter
import com.personal.finance.domain.EntrySearch
import com.personal.finance.domain.Fx
import com.personal.finance.domain.Ledger
import com.personal.finance.money.Currencies
import com.personal.finance.domain.Reports
import com.personal.finance.domain.localDateTime
import com.personal.finance.theme.FinanceType
import com.personal.finance.theme.LocalFinanceColors
import com.personal.finance.ui.FinanceIcons
import com.personal.finance.ui.PlatformBackHandler
import com.personal.finance.ui.SearchField
import com.personal.finance.ui.accountIcon
import com.personal.finance.ui.categoryIcon
import com.personal.finance.ui.consultant.CircleButton
import com.personal.finance.ui.home.DayCard
import com.personal.finance.ui.home.DayHeader
import com.personal.finance.ui.reports.PeriodSwitcher
import com.personal.finance.ui.reports.periodLabel
import kotlinx.datetime.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn

/**
 * Every entry ever logged. With nothing typed it pages month by month; typing or picking a
 * filter searches all of them at once. Tapping an entry opens it to change or delete.
 */
@Composable
fun HistoryScreen(repository: FinanceRepository, onOpenEntry: (Long) -> Unit, onClose: () -> Unit) {
    val c = LocalFinanceColors.current
    PlatformBackHandler(onBack = onClose)
    val tz = remember { TimeZone.currentSystemDefault() }
    val today = remember { Clock.System.todayIn(tz) }

    val all by repository.allEntries.collectAsState(null)
    val categories by repository.allCategories.collectAsState(emptyList())
    val accounts by repository.allAccounts.collectAsState(emptyList())
    val startDay by repository.monthStartDay.collectAsState(1)
    val fx by remember { repository.fx(tz) }.collectAsState(Fx.single(Currencies.main))
    val categoryById = remember(categories) { categories.associateBy { it.id } }
    val accountById = remember(accounts) { accounts.associateBy { it.id } }

    var query by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf<EntryType?>(null) }
    var categoryId by rememberSaveable { mutableStateOf<Long?>(null) }
    var accountId by rememberSaveable { mutableStateOf<Long?>(null) }
    // Which month is shown while browsing, as the epoch day of any date inside it.
    var monthDay by rememberSaveable { mutableStateOf(today.toEpochDays()) }

    val filter = EntryFilter(query, type, categoryId, accountId)
    val period = BudgetPeriod.containing(LocalDate.fromEpochDays(monthDay), startDay)
    val current = BudgetPeriod.containing(today, startDay)

    val shown = remember(all, filter, period, categoryById, accountById) {
        val list = all.orEmpty()
        if (filter.isEmpty) {
            list.filter { it.localDateTime(tz).date in period }
        } else {
            EntrySearch.filter(list, filter, categoryById, accountById)
        }
    }
    val totals = remember(shown, fx) { EntrySearch.totals(fx.inMain(shown)) }
    val days = remember(shown, fx) { Ledger.groupByDay(shown, tz, fx::toMain) }
    // A new search or month starts at the top (the list would otherwise hold on to the old first row).
    val listState = rememberLazyListState()
    LaunchedEffect(filter, period) { listState.scrollToItem(0) }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp).height(52.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircleButton(FinanceIcons.ChevronLeft, "Back", enabled = true, onClick = onClose)
            Spacer(Modifier.width(12.dp))
            Text("History", style = FinanceType.header, color = c.text)
        }
        SearchField(
            query,
            onValue = { query = it },
            placeholder = "Search notes, categories, amounts",
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp),
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ChoiceChip(
                label = when (type) {
                    null -> "All types"
                    EntryType.EXPENSE -> "Expenses"
                    EntryType.INCOME -> "Income"
                    EntryType.TRANSFER -> "Transfers"
                },
                active = type != null,
                options = listOf(
                    ChipOption("All types", null) { type = null },
                    ChipOption("Expenses", null) { type = EntryType.EXPENSE },
                    ChipOption("Income", null) { type = EntryType.INCOME },
                    ChipOption("Transfers", null) { type = EntryType.TRANSFER },
                ),
            )
            ChoiceChip(
                label = categoryId?.let { categoryById[it]?.name } ?: "Any category",
                active = categoryId != null,
                options = listOf(ChipOption("Any category", null) { categoryId = null }) +
                    // A main category includes its subcategories; each subcategory can be picked on its own too.
                    CategoryTree.ordered(categories.filter { type == null || it.kind == type }).map { cat ->
                        ChipOption(if (cat.isMain) cat.name else "    ${cat.name}", categoryIcon(cat.iconKey)) { categoryId = cat.id }
                    },
            )
            ChoiceChip(
                label = accountId?.let { accountById[it]?.name } ?: "Any account",
                active = accountId != null,
                options = listOf(ChipOption("Any account", null) { accountId = null }) +
                    accounts.map { acc -> ChipOption(acc.name, accountIcon(acc.kind)) { accountId = acc.id } },
            )
        }

        if (filter.isEmpty) {
            PeriodSwitcher(
                label = periodLabel(period, startDay),
                canGoForward = period.start < current.start,
                onBack = { monthDay = Reports.previousPeriod(period, startDay).start.toEpochDays() },
                onForward = { monthDay = Reports.nextPeriod(period, startDay).start.toEpochDays() },
            )
        }

        // Spent · in · count, for the month or for what was found.
        Text(
            buildString {
                append(if (totals.count == 1) "1 entry" else "${totals.count} entries")
                if (totals.spent.fen > 0) append("  ·  ${totals.spent.formatWhole()} spent")
                if (totals.income.fen > 0) append("  ·  +${totals.income.formatWhole()} in")
            },
            style = FinanceType.label,
            color = c.text2,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 6.dp),
        )

        if (all != null && days.isEmpty()) {
            Text(
                if (filter.isEmpty) "Nothing logged in ${periodLabel(period, startDay)}." else "Nothing matches. Try fewer words or clear a filter.",
                style = FinanceType.body,
                color = c.text2,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp),
            )
        }

        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState, contentPadding = PaddingValues(bottom = 32.dp)) {
            var lastMonth: BudgetPeriod? = null
            days.forEach { day ->
                // While searching, results span months: a heading starts each one.
                if (!filter.isEmpty) {
                    val month = BudgetPeriod.containing(day.date, startDay)
                    if (month != lastMonth) {
                        lastMonth = month
                        val monthTotals = EntrySearch.totals(days.filter { it.date in month }.flatMap { it.entries })
                        item(key = "m-${month.start}") {
                            Row(
                                Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 20.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(periodLabel(month, startDay), style = FinanceType.section, color = c.text)
                                Spacer(Modifier.weight(1f))
                                if (monthTotals.spent.fen > 0) Text(monthTotals.spent.formatWhole(), style = FinanceType.label, color = c.text2)
                            }
                        }
                    }
                }
                item(key = "d-${day.date}") {
                    DayHeader(day, today)
                    DayCard(day.entries, categoryById, accountById, tz, onOpenEntry, Modifier.padding(horizontal = 16.dp))
                }
            }
        }
    }
}

private class ChipOption(val label: String, val icon: ImageVector?, val onPick: () -> Unit)

/** A filter chip that opens a menu. Filled green while it filters something. */
@Composable
private fun ChoiceChip(label: String, active: Boolean, options: List<ChipOption>) {
    val c = LocalFinanceColors.current
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier
                .clip(CircleShape)
                .background(if (active) c.fab else c.surface)
                .border(1.dp, if (active) c.fab else c.line, CircleShape)
                .clickable(role = Role.DropdownList) { open = true }
                .padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = FinanceType.segment, color = if (active) c.onFab else c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.width(4.dp))
            Icon(FinanceIcons.ChevronDown, contentDescription = null, tint = if (active) c.onFab else c.text3, modifier = Modifier.size(15.dp))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = c.surface, shape = RoundedCornerShape(14.dp)) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label, style = FinanceType.body, color = c.text) },
                    leadingIcon = option.icon?.let { icon -> { Icon(icon, contentDescription = null, tint = c.icon, modifier = Modifier.size(18.dp)) } },
                    onClick = { option.onPick(); open = false },
                )
            }
        }
    }
}
