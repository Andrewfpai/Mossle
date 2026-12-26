package com.personal.finance.domain

import com.personal.finance.data.AccountEntity
import com.personal.finance.data.CategoryEntity
import com.personal.finance.data.EntryEntity
import com.personal.finance.data.EntryType
import com.personal.finance.money.Money

/** What History is filtered by. Empty means "browse month by month". */
data class EntryFilter(
    val query: String = "",
    val type: EntryType? = null,
    val categoryId: Long? = null,
    val accountId: Long? = null,
) {
    val isEmpty: Boolean get() = query.isBlank() && type == null && categoryId == null && accountId == null
}

object EntrySearch {
    /**
     * Entries that pass every part of [filter]. Each word of the query must match the note,
     * the category, either account, or the amount ("16" finds ¥16.00 and ¥16.50; "16.5" only ¥16.50).
     */
    fun filter(
        entries: List<EntryEntity>,
        filter: EntryFilter,
        categories: Map<Long, CategoryEntity>,
        accounts: Map<Long, AccountEntity>,
    ): List<EntryEntity> {
        val words = filter.query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        return entries.filter { e ->
            (filter.type == null || e.type == filter.type) &&
                (filter.categoryId == null || CategoryTree.isUnder(e.categoryId, filter.categoryId, categories)) &&
                (filter.accountId == null || e.accountId == filter.accountId || e.toAccountId == filter.accountId) &&
                words.all { w -> matches(e, w, categories, accounts) }
        }
    }

    private fun matches(e: EntryEntity, word: String, categories: Map<Long, CategoryEntity>, accounts: Map<Long, AccountEntity>): Boolean {
        if (word in e.note.lowercase()) return true
        // "transport" also finds entries logged under Transport › Taxi.
        if (e.categoryId?.let { CategoryTree.label(it, categories).lowercase().contains(word) } == true) return true
        if (accounts[e.accountId]?.name?.lowercase()?.contains(word) == true) return true
        if (e.toAccountId?.let { accounts[it]?.name?.lowercase()?.contains(word) } == true) return true
        val number = word.removePrefix("¥").replace(",", "")
        val amount = Money.parse(number) ?: return false
        return if ('.' in number) e.amountFen == amount.fen else e.amountFen / 100 == amount.fen / 100
    }

    /** Totals for a list of entries: spent, came in, and how many. */
    fun totals(entries: List<EntryEntity>): Totals = Totals(
        spent = Money(entries.filter { it.type == EntryType.EXPENSE }.sumOf { it.amountFen }),
        income = Money(entries.filter { it.type == EntryType.INCOME }.sumOf { it.amountFen }),
        count = entries.size,
    )

    data class Totals(val spent: Money, val income: Money, val count: Int)
}
