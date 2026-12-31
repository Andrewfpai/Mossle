package com.personal.finance.ui.settings

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.personal.finance.data.AccountEntity
import com.personal.finance.data.AccountKind
import com.personal.finance.data.ApiKey
import com.personal.finance.data.FinanceRepository
import com.personal.finance.data.SecretStore
import com.personal.finance.consultant.ClaudeEffort
import com.personal.finance.consultant.ClaudeModel
import com.personal.finance.domain.Fx
import com.personal.finance.domain.Ledger
import com.personal.finance.money.Currencies
import com.personal.finance.ui.CurrencyDialog
import com.personal.finance.ui.CurrencyField
import com.personal.finance.money.Money
import com.personal.finance.theme.FinanceType
import com.personal.finance.theme.LocalFinanceColors
import com.personal.finance.ui.AmountText
import com.personal.finance.ui.FieldBox
import com.personal.finance.ui.GroupedDigits
import com.personal.finance.ui.FinanceDialog
import com.personal.finance.ui.FinanceIcons
import com.personal.finance.ui.GroupCard
import com.personal.finance.ui.IconPicker
import com.personal.finance.ui.ListRow
import com.personal.finance.ui.PlatformBackHandler
import com.personal.finance.ui.RowValue
import com.personal.finance.ui.SectionTitle
import com.personal.finance.ui.accountIcon
import com.personal.finance.ui.ordinal
import com.personal.finance.ui.rememberCardBrush
import com.personal.finance.consultant.ClaudePricing
import com.personal.finance.consultant.Consultant
import com.personal.finance.consultant.UsageSummary
import com.personal.finance.consultant.formatTokens
import com.personal.finance.data.ApiUsageEntity
import com.personal.finance.backup.BackupManager
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.todayIn
import com.personal.finance.data.ConsultantNoteEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width

/** Settings, after design/Settings.html, plus a Consultant group for the Claude API key and its memory. */
@Composable
fun SettingsScreen(repository: FinanceRepository, secrets: SecretStore, consultant: Consultant, backup: BackupManager) {
    var showCategories by rememberSaveable { mutableStateOf(false) }
    var showHomeCard by rememberSaveable { mutableStateOf(false) }
    var showRepeating by rememberSaveable { mutableStateOf(false) }
    if (showRepeating) {
        PlatformBackHandler { showRepeating = false }
        RepeatingScreen(repository, onBack = { showRepeating = false })
    } else if (showHomeCard) {
        PlatformBackHandler { showHomeCard = false }
        HomeCardScreen(repository, onBack = { showHomeCard = false })
    } else if (showCategories) {
        PlatformBackHandler { showCategories = false }
        CategoriesScreen(repository, onBack = { showCategories = false })
    } else {
        SettingsHome(repository, secrets, consultant, backup, onCategories = { showCategories = true }, onHomeCard = { showHomeCard = true }, onRepeating = { showRepeating = true })
    }
}

/** Which dialog is open. Kept as plain values so it survives rotation. */
private sealed interface Editing {
    data object Budget : Editing
    data object MainCurrency : Editing
    data object NewAccount : Editing
    data class Account(val id: Long) : Editing
    data object Key : Editing
    data object Memory : Editing
    data object Usage : Editing
    data object Model : Editing
}

