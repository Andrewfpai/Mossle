package com.personal.finance.ui.settings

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.personal.finance.data.CategoryEntity
import com.personal.finance.data.EntryType
import com.personal.finance.data.FinanceRepository
import com.personal.finance.theme.FinanceType
import com.personal.finance.theme.LocalFinanceColors
import com.personal.finance.ui.FieldBox
import com.personal.finance.ui.FinanceDialog
import com.personal.finance.ui.FinanceIcons
import com.personal.finance.ui.GroupCard
import com.personal.finance.ui.ListRow
import com.personal.finance.ui.Segmented
import com.personal.finance.ui.categoryIcon
import com.personal.finance.ui.CategoryDialog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Expense and income categories: rename, change icon, add, hide. */
@Composable
fun CategoriesScreen(repository: FinanceRepository, onBack: () -> Unit) {
    val c = LocalFinanceColors.current
    val all by repository.allCategories.collectAsState(emptyList())
    var kind by rememberSaveable { mutableStateOf(EntryType.EXPENSE) }
    // -1 = nothing open, 0 = new category, otherwise the id being edited.
    var editingId by rememberSaveable { mutableStateOf(-1L) }

    val ofKind = all.filter { it.kind == kind }
    val shown = ofKind.filterNot { it.archived } + ofKind.filter { it.archived }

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
            Text("Categories", style = FinanceType.header, color = c.text)
        }

        Segmented(
            options = listOf("Expense", "Income"),
            selected = if (kind == EntryType.EXPENSE) 0 else 1,
            onSelect = { kind = if (it == 0) EntryType.EXPENSE else EntryType.INCOME },
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 14.dp),
        )

        GroupCard(Modifier.padding(horizontal = 16.dp)) {
            shown.forEachIndexed { i, category ->
                ListRow(
                    icon = categoryIcon(category.iconKey),
                    title = category.name,
                    subtitle = if (category.archived) "Hidden" else null,
                    dimmed = category.archived,
                    onClick = { editingId = category.id },
                    showDivider = i > 0,
                )
            }
            ListRow(
                icon = FinanceIcons.Plus,
                title = "Add category",
                onClick = { editingId = 0L },
                showDivider = shown.isNotEmpty(),
            )
        }
        Text(
            "Hidden categories leave the Add screen but keep their past entries. The Consultant reads these names, so use your own words.",
            style = FinanceType.caption,
            color = c.text3,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp),
        )
    }

    when (editingId) {
        -1L -> Unit
        0L -> CategoryDialog(repository, category = null, kind = kind, siblings = ofKind, onDone = { editingId = -1L })
        else -> all.firstOrNull { it.id == editingId }?.let { category ->
            CategoryDialog(repository, category, category.kind, all.filter { it.kind == category.kind }, onDone = { editingId = -1L })
        }
    }
}
