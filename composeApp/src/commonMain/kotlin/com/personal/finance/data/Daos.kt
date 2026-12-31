package com.personal.finance.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface EntryDao {
    /** Entries with from <= occurredAt < to, newest first. */
    @Query("SELECT * FROM entry WHERE occurredAt >= :fromMillis AND occurredAt < :toMillis ORDER BY occurredAt DESC, id DESC")
    fun observeBetween(fromMillis: Long, toMillis: Long): Flow<List<EntryEntity>>

    @Query("SELECT * FROM entry ORDER BY occurredAt DESC, id DESC")
    fun observeAll(): Flow<List<EntryEntity>>

    /** When the oldest entry happened, or null if there are none. */
    @Query("SELECT MIN(occurredAt) FROM entry")
    suspend fun earliestOccurredAt(): Long?

    @Query("SELECT * FROM entry WHERE id = :id")
    suspend fun get(id: Long): EntryEntity?

    /** Every entry that moved money in or out of one account. */
    @Query("SELECT * FROM entry WHERE accountId = :accountId OR toAccountId = :accountId")
    suspend fun allForAccount(accountId: Long): List<EntryEntity>

    @Insert
    suspend fun insert(entry: EntryEntity): Long

    @Update
    suspend fun update(entry: EntryEntity)

    @Delete
    suspend fun delete(entry: EntryEntity)
}

@Dao
interface AccountDao {
    @Query("SELECT * FROM account ORDER BY sortOrder, id")
    fun observeAll(): Flow<List<AccountEntity>>

    @Query("SELECT COUNT(*) FROM account")
    suspend fun count(): Int

    @Query("SELECT * FROM account WHERE id = :id")
    suspend fun get(id: Long): AccountEntity?

    @Query("SELECT * FROM account WHERE archived = 0")
    suspend fun visible(): List<AccountEntity>

    @Query("SELECT * FROM account")
    suspend fun all(): List<AccountEntity>

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM account")
    suspend fun nextSortOrder(): Int

    @Insert
    suspend fun insert(account: AccountEntity): Long

    @Insert
    suspend fun insertAll(accounts: List<AccountEntity>): List<Long>

    @Update
    suspend fun update(account: AccountEntity)
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM category ORDER BY sortOrder, id")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT COUNT(*) FROM category")
    suspend fun count(): Int

    @Query("SELECT * FROM category WHERE id = :id")
    suspend fun get(id: Long): CategoryEntity?

    @Query("SELECT * FROM category WHERE kind = :kind AND archived = 0")
    suspend fun visible(kind: String): List<CategoryEntity>

    @Query("SELECT * FROM category WHERE kind = :kind AND archived = 0 AND parentId IS NULL")
    suspend fun visibleMains(kind: String): List<CategoryEntity>

    @Query("SELECT * FROM category WHERE parentId = :id")
    suspend fun children(id: Long): List<CategoryEntity>

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM category WHERE kind = :kind")
    suspend fun nextSortOrder(kind: String): Int

    @Insert
    suspend fun insert(category: CategoryEntity): Long

    @Insert
    suspend fun insertAll(categories: List<CategoryEntity>): List<Long>

    @Update
    suspend fun update(category: CategoryEntity)

    @Query("SELECT COUNT(*) FROM entry WHERE categoryId = :id")
    suspend fun entryCount(id: Long): Int

    @Query("SELECT COUNT(*) FROM repeating WHERE categoryId = :id")
    suspend fun repeatingCount(id: Long): Int

    @Query("UPDATE entry SET categoryId = :to WHERE categoryId = :from")
    suspend fun moveEntries(from: Long, to: Long)

    @Query("UPDATE repeating SET categoryId = :to WHERE categoryId = :from")
    suspend fun moveRepeating(from: Long, to: Long)

    @Query("DELETE FROM category WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface SettingDao {
    @Query("SELECT value FROM setting WHERE `key` = :key")
    fun observe(key: String): Flow<String?>

    @Query("SELECT value FROM setting WHERE `key` = :key")
    suspend fun get(key: String): String?

    @Upsert
    suspend fun put(setting: SettingEntity)

    @Query("DELETE FROM setting WHERE `key` = :key")
    suspend fun remove(key: String)
}