@Composable
private fun SettingsHome(repository: FinanceRepository, secrets: SecretStore, consultant: Consultant, backup: BackupManager, onCategories: () -> Unit, onHomeCard: () -> Unit, onRepeating: () -> Unit) {
    val c = LocalFinanceColors.current
    val budget by repository.monthlyBudget.collectAsState(null)
    val startDay by repository.monthStartDay.collectAsState(1)
    val accounts by repository.allAccounts.collectAsState(emptyList())
    val categories by repository.allCategories.collectAsState(emptyList())
    val entries by repository.allEntries.collectAsState(emptyList())
    val notes by consultant.notes.collectAsState(emptyList())
    val repeating by repository.repeating.collectAsState(emptyList())
    val usage by consultant.usage.collectAsState(emptyList())
    val home by repository.homeCardSettings.collectAsState(null)
    val claudeModel by repository.claudeModel.collectAsState(ClaudeModel.DEFAULT)
    val claudeEffort by repository.claudeEffort.collectAsState(ClaudeEffort.DEFAULT)
    val scope = rememberCoroutineScope()
    val tz = remember { TimeZone.currentSystemDefault() }
    val thisMonth = remember { Clock.System.todayIn(tz).let { LocalDate(it.year, it.monthNumber, 1) } }
    val monthUsage = remember(usage, thisMonth) { UsageSummary.month(usage, thisMonth, tz) }

    // Only the masked form is kept in UI state; the full key is read just long enough to mask it.
    var keyLoaded by remember { mutableStateOf(false) }
    var maskedKey by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        maskedKey = secrets.get(SecretStore.CLAUDE_API_KEY)?.let(ApiKey::masked)
        keyLoaded = true
    }

    var editing by remember { mutableStateOf<Editing?>(null) }

    val fx by remember { repository.fx(tz) }.collectAsState(Fx.single(Currencies.main))
    val today = remember { Clock.System.todayIn(tz) }
    // Each balance is in its account's own currency; the total is in the main one.
    val balances = remember(accounts, entries) { accounts.associate { it.id to Ledger.balance(it, entries) } }
    val visible = accounts.filterNot { it.archived }
    val hidden = accounts.filter { it.archived }
    val total = remember(visible, balances, fx) { fx.total(visible.map { it to (balances[it.id] ?: Money.ZERO) }, today) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 40.dp)) {
        Text(
            "Settings",
            style = FinanceType.header,
            color = c.text,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 22.dp, bottom = 14.dp),
        )

        BudgetCard(budget, startDay, onEdit = { editing = Editing.Budget }, modifier = Modifier.padding(horizontal = 16.dp))

        SectionTitle("Accounts") {
            AmountText(total, FinanceType.figure.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Normal), c.text2)
        }
        GroupCard(Modifier.padding(horizontal = 16.dp)) {
            (visible + hidden).forEachIndexed { i, account ->
                val currency = Currencies.of(account.currency)
                val balance = balances[account.id] ?: Money.ZERO
                // An account in another currency shows what it's worth in the main one: "IDR · about ¥4,312".
                val worth = if (currency.code == fx.main.code) null else if (balance.fen == 0L) currency.code else
                    currency.code + (fx.convertNow(balance.fen, currency, fx.main, today)?.let { " · about ${Money(it).formatWhole(fx.main)}" } ?: " · no rate yet")
                ListRow(
                    icon = accountIcon(account.kind),
                    title = account.name,
                    subtitle = listOfNotNull(if (account.archived) "Hidden" else null, worth).joinToString(" · ").ifEmpty { null },
                    dimmed = account.archived,
                    onClick = { editing = Editing.Account(account.id) },
                    showDivider = i > 0,
                ) {
                    AmountText(balance, FinanceType.figure, if (account.archived) c.text3 else c.text, currency = currency)
                }
            }
            ListRow(
                icon = FinanceIcons.Plus,
                title = "Add account",
                onClick = { editing = Editing.NewAccount },
                showDivider = accounts.isNotEmpty(),
            )
        }
        GroupCard(Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp)) {
            ListRow(
                icon = FinanceIcons.Currency,
                title = "Main currency",
                subtitle = "For totals, the budget and reports",
                onClick = { editing = Editing.MainCurrency },
                showDivider = false,
            ) {
                RowValue(fx.main.code)
            }
        }
        Text(
            when {
                fx.missing.isNotEmpty() ->
                    "No exchange rate yet for ${fx.missing.joinToString { it.code }}. Connect to the internet to get one; until then those accounts aren't in the total."
                !fx.isSingleCurrency ->
                    "Tap an account to set what it holds right now. Other currencies are converted with the European Central Bank's daily rates: each entry at its own day's rate, balances at today's."
                else -> "Tap an account to set what it holds right now, or to change its currency. Past entries stay as they are."
            },
            style = FinanceType.caption,
            color = c.text3,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp),
        )

        SectionTitle("Home")
        GroupCard(Modifier.padding(horizontal = 16.dp)) {
            ListRow(
                icon = FinanceIcons.Home,
                title = "Home card",
                subtitle = home?.summary(),
                onClick = onHomeCard,
                showDivider = false,
            ) {
                RowValue("Change")
            }
        }

        SectionTitle("Consultant")
        GroupCard(Modifier.padding(horizontal = 16.dp)) {
            ListRow(
                icon = FinanceIcons.Key,
                title = "Claude API key",
                onClick = if (keyLoaded) ({ editing = Editing.Key }) else null,
                showDivider = false,
            ) {
                RowValue(if (!keyLoaded) "" else maskedKey ?: "Not set")
            }
            ListRow(
                icon = FinanceIcons.Consultant,
                title = "Model",
                subtitle = "Effort: ${claudeEffort.label.lowercase()}",
                onClick = { editing = Editing.Model },
                showDivider = true,
            ) {
                RowValue(claudeModel.label)
            }
            ListRow(
                icon = FinanceIcons.Bookmark,
                title = "What it remembers",
                onClick = { editing = Editing.Memory },
                showDivider = true,
            ) {
                RowValue(if (notes.isEmpty()) "Nothing yet" else notes.size.toString())
            }
            ListRow(
                icon = FinanceIcons.Usage,
                title = "Claude usage",
                subtitle = "This month, estimated",
                onClick = { editing = Editing.Usage },
                showDivider = true,
            ) {
                RowValue(if (monthUsage.replies == 0) "None yet" else ClaudePricing.format(monthUsage.microDollars))
            }
        }
        Text(
            "The key is kept encrypted on this phone and never backed up. It and your money summary are only sent to Anthropic when you ask the Consultant something.",
            style = FinanceType.caption,
            color = c.text3,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp),
        )

        BackupSection(backup)

        SectionTitle("App")
        GroupCard(Modifier.padding(horizontal = 16.dp)) {
            ListRow(icon = FinanceIcons.Tag, title = "Categories", onClick = onCategories, showDivider = false) {
                RowValue(categories.count { !it.archived }.toString())
            }
            ListRow(
                icon = FinanceIcons.Repeat,
                title = "Repeating",
                subtitle = "Rent, bills and other regular entries",
                onClick = onRepeating,
                showDivider = true,
            ) {
                RowValue(if (repeating.isEmpty()) "None" else repeating.size.toString())
            }
        }
    }

    when (val e = editing) {
        Editing.Budget -> BudgetDialog(repository, budget, startDay, onDone = { editing = null })
        Editing.MainCurrency -> CurrencyDialog(
            title = "Main currency",
            selected = fx.main,
            note = "Totals, the budget and reports are shown in this. Each account keeps its own currency, and the budget is converted at today's rate.",
            onPick = { picked ->
                val from = fx.main
                editing = null
                if (picked.code != from.code) scope.launch {
                    // A ¥3,000 budget becomes about Rp8,300,000, rounded to whole units, not Rp3,000.
                    budget?.let { b -> fx.convertNow(b.fen, from, picked, today)?.let { repository.setMonthlyBudget(Money((it + 50) / 100 * 100)) } }
                    repository.setMainCurrency(picked)
                }
            },
            onDismiss = { editing = null },
        )
        Editing.NewAccount -> AccountDialog(repository, account = null, balance = Money.ZERO, allAccounts = accounts, onDone = { editing = null })
        is Editing.Account -> accounts.firstOrNull { it.id == e.id }?.let { account ->
            AccountDialog(repository, account, balances[account.id] ?: Money.ZERO, accounts, onDone = { editing = null })
        }
        Editing.Key -> ApiKeyDialog(
            secrets = secrets,
            maskedKey = maskedKey,
            onSaved = { maskedKey = it },
            onDone = { editing = null },
        )
        Editing.Memory -> MemoryDialog(
            notes = notes,
            onDelete = consultant::deleteNote,
            onForgetAll = { consultant.forgetEverything(); editing = null },
            onDone = { editing = null },
        )
        Editing.Usage -> UsageDialog(usage, thisMonth, tz, onDone = { editing = null })
        Editing.Model -> ModelDialog(
            model = claudeModel,
            effort = claudeEffort,
            onSave = { m, e ->
                editing = null
                scope.launch { repository.setClaudeModel(m); repository.setClaudeEffort(e) }
            },
            onDismiss = { editing = null },
        )
        null -> Unit
    }
}

