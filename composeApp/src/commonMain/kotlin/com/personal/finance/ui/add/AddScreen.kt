package com.personal.finance.ui.add

import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.PaddingValues
import kotlinx.coroutines.flow.flowOf
import com.personal.finance.domain.EntrySuggestions
import com.personal.finance.domain.Suggestion
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import com.personal.finance.domain.CategoryTree
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.personal.finance.ui.FieldBox
import com.personal.finance.ui.GroupedDigits
import com.personal.finance.money.DigitGrouping
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.personal.finance.data.AccountEntity
import com.personal.finance.data.CategoryEntity
import com.personal.finance.data.EntryEntity
import com.personal.finance.data.EntryType
import com.personal.finance.data.Repeat
import com.personal.finance.domain.RepeatSchedule
import com.personal.finance.domain.Fx
import com.personal.finance.money.Currencies
import com.personal.finance.money.Currency
import com.personal.finance.money.Money
import com.personal.finance.ui.FinanceDialog
import com.personal.finance.ui.PlatformBackHandler
import com.personal.finance.ui.settings.CategoriesScreen
import androidx.compose.ui.input.pointer.pointerInput
import com.personal.finance.data.FinanceRepository
import com.personal.finance.domain.AmountKeypad
import com.personal.finance.domain.EntryDraft
import com.personal.finance.theme.FinanceType
import com.personal.finance.theme.LocalFinanceColors
import com.personal.finance.ui.FinanceIcons
import com.personal.finance.ui.accountIcon
import com.personal.finance.ui.categoryIcon
import com.personal.finance.ui.hhmm
import com.personal.finance.ui.pickerLabel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn

/** Wraps a loaded value so "loaded, and it's null" differs from "not loaded yet". */
private data class Loaded<T>(val value: T)

