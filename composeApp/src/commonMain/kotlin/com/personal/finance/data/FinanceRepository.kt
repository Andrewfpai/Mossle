package com.personal.finance.data

import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import com.personal.finance.consultant.ClaudeEffort
import com.personal.finance.consultant.ClaudeModel
import com.personal.finance.domain.EntryDraft
import com.personal.finance.domain.Fx
import com.personal.finance.domain.Ledger
import com.personal.finance.domain.RateBook
import com.personal.finance.money.Currencies
import com.personal.finance.money.Currency
import com.personal.finance.domain.RepeatSchedule
import com.personal.finance.money.Money
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

/** The one place screens read and write data. Everything is on the phone, so it all works offline. */
class FinanceRepository(
    internal val db: AppDatabase,
    private val clock: Clock = Clock.System,
) {
    private val entryDao = db.entryDao()
    private val accountDao = db.accountDao()
    private val categoryDao = db.categoryDao()
    private val settingDao = db.settingDao()
    private val repeatingDao = db.repeatingDao()

    /** Repeating entries, the next one due first. */
    val repeating: Flow<List<RepeatingEntity>> = repeatingDao.observeAll()

    /** Includes archived accounts, so old entries can still show their account name. */
    val allAccounts: Flow<List<AccountEntity>> = accountDao.observeAll()

    /** Includes archived categories, for the same reason. */
    val allCategories: Flow<List<CategoryEntity>> = categoryDao.observeAll()

    /** Monthly spending budget, or null if none is set yet. */
    val monthlyBudget: Flow<Money?> =
        settingDao.observe(KEY_BUDGET_FEN).map { value -> value?.toLongOrNull()?.let(::Money) }

    /** Day of the month the budget month starts on (1–31). */
    val monthStartDay: Flow<Int> =
        settingDao.observe(KEY_MONTH_START_DAY).map { value -> value?.toIntOrNull()?.takeIf { it in 1..31 } ?: 1 }

    /** Totals, the budget and reports are in this currency. */
    val mainCurrency: Flow<Currency> = settingDao.observe(KEY_MAIN_CURRENCY).map { Currencies.of(it ?: Currencies.CNY.code) }

    suspend fun mainCurrencyCode(): String = settingDao.get(KEY_MAIN_CURRENCY) ?: Currencies.CNY.code

    suspend fun setMainCurrency(currency: Currency) = settingDao.put(SettingEntity(KEY_MAIN_CURRENCY, currency.code))

    /** Converts amounts into the main currency, with every downloaded rate. */
    fun fx(tz: TimeZone): Flow<Fx> = combine(mainCurrency, allAccounts, db.rateDao().observeAll()) { main, accounts, rates ->
        Fx(main, accounts.associate { it.id to Currencies.of(it.currency) }, RateBook(rates)) { e ->
            Instant.fromEpochMilliseconds(e.occurredAt).toLocalDateTime(tz).date
        }
    }

    /** Every currency in use (accounts and the main one), to know when new rates are needed. */
    val currencyCodes: Flow<Set<String>> =
        combine(mainCurrency, allAccounts) { main, accounts -> accounts.map { it.currency }.toSet() + main.code }.distinctUntilChanged()

    internal suspend fun setting(key: String): String? = settingDao.get(key)

    internal suspend fun putSetting(key: String, value: String) = settingDao.put(SettingEntity(key, value))

    /** Which Claude model the Consultant uses, and how much it thinks. Chosen in Settings. */
    val claudeModel: Flow<ClaudeModel> = settingDao.observe(KEY_CLAUDE_MODEL).map(ClaudeModel::fromId)

    val claudeEffort: Flow<ClaudeEffort> = settingDao.observe(KEY_CLAUDE_EFFORT).map(ClaudeEffort::fromKey)

    suspend fun setClaudeModel(model: ClaudeModel) = settingDao.put(SettingEntity(KEY_CLAUDE_MODEL, model.id))

    suspend fun setClaudeEffort(effort: ClaudeEffort) = settingDao.put(SettingEntity(KEY_CLAUDE_EFFORT, effort.key))

    /** The account used last, so the Add screen can pick it again. */
    val lastAccountId: Flow<Long?> =
        settingDao.observe(KEY_LAST_ACCOUNT_ID).map { it?.toLongOrNull() }

    /**
     * How the Home card looks. Read from several settings, each saved on its own.
     * Older choices (a "Big number" of Spent, the weekly strip turned off) carry over.
     */
    val homeCardSettings: Flow<HomeCardSettings> = combine(
        settingDao.observe(KEY_HOME_TOP),
        settingDao.observe(KEY_HOME_BOTTOM),
        settingDao.observe(KEY_HOME_PACE_BAR),
        settingDao.observe(KEY_HOME_BIG_NUMBER),
        settingDao.observe(KEY_HOME_WEEK_STRIP),
    ) { top, bottom, pace, oldBig, oldStrip ->
        HomeCardSettings(
            top = CardTop.fromKey(top) ?: if (oldBig == "spent") CardTop.SPENT else CardTop.LEFT,
            bottom = CardBottom.fromKey(bottom) ?: if (oldStrip == "0") CardBottom.NONE else CardBottom.CATEGORIES,
            showPaceBar = pace != "0",
        )
    }

    suspend fun setHomeTop(top: CardTop) = settingDao.put(SettingEntity(KEY_HOME_TOP, top.key))

    suspend fun setHomeBottom(bottom: CardBottom) = settingDao.put(SettingEntity(KEY_HOME_BOTTOM, bottom.key))

    suspend fun setHomePaceBar(show: Boolean) = settingDao.put(SettingEntity(KEY_HOME_PACE_BAR, if (show) "1" else "0"))

    fun entriesBetween(from: Instant, toExclusive: Instant): Flow<List<EntryEntity>> =
        entryDao.observeBetween(from.toEpochMilliseconds(), toExclusive.toEpochMilliseconds())

    val allEntries: Flow<List<EntryEntity>> = entryDao.observeAll()

    suspend fun addEntry(draft: EntryDraft): Long {
        val problem = draft.problem()
        require(problem == null) { problem.orEmpty() }
        val now = clock.now().toEpochMilliseconds()
        val isTransfer = draft.type == EntryType.TRANSFER
        val id = entryDao.insert(
            EntryEntity(
                type = draft.type,
                amountFen = draft.amount.fen,
                categoryId = if (isTransfer) null else draft.categoryId,
                accountId = draft.accountId!!,
                toAccountId = if (isTransfer) draft.toAccountId else null,
                note = draft.note.trim(),
                occurredAt = draft.occurredAt.toEpochMilliseconds(),
                createdAt = now,
                updatedAt = now,
                toAmountFen = if (isTransfer) draft.received?.fen else null,
            ),
        )
        settingDao.put(SettingEntity(KEY_LAST_ACCOUNT_ID, draft.accountId.toString()))
        return id
    }

    /**
     * Saves [draft] as a new entry that repeats from its day on. If that day is in the past, the
     * entries it would have made since then are logged straight away.
     */
    suspend fun addRepeatingEntry(draft: EntryDraft, repeat: Repeat, tz: TimeZone): Long {
        val id = addEntry(draft)
        val at = draft.occurredAt.toLocalDateTime(tz)
        val isTransfer = draft.type == EntryType.TRANSFER
        repeatingDao.insert(
            RepeatingEntity(
                type = draft.type,
                amountFen = draft.amount.fen,
                categoryId = if (isTransfer) null else draft.categoryId,
                accountId = draft.accountId!!,
                toAccountId = if (isTransfer) draft.toAccountId else null,
                note = draft.note.trim(),
                repeat = repeat,
                startDate = at.date.toString(),
                nextDate = RepeatSchedule.nextAfter(at.date, repeat, at.date).toString(),
                minuteOfDay = at.hour * 60 + at.minute,
                createdAt = clock.now().toEpochMilliseconds(),
                toAmountFen = if (isTransfer) draft.received?.fen else null,
            ),
        )
        logDueRepeating(tz)
        return id
    }

    /**
     * Logs every repeating entry that is due by today. Safe to call often: each rule moves on to its
     * next day in the same transaction, so nothing is logged twice. Returns how many were logged.
     */
    suspend fun logDueRepeating(tz: TimeZone): Int {
        val today = clock.now().toLocalDateTime(tz).date
        return db.useWriterConnection { transactor ->
            transactor.immediateTransaction {
                var logged = 0
                for (rule in repeatingDao.due(today.toString())) {
                    val start = LocalDate.parse(rule.startDate)
                    val days = RepeatSchedule.dueDates(start, rule.repeat, LocalDate.parse(rule.nextDate), today)
                    val time = LocalTime(rule.minuteOfDay / 60, rule.minuteOfDay % 60)
                    val now = clock.now().toEpochMilliseconds()
                    for (day in days) {
                        entryDao.insert(
                            EntryEntity(
                                type = rule.type,
                                amountFen = rule.amountFen,
                                categoryId = rule.categoryId,
                                accountId = rule.accountId,
                                toAccountId = rule.toAccountId,
                                note = rule.note,
                                occurredAt = LocalDateTime(day, time).toInstant(tz).toEpochMilliseconds(),
                                createdAt = now,
                                updatedAt = now,
                                toAmountFen = rule.toAmountFen,
                            ),
                        )
                    }
                    val last = days.lastOrNull() ?: continue
                    repeatingDao.update(rule.copy(nextDate = RepeatSchedule.nextAfter(start, rule.repeat, last).toString()))
                    logged += days.size
                }
                logged
            }
        }
    }

    /** Stops a repeating entry. The entries it already logged stay. */
    suspend fun stopRepeating(id: Long) = repeatingDao.delete(id)

    suspend fun entry(id: Long): EntryEntity? = entryDao.get(id)

    /** Saves changes to an entry. When it was made stays as it was; only [EntryDraft.occurredAt] moves it. */
    suspend fun updateEntry(id: Long, draft: EntryDraft) {
        val problem = draft.problem()
        require(problem == null) { problem.orEmpty() }
        val old = entryDao.get(id) ?: error("This entry was deleted")
        val isTransfer = draft.type == EntryType.TRANSFER
        entryDao.update(
            old.copy(
                type = draft.type,
                amountFen = draft.amount.fen,
                categoryId = if (isTransfer) null else draft.categoryId,
                accountId = draft.accountId!!,
                toAccountId = if (isTransfer) draft.toAccountId else null,
                note = draft.note.trim(),
                occurredAt = draft.occurredAt.toEpochMilliseconds(),
                updatedAt = clock.now().toEpochMilliseconds(),
                toAmountFen = if (isTransfer) draft.received?.fen else null,
            ),
        )
    }

    suspend fun deleteEntry(id: Long) {
        entryDao.get(id)?.let { entryDao.delete(it) }
    }

    suspend fun setMonthlyBudget(budget: Money) =
        settingDao.put(SettingEntity(KEY_BUDGET_FEN, budget.fen.toString()))

    suspend fun clearMonthlyBudget() = settingDao.remove(KEY_BUDGET_FEN)

    suspend fun setMonthStartDay(day: Int) {
        require(day in 1..31)
        settingDao.put(SettingEntity(KEY_MONTH_START_DAY, day.toString()))
    }

    /**
     * Adds an account ([id] null) or edits one. [currentBalance] is what the account holds right now;
     * the opening balance is worked out from it so the entries already logged stay untouched.
     */
    suspend fun saveAccount(id: Long?, name: String, kind: AccountKind, currentBalance: Money, currency: Currency = Currencies.CNY) {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "Give the account a name" }
        db.useWriterConnection { transactor -> transactor.immediateTransaction {
            if (id == null) {
                accountDao.insert(
                    AccountEntity(name = cleanName, kind = kind, openingBalanceFen = currentBalance.fen, sortOrder = accountDao.nextSortOrder(), currency = currency.code),
                )
            } else {
                val account = requireNotNull(accountDao.get(id)) { "Account not found" }
                val opening = Ledger.openingBalanceFor(id, entryDao.allForAccount(id), currentBalance)
                accountDao.update(account.copy(name = cleanName, kind = kind, openingBalanceFen = opening, currency = currency.code))
            }
        } }
    }

    /** Hidden accounts leave the pickers but keep their entries. At least one account always stays. */
    suspend fun setAccountHidden(id: Long, hidden: Boolean) {
        val account = requireNotNull(accountDao.get(id)) { "Account not found" }
        if (hidden && !account.archived) {
            require(accountDao.visible().size > 1) { "Keep at least one account" }
        }
        accountDao.update(account.copy(archived = hidden))
    }

    /** Adds a category ([id] null) or renames one / changes its icon. Returns the category's id. */
    /**
     * Adds or changes a category. [parentId] puts it inside a main category (Taxi inside Transport);
     * null makes it a main category. A category that has subcategories stays a main one.
     */
    suspend fun saveCategory(id: Long?, name: String, iconKey: String, kind: EntryType, parentId: Long? = null): Long {
        require(kind != EntryType.TRANSFER) { "Transfers have no category" }
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "Give the category a name" }
        if (parentId != null) {
            val parent = requireNotNull(categoryDao.get(parentId)) { "Category not found" }
            require(parent.id != id && parent.isMain && parent.kind == kind) { "Choose a main ${kind.name.lowercase()} category" }
            if (id != null) require(categoryDao.children(id).isEmpty()) { "It has its own subcategories, so it stays a main category" }
        }
        return if (id == null) {
            categoryDao.insert(
                CategoryEntity(name = cleanName, iconKey = iconKey, kind = kind, sortOrder = categoryDao.nextSortOrder(kind.name), parentId = parentId),
            )
        } else {
            val category = requireNotNull(categoryDao.get(id)) { "Category not found" }
            if (category.isMain && parentId != null && !category.archived) {
                require(categoryDao.visibleMains(kind.name).any { it.id != id }) { "Keep at least one main ${kind.name.lowercase()} category" }
            }
            categoryDao.update(category.copy(name = cleanName, iconKey = iconKey, parentId = parentId))
            id
        }
    }

    /** Hidden categories leave the Add screen but keep their entries. Each kind keeps at least one main one. */
    suspend fun setCategoryHidden(id: Long, hidden: Boolean) {
        val category = requireNotNull(categoryDao.get(id)) { "Category not found" }
        if (hidden && !category.archived && category.isMain) {
            require(categoryDao.visibleMains(category.kind.name).size > 1) { "Keep at least one ${category.kind.name.lowercase()} category" }
        }
        categoryDao.update(category.copy(archived = hidden))
    }

    /** How many entries (and repeating entries) use a category, or its subcategories, to warn before deleting it. */
    suspend fun categoryUse(id: Long): CategoryUse {
        val ids = listOf(id) + categoryDao.children(id).map { it.id }
        return CategoryUse(ids.sumOf { categoryDao.entryCount(it) }, ids.sumOf { categoryDao.repeatingCount(it) }, subcategories = ids.size - 1)
    }

    /**
     * Deletes a category. If entries use it, they (and any repeating entries) move to [moveTo] first,
     * so no entry is left without a category. Each kind keeps at least one category.
     */
    suspend fun deleteCategory(id: Long, moveTo: Long?) {
        db.useWriterConnection { transactor -> transactor.immediateTransaction {
            val category = requireNotNull(categoryDao.get(id)) { "Category not found" }
            if (category.isMain) {
                require(categoryDao.visibleMains(category.kind.name).any { it.id != id }) { "Keep at least one ${category.kind.name.lowercase()} category" }
            }
            // A main category goes with its subcategories; their entries move too.
            val ids = listOf(id) + categoryDao.children(id).map { it.id }
            val used = ids.any { categoryDao.entryCount(it) + categoryDao.repeatingCount(it) > 0 }
            if (used) {
                val target = requireNotNull(moveTo?.let { categoryDao.get(it) }) { "Choose where its entries go" }
                require(target.id !in ids && target.kind == category.kind) { "Choose another ${category.kind.name.lowercase()} category" }
                ids.forEach {
                    categoryDao.moveEntries(it, target.id)
                    categoryDao.moveRepeating(it, target.id)
                }
            }
            ids.reversed().forEach { categoryDao.delete(it) }
        } }
    }

    /** Adds a ready-made category (inside [parentId], if given), at the end of its list. Returns its id. */
    suspend fun addCategoryTemplate(template: CategoryTemplate, kind: EntryType, parentId: Long? = null): Long =
        saveCategory(null, template.name, template.iconKey, kind, parentId)

    /** Adds the default categories and accounts on first launch. Safe to call every launch. */
    suspend fun ensureSeeded() {
        if (categoryDao.count() == 0) categoryDao.insertAll(Defaults.categories())
        if (accountDao.count() == 0) accountDao.insertAll(Defaults.accounts())
    }

    companion object {
        const val KEY_BUDGET_FEN = "budget_fen"
        const val KEY_MONTH_START_DAY = "month_start_day"
        const val KEY_LAST_ACCOUNT_ID = "last_account_id"
        const val KEY_MAIN_CURRENCY = "main_currency"
        const val KEY_CLAUDE_MODEL = "claude_model"
        const val KEY_CLAUDE_EFFORT = "claude_effort"
        const val KEY_HOME_TOP = "home_top"
        const val KEY_HOME_BOTTOM = "home_bottom"
        const val KEY_HOME_PACE_BAR = "home_pace_bar"
        /** Read only, so choices made before the top/bottom split carry over. */
        private const val KEY_HOME_BIG_NUMBER = "home_big_number"
        private const val KEY_HOME_WEEK_STRIP = "home_week_strip"
    }
}

data class CategoryUse(val entries: Int, val repeating: Int, val subcategories: Int = 0) {
    val inUse: Boolean get() = entries > 0 || repeating > 0
}