@Dao
interface ChatDao {
    @Query("SELECT * FROM chat_message WHERE conversationId = :conversationId ORDER BY id")
    fun observeConversation(conversationId: Long): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_message WHERE conversationId = :conversationId ORDER BY id")
    suspend fun conversation(conversationId: Long): List<ChatMessageEntity>

    @Query("SELECT * FROM chat_message WHERE id = :id")
    suspend fun get(id: Long): ChatMessageEntity?

    @Insert
    suspend fun insert(message: ChatMessageEntity): Long

    @Update
    suspend fun update(message: ChatMessageEntity)

    @Query("DELETE FROM chat_message WHERE id IN (:ids)")
    suspend fun delete(ids: List<Long>)
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM consultant_note ORDER BY id")
    fun observeAll(): Flow<List<ConsultantNoteEntity>>

    @Query("SELECT * FROM consultant_note ORDER BY id")
    suspend fun all(): List<ConsultantNoteEntity>

    @Insert
    suspend fun insert(note: ConsultantNoteEntity): Long

    @Query("DELETE FROM consultant_note WHERE id = :id")
    suspend fun delete(id: Long)

    /** Notes saved by replies in one chat, for the "Remembered" lines under them. */
    @Query("SELECT * FROM consultant_note WHERE messageId IN (SELECT id FROM chat_message WHERE conversationId = :conversationId) ORDER BY id")
    fun observeForConversation(conversationId: Long): Flow<List<ConsultantNoteEntity>>

    @Query("DELETE FROM consultant_note")
    suspend fun deleteAll()
}

@Dao
interface RepeatingDao {
    @Query("SELECT * FROM repeating ORDER BY nextDate, id")
    fun observeAll(): Flow<List<RepeatingEntity>>

    @Query("SELECT * FROM repeating WHERE nextDate <= :today ORDER BY nextDate, id")
    suspend fun due(today: String): List<RepeatingEntity>

    @Insert
    suspend fun insert(rule: RepeatingEntity): Long

    @Update
    suspend fun update(rule: RepeatingEntity)

    @Query("DELETE FROM repeating WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface ConversationDao {
    @Query("SELECT * FROM conversation ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversation WHERE id = :id")
    suspend fun get(id: Long): ConversationEntity?

    @Query("SELECT * FROM conversation WHERE id = :id")
    fun observe(id: Long): Flow<ConversationEntity?>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(conversation: ConversationEntity)

    @Update
    suspend fun update(conversation: ConversationEntity)

    @Query("DELETE FROM conversation WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM chat_message WHERE conversationId = :id")
    suspend fun deleteMessages(id: Long)

    /** Chats that have messages but no row yet (made before the chat list existed). */
    @Query("SELECT DISTINCT conversationId FROM chat_message WHERE conversationId NOT IN (SELECT id FROM conversation)")
    suspend fun missingIds(): List<Long>

    @Query("SELECT * FROM chat_message WHERE conversationId = :id AND role = 'USER' ORDER BY id LIMIT 1")
    suspend fun firstQuestion(id: Long): ChatMessageEntity?

    @Query("SELECT MAX(createdAt) FROM chat_message WHERE conversationId = :id")
    suspend fun lastActivity(id: Long): Long?

    @Query("SELECT * FROM chat_section ORDER BY sortOrder, id")
    fun observeSections(): Flow<List<ChatSectionEntity>>

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM chat_section")
    suspend fun nextSectionOrder(): Int

    @Insert
    suspend fun insertSection(section: ChatSectionEntity): Long

    @Update
    suspend fun updateSection(section: ChatSectionEntity)

    @Query("SELECT * FROM chat_section WHERE id = :id")
    suspend fun section(id: Long): ChatSectionEntity?

    @Query("DELETE FROM chat_section WHERE id = :id")
    suspend fun deleteSection(id: Long)

    /** When a section is deleted its chats stay, filed under no section. */
    @Query("UPDATE conversation SET sectionId = NULL WHERE sectionId = :sectionId")
    suspend fun unfile(sectionId: Long)
}

@Dao
interface UsageDao {
    @Query("SELECT * FROM api_usage ORDER BY createdAt")
    fun observeAll(): Flow<List<ApiUsageEntity>>

