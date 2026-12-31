package com.personal.finance.ui.settings

import com.personal.finance.money.Currencies
import kotlinx.coroutines.flow.map

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.personal.finance.data.EntryType
import com.personal.finance.data.FinanceRepository
import com.personal.finance.data.RepeatingEntity
import com.personal.finance.domain.RepeatSchedule
import com.personal.finance.theme.FinanceType
import com.personal.finance.theme.LocalFinanceColors
import com.personal.finance.ui.FinanceDialog
import com.personal.finance.ui.FinanceIcons
import com.personal.finance.ui.GroupCard
import com.personal.finance.ui.ListRow
import com.personal.finance.ui.RowValue
import com.personal.finance.ui.categoryIcon
import com.personal.finance.ui.pickerLabel
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn

/** Settings › Repeating: the entries the app logs by itself, and a way to stop each one. */
@Composable
internal fun RepeatingScreen(repository: FinanceRepository, onBack: () -> Unit) {
    val c = LocalFinanceColors.current
    val scope = rememberCoroutineScope()
    val rules by repository.repeating.collectAsState(null)
    val categories by repository.allCategories.collectAsState(emptyList())
    val accountCurrency by remember { repository.allAccounts.map { all -> all.associate { it.id to Currencies.of(it.currency) } } }.collectAsState(emptyMap())
    val today = remember { Clock.System.todayIn(TimeZone.currentSystemDefault()) }
    var stopping by remember { mutableStateOf<RepeatingEntity?>(null) }
    val byId = categories.associateBy { it.id }

    fun name(rule: RepeatingEntity): String = rule.note.ifBlank {
        if (rule.type == EntryType.TRANSFER) "Transfer" else byId[rule.categoryId]?.name ?: "Entry"
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 40.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp).height(52.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(c.surface)
                    .border(1.dp, c.line, CircleShape)
                    .clickable(role = Role.Button, onClickLabel = "Back", onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(FinanceIcons.ChevronLeft, contentDescription = "Back", tint = c.text, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Text("Repeating", style = FinanceType.header, color = c.text)
        }

        val list = rules ?: return@Column
        if (list.isEmpty()) {
            Text(
                "Nothing repeats yet. When you add an entry, set \"Doesn't repeat\" to every day, week, month or year, " +
                    "and Mossle will log it on its day by itself.",
                style = FinanceType.body,
                color = c.text2,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp),
            )
        } else {
            GroupCard(Modifier.padding(horizontal = 16.dp).padding(top = 12.dp)) {
                list.forEachIndexed { i, rule ->
                    val icon = if (rule.type == EntryType.TRANSFER) FinanceIcons.Transfer
                    else byId[rule.categoryId]?.let { categoryIcon(it.iconKey) } ?: FinanceIcons.Repeat
                    ListRow(
                        icon = icon,
                        title = name(rule),
                        subtitle = "${RepeatSchedule.label(rule.repeat)} · next ${LocalDate.parse(rule.nextDate).pickerLabel(today)}",
                        onClick = { stopping = rule },
                        showDivider = i > 0,
                    ) {
                        RowValue((if (rule.type == EntryType.INCOME) "+" else "") + rule.amount.format(accountCurrency[rule.accountId] ?: Currencies.main))
                    }
                }
            }
            Text(
                "Each one is logged on its day as an ordinary entry, which you can change or delete like any other. Tap one to stop it.",
                style = FinanceType.caption,
                color = c.text3,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp),
            )
        }
    }

    stopping?.let { rule ->
        FinanceDialog(
            title = "Stop repeating?",
            onDismiss = { stopping = null },
            primaryLabel = "Stop",
            primaryEnabled = true,
            onPrimary = {
                scope.launch { repository.stopRepeating(rule.id) }
                stopping = null
            },
        ) {
            Text(
                "${name(rule)}, ${rule.amount.format(accountCurrency[rule.accountId] ?: Currencies.main)} ${RepeatSchedule.label(rule.repeat).lowercase()}, won't be logged any more. " +
                    "The entries it already made stay.",
                style = FinanceType.body,
                color = c.text2,
            )
        }
    }
}
