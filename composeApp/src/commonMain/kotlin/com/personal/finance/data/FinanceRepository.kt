package com.personal.finance.data

import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import com.personal.finance.domain.EntryDraft
import com.personal.finance.domain.Ledger
import com.personal.finance.money.Money
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant

/** The one place screens read and write data. Everything is on the phone, so it all works offline. */
class FinanceRepository(
    internal val db: AppDatabase,
    private val clock: Clock = Clock.System,
) {
    private val entryDao = db.entryDao()
    private val accountDao = db.accountDao()
    private val categoryDao = db.categoryDao()
    private val settingDao = db.settingDao()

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
            bottom = CardBottom.fromKey(bottom) ?: if (oldStrip == "0") CardBottom.NONE else CardBottom.WEEKS,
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
            ),
        )
        settingDao.put(SettingEntity(KEY_LAST_ACCOUNT_ID, draft.accountId.toString()))
        return id
    }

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
    suspend fun saveAccount(id: Long?, name: String, kind: AccountKind, currentBalance: Money) {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "Give the account a name" }
        db.useWriterConnection { transactor -> transactor.immediateTransaction {
            if (id == null) {
                accountDao.insert(
                    AccountEntity(name = cleanName, kind = kind, openingBalanceFen = currentBalance.fen, sortOrder = accountDao.nextSortOrder()),
                )
            } else {
                val account = requireNotNull(accountDao.get(id)) { "Account not found" }
                val opening = Ledger.openingBalanceFor(id, entryDao.allForAccount(id), currentBalance)
                accountDao.update(account.copy(name = cleanName, kind = kind, openingBalanceFen = opening))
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
    suspend fun saveCategory(id: Long?, name: String, iconKey: String, kind: EntryType): Long {
        require(kind != EntryType.TRANSFER) { "Transfers have no category" }
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "Give the category a name" }
        return if (id == null) {
            categoryDao.insert(
                CategoryEntity(name = cleanName, iconKey = iconKey, kind = kind, sortOrder = categoryDao.nextSortOrder(kind.name)),
            )
        } else {
            val category = requireNotNull(categoryDao.get(id)) { "Category not found" }
            categoryDao.update(category.copy(name = cleanName, iconKey = iconKey))
            id
        }
    }

    /** Hidden categories leave the Add screen but keep their entries. Each kind keeps at least one. */
    suspend fun setCategoryHidden(id: Long, hidden: Boolean) {
        val category = requireNotNull(categoryDao.get(id)) { "Category not found" }
        if (hidden && !category.archived) {
            require(categoryDao.visible(category.kind.name).size > 1) { "Keep at least one ${category.kind.name.lowercase()} category" }
        }
        categoryDao.update(category.copy(archived = hidden))
    }

    /** Adds the default categories and accounts on first launch. Safe to call every launch. */
    suspend fun ensureSeeded() {
        if (categoryDao.count() == 0) categoryDao.insertAll(Defaults.categories())
        if (accountDao.count() == 0) accountDao.insertAll(Defaults.accounts())
    }

    companion object {
        const val KEY_BUDGET_FEN = "budget_fen"
        const val KEY_MONTH_START_DAY = "month_start_day"
        const val KEY_LAST_ACCOUNT_ID = "last_account_id"
        const val KEY_HOME_TOP = "home_top"
        const val KEY_HOME_BOTTOM = "home_bottom"
        const val KEY_HOME_PACE_BAR = "home_pace_bar"
        /** Read only, so choices made before the top/bottom split carry over. */
        private const val KEY_HOME_BIG_NUMBER = "home_big_number"
        private const val KEY_HOME_WEEK_STRIP = "home_week_strip"
    }
}
