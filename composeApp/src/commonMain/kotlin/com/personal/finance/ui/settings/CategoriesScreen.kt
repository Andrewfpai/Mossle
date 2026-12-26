package com.personal.finance.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.finance.data.CategoryEntity
import com.personal.finance.data.CategoryTemplate
import com.personal.finance.data.CategoryUse
import com.personal.finance.data.Defaults
import com.personal.finance.data.EntryType
import com.personal.finance.data.FinanceRepository
import com.personal.finance.theme.FinanceType
import com.personal.finance.theme.LocalFinanceColors
import com.personal.finance.ui.CategoryDialog
import com.personal.finance.ui.FinanceDialog
import com.personal.finance.ui.FinanceIcons
import com.personal.finance.ui.GroupCard
import com.personal.finance.ui.IconChip
import com.personal.finance.ui.ListRow
import com.personal.finance.ui.PlatformBackHandler
import com.personal.finance.ui.Segmented
import com.personal.finance.ui.categoryIcon
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private sealed interface CategoryAction {
    /** Ready-made main categories, or subcategory ideas when [parentId] is set. */
    data class Templates(val parentId: Long?) : CategoryAction
    data class New(val parentId: Long?) : CategoryAction
    data class Edit(val id: Long) : CategoryAction
    data class Delete(val id: Long) : CategoryAction
}

/**
 * Expense and income categories. The first page lists main categories (Food, Transport…); tapping one
 * opens its subcategories (Taxi, Metro…). Both levels can be added from ready-made ones, renamed and
 * deleted, the starting ones too. Deleting one that entries use asks where they go first.
 */
