package com.personal.finance.ui.reports

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.personal.finance.data.CategoryEntity
import com.personal.finance.data.FinanceRepository
import com.personal.finance.domain.BudgetPeriod
import com.personal.finance.domain.CategoryLine
import com.personal.finance.domain.Report
import com.personal.finance.domain.Fx
import com.personal.finance.domain.Reports
import com.personal.finance.money.Currencies
import com.personal.finance.money.Money
import com.personal.finance.theme.FinanceType
import com.personal.finance.theme.LocalFinanceColors
import com.personal.finance.ui.FinanceIcons
import com.personal.finance.ui.GroupCard
import com.personal.finance.ui.IconChip
import com.personal.finance.ui.Segmented
import com.personal.finance.ui.categoryIcon
import com.personal.finance.ui.monthName
import com.personal.finance.ui.shortLabel
import kotlinx.coroutines.delay
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.todayIn

/** Gold for "now" on a light card. The design uses this deeper gold on white, the paler one on green. */
private val NowBar = Color(0xFFD4B868)

/** Reports, after design/Reports.html: the month (or year) total, a bar per day (or month), then categories. */
@Composable
fun ReportsScreen(repository: FinanceRepository) {
    val c = LocalFinanceColors.current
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
    val budget by repository.monthlyBudget.collectAsState(null)
    val entries by repository.allEntries.collectAsState(null)
    val fx by remember { repository.fx(tz) }.collectAsState(Fx.single(Currencies.main))
    val categories by repository.allCategories.collectAsState(emptyList())
    val categoryById = remember(categories) { categories.associateBy { it.id } }

    var yearView by rememberSaveable { mutableStateOf(false) }
    // How many months (or years) back from now. 0 is the current one.
    var monthsBack by rememberSaveable { mutableStateOf(0) }
    var yearsBack by rememberSaveable { mutableStateOf(0) }

    val current = remember(today, startDay) { BudgetPeriod.containing(today, startDay) }
    val period = remember(current, monthsBack, startDay) {
        var p = current
        repeat(monthsBack) { p = Reports.previousPeriod(p, startDay) }
        p
    }
    val currentYear = current.lastDay.year
    val year = currentYear - yearsBack

    // Every report is in the main currency, each entry at the rate of its own day.
    val list = remember(entries, fx) { fx.inMain(entries.orEmpty()) }
    val report = remember(list, yearView, period, year, budget, startDay, today) {
        if (yearView) Reports.year(list, year, startDay, budget, today, tz)
        else Reports.month(list, period, startDay, budget, tz)
    }
    val previousPeriod = remember(period, startDay) { Reports.previousPeriod(period, startDay) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 48.dp)) {
        item(key = "header") {
            Row(
                Modifier.fillMaxWidth().padding(start = 24.dp, end = 16.dp, top = 22.dp).height(52.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Reports", style = FinanceType.header, color = c.text)
                Spacer(Modifier.weight(1f))
                Segmented(listOf("Month", "Year"), if (yearView) 1 else 0, onSelect = { yearView = it == 1 })
            }
        }
        item(key = "nav") {
            val label = if (yearView) "$year" else periodLabel(period, startDay)
            PeriodSwitcher(
                label = label,
                canGoForward = if (yearView) yearsBack > 0 else monthsBack > 0,
                onBack = { if (yearView) yearsBack++ else monthsBack++ },
                onForward = { if (yearView) yearsBack-- else monthsBack-- },
            )
        }
        item(key = "card") {
            val title = if (yearView) "Spent in $year" else "Spent in ${period.lastDay.monthName()}"
            val compareShort = if (yearView) "${year - 1}" else previousPeriod.lastDay.monthName().take(3)
            val compareName = if (yearView) "${year - 1}" else previousPeriod.lastDay.monthName()
            val compareLine = when {
                report.previousSpent.fen == 0L -> "Nothing logged in $compareName"
                yearView && yearsBack == 0 -> "Same time in ${year - 1}: ${report.previousSpent.formatWhole()}"
                else -> "$compareShort was ${report.previousSpent.formatWhole()}"
            }
            TotalCard(
                title = title,
                report = report,
                compareShort = compareShort,
                compareLine = compareLine,
                today = today,
                yearView = yearView,
                onOpenMonth = { index ->
                    // Tapping a month in the year view opens that month.
                    val target = Reports.monthsOfYear(year, startDay)[index]
                    var back = 0
                    var p = current
                    while (p.start > target.start && back < 600) { p = Reports.previousPeriod(p, startDay); back++ }
                    if (p == target) { monthsBack = back; yearView = false }
                },
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp),
            )
        }
        item(key = "cat-title") {
            Row(
                Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 18.dp, bottom = 8.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                Text("By category", style = FinanceType.section, color = c.text)
                Spacer(Modifier.weight(1f))
                Text(
                    if (yearView) (if (yearsBack == 0) "vs same time ${year - 1}" else "vs ${year - 1}")
                    else "vs ${previousPeriod.lastDay.monthName()}",
                    style = FinanceType.label,
                    color = c.text2,
                )
            }
        }
        item(key = "cats") {
            if (entries != null && report.categories.isEmpty()) {
                Text(
                    if (yearView) "Nothing spent in $year." else "Nothing spent in this month.",
                    style = FinanceType.body,
                    color = c.text2,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
            } else if (report.categories.isNotEmpty()) {
                CategoryList(report, categoryById, showChange = report.previousSpent.fen > 0, Modifier.padding(horizontal = 16.dp))
            }
        }
    }
}

