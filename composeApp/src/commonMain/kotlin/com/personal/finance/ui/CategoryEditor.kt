package com.personal.finance.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.personal.finance.data.CategoryEntity
import com.personal.finance.data.EntryType
import com.personal.finance.data.FinanceRepository
import com.personal.finance.theme.FinanceType
import com.personal.finance.theme.LocalFinanceColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * New or edit category: a name, an icon from the full set and, when [parents] is given, which main
 * category it sits inside (none makes it a main category). [siblings] is every category of this kind,
 * to catch a repeated name at the same level. [onSaved] gets the category's id.
 */
@Composable
fun CategoryDialog(
    repository: FinanceRepository,
    category: CategoryEntity?,
    kind: EntryType,
    siblings: List<CategoryEntity>,
    onDone: () -> Unit,
    onSaved: (Long) -> Unit = {},
    /** Shown as "Delete" for an existing category; the caller warns first if entries use it. */
    onDelete: (() -> Unit)? = null,
    parentId: Long? = category?.parentId,
    /** Main categories it can be put inside. Empty hides the choice (e.g. it has its own subcategories). */
    parents: List<CategoryEntity> = emptyList(),
) {
    val scope = rememberCoroutineScope()
    var parent by rememberSaveable { mutableStateOf(parentId) }
    var name by rememberSaveable { mutableStateOf(category?.name.orEmpty()) }
    var iconKey by rememberSaveable { mutableStateOf(category?.iconKey ?: "other") }
    // Until an icon is tapped, a new category's icon follows its name ("Coffee" picks the cup).
    var iconPicked by rememberSaveable { mutableStateOf(category != null) }
    var error by remember { mutableStateOf<String?>(null) }

    val duplicate = siblings.any { it.id != category?.id && it.parentId == parent && it.name.trim().equals(name.trim(), ignoreCase = true) }
    val problem = when {
        name.isBlank() -> "Give the category a name"
        duplicate -> "You already have ${name.trim()}"
        else -> null
    }

    fun run(action: suspend () -> Unit) {
        scope.launch {
            try {
                action()
                onDone()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "Couldn't save"
            }
        }
    }

    val kindWord = if (kind == EntryType.INCOME) "income" else "expense"
    FinanceDialog(
        title = when {
            category != null -> "Edit category"
            parent != null -> "New subcategory"
            else -> "New $kindWord category"
        },
        onDismiss = onDone,
        primaryLabel = "Save",
        primaryEnabled = problem == null,
        error = error ?: problem?.takeIf { name.isNotEmpty() },
        secondaryLabel = when {
            category == null -> null
            category.archived -> "Show"
            onDelete != null -> "Delete"
            else -> "Hide"
        },
        onSecondary = {
            when {
                category == null -> Unit
                !category.archived && onDelete != null -> onDelete()
                else -> run { repository.setCategoryHidden(category.id, !category.archived) }
            }
        },
        onPrimary = { run { onSaved(repository.saveCategory(category?.id, name, iconKey, kind, parent)) } },
    ) {
        FieldBox(
            label = "Name",
            value = name,
            onValue = {
                name = it.take(20)
                if (!iconPicked) iconKey = suggestIcon(name) ?: "other"
            },
            placeholder = if (kind == EntryType.INCOME) "e.g. Scholarship" else "e.g. Coffee",
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        )
        val choices = parents.filter { it.id != category?.id && it.isMain }
        if (choices.isNotEmpty()) ParentPicker(choices, parent, onSelect = { parent = it })
        CategoryIconPicker(selected = iconKey, onSelect = { iconKey = it; iconPicked = true })
    }
}

/** "Inside": none (a main category) or one of the main categories, as a scrolling row of chips. */
@Composable
private fun ParentPicker(mains: List<CategoryEntity>, selected: Long?, onSelect: (Long?) -> Unit) {
    val c = LocalFinanceColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Inside", style = FinanceType.label, color = c.text2)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (listOf<CategoryEntity?>(null) + mains).forEach { main ->
                val on = main?.id == selected
                Text(
                    main?.name ?: "Nothing (main)",
                    style = FinanceType.label,
                    color = if (on) c.onFab else c.text,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (on) c.fab else c.surface)
                        .border(1.dp, if (on) c.fab else c.line, CircleShape)
                        .clickable(role = Role.RadioButton) { onSelect(main?.id) }
                        .semantics { this.selected = on }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                )
            }
        }
    }
}

/** The whole icon set, a few rows per group, six icons a row. */
@Composable
fun CategoryIconPicker(selected: String, onSelect: (String) -> Unit) {
    val c = LocalFinanceColors.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        categoryIconGroups.forEach { group ->
            Text(group.title, style = FinanceType.label, color = c.text2, modifier = Modifier.padding(top = 6.dp))
            group.icons.chunked(6).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { def ->
                        val on = def.key == selected
                        Box(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(13.dp))
                                .clickable(role = Role.RadioButton) { onSelect(def.key) }
                                .semantics { contentDescription = def.label; this.selected = on },
                            contentAlignment = Alignment.Center,
                        ) {
                            IconChip(def.icon, size = 44, corner = 13, iconSize = 22, selected = on)
                        }
                    }
                    repeat(6 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** The icon whose name matches a word of the category name, if any. */
private fun suggestIcon(name: String): String? {
    val words = name.lowercase().split(' ', '-', '/', '&').filter { it.length >= 3 }
    if (words.isEmpty()) return null
    val all = categoryIconGroups.flatMap { it.icons }
    return all.firstOrNull { def -> words.any { w -> def.label.lowercase().startsWith(w) || def.key.startsWith(w) || w.startsWith(def.key) } }?.key
}