    @Insert
    suspend fun insert(usage: ApiUsageEntity): Long
}

/** Reads and replaces everything at once, for backups. */
@Dao
interface BackupDao {
    @Query("SELECT * FROM account ORDER BY id") suspend fun accounts(): List<AccountEntity>
    @Query("SELECT * FROM category ORDER BY id") suspend fun categories(): List<CategoryEntity>
    @Query("SELECT * FROM entry ORDER BY id") suspend fun entries(): List<EntryEntity>
    @Query("SELECT * FROM setting ORDER BY `key`") suspend fun settings(): List<SettingEntity>
    @Query("SELECT * FROM chat_message ORDER BY id") suspend fun messages(): List<ChatMessageEntity>
    @Query("SELECT * FROM consultant_note ORDER BY id") suspend fun notes(): List<ConsultantNoteEntity>
    @Query("SELECT * FROM conversation ORDER BY id") suspend fun conversations(): List<ConversationEntity>
    @Query("SELECT * FROM chat_section ORDER BY id") suspend fun sections(): List<ChatSectionEntity>
    @Query("SELECT * FROM api_usage ORDER BY id") suspend fun usage(): List<ApiUsageEntity>
    @Query("SELECT * FROM repeating ORDER BY id") suspend fun repeating(): List<RepeatingEntity>

    /**
     * Emits whenever any backed-up table changes (Room re-runs a query when a table it reads is written).
     * The number itself means nothing.
     */
    @Query(
        "SELECT (SELECT COUNT(*) FROM entry) + (SELECT COUNT(*) FROM account) + (SELECT COUNT(*) FROM category)" +
            " + (SELECT COUNT(*) FROM setting) + (SELECT COUNT(*) FROM chat_message) + (SELECT COUNT(*) FROM consultant_note)" +
            " + (SELECT COUNT(*) FROM conversation) + (SELECT COUNT(*) FROM chat_section) + (SELECT COUNT(*) FROM api_usage)" +
            " + (SELECT COUNT(*) FROM repeating)",
    )
    fun changes(): Flow<Long>

    @Query("DELETE FROM entry") suspend fun clearEntries()
    @Query("DELETE FROM account") suspend fun clearAccounts()
    @Query("DELETE FROM category") suspend fun clearCategories()
    @Query("DELETE FROM setting WHERE `key` NOT LIKE 'backup_%'") suspend fun clearSettings()
    @Query("DELETE FROM chat_message") suspend fun clearMessages()
    @Query("DELETE FROM consultant_note") suspend fun clearNotes()
    @Query("DELETE FROM conversation") suspend fun clearConversations()
    @Query("DELETE FROM chat_section") suspend fun clearSections()
    @Query("DELETE FROM api_usage") suspend fun clearUsage()
    @Query("DELETE FROM repeating") suspend fun clearRepeating()

    @Insert suspend fun insertAccounts(list: List<AccountEntity>)
    @Insert suspend fun insertCategories(list: List<CategoryEntity>)
    @Insert suspend fun insertEntries(list: List<EntryEntity>)
    @Upsert suspend fun upsertSettings(list: List<SettingEntity>)
    @Insert suspend fun insertMessages(list: List<ChatMessageEntity>)
    @Insert suspend fun insertNotes(list: List<ConsultantNoteEntity>)
    @Insert suspend fun insertConversations(list: List<ConversationEntity>)
    @Insert suspend fun insertSections(list: List<ChatSectionEntity>)
    @Insert suspend fun insertUsage(list: List<ApiUsageEntity>)
    @Insert suspend fun insertRepeating(list: List<RepeatingEntity>)
}

@Dao
interface RateDao {
    @Query("SELECT * FROM fx_rate ORDER BY currency, day")
    fun observeAll(): Flow<List<FxRateEntity>>

    /** The first and last day stored for one currency, or nulls if none. */
    @Query("SELECT MIN(day) AS firstDay, MAX(day) AS lastDay FROM fx_rate WHERE currency = :currency")
    suspend fun coverage(currency: String): RateCoverage

    @Upsert
    suspend fun putAll(rates: List<FxRateEntity>)
}

data class RateCoverage(val firstDay: Int?, val lastDay: Int?)
