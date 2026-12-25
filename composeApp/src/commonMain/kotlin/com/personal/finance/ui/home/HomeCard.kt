package com.personal.finance.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.finance.data.AccountEntity
import com.personal.finance.data.CardBottom
import com.personal.finance.data.CardTop
import com.personal.finance.data.CategoryEntity
import com.personal.finance.data.EntryEntity
import com.personal.finance.data.EntryType
import com.personal.finance.data.FinanceRepository
import com.personal.finance.data.HomeCardSettings
import com.personal.finance.domain.BudgetPeriod
import com.personal.finance.domain.Ledger
import com.personal.finance.domain.Week
import com.personal.finance.domain.localDateTime
import com.personal.finance.money.Money
import com.personal.finance.theme.FinanceType
import com.personal.finance.theme.LocalFinanceColors
import com.personal.finance.ui.FinanceIcons
import com.personal.finance.ui.accountIcon
import com.personal.finance.ui.categoryIcon
import com.personal.finance.ui.rememberCardBrush
import com.personal.finance.ui.shortLabel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.minus
import kotlinx.datetime.todayIn

/** Everything the Home card can show, worked out once and shared by every top and bottom. */
class HomeCardData(
    val today: LocalDate,
    val period: BudgetPeriod,
    val budget: Money?,
    /** This budget month's entries, or null while they load. */
    val monthEntries: List<EntryEntity>?,
    val allEntries: List<EntryEntity>,
    val accounts: List<AccountEntity>,
    val categories: List<CategoryEntity>,
    val timeZone: TimeZone,
) {
    private val month = monthEntries.orEmpty()
    val spent: Money = Ledger.spent(month)
    val status = budget?.let { Ledger.budgetStatus(it, spent, period, today) }
    val daysLeft: Int = period.days - period.dayNumber(today) + 1
    val slices: List<Week> = period.fourSlices()
    val perSlice: List<Money> = Ledger.spentPerWeek(month, slices, timeZone)
    val expensesByDate: Map<LocalDate, List<EntryEntity>> =
        month.filter { it.type == EntryType.EXPENSE }.groupBy { it.localDateTime(timeZone).date }
    val spentToday: Money = Money(expensesByDate[today].orEmpty().sumOf { it.amountFen })
    val visibleAccounts: List<Pair<AccountEntity, Money>> =
        accounts.filterNot { it.archived }.map { it to Ledger.balance(it, allEntries) }
    val income: Money = Money(month.filter { it.type == EntryType.INCOME }.sumOf { it.amountFen })

    /** What can be spent today, from the morning: the budget left before today, spread over the days left. */
    val todayAllowance: Money? = budget?.let { Money(maxOf(0L, (it - (spent - spentToday)).fen) / daysLeft) }
}

/** Reads what the card needs and keeps "today" current past midnight. */
@Composable
fun rememberHomeCardData(repository: FinanceRepository): HomeCardData {
    val tz = remember { TimeZone.currentSystemDefault() }
    var today by remember { mutableStateOf(Clock.System.todayIn(tz)) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            val now = Clock.System.todayIn(tz)
            if (now != today) today = now
        }
    }
    val startDay by repository.monthStartDay.collectAsState(1)
    val period = remember(today, startDay) { BudgetPeriod.containing(today, startDay) }
    val month by remember(period) {
        repository.entriesBetween(period.start.atStartOfDayIn(tz), period.endExclusive.atStartOfDayIn(tz))
    }.collectAsState(null)
    val all by repository.allEntries.collectAsState(emptyList())
    val accounts by repository.allAccounts.collectAsState(emptyList())
    val categories by repository.allCategories.collectAsState(emptyList())
    val budget by repository.monthlyBudget.collectAsState(null)
    return remember(today, period, month, all, accounts, categories, budget) {
        HomeCardData(today, period, budget, month, all, accounts, categories, tz)
    }
}

/** The Home card: the chosen top, then the chosen bottom. */
@Composable
fun HomeSummaryCard(settings: HomeCardSettings, data: HomeCardData, modifier: Modifier = Modifier) {
    CardShell(modifier) {
        CardTopPart(settings.top, data, settings.showPaceBar)
        CardBottomPart(settings.bottom, data)
    }
}

/**
 * The card as a picker, for Settings: swipe the top half and the bottom half separately
 * to mix them, like a shirt and trousers. Each swipe is saved straight away.
 */