@Composable
fun CategoriesScreen(repository: FinanceRepository, onBack: () -> Unit, startKind: EntryType = EntryType.EXPENSE) {
    val c = LocalFinanceColors.current
    val all by repository.allCategories.collectAsState(emptyList())
    var kind by rememberSaveable { mutableStateOf(if (startKind == EntryType.INCOME) EntryType.INCOME else EntryType.EXPENSE) }
    var openId by rememberSaveable { mutableStateOf<Long?>(null) }
    var action by remember { mutableStateOf<CategoryAction?>(null) }

    val ofKind = all.filter { it.kind == kind }
    val mains = ofKind.filter { it.isMain }
    val subsOf = ofKind.filter { !it.isMain }.groupBy { it.parentId }
    val open = openId?.let { id -> all.firstOrNull { it.id == id && it.isMain } }

    // Back from a main category's page returns to the list (a deleted one closes its page too).
    LaunchedEffect(open, all) { if (openId != null && open == null && all.isNotEmpty()) openId = null }
    PlatformBackHandler(enabled = open != null) { openId = null }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 40.dp)) {
        Header(title = open?.name ?: "Categories", onBack = { if (open != null) openId = null else onBack() })

        if (open == null) {
            Segmented(
                options = listOf("Expense", "Income"),
                selected = if (kind == EntryType.EXPENSE) 0 else 1,
                onSelect = { kind = if (it == 0) EntryType.EXPENSE else EntryType.INCOME },
                modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 14.dp),
            )
            GroupCard(Modifier.padding(horizontal = 16.dp)) {
                ListRow(
                    icon = FinanceIcons.Plus,
                    title = "Add categories",
                    subtitle = "Pick from ready-made ones, or make your own",
                    onClick = { action = CategoryAction.Templates(parentId = null) },
                    showDivider = false,
                )
                (mains.filterNot { it.archived } + mains.filter { it.archived }).forEach { main ->
                    val subs = subsOf[main.id].orEmpty()
                    ListRow(
                        icon = categoryIcon(main.iconKey),
                        title = main.name,
                        subtitle = when {
                            main.archived -> "Hidden"
                            subs.isNotEmpty() -> subs.joinToString(", ") { it.name }
                            else -> null
                        },
                        dimmed = main.archived,
                        onClick = { openId = main.id },
                        showDivider = true,
                        trailing = {
                            Icon(FinanceIcons.ChevronRight, contentDescription = null, tint = c.text3, modifier = Modifier.size(18.dp))
                        },
                    )
                }
            }
            Caption("Tap a category to add subcategories inside it, rename it or delete it. The Consultant reads these names, so use your own words.")
        } else {
            val subs = subsOf[open.id].orEmpty()
            GroupCard(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
                ListRow(
                    icon = categoryIcon(open.iconKey),
                    title = open.name,
                    subtitle = if (open.archived) "Hidden" else "Change the name or icon, hide or delete",
                    dimmed = open.archived,
                    onClick = { action = CategoryAction.Edit(open.id) },
                    showDivider = false,
                )
            }
            Text(
                "Subcategories",
                style = FinanceType.section,
                color = c.text,
                modifier = Modifier.padding(start = 24.dp, top = 22.dp, bottom = 10.dp),
            )
            GroupCard(Modifier.padding(horizontal = 16.dp)) {
                ListRow(
                    icon = FinanceIcons.Plus,
                    title = "Add subcategories",
                    subtitle = "Pick from ideas, or make your own",
                    onClick = { action = CategoryAction.Templates(parentId = open.id) },
                    showDivider = false,
                )
                (subs.filterNot { it.archived } + subs.filter { it.archived }).forEach { sub ->
                    ListRow(
                        icon = categoryIcon(sub.iconKey),
                        title = sub.name,
                        subtitle = if (sub.archived) "Hidden" else null,
                        dimmed = sub.archived,
                        onClick = { action = CategoryAction.Edit(sub.id) },
                        showDivider = true,
                    )
                }
            }
            Caption(
                "On the Add screen, tap ${open.name}, then a subcategory for more detail, or just save it as ${open.name}. " +
                    "Reports count subcategories under ${open.name}.",
            )
        }
    }

    when (val a = action) {
        null -> Unit
        is CategoryAction.Templates -> {
            val parent = a.parentId?.let { id -> all.firstOrNull { it.id == id } }
            val existing = if (parent == null) mains else subsOf[parent.id].orEmpty()
            TemplatesDialog(
                title = when {
                    parent != null -> "Add to ${parent.name}"
                    kind == EntryType.INCOME -> "Add income categories"
                    else -> "Add expense categories"
                },
                sections = if (parent == null) listOf(null to Defaults.templates(kind))
                else Defaults.subTemplates(parent).map { it.name to it.subs },
                existing = existing,
                onAdd = { template -> repository.addCategoryTemplate(template, kind, parent?.id) },
                onOwn = { action = CategoryAction.New(parent?.id) },
                onDone = { action = null },
            )
        }
        is CategoryAction.New -> CategoryDialog(
            repository,
            category = null,
            kind = kind,
            siblings = ofKind,
            onDone = { action = null },
            parentId = a.parentId,
        )
        is CategoryAction.Edit -> all.firstOrNull { it.id == a.id }?.let { category ->
            val sameKind = all.filter { it.kind == category.kind }
            val hasSubs = sameKind.any { it.parentId == category.id }
            CategoryDialog(
                repository = repository,
                category = category,
                kind = category.kind,
                siblings = sameKind,
                onDone = { action = null },
                onDelete = { action = CategoryAction.Delete(category.id) },
                // A main category with subcategories of its own can't go inside another one.
                parents = if (hasSubs) emptyList() else sameKind.filter { it.isMain && !it.archived },
            )
        }
        is CategoryAction.Delete -> all.firstOrNull { it.id == a.id }?.let { category ->
            val sameKind = all.filter { it.kind == category.kind && !it.archived }
            // Where its entries can go: a subcategory's main one or its siblings; another main category.
            val targets = if (category.isMain) sameKind.filter { it.isMain && it.id != category.id }
            else sameKind.filter { (it.id == category.parentId || it.parentId == category.parentId) && it.id != category.id }
            DeleteCategoryDialog(
                repository = repository,
                category = category,
                others = targets,
                preferred = category.parentId ?: targets.firstOrNull { it.iconKey == "other" }?.id,
                onDone = { action = null },
            )
        }
    }
}

