package com.personal.finance.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.personal.finance.data.AccountEntity
import com.personal.finance.data.CategoryEntity
import com.personal.finance.data.EntryEntity
import com.personal.finance.data.EntryType
import com.personal.finance.domain.DayGroup
import com.personal.finance.domain.localDateTime
import com.personal.finance.money.Currencies
import com.personal.finance.theme.FinanceType
import com.personal.finance.theme.LocalFinanceColors
import com.personal.finance.ui.AmountText
import com.personal.finance.ui.FinanceIcons
import com.personal.finance.ui.categoryIcon
import com.personal.finance.ui.hhmm
import com.personal.finance.ui.relativeName
import com.personal.finance.ui.shortLabel
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

// Day headers and entry cards, shared by Home and History. Tapping an entry opens it to change or delete.

@Composable
internal fun DayHeader(day: DayGroup, today: LocalDate) {
    val c = LocalFinanceColors.current
    Row(
        Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        val relative = day.date.relativeName(today)
        Text(
            buildAnnotatedString {
                if (relative != null) {
                    append(relative)
                    withStyle(SpanStyle(fontWeight = FontWeight.Normal, color = c.text3)) { append("   ${day.date.shortLabel()}") }
                } else {
                    append(day.date.shortLabel())
                }
            },
            style = FinanceType.labelStrong,
            color = c.text,
        )
        Spacer(Modifier.weight(1f))
        if (day.spent.fen > 0) {
            AmountText(day.spent, FinanceType.figure.copy(fontWeight = FontWeight.Normal, fontSize = FinanceType.body.fontSize), c.text2)
        }
    }
}

@Composable
internal fun DayCard(
    entries: List<EntryEntity>,
    categoryById: Map<Long, CategoryEntity>,
    accountById: Map<Long, AccountEntity>,
    tz: TimeZone,
    onOpen: (Long) -> Unit,
    modifier: Modifier = Modifier,
    /** Shows the date instead of the time, for lists that mix days (search results). */
    showDate: Boolean = false,
) {
    val c = LocalFinanceColors.current
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier
            .fillMaxWidth()
            // 1px line under the card, like the design's box-shadow: 0 1px 0 var(--rule)
            .drawBehind { drawRoundRect(c.line, topLeft = Offset(0f, 1.dp.toPx()), size = size, cornerRadius = CornerRadius(20.dp.toPx())) }
            .clip(shape)
            .background(c.surface),
    ) {
        entries.forEachIndexed { i, entry ->
            EntryRow(entry, categoryById, accountById, tz, showDivider = i > 0, showDate = showDate, onOpen = { onOpen(entry.id) })
        }
    }
}

@Composable
private fun EntryRow(
    entry: EntryEntity,
    categoryById: Map<Long, CategoryEntity>,
    accountById: Map<Long, AccountEntity>,
    tz: TimeZone,
    showDivider: Boolean,
    showDate: Boolean,
    onOpen: () -> Unit,
) {
    val c = LocalFinanceColors.current
    val category = entry.categoryId?.let(categoryById::get)
    val account = accountById[entry.accountId]?.name ?: "?"
    val currency = Currencies.of(accountById[entry.accountId]?.currency)
    val at = entry.localDateTime(tz)
    val time = if (showDate) at.date.shortLabel() else at.time.hhmm()
    val isTransfer = entry.type == EntryType.TRANSFER

    val icon = if (isTransfer) FinanceIcons.Transfer else categoryIcon(category?.iconKey.orEmpty())
    val title = entry.note.ifBlank { if (isTransfer) "Transfer" else category?.name ?: "Entry" }
    val subtitle = if (isTransfer) {
        "$account → ${entry.toAccountId?.let(accountById::get)?.name ?: "?"} · $time"
    } else {
        "${category?.name ?: "—"} · $account · $time"
    }

    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = "Change or delete", onClick = onOpen)
            .drawBehind {
                if (showDivider) drawLine(c.line, Offset(64.dp.toPx(), 0f), Offset(size.width - 16.dp.toPx(), 0f), 1.dp.toPx())
            }
            .padding(start = 12.dp, end = 16.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(c.iconTint),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = c.icon, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(title, style = FinanceType.bodyMedium, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = FinanceType.caption, color = c.text3, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(12.dp))
        when (entry.type) {
            EntryType.EXPENSE -> AmountText(entry.amount, FinanceType.figure, c.text, currency = currency)
            EntryType.INCOME -> AmountText(entry.amount, FinanceType.figure, c.icon, prefix = "+", currency = currency)
            EntryType.TRANSFER -> AmountText(entry.amount, FinanceType.figure, c.text2, currency = currency)
        }
    }
}