/**
 * Add expense / income / transfer: amount → category → save. With [editing] the same screen changes
 * an entry already logged, and can delete it.
 * Layout follows design/Add.html. The "Or just type it" bar and receipt photo from the design are
 * later features (not v1), so they are left out for now.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddScreen(repository: FinanceRepository, onClose: () -> Unit, editing: EntryEntity? = null) {
    val c = LocalFinanceColors.current
    val tz = remember { TimeZone.currentSystemDefault() }
    val today = remember { Clock.System.todayIn(tz) }
    val original = remember(editing) { editing?.let { Instant.fromEpochMilliseconds(it.occurredAt).toLocalDateTime(tz) } }
    val openedAt = remember { original?.time ?: Clock.System.now().toLocalDateTime(tz).time }
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current

    // A hidden account or category still shows when the entry being changed uses it.
    val keepIds = setOfNotNull(editing?.accountId, editing?.toAccountId)
    val accounts by remember { repository.allAccounts.map { all -> all.filter { !it.archived || it.id in keepIds } } }.collectAsState(null)
    val categories by remember { repository.allCategories.map { all -> all.filter { !it.archived || it.id == editing?.categoryId } } }.collectAsState(null)
    val lastAccount by remember { repository.lastAccountId.map { Loaded(it) } }.collectAsState(null)

    var type by rememberSaveable { mutableStateOf(editing?.type ?: EntryType.EXPENSE) }
    var input by rememberSaveable { mutableStateOf(editing?.let { keypadText(it.amount) } ?: "") }
    var note by rememberSaveable { mutableStateOf(editing?.note ?: "") }
    var categoryId by rememberSaveable { mutableStateOf(editing?.categoryId) }
    var accountId by rememberSaveable { mutableStateOf(editing?.accountId) }
    var toAccountId by rememberSaveable { mutableStateOf(editing?.toAccountId) }
    var dateDays by rememberSaveable { mutableStateOf((original?.date ?: today).toEpochDays()) }
    var confirmingDelete by remember { mutableStateOf(false) }
    var managingCategories by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }
    var pickingDate by remember { mutableStateOf(false) }
    // Once a category is tapped, typing a note no longer changes it.
    var categoryTouched by rememberSaveable { mutableStateOf(editing != null) }
    // Only a new entry can be made to repeat; repeating ones are managed in Settings › Repeating.
    var repeat by rememberSaveable { mutableStateOf<Repeat?>(null) }
    val history by remember { if (editing == null) repository.allEntries else flowOf(emptyList()) }.collectAsState(emptyList())
    val fx by remember { repository.fx(tz) }.collectAsState(Fx.single(Currencies.main))
    // A transfer between currencies: what arrives, typed in ("" means use today's rate).
    var receivedText by rememberSaveable { mutableStateOf(editing?.toAmountFen?.let { Money.editText(Money(it)) } ?: "") }
    val openedNow = remember { Clock.System.now() }

    val date = LocalDate.fromEpochDays(dateDays)
    val kindCategories = categories.orEmpty().filter { it.kind == type }
    val accountById = accounts.orEmpty().associateBy { it.id }
    // The amount is in the account's currency: Rp for a rupiah account.
    val currency = Currencies.of(accountId?.let(accountById::get)?.currency ?: Currencies.main.code)
    val toCurrency = Currencies.of(toAccountId?.let(accountById::get)?.currency ?: currency.code)
    val crossCurrency = type == EntryType.TRANSFER && toCurrency.code != currency.code
    val estimatedReceived = if (crossCurrency) fx.convert(AmountKeypad.amount(input, currency).fen, currency, toCurrency, date)?.let(::Money) else null
    val received = if (!crossCurrency) null else if (receivedText.isBlank()) estimatedReceived else Money.parse(receivedText)

    // Start on the account used last time, so logging is one tap shorter.
    LaunchedEffect(accounts, lastAccount) {
        val list = accounts ?: return@LaunchedEffect
        val last = lastAccount ?: return@LaunchedEffect
        if (accountId == null || list.none { it.id == accountId }) {
            accountId = list.firstOrNull { it.id == last.value }?.id ?: list.firstOrNull()?.id
        }
        if (toAccountId == null || toAccountId == accountId) {
            toAccountId = list.firstOrNull { it.id != accountId }?.id
        }
    }
    // Keep a category of the right kind selected when switching Expense / Income.
    LaunchedEffect(type, categories) {
        if (categories == null) return@LaunchedEffect // not loaded yet: keep the entry's own category
        if (type != EntryType.TRANSFER && kindCategories.none { it.id == categoryId }) {
            categoryId = kindCategories.firstOrNull()?.id
        }
    }

    // A note logged before brings its category along ("Milk tea" → Jajan), until a category is tapped.
    LaunchedEffect(note, type, history) {
        if (categoryTouched || type == EntryType.TRANSFER) return@LaunchedEffect
        val past = EntrySuggestions.exact(history, type, note) ?: return@LaunchedEffect
        if (kindCategories.any { it.id == past.categoryId }) categoryId = past.categoryId
    }
    val suggestions = remember(history, type, note, input) {
        if (editing != null) {
            emptyList()
        } else {
            EntrySuggestions.suggest(history, type, note, openedNow, tz)
                // Already filled in: no need to offer it again.
                .filterNot { EntrySuggestions.normalize(it.note) == EntrySuggestions.normalize(note) && input.isNotEmpty() }
        }
    }
    fun pick(s: Suggestion) {
        note = s.note
        if (type != EntryType.TRANSFER && kindCategories.any { it.id == s.categoryId }) {
            categoryId = s.categoryId
            categoryTouched = true
        }
        val list = accounts.orEmpty()
        if (list.any { it.id == s.accountId }) accountId = s.accountId
        if (s.toAccountId != null && list.any { it.id == s.toAccountId }) toAccountId = s.toAccountId
        // Keep an amount that was already typed; otherwise use the usual one.
        if (AmountKeypad.amount(input, currency) == Money.ZERO && !AmountKeypad.hasOperator(input)) input = keypadText(s.amount)
        focus.clearFocus()
    }
    // Rupiah and yen have no decimals: drop any typed when switching to such an account.
    LaunchedEffect(currency) {
        if (currency.decimals == 0 && '.' in input) input = AmountKeypad.dropDecimals(input)
    }

    val draft = EntryDraft(
        type = type,
        amount = AmountKeypad.amount(input, currency),
        categoryId = categoryId,
        accountId = accountId,
        toAccountId = toAccountId,
        note = note,
        occurredAt = Instant.DISTANT_PAST, // set at save time
        received = received,
    )
    val problem = AmountKeypad.problem(input, currency) ?: draft.problem() ?: if (crossCurrency && received == null) "Enter what arrives in ${toCurrency.code}" else null

    fun save() {
        if (saving || problem != null) return
        saving = true
        saveError = null
        val occurredAt = when {
            // Changing an entry keeps its time unless its day was changed.
            editing != null && date == original?.date -> Instant.fromEpochMilliseconds(editing.occurredAt)
            editing == null && date == today -> Clock.System.now()
            else -> LocalDateTime(date, openedAt).toInstant(tz)
        }
        scope.launch {
            try {
                if (editing != null) repository.updateEntry(editing.id, draft.copy(occurredAt = occurredAt))
                else if (repeat != null) repository.addRepeatingEntry(draft.copy(occurredAt = occurredAt), repeat!!, tz)
                else repository.addEntry(draft.copy(occurredAt = occurredAt))
                onClose()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                saving = false
                saveError = "Couldn't save: ${e.message ?: "unknown error"}"
            }
        }
    }

    Column(Modifier.fillMaxSize().background(c.background)) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState()),
        ) {
            Header(
                type = type,
                onType = { type = it },
                onClose = onClose,
                onDelete = if (editing != null) ({ confirmingDelete = true }) else null,
            )

            // Category (or Transfer), date and time
            Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 18.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    val selected = kindCategories.firstOrNull { it.id == categoryId }
                    val (icon, name) = when {
                        type == EntryType.TRANSFER -> FinanceIcons.Transfer to "Transfer"
                        selected != null -> categoryIcon(selected.iconKey) to CategoryTree.label(selected.id, kindCategories.associateBy { it.id })
                        else -> FinanceIcons.Other to ""
                    }
                    Chip(icon, size = 32, corner = 10, iconSize = 19)
                    Spacer(Modifier.width(8.dp))
                    Text(name, style = FinanceType.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = c.text)
                    Spacer(Modifier.weight(1f))
                    Text("${date.pickerLabel(today)}, ${openedAt.hhmm()}", style = FinanceType.label, color = c.text3)
                }

                val shown = AmountKeypad.display(input, currency)
                AmountKeypad.expression(input)?.let { sum ->
                    // The sum as typed; a long one keeps its end in view.
                    Text(
                        sum,
                        style = FinanceType.figure.copy(fontWeight = FontWeight.Normal),
                        color = c.text3,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .padding(top = 10.dp)
                            .horizontalScroll(rememberScrollState(), reverseScrolling = true),
                    )
                }
                Text(
                    buildAnnotatedString {
                        append(shown.typed)
                        withStyle(SpanStyle(color = c.text3)) { append(shown.hint) }
                    },
                    style = FinanceType.figureHero,
                    color = c.text,
                    modifier = Modifier.padding(top = if (AmountKeypad.hasOperator(input)) 2.dp else 10.dp),
                )

                NoteField(note = note, onNote = { note = it })
            }

            if (suggestions.isNotEmpty()) {
                SuggestionRow(
                    suggestions,
                    categoryById = categories.orEmpty().associateBy { it.id },
                    currencyOf = { id -> Currencies.of(accountById[id]?.currency ?: Currencies.main.code) },
                    typed = note.isNotBlank(),
                    onPick = ::pick,
                )
            }

            if (type != EntryType.TRANSFER) {
                // Main categories in the grid; a subcategory picks its main one there too.
                val selectedMain = kindCategories.firstOrNull { it.id == categoryId }?.let { it.parentId ?: it.id }
                CategoryGrid(
                    kindCategories.filter { it.isMain },
                    selectedId = selectedMain,
                    onSelect = { categoryId = it; categoryTouched = true; focus.clearFocus() },
                    onEdit = { focus.clearFocus(); managingCategories = true },
                )
                val main = kindCategories.firstOrNull { it.id == selectedMain }
                val subs = kindCategories.filter { it.parentId != null && it.parentId == selectedMain }
                if (main != null && subs.isNotEmpty()) {
                    SubcategoryRow(
                        main = main,
                        subs = subs,
                        selectedId = categoryId,
                        onSelect = { categoryId = it; categoryTouched = true; focus.clearFocus() },
                    )
                }
            }

            val list = accounts.orEmpty()
            Column(
                Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (type == EntryType.TRANSFER) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        AccountSelector(list, accountId, onSelect = { accountId = it }, Modifier.weight(1f))
                        Icon(FinanceIcons.ArrowRight, contentDescription = "to", tint = c.text3, modifier = Modifier.size(18.dp))
                        AccountSelector(list, toAccountId, onSelect = { toAccountId = it }, Modifier.weight(1f))
                    }
                    if (crossCurrency) {
                        val toName = toAccountId?.let(accountById::get)?.name.orEmpty()
                        FieldBox(
                            label = "Arrives in $toName",
                            value = receivedText,
                            onValue = { text -> receivedText = text.replace(',', '.').filter { it.isDigit() || it == '.' }.take(16) },
                            prefix = toCurrency.symbol.trim(),
                            placeholder = estimatedReceived?.let { DigitGrouping.group(Money.editText(it).ifEmpty { "0" }) } ?: "0",
                            textStyle = FinanceType.figure,
                            visualTransformation = GroupedDigits,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                        )
                        Text(
                            if (estimatedReceived != null) "Left empty, it uses ${date.pickerLabel(today).lowercase()}'s rate. Type what really arrived to be exact."
                            else "No exchange rate yet. Type what arrived.",
                            style = FinanceType.caption,
                            color = c.text3,
                        )
                    }
                    SelectorButton(FinanceIcons.Calendar, date.pickerLabel(today), onClick = { pickingDate = true })
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AccountSelector(list, accountId, onSelect = { accountId = it }, Modifier.weight(1f))
                        SelectorButton(
                            FinanceIcons.Calendar,
                            date.pickerLabel(today),
                            onClick = { pickingDate = true },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                if (editing == null) RepeatSelector(repeat, onSelect = { repeat = it })
            }
        }

        // While the system keyboard is up (typing a note) it takes the number pad's place.
        if (!WindowInsets.isImeVisible) KeypadPanel(
            onKey = { key -> focus.clearFocus(); input = AmountKeypad.press(input, key, currency) },
            onBackspace = { input = AmountKeypad.backspace(input) },
            onClear = { input = "" },
            message = saveError ?: AmountKeypad.problem(input, currency) ?: problem?.takeIf { draft.amount.fen > 0 },
            saveLabel = when {
                editing != null -> "Save changes"
                type == EntryType.EXPENSE -> "Save expense"
                type == EntryType.INCOME -> "Save income"
                else -> "Save transfer"
            },
            saveEnabled = problem == null && !saving,
            onSave = ::save,
        )
    }

    // Category settings open over this screen, so what's typed here is still here afterwards.
    if (managingCategories) {
        PlatformBackHandler { managingCategories = false }
        Box(Modifier.fillMaxSize().background(c.background).statusBarsPadding().pointerInput(Unit) {}) {
            CategoriesScreen(repository, onBack = { managingCategories = false }, startKind = type)
        }
    }

    // A category deleted in settings can't stay picked.
    LaunchedEffect(categories, categoryId) {
        val list = categories ?: return@LaunchedEffect
        if (categoryId != null && list.none { it.id == categoryId }) categoryId = null
    }

    if (confirmingDelete && editing != null) {
        FinanceDialog(
            title = "Delete this entry?",
            onDismiss = { confirmingDelete = false },
            primaryLabel = "Delete",
            destructive = true,
            primaryEnabled = !saving,
            onPrimary = {
                saving = true
                scope.launch {
                    try {
                        repository.deleteEntry(editing.id)
                        onClose()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        saving = false
                        confirmingDelete = false
                        saveError = "Couldn't delete: ${e.message ?: "unknown error"}"
                    }
                }
            },
        ) {
            Text(
                "${editing.amount.format(currency)}${editing.note.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""} will be removed. This can't be undone.",
                style = FinanceType.body,
                color = c.text2,
            )
        }
    }

    if (pickingDate) {
        val todayMillis = today.atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds()
        val state = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= todayMillis
            },
        )
        DatePickerDialog(
            onDismissRequest = { pickingDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { millis ->
                        dateDays = Instant.fromEpochMilliseconds(millis).toLocalDateTime(TimeZone.UTC).date.toEpochDays()
                    }
                    pickingDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickingDate = false }) { Text("Cancel") } },
        ) {
            DatePicker(state = state, showModeToggle = false)
        }
    }
}

@Composable
private fun Header(type: EntryType, onType: (EntryType) -> Unit, onClose: () -> Unit, onDelete: (() -> Unit)?) {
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
                .clickable(role = Role.Button, onClickLabel = "Close", onClick = onClose),
            contentAlignment = Alignment.Center,
        ) {
            Icon(FinanceIcons.Close, contentDescription = "Close", tint = c.text, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.weight(1f))
        Row(
            Modifier
                .clip(CircleShape)
                .background(c.surface)
                .border(1.dp, c.line, CircleShape)
                .padding(4.dp),
        ) {
            listOf(EntryType.EXPENSE to "Expense", EntryType.INCOME to "Income", EntryType.TRANSFER to "Transfer").forEach { (t, label) ->
                val on = t == type
                Text(
                    label,
                    style = FinanceType.segment,
                    color = if (on) c.onFab else c.text2,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (on) c.fab else c.surface)
                        .clickable(role = Role.Tab) { onType(t) }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                )
            }
        }
        Spacer(Modifier.weight(1f))
        if (onDelete == null) {
            Spacer(Modifier.width(40.dp))
        } else {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(c.surface)
                    .border(1.dp, c.line, CircleShape)
                    .clickable(role = Role.Button, onClickLabel = "Delete entry", onClick = onDelete),
                contentAlignment = Alignment.Center,
            ) {
                Icon(FinanceIcons.Trash, contentDescription = "Delete entry", tint = c.warn, modifier = Modifier.size(19.dp))
            }
        }
    }
}

/** What the keypad starts with when changing an amount: ¥16.00 → "16", ¥16.50 → "16.5". */
private fun keypadText(amount: Money): String =
    Money.editText(amount).removeSuffix(".00").let { if ('.' in it) it.trimEnd('0') else it }