@Composable
private fun Header(title: String, onBack: () -> Unit) {
    val c = LocalFinanceColors.current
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
        Text(title, style = FinanceType.header, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Caption(text: String) {
    Text(
        text,
        style = FinanceType.caption,
        color = LocalFinanceColors.current.text3,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp),
    )
}

/**
 * Ready-made categories: one tap adds one, so nothing needs typing. Ones already there show as added.
 * [sections] are an optional heading and its templates.
 */
@Composable
private fun TemplatesDialog(
    title: String,
    sections: List<Pair<String?, List<CategoryTemplate>>>,
    existing: List<CategoryEntity>,
    onAdd: suspend (CategoryTemplate) -> Unit,
    onOwn: () -> Unit,
    onDone: () -> Unit,
) {
    val c = LocalFinanceColors.current
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf<String?>(null) }
    val have = existing.map { it.name.trim().lowercase() }.toSet()

    FinanceDialog(
        title = title,
        onDismiss = onDone,
        primaryLabel = "Done",
        primaryEnabled = true,
        showCancel = false,
        error = error,
        secondaryLabel = "Make your own",
        secondaryWarns = false,
        onSecondary = onOwn,
        onPrimary = onDone,
    ) {
        Text("Tap to add. You can rename them or change the icon later.", style = FinanceType.caption, color = c.text3)
        sections.forEach { (heading, templates) ->
            if (heading != null) Text(heading, style = FinanceType.label, color = c.text2, modifier = Modifier.padding(top = 4.dp))
            templates.chunked(4).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { template ->
                        val added = template.name.lowercase() in have
                        Column(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = !added, role = Role.Button, onClickLabel = "Add ${template.name}") {
                                    error = null
                                    scope.launch {
                                        try {
                                            onAdd(template)
                                        } catch (e: CancellationException) {
                                            throw e
                                        } catch (e: Exception) {
                                            error = e.message ?: "Couldn't add ${template.name}"
                                        }
                                    }
                                }
                                .semantics { selected = added }
                                .padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            IconChip(categoryIcon(template.iconKey), size = 44, corner = 13, iconSize = 22, selected = added)
                            Text(
                                template.name,
                                style = FinanceType.small,
                                color = if (added) c.text else c.text2,
                                maxLines = 2,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/**
 * Deleting a category. Unused: a plain confirm. Used: a warning with how many entries use it, where
 * they will move, and the choice to hide it instead so they stay as they are. A main category takes
 * its subcategories with it.
 */
@Composable
private fun DeleteCategoryDialog(
    repository: FinanceRepository,
    category: CategoryEntity,
    others: List<CategoryEntity>,
    preferred: Long?,
    onDone: () -> Unit,
) {
    val c = LocalFinanceColors.current
    val scope = rememberCoroutineScope()
    var use by remember { mutableStateOf<CategoryUse?>(null) }
    var moveTo by remember { mutableStateOf(preferred?.takeIf { id -> others.any { it.id == id } } ?: others.firstOrNull()?.id) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(category.id) { use = repository.categoryUse(category.id) }

    fun run(action: suspend () -> Unit) {
        busy = true
        error = null
        scope.launch {
            try {
                action()
                onDone()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                busy = false
                error = e.message ?: "Couldn't delete"
            }
        }
    }

    val u = use ?: return
    val kindWord = category.kind.name.lowercase()
    val subsNote = when (u.subcategories) {
        0 -> ""
        1 -> " Its subcategory goes too."
        else -> " Its ${u.subcategories} subcategories go too."
    }
    when {
        others.isEmpty() -> FinanceDialog(
            title = "Can't delete ${category.name}",
            onDismiss = onDone,
            primaryLabel = "OK",
            primaryEnabled = true,
            showCancel = false,
            onPrimary = onDone,
        ) {
            Text("It's your only $kindWord category. Add another one first.", style = FinanceType.body, color = c.text2)
        }
        !u.inUse -> FinanceDialog(
            title = "Delete ${category.name}?",
            onDismiss = onDone,
            primaryLabel = if (busy) "Deleting…" else "Delete",
            destructive = true,
            primaryEnabled = !busy,
            error = error,
            onPrimary = { run { repository.deleteCategory(category.id, moveTo = null) } },
        ) {
            Text("No entries use it, so nothing else changes.$subsNote", style = FinanceType.body, color = c.text2)
        }
        else -> FinanceDialog(
            title = "${category.name} is in use",
            onDismiss = onDone,
            primaryLabel = if (busy) "Deleting…" else "Move and delete",
            destructive = true,
            primaryEnabled = !busy && moveTo != null,
            error = error,
            secondaryLabel = "Hide instead",
            secondaryWarns = false,
            onSecondary = { run { repository.setCategoryHidden(category.id, true) } },
            onPrimary = { run { repository.deleteCategory(category.id, moveTo) } },
        ) {
            val count = u.entries + u.repeating
            val parts = buildList {
                if (u.entries > 0) add(if (u.entries == 1) "1 entry" else "${u.entries} entries")
                if (u.repeating > 0) add(if (u.repeating == 1) "1 repeating entry" else "${u.repeating} repeating entries")
            }
            val them = if (count == 1) "it" else "them"
            Text(
                "${parts.joinToString(" and ")} ${if (count == 1) "uses" else "use"} ${category.name}. " +
                    "Deleting it moves $them to the category you pick below, and your reports will count $them there.$subsNote " +
                    "This can't be undone.",
                style = FinanceType.body,
                color = c.text2,
            )
            Text("Move to", style = FinanceType.label, color = c.text2)
            others.chunked(4).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { other ->
                        val on = other.id == moveTo
                        Column(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(role = Role.RadioButton) { moveTo = other.id }
                                .semantics { selected = on }
                                .padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            IconChip(categoryIcon(other.iconKey), size = 40, corner = 12, iconSize = 20, selected = on)
                            Text(other.name, style = FinanceType.small, color = if (on) c.text else c.text2, maxLines = 1)
                        }
                    }
                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            Text(
                "Or hide it: it leaves the Add screen and its entries stay as they are.",
                style = FinanceType.caption,
                color = c.text3,
            )
        }
    }
}