/** "December 2026", or "25 Nov – 24 Dec" when the budget month doesn't start on the 1st. */
internal fun periodLabel(period: BudgetPeriod, startDay: Int): String =
    if (startDay == 1) "${period.lastDay.monthName()} ${period.lastDay.year}"
    else "${dayMonth(period.start)} – ${dayMonth(period.lastDay)}"

private fun dayMonth(d: LocalDate) = "${d.dayOfMonth} ${d.monthName().take(3)}"

@Composable
internal fun PeriodSwitcher(label: String, canGoForward: Boolean, onBack: () -> Unit, onForward: () -> Unit) {
    val c = LocalFinanceColors.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundButton(FinanceIcons.ChevronLeft, "Earlier", enabled = true, onClick = onBack)
        Text(label, style = FinanceType.bodyMedium, color = c.text, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
        RoundButton(FinanceIcons.ChevronRight, "Later", enabled = canGoForward, onClick = onForward)
    }
}

@Composable
internal fun RoundButton(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    val c = LocalFinanceColors.current
    Box(
        Modifier
            .size(40.dp)
            .alpha(if (enabled) 1f else 0.35f)
            .clip(CircleShape)
            .background(c.surface)
            .border(1.dp, c.line, CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = c.text2, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun TotalCard(
    title: String,
    report: Report,
    compareShort: String,
    compareLine: String,
    today: LocalDate,
    yearView: Boolean,
    onOpenMonth: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalFinanceColors.current
    var picked by remember(report.start, yearView) { mutableStateOf<Int?>(null) }

    GroupCard(modifier) {
        Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 16.dp, bottom = 12.dp)) {
            Row(Modifier.padding(horizontal = 2.dp), verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = FinanceType.label, color = c.text2)
                    Text(
                        buildAnnotatedString {
                            val main = Currencies.main
                            if (main.decimals == 0) {
                                append("${main.symbol}${report.spent.roundedPart}")
                            } else {
                                append("${main.symbol}${report.spent.yuanPart}")
                                withStyle(SpanStyle(fontSize = 0.6.em, color = c.text2)) { append(".${report.spent.fenPart}") }
                            }
                        },
                        style = FinanceType.figure.copy(fontSize = 32.sp, lineHeight = 37.sp, fontWeight = FontWeight.Normal),
                        color = c.text,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    val change = report.change
                    if (change != null) {
                        val up = change >= 10
                        Text(
                            "${signed(change)} vs $compareShort",
                            style = FinanceType.labelStrong,
                            color = if (up) c.warn else c.text2,
                        )
                    }
                    Text(compareLine, style = FinanceType.caption, color = c.text3)
                }
            }

            BarChart(
                report = report,
                today = today,
                picked = picked,
                onTap = { i -> if (yearView) onOpenMonth(i) else picked = if (picked == i) null else i },
                modifier = Modifier.padding(top = 14.dp),
            )
            AxisLabels(report, yearView, today, Modifier.padding(top = 6.dp))

            val p = picked
            val line = when {
                p != null && !yearView -> {
                    val bar = report.bars[p]
                    "${bar.start.shortLabel()}: ${bar.spent.format()}"
                }
                yearView -> "Tap a month to open it"
                else -> null
            }
            if (line != null) {
                Text(line, style = FinanceType.caption, color = c.text2, modifier = Modifier.padding(top = 8.dp, start = 2.dp))
            }
        }
    }
}

