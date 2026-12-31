package com.personal.finance.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.personal.finance.money.Currencies
import com.personal.finance.money.Currency
import com.personal.finance.theme.FinanceType
import com.personal.finance.theme.LocalFinanceColors

/** A row that shows a currency and opens the list to change it. */
@Composable
fun CurrencyField(label: String, currency: Currency, onClick: () -> Unit) {
    val c = LocalFinanceColors.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = FinanceType.label, color = c.text2)
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(c.background)
                .clickable(role = Role.Button, onClickLabel = "Change currency", onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(currency.code, style = FinanceType.bodyMedium, color = c.text)
            Spacer(Modifier.width(8.dp))
            Text(currency.name, style = FinanceType.body, color = c.text2, modifier = Modifier.weight(1f), maxLines = 1)
            androidx.compose.material3.Icon(FinanceIcons.ChevronRight, contentDescription = null, tint = c.text3)
        }
    }
}

/** Every currency Mossle can convert, with search. Picking one closes the list. */
@Composable
fun CurrencyDialog(title: String, selected: Currency, onPick: (Currency) -> Unit, onDismiss: () -> Unit, note: String? = null) {
    val c = LocalFinanceColors.current
    var query by remember { mutableStateOf("") }
    val q = query.trim()
    val shown = Currencies.all.filter {
        q.isEmpty() || it.code.contains(q, ignoreCase = true) || it.name.contains(q, ignoreCase = true)
    }
    FinanceDialog(
        title = title,
        onDismiss = onDismiss,
        primaryLabel = "Done",
        primaryEnabled = true,
        onPrimary = onDismiss,
        showCancel = false,
    ) {
        if (note != null) Text(note, style = FinanceType.caption, color = c.text3)
        SearchField(query, onValue = { query = it }, placeholder = "Search, e.g. rupiah or IDR")
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (shown.isEmpty()) Text("No currency matches", style = FinanceType.caption, color = c.text3)
            shown.forEach { currency ->
                val isSelected = currency.code == selected.code
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) c.iconTint else c.surface)
                        .clickable(role = Role.Button) { onPick(currency) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        currency.code,
                        style = FinanceType.bodyMedium.copy(fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium),
                        color = if (isSelected) c.icon else c.text,
                        modifier = Modifier.width(48.dp),
                    )
                    Text(currency.name, style = FinanceType.body, color = c.text2, modifier = Modifier.weight(1f), maxLines = 1)
                    Text(currency.symbol.trim(), style = FinanceType.body, color = c.text3)
                }
            }
        }
    }
}