/** "Usually now: Milk tea · ¥16, Baozi · ¥8": one tap fills in a past entry. */
@Composable
private fun SuggestionRow(
    suggestions: List<Suggestion>,
    categoryById: Map<Long, CategoryEntity>,
    currencyOf: (Long) -> Currency,
    typed: Boolean,
    onPick: (Suggestion) -> Unit,
) {
    val c = LocalFinanceColors.current
    Column(Modifier.padding(top = 12.dp)) {
        Text(
            if (typed) "Logged before" else "Usually around now",
            style = FinanceType.caption,
            color = c.text3,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(top = 6.dp),
        ) {
            items(suggestions, key = { it.note }) { s ->
                val category = s.categoryId?.let { categoryById[it] }
                Row(
                    Modifier
                        .clip(CircleShape)
                        .background(c.surface)
                        .border(1.dp, c.line, CircleShape)
                        .clickable(role = Role.Button, onClickLabel = "Fill in") { onPick(s) }
                        .padding(start = 6.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(26.dp).clip(CircleShape).background(c.iconTint),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (s.type == EntryType.TRANSFER) FinanceIcons.Transfer else categoryIcon(category?.iconKey ?: "other"),
                            contentDescription = null,
                            tint = c.icon,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(s.note, style = FinanceType.label, color = c.text, maxLines = 1)
                    Text(" · " + s.amount.formatShort(currencyOf(s.accountId)), style = FinanceType.label, color = c.text3, maxLines = 1)
                }
            }
        }
    }
}

/** ¥16 for whole yuan, ¥16.50 otherwise. */
private fun Money.formatShort(currency: Currency): String = if (fen % 100 == 0L) formatWhole(currency) else format(currency)

@Composable
private fun NoteField(note: String, onNote: (String) -> Unit) {
    val c = LocalFinanceColors.current
    val focus = LocalFocusManager.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .drawBehind {
                drawLine(c.line, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 1.dp.toPx())
            }
            .padding(bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(FinanceIcons.Tag, contentDescription = null, tint = c.text2, modifier = Modifier.size(18.dp))
        BasicTextField(
            value = note,
            onValueChange = onNote,
            singleLine = true,
            textStyle = FinanceType.body.copy(color = c.text),
            cursorBrush = SolidColor(c.icon),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                Box {
                    if (note.isEmpty()) Text("Note or shop name", style = FinanceType.body, color = c.text3)
                    inner()
                }
            },
        )
    }
}