@Composable
private fun BudgetCard(budget: Money?, startDay: Int, onEdit: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalFinanceColors.current
    val shape = RoundedCornerShape(22.dp)
    Row(
        modifier
            .fillMaxWidth()
            .shadow(12.dp, shape, ambientColor = c.cardEnd, spotColor = c.cardEnd)
            .clip(shape)
            .background(rememberCardBrush(c))
            .clickable(role = Role.Button, onClick = onEdit)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Monthly budget", style = FinanceType.label, color = c.onCard.copy(alpha = 0.82f))
            Text(
                budget?.formatWhole() ?: "Not set",
                style = if (budget != null) FinanceType.figureKey.copy(fontSize = FinanceType.figureKey.fontSize * (26f / 24f)) else FinanceType.title,
                color = c.onCard,
                modifier = Modifier.padding(vertical = 2.dp),
            )
            Text("Month starts on the ${ordinal(startDay)}", style = FinanceType.caption, color = c.onCard.copy(alpha = 0.68f))
        }
        Text(
            if (budget != null) "Edit" else "Set",
            style = FinanceType.segment.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
            color = c.onCard,
            modifier = Modifier
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.14f))
                .padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun BudgetDialog(repository: FinanceRepository, budget: Money?, startDay: Int, onDone: () -> Unit) {
    val c = LocalFinanceColors.current
    val scope = rememberCoroutineScope()
    var amountText by rememberSaveable { mutableStateOf(budget?.let(Money::editText).orEmpty()) }
    var dayText by rememberSaveable { mutableStateOf(startDay.toString()) }
    var error by remember { mutableStateOf<String?>(null) }

    val amount = Money.parse(amountText)
    val day = dayText.toIntOrNull()
    val problem = when {
        amountText.isNotBlank() && amount == null -> "Enter the budget as a number, like 3000"
        amount != null && amount.fen <= 0 -> "The budget has to be more than 0"
        day == null || day !in 1..31 -> "The start day is a day of the month, 1 to 31"
        else -> null
    }

    FinanceDialog(
        title = "Monthly budget",
        onDismiss = onDone,
        primaryLabel = "Save",
        primaryEnabled = problem == null,
        error = error ?: problem?.takeIf { amountText.isNotEmpty() || dayText.isNotEmpty() },
        secondaryLabel = if (budget != null) "Remove" else null,
        onSecondary = {
            scope.launch {
                repository.clearMonthlyBudget()
                onDone()
            }
        },
        onPrimary = {
            scope.launch {
                try {
                    if (amount == null) repository.clearMonthlyBudget() else repository.setMonthlyBudget(amount)
                    repository.setMonthStartDay(day!!)
                    onDone()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    error = "Couldn't save: ${e.message ?: "unknown error"}"
                }
            }
        },
    ) {
        FieldBox(
            label = "How much you plan to spend each month",
            value = amountText,
            onValue = { amountText = it.replace(',', '.').filter { ch -> ch.isDigit() || ch == '.' }.take(12) },
            prefix = Currencies.main.symbol.trim(),
            placeholder = "3,000",
            textStyle = FinanceType.figure,
            visualTransformation = GroupedDigits,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
        )
        FieldBox(
            label = "Month starts on day",
            value = dayText,
            onValue = { dayText = it.filter(Char::isDigit).take(2) },
            placeholder = "1",
            textStyle = FinanceType.figure,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        )
        Text(
            "Use the day your allowance or salary arrives. In shorter months the budget month starts on the last day instead.",
            style = FinanceType.caption,
            color = c.text3,
        )
    }
}