@Composable
fun HomeCardPicker(
    settings: HomeCardSettings,
    data: HomeCardData,
    onTop: (CardTop) -> Unit,
    onBottom: (CardBottom) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tops = CardTop.entries
    val bottoms = CardBottom.entries
    val topPager = rememberPagerState(initialPage = tops.indexOf(settings.top)) { tops.size }
    val bottomPager = rememberPagerState(initialPage = bottoms.indexOf(settings.bottom)) { bottoms.size }
    // Read through rememberUpdatedState: these effects run once, but the settings and callbacks change.
    val current by rememberUpdatedState(settings)
    val saveTop by rememberUpdatedState(onTop)
    val saveBottom by rememberUpdatedState(onBottom)
    LaunchedEffect(topPager) {
        snapshotFlow { topPager.settledPage }.collect { if (tops[it] != current.top) saveTop(tops[it]) }
    }
    LaunchedEffect(bottomPager) {
        snapshotFlow { bottomPager.settledPage }.collect { if (bottoms[it] != current.bottom) saveBottom(bottoms[it]) }
    }

    Column(modifier) {
        CardShell {
            HorizontalPager(state = topPager, verticalAlignment = Alignment.Top) { i ->
                Column { CardTopPart(tops[i], data, settings.showPaceBar) }
            }
            HorizontalPager(state = bottomPager, verticalAlignment = Alignment.Top) { i ->
                Column {
                    CardBottomPart(bottoms[i], data)
                    if (bottoms[i] == CardBottom.NONE) {
                        Text(
                            "No bottom part",
                            style = FinanceType.caption,
                            color = LocalFinanceColors.current.onCard.copy(alpha = 0.55f),
                            modifier = Modifier.padding(horizontal = 18.dp).padding(top = 10.dp),
                        )
                    }
                }
            }
        }
        PickerRow("Top", tops.map { it.title }, topPager, Modifier.padding(top = 14.dp))
        PickerRow("Bottom", bottoms.map { it.title }, bottomPager, Modifier.padding(top = 6.dp))
    }
}

/** "Top  ‹ Left to spend ›  ● ○ ○ ○": what is picked, with arrows for anyone who'd rather tap than swipe. */
@Composable
private fun PickerRow(label: String, titles: List<String>, pager: PagerState, modifier: Modifier = Modifier) {
    val c = LocalFinanceColors.current
    val scope = rememberCoroutineScope()
    val page = pager.currentPage
    Row(modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = FinanceType.label, color = c.text3, modifier = Modifier.width(58.dp))
        ArrowButton(FinanceIcons.ChevronLeft, "Previous ${label.lowercase()}", enabled = page > 0) {
            scope.launch { pager.animateScrollToPage(page - 1) }
        }
        Text(
            titles[page],
            style = FinanceType.bodyMedium,
            color = c.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            titles.indices.forEach { i ->
                Box(Modifier.size(width = if (i == page) 14.dp else 6.dp, height = 6.dp).clip(CircleShape).background(if (i == page) c.icon else c.line))
            }
        }
        ArrowButton(FinanceIcons.ChevronRight, "Next ${label.lowercase()}", enabled = page < titles.lastIndex) {
            scope.launch { pager.animateScrollToPage(page + 1) }
        }
    }
}

@Composable
private fun ArrowButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    val c = LocalFinanceColors.current
    Box(
        Modifier.size(40.dp).clip(CircleShape).clickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = label, tint = if (enabled) c.text2 else c.line, modifier = Modifier.size(18.dp))
    }
}

/** The deep green shell. The parts pad themselves, so in the picker they slide edge to edge. */
@Composable
private fun CardShell(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = LocalFinanceColors.current
    val shape = RoundedCornerShape(26.dp)
    Column(
        modifier
            .fillMaxWidth()
            .shadow(16.dp, shape, ambientColor = c.cardEnd, spotColor = c.cardEnd)
            .clip(shape)
            .background(rememberCardBrush(c))
            .padding(top = 16.dp, bottom = 15.dp),
        content = content,
    )
}

private val PartPadding = Modifier.padding(horizontal = 18.dp)

// ---------- Tops ----------

@Composable
private fun CardTopPart(top: CardTop, data: HomeCardData, showPaceBar: Boolean) {
    when (top) {
        CardTop.LEFT -> BudgetTop(data, showLeft = true, showPaceBar)
        CardTop.SPENT -> BudgetTop(data, showLeft = false, showPaceBar)
        CardTop.TODAY -> TodayTop(data)
        CardTop.ACCOUNTS -> AccountsTop(data)
    }
}