@Composable
private fun CategoryGrid(categories: List<CategoryEntity>, selectedId: Long?, onSelect: (Long) -> Unit, onEdit: () -> Unit) {
    val c = LocalFinanceColors.current
    Column(
        Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // The last tile opens category settings: add (from ready-made ones), rename, delete.
        (categories.map<CategoryEntity, CategoryEntity?> { it } + null).chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { category ->
                    if (category == null) {
                        Column(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(role = Role.Button, onClickLabel = "Edit categories", onClick = onEdit)
                                .padding(vertical = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(
                                Modifier
                                    .size(46.dp)
                                    .drawBehind {
                                        drawRoundRect(
                                            c.text3,
                                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(15.dp.toPx()),
                                            style = androidx.compose.ui.graphics.drawscope.Stroke(
                                                width = 1.4.dp.toPx(),
                                                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())),
                                            ),
                                        )
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(FinanceIcons.Settings, contentDescription = null, tint = c.text2, modifier = Modifier.size(20.dp))
                            }
                            Text("Edit", style = FinanceType.small, color = c.text2, maxLines = 1)
                        }
                        return@forEach
                    }
                    val on = category.id == selectedId
                    Column(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(role = Role.RadioButton) { onSelect(category.id) }
                            .padding(vertical = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Chip(categoryIcon(category.iconKey), size = 46, corner = 15, iconSize = 22, selected = on)
                        Text(category.name, style = FinanceType.small, color = if (on) c.text else c.text2, maxLines = 1)
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/**
 * The picked main category's subcategories: the main one itself (just "Transport") or one of them
 * ("Taxi") for more detail.
 */
@Composable
private fun SubcategoryRow(main: CategoryEntity, subs: List<CategoryEntity>, selectedId: Long?, onSelect: (Long) -> Unit) {
    val c = LocalFinanceColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        (listOf(main) + subs).forEach { category ->
            val on = category.id == selectedId
            Row(
                Modifier
                    .clip(CircleShape)
                    .background(if (on) c.fab else c.surface)
                    .border(1.dp, if (on) c.fab else c.line, CircleShape)
                    .clickable(role = Role.RadioButton) { onSelect(category.id) }
                    .semantics { selected = on }
                    .padding(start = 10.dp, end = 14.dp, top = 7.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(categoryIcon(category.iconKey), contentDescription = null, tint = if (on) c.onFab else c.icon, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    category.name,
                    style = FinanceType.label,
                    color = if (on) c.onFab else c.text,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun Chip(icon: ImageVector, size: Int, corner: Int, iconSize: Int, selected: Boolean = false) {
    val c = LocalFinanceColors.current
    Box(
        Modifier.size(size.dp).clip(RoundedCornerShape(corner.dp)).background(if (selected) c.fab else c.iconTint),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = if (selected) c.onFab else c.icon, modifier = Modifier.size(iconSize.dp))
    }
}

@Composable
private fun AccountSelector(
    accounts: List<AccountEntity>,
    selectedId: Long?,
    onSelect: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalFinanceColors.current
    var open by remember { mutableStateOf(false) }
    val selected = accounts.firstOrNull { it.id == selectedId }
    Box(modifier) {
        SelectorButton(
            icon = selected?.let { accountIcon(it.kind) } ?: FinanceIcons.Card,
            text = selected?.name ?: "Account",
            onClick = { open = true },
        )
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            containerColor = c.surface,
            shape = RoundedCornerShape(14.dp),
        ) {
            accounts.forEach { account ->
                DropdownMenuItem(
                    text = { Text(account.name, style = FinanceType.body, color = c.text) },
                    leadingIcon = { Icon(accountIcon(account.kind), contentDescription = null, tint = c.icon, modifier = Modifier.size(18.dp)) },
                    onClick = { onSelect(account.id); open = false },
                )
            }
        }
    }
}

/** "Doesn't repeat", or how often the new entry comes back (rent, a phone plan…). */
@Composable
private fun RepeatSelector(repeat: Repeat?, onSelect: (Repeat?) -> Unit) {
    val c = LocalFinanceColors.current
    var open by remember { mutableStateOf(false) }
    Box {
        SelectorButton(
            icon = FinanceIcons.Repeat,
            text = repeat?.let(RepeatSchedule::label) ?: "Doesn't repeat",
            onClick = { open = true },
        )
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            containerColor = c.surface,
            shape = RoundedCornerShape(14.dp),
        ) {
            (listOf<Repeat?>(null) + Repeat.entries).forEach { option ->
                DropdownMenuItem(
                    text = { Text(option?.let(RepeatSchedule::label) ?: "Doesn't repeat", style = FinanceType.body, color = c.text) },
                    onClick = { onSelect(option); open = false },
                )
            }
        }
    }
}

@Composable
private fun SelectorButton(icon: ImageVector, text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalFinanceColors.current
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(shape)
            .background(c.surface)
            .border(1.dp, c.line, shape)
            .clickable(role = Role.DropdownList, onClick = onClick)
            .padding(start = 14.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, contentDescription = null, tint = c.icon, modifier = Modifier.size(18.dp))
        Text(text, style = FinanceType.segment.copy(fontWeight = FontWeight.Normal), color = c.text, maxLines = 1, modifier = Modifier.weight(1f))
        Icon(FinanceIcons.ChevronDown, contentDescription = null, tint = c.text3, modifier = Modifier.size(15.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun KeypadPanel(
    onKey: (Char) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    message: String?,
    saveLabel: String,
    saveEnabled: Boolean,
    onSave: () -> Unit,
) {
    val c = LocalFinanceColors.current
    val haptics = LocalHapticFeedback.current
    Column(
        Modifier
            .fillMaxWidth()
            .background(c.surface)
            .drawBehind { drawLine(c.line, Offset.Zero, Offset(size.width, 0f), strokeWidth = 1.dp.toPx()) }
            .navigationBarsPadding()
            .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("123+", "456−", "789×", ".0⌫÷").forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { key ->
                        val isBackspace = key == '⌫'
                        Box(
                            Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .combinedClickable(
                                    role = Role.Button,
                                    onClickLabel = if (isBackspace) "Delete" else null,
                                    onLongClickLabel = if (isBackspace) "Clear amount" else null,
                                    onLongClick = if (isBackspace) ({ onClear() }) else null,
                                ) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    if (isBackspace) onBackspace() else onKey(key)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isBackspace) {
                                Icon(FinanceIcons.Backspace, contentDescription = "Delete", tint = c.text, modifier = Modifier.size(22.dp))
                            } else {
                                Text(key.toString(), style = FinanceType.figureKey, color = if (key in "+−×÷") c.text2 else c.text)
                            }
                        }
                    }
                }
            }
        }
        if (message != null) {
            Text(
                message,
                style = FinanceType.label,
                color = c.warn,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
        }
        Box(
            Modifier
                .padding(top = 10.dp)
                .fillMaxWidth()
                .height(52.dp)
                .alpha(if (saveEnabled) 1f else 0.45f)
                .clip(RoundedCornerShape(26.dp))
                .background(c.fab)
                .clickable(enabled = saveEnabled, role = Role.Button, onClick = onSave),
            contentAlignment = Alignment.Center,
        ) {
            Text(saveLabel, style = FinanceType.button, color = c.onFab, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
    }
}
