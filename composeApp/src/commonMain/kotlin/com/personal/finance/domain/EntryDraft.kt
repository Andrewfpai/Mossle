package com.personal.finance.domain

import com.personal.finance.data.EntryType
import com.personal.finance.money.Money
import kotlinx.datetime.Instant

/** What the Add screen hands over to be saved. */
data class EntryDraft(
    val type: EntryType,
    val amount: Money,
    val categoryId: Long?,
    val accountId: Long?,
    val toAccountId: Long?,
    val note: String,
    val occurredAt: Instant,
    /** A transfer between currencies: what arrives in the other account, in its currency. */
    val received: Money? = null,
) {
    /** Why this can't be saved yet, in words for the user, or null if it's fine. */
    fun problem(): String? = when {
        amount.fen <= 0 -> "Enter an amount"
        accountId == null -> "Pick an account"
        type == EntryType.TRANSFER && toAccountId == null -> "Pick where the money goes"
        type == EntryType.TRANSFER && toAccountId == accountId -> "Pick two different accounts"
        type != EntryType.TRANSFER && categoryId == null -> "Pick a category"
        type == EntryType.TRANSFER && received != null && received.fen <= 0 -> "Enter what arrives"
        else -> null
    }
}