/** What's left (or spent) this month, the pace bar and how far ahead or behind pace. */
@Composable
private fun BudgetTop(data: HomeCardData, showLeft: Boolean, showPaceBar: Boolean) {
    val c = LocalFinanceColors.current
    val soft = c.onCard.copy(alpha = 0.82f)
    val status = data.status
    val left = showLeft && status != null

    Column(PartPadding) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (left) "Left to spend" else "Spent this month", style = FinanceType.label, color = soft)
            Spacer(Modifier.weight(1f))
            Pill(if (data.daysLeft == 1) "1 day left" else "${data.daysLeft} days left", Color.White.copy(alpha = 0.13f), c.onCard)
        }
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.Bottom) {
            Text(
                (if (left) status!!.left else data.spent).formatWhole(),
                style = FinanceType.figureLarge,
                color = if (left && status!!.left.isNegative) c.coral else c.onCard,
            )
            Spacer(Modifier.weight(1f))
            if (status != null) {
                Text(
                    when {
                        status.left.isNegative -> "over budget"
                        left -> "about ${status.perDay.formatWhole()} a day"
                        else -> "of ${status.budget.formatWhole()}"
                    },
                    style = FinanceType.label,
                    color = soft,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
        }
        if (status == null) {
            Text("Set a monthly budget to see what's left", style = FinanceType.caption, color = soft)
            return@Column
        }
        if (showPaceBar) PaceBar(status.spent, status.expectedByToday, status.budget, Modifier.padding(top = 10.dp))
        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            val figure = FinanceType.figure
            val figureStyle = SpanStyle(fontFamily = figure.fontFamily, fontWeight = FontWeight.Medium, fontSize = figure.fontSize * (16f / 17f), color = c.onCard)
            Text(
                buildAnnotatedString {
                    when {
                        left -> {
                            withStyle(figureStyle) { append(status.spent.formatWhole()) }
                            append("  spent of ${status.budget.formatWhole()}")
                        }
                        status.left.isNegative -> {
                            withStyle(figureStyle) { append((-status.left).formatWhole()) }
                            append("  over budget")
                        }
                        else -> {
                            withStyle(figureStyle) { append(status.left.formatWhole()) }
                            append("  left · ${status.perDay.formatWhole()} a day")
                        }
                    }
                },
                style = FinanceType.label,
                color = soft,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            val pace = status.overPace
            when {
                pace.fen >= 100 -> Pill("${pace.formatWhole()} over pace", c.coral.copy(alpha = 0.2f), OverText, bold = true)
                pace.fen <= -100 -> Pill("${(-pace).formatWhole()} under pace", Color.White.copy(alpha = 0.13f), c.onCard, bold = true)
                else -> Pill("On pace", Color.White.copy(alpha = 0.13f), c.onCard, bold = true)
            }
        }
    }
}

/** Spent today against what can be spent per day. */
@Composable
private fun TodayTop(data: HomeCardData) {
    val c = LocalFinanceColors.current
    val soft = c.onCard.copy(alpha = 0.82f)
    val spent = data.spentToday
    val allowance = data.todayAllowance
    val count = data.expensesByDate[data.today].orEmpty().size

    Column(PartPadding) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Spent today", style = FinanceType.label, color = soft)
            Spacer(Modifier.weight(1f))
            Pill(data.today.shortLabel(), Color.White.copy(alpha = 0.13f), c.onCard)
        }
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.Bottom) {
            Text(spent.formatWhole(), style = FinanceType.figureLarge, color = c.onCard)
            Spacer(Modifier.weight(1f))
            if (allowance != null) {
                val over = spent - allowance
                Text(
                    if (over.fen > 0) "${over.formatWhole()} over today's ${allowance.formatWhole()}"
                    else "${(allowance - spent).formatWhole()} left for today",
                    style = FinanceType.label,
                    color = if (over.fen > 0) OverText else soft,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
        }
        if (allowance != null) {
            PaceBar(spent, allowance, if (spent > allowance) spent else allowance, Modifier.padding(top = 10.dp), tick = false)
        }
        Text(
            when (count) {
                0 -> "Nothing logged today"
                1 -> "1 expense today"
                else -> "$count expenses today"
            },
            style = FinanceType.label,
            color = soft,
            modifier = Modifier.padding(top = 10.dp),
        )
    }
}

