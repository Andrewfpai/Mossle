package com.personal.finance.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.personal.finance.money.Money

enum class EntryType { EXPENSE, INCOME, TRANSFER }

enum class AccountKind { WECHAT, ALIPAY, CASH, BANK, OTHER }

@Entity(tableName = "account")
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val kind: AccountKind,
    /** What the account held before the first entry was logged, in fen. */
    val openingBalanceFen: Long = 0,
    val sortOrder: Int = 0,
    /** Archived accounts disappear from pickers but keep their old entries. */
    val archived: Boolean = false,
    /** ISO code of what the account holds (CNY, IDR, USD). Its balance and entries are in it. */
    @ColumnInfo(defaultValue = "CNY") val currency: String = "CNY",
)

@Entity(tableName = "category", indices = [Index("kind"), Index("parentId")])
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** In the user's own words, e.g. "Jajan". */
    val name: String,
    /** Which icon to draw; see CategoryIcons. */
    val iconKey: String,
    /** EXPENSE or INCOME (transfers have no category). */
    val kind: EntryType,
    val sortOrder: Int = 0,
    val archived: Boolean = false,
    /**
     * The main category this one sits inside (Taxi inside Transport), or null for a main category.
     * Only two levels: a subcategory never has its own subcategories.
     */
    @ColumnInfo(defaultValue = "NULL") val parentId: Long? = null,
) {
    val isMain: Boolean get() = parentId == null
}

/**
 * One logged expense, income or transfer.
 *
 * The amount is always positive; [type] says which way the money went.
 * Expenses and income have a category; transfers have [toAccountId] instead and never count as spending.
 */
@Entity(
    tableName = "entry",
    foreignKeys = [
        ForeignKey(entity = AccountEntity::class, parentColumns = ["id"], childColumns = ["accountId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = AccountEntity::class, parentColumns = ["id"], childColumns = ["toAccountId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = CategoryEntity::class, parentColumns = ["id"], childColumns = ["categoryId"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [Index("occurredAt"), Index("accountId"), Index("toAccountId"), Index("categoryId")],
)
data class EntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: EntryType,
    val amountFen: Long,
    val categoryId: Long?,
    /** The account the money left (expense, transfer) or arrived in (income). */
    val accountId: Long,
    val toAccountId: Long?,
    /** Note or shop name. The Consultant reads this to judge a purchase. */
    val note: String,
    /** When it happened, epoch milliseconds (UTC). */
    val occurredAt: Long,
    val createdAt: Long,
    val updatedAt: Long,
    /**
     * For a transfer between accounts in different currencies: what arrived, in the receiving
     * account's currency (Rp1,000,000 out, ¥450 in). Null when it's the same as [amountFen].
     */
    @ColumnInfo(defaultValue = "NULL") val toAmountFen: Long? = null,
) {
    val amount: Money get() = Money(amountFen)

    /** What the receiving account got from a transfer. */
    val receivedFen: Long get() = toAmountFen ?: amountFen
}

@Entity(tableName = "setting")
data class SettingEntity(
    @PrimaryKey val key: String,
    val value: String,
)

/**
 * One message in a chat with the Consultant, stored exactly as it was sent to Claude so later turns
 * can replay the conversation unchanged (the API checks that earlier turns were not edited).
 */
@Entity(tableName = "chat_message", indices = [Index("conversationId")])
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val conversationId: Long,
    val role: ChatRole,
    /** USER: the question. CONTEXT: the money summary Claude read. ASSISTANT: the reply's JSON text. */
    val text: String,
    /** ASSISTANT only: the response's full `content` array, replayed as-is on later turns. */
    val contentJson: String? = null,
    /** ASSISTANT only: the user tapped "Use this plan". */
    val planAccepted: Boolean = false,
    val createdAt: Long,
)

enum class ChatRole { USER, CONTEXT, ASSISTANT }

/** Something the user told the Consultant that it should remember in later chats. */
@Entity(tableName = "consultant_note")
data class ConsultantNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    val createdAt: Long,
    /** The reply that saved it, so the chat can show "Remembered" under that reply with Undo. Null for older notes and plans. */
    @ColumnInfo(defaultValue = "NULL") val messageId: Long? = null,
)

enum class Repeat { DAILY, WEEKLY, MONTHLY, YEARLY }

/**
 * An entry that comes back on a schedule, like rent or a phone plan. The app logs each one on its
 * day by itself ([nextDate]); the entries it made are ordinary entries the user can change or delete.
 */
@Entity(
    tableName = "repeating",
    foreignKeys = [
        ForeignKey(entity = AccountEntity::class, parentColumns = ["id"], childColumns = ["accountId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = AccountEntity::class, parentColumns = ["id"], childColumns = ["toAccountId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = CategoryEntity::class, parentColumns = ["id"], childColumns = ["categoryId"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [Index("accountId"), Index("toAccountId"), Index("categoryId")],
)
data class RepeatingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: EntryType,
    val amountFen: Long,
    val categoryId: Long?,
    val accountId: Long,
    val toAccountId: Long?,
    val note: String,
    val repeat: Repeat,
    /** The first day it happened, as an ISO date (2026-12-26). Monthly and yearly ones keep its day of the month. */
    val startDate: String,
    /** The next day an entry is due, as an ISO date. */
    val nextDate: String,
    /** The time of day each entry gets, in minutes after midnight. */
    val minuteOfDay: Int,
    val createdAt: Long,
    /** Same as [EntryEntity.toAmountFen]. */
    @ColumnInfo(defaultValue = "NULL") val toAmountFen: Long? = null,
) {
    val amount: Money get() = Money(amountFen)
}

/**
 * One day's exchange rate: how many units of [currency] one euro bought on [day] (days since
 * 1970-01-01), from the European Central Bank. Only working days have rates; a weekend uses Friday's.
 * Not backed up: they can always be downloaded again.
 */
@Entity(tableName = "fx_rate", primaryKeys = ["currency", "day"])
data class FxRateEntity(
    val currency: String,
    val day: Int,
    val perEur: Double,
)

/**
 * One chat with the Consultant, for the chat list. [id] is the conversationId its messages carry.
 * The title starts as the first question and can be renamed.
 */
@Entity(tableName = "conversation", indices = [Index("sectionId"), Index("updatedAt")])
data class ConversationEntity(
    @PrimaryKey val id: Long,
    val title: String,
    /** The section (folder) it is filed under, or null. */
    val sectionId: Long? = null,
    val createdAt: Long,
    /** When the last question was asked; the list shows the most recent first. */
    val updatedAt: Long,
)

/** A section the user files chats under, like a folder. */
@Entity(tableName = "chat_section")
data class ChatSectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val sortOrder: Int = 0,
)

/**
 * The tokens one Claude answer used, as the API reported them. Kept when a chat is deleted,
 * because the money was still spent. Cost is estimated from these with [com.personal.finance.consultant.ClaudePricing].
 */
@Entity(tableName = "api_usage", indices = [Index("createdAt")])
data class ApiUsageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val conversationId: Long,
    /** The model that answered (a fallback model can answer instead of the one asked for). */
    val model: String,
    val inputTokens: Long,
    val outputTokens: Long,
    val cacheReadTokens: Long,
    val cacheWriteTokens: Long,
    val createdAt: Long,
)