private val accountKinds = listOf(
    AccountKind.WECHAT to "WeChat",
    AccountKind.ALIPAY to "Alipay",
    AccountKind.CASH to "Cash",
    AccountKind.BANK to "Bank",
    AccountKind.OTHER to "Other",
)

@Composable
private fun AccountDialog(
    repository: FinanceRepository,
    account: AccountEntity?,
    balance: Money,
    allAccounts: List<AccountEntity>,
    onDone: () -> Unit,
) {
    val c = LocalFinanceColors.current
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf(account?.name.orEmpty()) }
    var kind by rememberSaveable { mutableStateOf(account?.kind ?: AccountKind.OTHER) }
    var balanceText by rememberSaveable { mutableStateOf(Money.editText(balance)) }
    var currencyCode by rememberSaveable { mutableStateOf(account?.currency ?: Currencies.main.code) }
    var pickingCurrency by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val currency = Currencies.of(currencyCode)

    val parsed = if (balanceText.isBlank()) Money.ZERO else Money.parseSigned(balanceText)
    val duplicate = allAccounts.any { it.id != account?.id && it.name.trim().equals(name.trim(), ignoreCase = true) }
    val problem = when {
        name.isBlank() -> "Give the account a name"
        duplicate -> "You already have an account called ${name.trim()}"
        parsed == null -> "Enter the balance as a number, like 1240.50"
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

    FinanceDialog(
        title = if (account == null) "New account" else "Edit account",
        onDismiss = onDone,
        primaryLabel = "Save",
        primaryEnabled = problem == null,
        error = error ?: problem?.takeIf { name.isNotEmpty() },
        secondaryLabel = when {
            account == null -> null
            account.archived -> "Show"
            else -> "Hide"
        },
        onSecondary = { if (account != null) run { repository.setAccountHidden(account.id, !account.archived) } },
        onPrimary = { run { repository.saveAccount(account?.id, name, kind, parsed!!, currency) } },
    ) {
        FieldBox(
            label = "Name",
            value = name,
            onValue = { name = it.take(24) },
            placeholder = "e.g. ICBC card",
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
        )
        IconPicker(
            options = accountKinds.map { (k, _) -> k to accountIcon(k) },
            selected = kind,
            onSelect = { kind = it },
            labels = accountKinds.toMap(),
        )
        CurrencyField("Currency", currency, onClick = { pickingCurrency = true })
        FieldBox(
            label = "Balance right now",
            value = balanceText,
            onValue = { text -> balanceText = text.replace(',', '.').filter { it.isDigit() || it == '.' || it == '-' || it == '−' }.take(16) },
            prefix = currency.symbol.trim(),
            placeholder = if (currency.decimals == 0) "0" else "0.00",
            textStyle = FinanceType.figure,
            visualTransformation = GroupedDigits,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        )
        Text(
            if (account == null) {
                "What's in it today, as WeChat, Alipay or your bank shows it. Start with a minus if you owe money on it."
            } else {
                "Change this to match what WeChat, Alipay or your bank shows. Entries you've logged stay the same. " +
                    "Hidden accounts leave the Add screen but keep their entries." +
                    if (currencyCode != account.currency) " Changing the currency doesn't convert entries already logged in it." else ""
            },
            style = FinanceType.caption,
            color = c.text3,
        )
    }
    if (pickingCurrency) {
        CurrencyDialog(
            title = "Account currency",
            selected = currency,
            onPick = { currencyCode = it.code; pickingCurrency = false },
            onDismiss = { pickingCurrency = false },
        )
    }
}