/** The total in all accounts, and this month's money in and out. */
@Composable
private fun AccountsTop(data: HomeCardData) {
    val c = LocalFinanceColors.current
    val soft = c.onCard.copy(alpha = 0.82f)
    val total = Money(data.visibleAccounts.sumOf { it.second.fen })
    val n = data.visibleAccounts.size

    Column(PartPadding) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("In your accounts", style = FinanceType.label, color = soft)
            Spacer(Modifier.weight(1f))
            Pill(if (n == 1) "1 account" else "$n accounts", Color.White.copy(alpha = 0.13f), c.onCard)
        }
        Text(
            total.formatWhole(),
            style = FinanceType.figureLarge,
            color = if (total.isNegative) c.coral else c.onCard,
            modifier = Modifier.padding(top = 4.dp),
        )
        Row(Modifier.padding(top = 6.dp)) {
            Text("This month", style = FinanceType.label, color = soft)
            Spacer(Modifier.weight(1f))
            Text("+${data.income.formatWhole()} in  ·  −${data.spent.formatWhole()} out", style = FinanceType.label, color = c.onCard)
        }
    }
}

// ---------- Bottoms ----------

@Composable
private fun CardBottomPart(bottom: CardBottom, data: HomeCardData) {
    when (bottom) {
        CardBottom.WEEKS -> BottomFrame { WeekStrip(data.slices, data.perSlice, data.today) }
        CardBottom.LAST_7_DAYS -> BottomFrame { LastSevenDays(data) }
        CardBottom.CATEGORIES -> BottomFrame { TopCategories(data) }
        CardBottom.ACCOUNTS -> BottomFrame { AccountTiles(data) }
        CardBottom.NONE -> Unit
    }
}

/** A thin line, then the bottom part. */
@Composable
private fun BottomFrame(content: @Composable () -> Unit) {
    Box(
        PartPadding
            .fillMaxWidth()
            .padding(top = 12.dp)
            .drawBehind { drawLine(Color.White.copy(alpha = 0.14f), Offset.Zero, Offset(size.width, 0f), 1.dp.toPx()) }
            .padding(top = 12.dp),
    ) { content() }
}

/** Four slices of the month, the last one longer; the current one is gold. */
@Composable
private fun WeekStrip(weeks: List<Week>, perWeek: List<Money>, today: LocalDate) {
    val c = LocalFinanceColors.current
    val dim = c.onCard.copy(alpha = 0.68f)
    val max = perWeek.maxOfOrNull { it.fen }?.takeIf { it > 0 } ?: 1L
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        weeks.forEachIndexed { i, week ->
            val isNow = today in week
            val isFuture = week.start > today
            val amount = perWeek.getOrElse(i) { Money.ZERO }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Bar(amount, max, isNow, isFuture)
                Text(
                    if (isFuture) "—" else amount.formatWhole(),
                    style = FinanceType.figureSmall.copy(fontWeight = if (isNow) FontWeight.Medium else FontWeight.Normal),
                    color = if (isFuture) dim else c.onCard,
                    maxLines = 1,
                )
                Text(week.label, style = FinanceType.tabLabel.copy(fontWeight = FontWeight.Normal), color = if (isNow) c.onCard else dim)
            }
        }
    }
}

/** The last seven days, today last and gold. */
@Composable
private fun LastSevenDays(data: HomeCardData) {
    val c = LocalFinanceColors.current
    val dim = c.onCard.copy(alpha = 0.68f)
    val week = (6 downTo 0).map { data.today.minus(it, DateTimeUnit.DAY) }
    val amounts = week.map { d -> Money(data.expensesByDate[d].orEmpty().sumOf { it.amountFen }) }
    val max = amounts.maxOfOrNull { it.fen }?.takeIf { it > 0 } ?: 1L
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        week.forEachIndexed { i, d ->
            val isToday = d == data.today
            // Days before this budget month aren't loaded here, so they show a dash.
            val known = d in data.period
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Bar(if (known) amounts[i] else Money.ZERO, max, isToday, isFuture = false)
                Text(
                    if (known) amounts[i].yuanPart else "—",
                    style = FinanceType.figureSmall.copy(fontSize = 13.sp, fontWeight = if (isToday) FontWeight.Medium else FontWeight.Normal),
                    color = if (known) c.onCard else dim,
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    d.dayOfWeek.name.take(3).lowercase().replaceFirstChar { it.uppercase() },
                    style = FinanceType.tabLabel.copy(fontWeight = FontWeight.Normal),
                    color = if (isToday) c.onCard else dim,
                )
            }
        }
    }
}