/** "+11%", "−9%", "±0%". */
private fun signed(percent: Int): String = when {
    percent > 0 -> "+$percent%"
    percent < 0 -> "−${-percent}%"
    else -> "±0%"
}

@Composable
private fun BarChart(report: Report, today: LocalDate, picked: Int?, onTap: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = LocalFinanceColors.current
    val bars = report.bars
    val pace = report.pacePerBar
    val max = maxOf(bars.maxOfOrNull { it.spent.fen } ?: 0L, pace?.fen ?: 0L).coerceAtLeast(1L) * 1.08f
    val chartHeight = 104.dp

    Box(modifier.fillMaxWidth().height(chartHeight)) {
        Canvas(
            Modifier
                .fillMaxSize()
                .pointerInput(bars.size) {
                    detectTapGestures { pos ->
                        val i = (pos.x / size.width * bars.size).toInt().coerceIn(0, bars.size - 1)
                        onTap(i)
                    }
                },
        ) {
            val gap = if (bars.size > 20) 3.dp.toPx() else 6.dp.toPx()
            val w = (size.width - gap * (bars.size - 1)) / bars.size
            bars.forEachIndexed { i, bar ->
                val isNow = today in bar
                val isFuture = bar.start > today
                val x = i * (w + gap)
                val stub = 3.dp.toPx()
                val (h, color) = when {
                    isFuture -> stub to c.line
                    bar.spent.fen == 0L -> stub to (if (isNow) NowBar else c.line)
                    else -> maxOf(stub, size.height * bar.spent.fen / max) to (if (isNow) NowBar else c.icon)
                }
                val faded = picked != null && picked != i
                val path = Path().apply {
                    addRoundRect(
                        RoundRect(
                            left = x, top = size.height - h, right = x + w, bottom = size.height,
                            topLeftCornerRadius = CornerRadius(3.dp.toPx()),
                            topRightCornerRadius = CornerRadius(3.dp.toPx()),
                            bottomRightCornerRadius = CornerRadius(1.dp.toPx()),
                            bottomLeftCornerRadius = CornerRadius(1.dp.toPx()),
                        ),
                    )
                }
                drawPath(path, color.copy(alpha = if (faded) color.alpha * 0.45f else color.alpha))
            }
            if (pace != null && pace.fen > 0) {
                val y = size.height - size.height * pace.fen / max
                drawLine(
                    color = c.text3.copy(alpha = 0.7f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
                )
            }
        }
        if (pace != null && pace.fen > 0) {
            val fromBottom = chartHeight * (pace.fen / max) + 4.dp
            Text(
                if (report.bars.size > 12) "${pace.formatWhole()}/day pace" else "${pace.formatWhole()}/month budget",
                style = FinanceType.tabLabel.copy(fontWeight = FontWeight.SemiBold),
                color = c.text2,
                modifier = Modifier
                    // Month view: right, over the days still to come. Year view: left, clear of the current month.
                    .align(if (report.bars.size > 12) Alignment.BottomEnd else Alignment.BottomStart)
                    .padding(bottom = fromBottom.coerceAtMost(chartHeight - 16.dp))
                    .clip(RoundedCornerShape(6.dp))
                    .background(c.surface)
                    .padding(horizontal = 6.dp, vertical = 1.dp),
            )
        }
    }
}

@Composable
private fun AxisLabels(report: Report, yearView: Boolean, today: LocalDate, modifier: Modifier = Modifier) {
    val c = LocalFinanceColors.current
    val style = FinanceType.tabLabel.copy(fontWeight = FontWeight.Normal)
    if (yearView) {
        // One letter under each month, as wide as its bar.
        Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            report.bars.forEach { bar ->
                val now = today in bar
                Text(
                    bar.endExclusive.minus(1, DateTimeUnit.DAY).monthName().take(1),
                    style = style.copy(fontWeight = if (now) FontWeight.SemiBold else FontWeight.Normal),
                    color = if (now) c.text else c.text3,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    } else {
        // Day numbers at the first day, then every 7 days, and the last day (design: 1, 8, 15, 22, 31).
        val bars = report.bars
        val marks = (listOf(0, 7, 14, 21).filter { it < bars.size - 2 } + (bars.size - 1)).distinct()
        Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            marks.forEach { i -> Text("${bars[i].start.dayOfMonth}", style = style, color = c.text3) }
        }
    }
}

@Composable
private fun CategoryList(report: Report, categoryById: Map<Long, CategoryEntity>, showChange: Boolean, modifier: Modifier = Modifier) {
    // Subcategories count under their main category; the split shows under its bar.
    val lines = remember(report, categoryById) { Reports.byMainCategory(report.categories, categoryById) }
    val top = lines.firstOrNull()?.spent?.fen?.takeIf { it > 0 } ?: 1L
    GroupCard(modifier) {
        lines.forEachIndexed { i, line ->
            CategoryRow(line, categoryById, report.spent, top, showChange, showDivider = i > 0)
        }
    }
}

@Composable
private fun CategoryRow(line: CategoryLine, categoryById: Map<Long, CategoryEntity>, total: Money, top: Long, showChange: Boolean, showDivider: Boolean) {
    val c = LocalFinanceColors.current
    val category = categoryById[line.categoryId]
    val share = Reports.sharePercent(line.spent, total)
    val change = Reports.changePercent(line.spent, line.previous)
    Row(
        Modifier
            .fillMaxWidth()
            .drawBehind {
                if (showDivider) drawLine(c.line, Offset(60.dp.toPx(), 0f), Offset(size.width - 14.dp.toPx(), 0f), 1.dp.toPx())
            }
            .padding(start = 12.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconChip(categoryIcon(category?.iconKey.orEmpty()))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                buildAnnotatedString {
                    append(category?.name ?: "Other")
                    withStyle(SpanStyle(fontWeight = FontWeight.Normal, fontSize = 12.5.sp, color = c.text3)) { append("  $share%") }
                },
                style = FinanceType.bodyMedium,
                color = c.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(c.iconTint)) {
                Box(
                    Modifier
                        .fillMaxWidth((line.spent.fen.toFloat() / top).coerceIn(0.02f, 1f))
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(c.icon),
                )
            }
            if (line.subs.isNotEmpty()) {
                Text(
                    line.subs.joinToString("  ·  ") { sub ->
                        val name = if (sub.categoryId == line.categoryId) "Other" else categoryById[sub.categoryId]?.name ?: "Other"
                        "$name ${sub.spent.formatWhole()}"
                    },
                    style = FinanceType.small.copy(fontWeight = FontWeight.Normal),
                    color = c.text3,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        // Fixed width, so every category's bar track is the same length.
        Column(Modifier.widthIn(min = 64.dp), horizontalAlignment = Alignment.End) {
            Text(line.spent.formatWhole(), style = FinanceType.figure, color = c.text)
            when {
                !showChange -> Unit
                change == null -> Text("new", style = FinanceType.small.copy(fontWeight = FontWeight.Normal), color = c.text3)
                change >= 10 -> Text(signed(change), style = FinanceType.small.copy(fontWeight = FontWeight.SemiBold), color = c.warn)
                else -> Text(signed(change), style = FinanceType.small.copy(fontWeight = FontWeight.Normal), color = c.text3)
            }
        }
    }
}
