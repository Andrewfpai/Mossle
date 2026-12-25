package com.personal.finance.domain

import com.personal.finance.data.AccountEntity
import com.personal.finance.data.AccountKind
import com.personal.finance.data.CategoryEntity
import com.personal.finance.data.EntryEntity
import com.personal.finance.data.EntryType
import kotlin.test.Test
import kotlin.test.assertEquals

class EntrySearchTest {
    private val food = CategoryEntity(id = 1, name = "Food", iconKey = "food", kind = EntryType.EXPENSE)
    private val jajan = CategoryEntity(id = 2, name = "Jajan", iconKey = "jajan", kind = EntryType.EXPENSE)
    private val wechat = AccountEntity(id = 1, name = "WeChat Pay", kind = AccountKind.WECHAT)
    private val cash = AccountEntity(id = 2, name = "Cash", kind = AccountKind.CASH)
    private val categories = listOf(food, jajan).associateBy { it.id }
    private val accounts = listOf(wechat, cash).associateBy { it.id }

    private fun entry(id: Long, fen: Long, note: String, category: Long? = 1, account: Long = 1, type: EntryType = EntryType.EXPENSE, to: Long? = null) =
        EntryEntity(id = id, type = type, amountFen = fen, categoryId = category, accountId = account, toAccountId = to, note = note, occurredAt = id, createdAt = 0, updatedAt = 0)

    private val all = listOf(
        entry(1, 1600, "Milk tea", category = 2),
        entry(2, 1650, "Milk tea large", category = 2, account = 2),
        entry(3, 3000, "Malatang"),
        entry(4, 50000, "Top up", category = null, type = EntryType.TRANSFER, to = 2),
    )

    private fun ids(filter: EntryFilter) = EntrySearch.filter(all, filter, categories, accounts).map { it.id }

    @Test
    fun wordsMatchNoteCategoryAndAccount() {
        assertEquals(listOf(1L, 2L), ids(EntryFilter(query = "milk")))
        assertEquals(listOf(1L, 2L), ids(EntryFilter(query = "jajan")))
        assertEquals(listOf(2L, 4L), ids(EntryFilter(query = "cash")))
        assertEquals(listOf(2L), ids(EntryFilter(query = "tea cash")))
    }

    @Test
    fun amountsMatchWholeYuanOrExactly() {
        assertEquals(listOf(1L, 2L), ids(EntryFilter(query = "16")))
        assertEquals(listOf(2L), ids(EntryFilter(query = "16.5")))
        assertEquals(listOf(4L), ids(EntryFilter(query = "¥500")))
    }

    @Test
    fun filtersCombine() {
        assertEquals(listOf(4L), ids(EntryFilter(type = EntryType.TRANSFER)))
        assertEquals(listOf(2L, 4L), ids(EntryFilter(accountId = 2)))
        assertEquals(listOf(2L), ids(EntryFilter(accountId = 2, categoryId = 2)))
        assertEquals(true, EntryFilter().isEmpty)
    }

    @Test
    fun totalsCountSpendingAndIncomeOnly() {
        val t = EntrySearch.totals(all)
        assertEquals(1600L + 1650 + 3000, t.spent.fen)
        assertEquals(0L, t.income.fen)
        assertEquals(4, t.count)
    }
}