/** The three categories that took the most this month. */
@Composable
private fun TopCategories(data: HomeCardData) {
    val c = LocalFinanceColors.current
    val soft = c.onCard.copy(alpha = 0.82f)
    val byId = data.categories.associateBy { it.id }
    val top = data.monthEntries.orEmpty()
        .filter { it.type == EntryType.EXPENSE && it.categoryId != null }
        .groupBy { it.categoryId!! }
        .map { (id, list) -> id to Money(list.sumOf { it.amountFen }) }
        .sortedByDescending { it.second.fen }
        .take(3)
    if (top.isEmpty()) {
        Text("Nothing spent yet this month", style = FinanceType.label, color = soft)
        return
    }
    val max = top.first().second.fen.coerceAtLeast(1L)
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        top.forEach { (id, amount) ->
            val category = byId[id]
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(categoryIcon(category?.iconKey.orEmpty()), contentDescription = null, tint = soft, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(category?.name ?: "Other", style = FinanceType.label, color = c.onCard, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.15f))) {
                        Box(
                            Modifier.fillMaxWidth((amount.fen.toFloat() / max).coerceIn(0.03f, 1f)).height(4.dp)
                                .clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.7f)),
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Text(amount.formatWhole(), style = FinanceType.figureSmall, color = c.onCard)
            }
        }
    }
}

/** Up to four accounts as tiles. */
@Composable
private fun AccountTiles(data: HomeCardData) {
    val c = LocalFinanceColors.current
    val soft = c.onCard.copy(alpha = 0.82f)
    val shown = data.visibleAccounts.take(4)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        shown.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (account, balance) ->
                    Row(
                        Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.09f)).padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(accountIcon(account.kind), contentDescription = null, tint = soft, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(account.name, style = FinanceType.caption, color = soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                balance.formatWhole(),
                                style = FinanceType.figure.copy(fontSize = 16.sp),
                                color = if (balance.isNegative) OverText else c.onCard,
                                maxLines = 1,
                            )
                        }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        if (data.visibleAccounts.size > 4) {
            Text("and ${data.visibleAccounts.size - 4} more in Settings", style = FinanceType.caption, color = soft)
        }
    }
}

// ---------- Shared pieces ----------

/** Light coral for "over" text on the green card. */
private val OverText = Color(0xFFFFC8B6)

/** One bar of a strip: gold for now, faint for days or slices still to come. */
@Composable
private fun Bar(amount: Money, max: Long, isNow: Boolean, isFuture: Boolean) {
    val c = LocalFinanceColors.current
    Box(Modifier.fillMaxWidth().height(20.dp), contentAlignment = Alignment.BottomStart) {
        val h = if (isFuture || amount.fen == 0L) 3.dp else (20f * amount.fen / max).coerceAtLeast(4f).dp
        Box(
            Modifier
                .fillMaxWidth()
                .height(h)
                .clip(RoundedCornerShape(5.dp))
                .background(
                    when {
                        isNow -> c.gold
                        isFuture -> Color.White.copy(alpha = 0.15f)
                        else -> Color.White.copy(alpha = 0.27f)
                    },
                ),
        )
    }
}

/** Spent so far (white), the over-pace part (coral) and a gold tick where even spending would be today. */
@Composable
private fun PaceBar(spent: Money, expected: Money, budget: Money, modifier: Modifier = Modifier, tick: Boolean = true) {
    val c = LocalFinanceColors.current
    fun frac(m: Money) = if (budget.fen <= 0) 0f else (m.fen.toFloat() / budget.fen).coerceIn(0f, 1f)
    val spentF = frac(spent)
    val expectedF = frac(expected)
    Box(
        modifier
            .fillMaxWidth()
            .height(8.dp)
            .drawBehind {
                val r = CornerRadius(4.dp.toPx())
                drawRoundRect(Color.White.copy(alpha = 0.17f), cornerRadius = r)
                val whiteEnd = minOf(spentF, expectedF) * size.width
                if (whiteEnd > 0f) drawRoundRect(c.onCard, size = Size(whiteEnd, size.height), cornerRadius = r)
                if (spentF > expectedF) {
                    drawRoundRect(
                        c.coral,
                        topLeft = Offset(expectedF * size.width, 0f),
                        size = Size((spentF - expectedF) * size.width, size.height),
                        cornerRadius = r,
                    )
                }
                if (tick) {
                    val tickW = 2.dp.toPx()
                    drawRoundRect(
                        c.gold,
                        topLeft = Offset(expectedF * size.width - tickW / 2, -4.dp.toPx()),
                        size = Size(tickW, size.height + 8.dp.toPx()),
                        cornerRadius = CornerRadius(1.dp.toPx()),
                    )
                }
            },
    )
}

@Composable
private fun Pill(text: String, background: Color, color: Color, bold: Boolean = false) {
    Text(
        text,
        style = FinanceType.small.copy(fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Medium),
        color = color,
        modifier = Modifier
            .clip(RoundedCornerShape(99.dp))
            .background(background)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}