@Composable
private fun ApiKeyDialog(
    secrets: SecretStore,
    maskedKey: String?,
    onSaved: (String?) -> Unit,
    onDone: () -> Unit,
) {
    val c = LocalFinanceColors.current
    val scope = rememberCoroutineScope()
    // Not rememberSaveable: the key must not end up in the saved instance state.
    var text by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val cleaned = ApiKey.clean(text)
    val problem = ApiKey.problem(cleaned)

    fun run(action: suspend () -> Unit) {
        scope.launch {
            try {
                action()
                onDone()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = "Couldn't save the key: ${e.message ?: "unknown error"}"
            }
        }
    }

    FinanceDialog(
        title = "Claude API key",
        onDismiss = onDone,
        primaryLabel = "Save",
        primaryEnabled = problem == null,
        error = error ?: problem?.takeIf { text.isNotEmpty() },
        secondaryLabel = if (maskedKey != null) "Remove" else null,
        onSecondary = {
            run {
                secrets.remove(SecretStore.CLAUDE_API_KEY)
                onSaved(null)
            }
        },
        onPrimary = {
            run {
                secrets.put(SecretStore.CLAUDE_API_KEY, cleaned)
                onSaved(ApiKey.masked(cleaned))
            }
        },
    ) {
        if (maskedKey != null) {
            Text("Saved key: $maskedKey", style = FinanceType.bodyMedium, color = c.text)
        }
        FieldBox(
            label = if (maskedKey != null) "Paste a new key to replace it" else "Paste your key",
            value = text,
            onValue = { text = it },
            placeholder = "sk-ant-…",
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Done,
            ),
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                "Make one at console.anthropic.com under API keys. Your VPN needs to be on when the Consultant uses it.",
                style = FinanceType.caption,
                color = c.text3,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                "It's encrypted with a key that never leaves this phone, and left out of backups.",
                style = FinanceType.caption,
                color = c.text3,
            )
        }
    }
}

