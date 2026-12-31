package com.personal.finance.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.personal.finance.ui.consultant.CircleButton
import com.personal.finance.ui.history.HistoryScreen
import com.personal.finance.backup.BackupManager
import com.personal.finance.backup.BackupText
import com.personal.finance.backup.CloudStatus
import com.personal.finance.ui.settings.cloudIcon
import com.personal.finance.ui.settings.rememberNow
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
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
import com.personal.finance.data.CategoryEntity
import com.personal.finance.data.EntryEntity
import com.personal.finance.data.EntryType
import com.personal.finance.data.FinanceRepository
import com.personal.finance.domain.DayGroup
import com.personal.finance.domain.Ledger
import com.personal.finance.domain.Week
import com.personal.finance.domain.localDateTime
import com.personal.finance.money.Money
import com.personal.finance.theme.FinanceType
import com.personal.finance.theme.LocalFinanceColors
import com.personal.finance.ui.AmountText
import com.personal.finance.ui.FinanceIcons
import com.personal.finance.ui.categoryIcon
import com.personal.finance.ui.hhmm
import com.personal.finance.ui.monthName
import com.personal.finance.ui.relativeName
import com.personal.finance.ui.shortLabel
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

/**
 * Home, after design/Home.html: one summary card on top, its top and bottom halves as picked in
 * Settings, then this month's entries in three pages of about ten days each.
 */
@Composable
fun HomeScreen(repository: FinanceRepository, backup: BackupManager, onOpenEntry: (Long) -> Unit, onOpenSettings: () -> Unit) {
    val c = LocalFinanceColors.current
    var showHistory by rememberSaveable { mutableStateOf(false) }
    if (showHistory) {
        HistoryScreen(repository, onOpenEntry, onClose = { showHistory = false })
        return
    }
    val data = rememberHomeCardData(repository)
    val cardSettings by repository.homeCardSettings.collectAsState(null)
    val period = data.period
    val today = data.today
    val tz = data.timeZone

    val list = data.monthEntries.orEmpty()
    val days = remember(list, data.fx) { Ledger.groupByDay(list, tz, data.fx::toMain) }
    val pages = remember(period) { period.tenDayPages() }
    val categoryById = remember(data.categories) { data.categories.associateBy { it.id } }
    val accountById = remember(data.accounts) { data.accounts.associateBy { it.id } }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 48.dp)) {
        item(key = "header") {
            Row(
                Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 22.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    buildAnnotatedString {
                        append(period.lastDay.monthName())
                        withStyle(SpanStyle(fontWeight = FontWeight.Normal, color = c.text2)) { append(" ${period.lastDay.year}") }
                    },
                    style = FinanceType.header,
                    color = c.text,
                )
                Spacer(Modifier.weight(1f))
                BackupBadge(backup, onClick = onOpenSettings)
                Spacer(Modifier.width(8.dp))
                CircleButton(FinanceIcons.Search, "Search and history", enabled = true, onClick = { showHistory = true })
            }
        }
        item(key = "card") {
            val settings = cardSettings
            if (settings == null) {
                Spacer(Modifier.height(200.dp))
            } else {
                HomeSummaryCard(settings, data, Modifier.padding(horizontal = 16.dp))
            }
        }
        item(key = "title") {
            Row(
                Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 22.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("This month", style = FinanceType.section, color = c.text)
                Spacer(Modifier.weight(1f))
                if (data.monthEntries != null) {
                    Text(if (list.size == 1) "1 entry" else "${list.size} entries", style = FinanceType.label, color = c.text2)
                }
            }
        }
        item(key = "pages-$period") {
            if (data.monthEntries != null) {
                EntryPages(pages, days, today, categoryById, accountById, tz, onOpenEntry)
            }
        }
    }
}

/**
 * This month's entries in three pages: days 1–10, 11–20 and 21 to the end. All three are always there,
 * even with nothing logged; the page holding today opens first.
 */
@Composable
private fun EntryPages(
    pages: List<Week>,
    days: List<DayGroup>,
    today: LocalDate,
    categoryById: Map<Long, CategoryEntity>,
    accountById: Map<Long, AccountEntity>,
    tz: TimeZone,
    onOpenEntry: (Long) -> Unit,
) {
    val c = LocalFinanceColors.current
    val scope = rememberCoroutineScope()
    val start = pages.indexOfFirst { today in it }.let { if (it < 0) pages.lastIndex else it }
    val pager = rememberPagerState(initialPage = start) { pages.size }

    Column {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            pages.forEachIndexed { i, page ->
                val on = pager.currentPage == i
                val spent = days.filter { it.date in page }.fold(Money.ZERO) { acc, d -> acc + d.spent }
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (on) c.fab else c.surface)
                        .border(1.dp, if (on) c.fab else c.line, RoundedCornerShape(14.dp))
                        .clickable(role = Role.Tab, onClickLabel = "Show ${page.label}") { scope.launch { pager.animateScrollToPage(i) } }
                        .padding(vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (today in page) {
                            Box(Modifier.size(6.dp).clip(CircleShape).background(if (on) c.gold else NowDot))
                            Spacer(Modifier.width(5.dp))
                        }
                        Text(page.label, style = FinanceType.segment.copy(fontSize = 13.sp), color = if (on) c.onFab else c.text)
                    }
                    Text(
                        if (page.start > today) "—" else spent.formatWhole(),
                        style = FinanceType.figureSmall.copy(fontSize = 13.sp),
                        color = if (on) c.onFab.copy(alpha = 0.8f) else c.text3,
                    )
                }
            }
        }
        HorizontalPager(state = pager, verticalAlignment = Alignment.Top) { i ->
            val page = pages[i]
            val pageDays = days.filter { it.date in page }
            Column(Modifier.fillMaxWidth()) {
                if (pageDays.isEmpty()) {
                    Text(
                        when {
                            page.start > today -> "These days haven't come yet."
                            else -> "Nothing logged on ${page.label}. Tap + after you pay for something."
                        },
                        style = FinanceType.body,
                        color = c.text2,
                        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 24.dp),
                    )
                }
                pageDays.forEach { day ->
                    DayHeader(day, today)
                    DayCard(day.entries, categoryById, accountById, tz, onOpenEntry, Modifier.padding(horizontal = 16.dp))
                }
            }
        }
    }
}

/** Marks the page holding today on a light chip; the card's gold is too pale on white. */
private val NowDot = Color(0xFFD4B868)

/**
 * The cloud backup's state at a glance: a cloud with a tick once everything is backed up.
 * Hidden until cloud backup is set up. Tapping it opens Settings.
 */
@Composable
private fun BackupBadge(backup: BackupManager, onClick: () -> Unit) {
    val c = LocalFinanceColors.current
    val status by backup.status.collectAsState()
    if (status == CloudStatus.Off) return
    val now = rememberNow()
    val words = BackupText.status(status, now, TimeZone.currentSystemDefault())
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClickLabel = "Backup settings", onClick = onClick)
            .semantics { contentDescription = words },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            cloudIcon(status),
            contentDescription = null,
            tint = if (status is CloudStatus.Failed) c.warn else if (status is CloudStatus.UpToDate) c.icon else c.text3,
            modifier = Modifier.size(22.dp),
        )
    }
}