/** Lists what the Consultant has kept from earlier chats; each item can be removed. */
@Composable
private fun MemoryDialog(
    notes: List<ConsultantNoteEntity>,
    onDelete: (Long) -> Unit,
    onForgetAll: () -> Unit,
    onDone: () -> Unit,
) {
    val c = LocalFinanceColors.current
    FinanceDialog(
        title = "What it remembers",
        onDismiss = onDone,
        primaryLabel = "Done",
        primaryEnabled = true,
        onPrimary = onDone,
        secondaryLabel = if (notes.isNotEmpty()) "Forget all" else null,
        onSecondary = if (notes.isNotEmpty()) onForgetAll else null,
    ) {
        if (notes.isEmpty()) {
            Text(
                "Nothing yet. When you tell the Consultant why a purchase was needed, or agree to a plan, it keeps a short note here for later chats.",
                style = FinanceType.body,
                color = c.text2,
            )
        }
        notes.forEach { note ->
            Row(verticalAlignment = Alignment.Top) {
                Text(note.text, style = FinanceType.body.copy(fontSize = 14.sp, lineHeight = 20.sp), color = c.text, modifier = Modifier.weight(1f))
                Icon(
                    FinanceIcons.Close,
                    contentDescription = "Forget this",
                    tint = c.text3,
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .size(30.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button) { onDelete(note.id) }
                        .padding(6.dp),
                )
            }
        }
    }
}


/** What the Consultant has used, estimated from the token counts Anthropic reports with each answer. */
@Composable
private fun UsageDialog(usage: List<ApiUsageEntity>, thisMonth: LocalDate, tz: TimeZone, onDone: () -> Unit) {
    val c = LocalFinanceColors.current
    val lastMonth = remember(thisMonth) { thisMonth.minus(1, DateTimeUnit.MONTH) }
    val now = remember(usage, thisMonth) { UsageSummary.month(usage, thisMonth, tz) }
    val before = remember(usage, lastMonth) { UsageSummary.month(usage, lastMonth, tz) }
    val all = remember(usage) { UsageSummary.of(usage) }
    FinanceDialog(
        title = "Claude usage",
        onDismiss = onDone,
        primaryLabel = "Done",
        primaryEnabled = true,
        onPrimary = onDone,
    ) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(rememberCardBrush(c)).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text("${thisMonth.month.name.lowercase().replaceFirstChar { it.uppercase() }}, estimated", style = FinanceType.label, color = c.onCard.copy(alpha = 0.82f))
            Text(ClaudePricing.format(now.microDollars), style = FinanceType.figureLarge.copy(fontSize = 36.sp, lineHeight = 40.sp), color = c.onCard)
            Text(
                when (now.replies) {
                    0 -> "No answers yet this month"
                    1 -> "1 answer"
                    else -> "${now.replies} answers · about ${ClaudePricing.format(now.averageMicroDollars)} each"
                },
                style = FinanceType.caption,
                color = c.onCard.copy(alpha = 0.82f),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            UsageLine("Last month", if (before.replies == 0) "None" else "${ClaudePricing.format(before.microDollars)} · ${answers(before.replies)}")
            UsageLine("All time", if (all.replies == 0) "None" else "${ClaudePricing.format(all.microDollars)} · ${answers(all.replies)}")
            UsageLine("Read this month", "${formatTokens(now.readTokens)} tokens")
            UsageLine("  from cache", "${formatTokens(now.cacheReadTokens)} tokens")
            UsageLine("Written this month", "${formatTokens(now.outputTokens)} tokens")
        }
        Text(
            "This is the app's own estimate from the tokens Anthropic reports, at Claude Opus 5.6 prices " +
                "($4 per million tokens read, $20 per million written, cache reads $0.20). " +
                "Your real bill, and any use outside this app, is at console.anthropic.com under Usage and Billing.",
            style = FinanceType.caption,
            color = c.text3,
        )
    }
}

private fun answers(n: Int) = if (n == 1) "1 answer" else "$n answers"

@Composable
private fun UsageLine(label: String, value: String) {
    val c = LocalFinanceColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = FinanceType.label, color = if (label.startsWith(" ")) c.text3 else c.text2, modifier = Modifier.weight(1f))
        Text(value, style = FinanceType.label.copy(fontWeight = FontWeight.Medium), color = c.text)
    }
}


/** On/off switch in the app's green. */
@Composable
internal fun FinanceSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = LocalFinanceColors.current
    Switch(
        checked = checked,
        onCheckedChange = onChange,
        colors = SwitchDefaults.colors(
            checkedThumbColor = c.onFab,
            checkedTrackColor = c.fab,
            checkedBorderColor = c.fab,
            uncheckedThumbColor = c.text3,
            uncheckedTrackColor = c.background,
            uncheckedBorderColor = c.line,
        ),
    )
}
