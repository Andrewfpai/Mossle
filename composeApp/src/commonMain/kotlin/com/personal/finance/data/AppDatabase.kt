package com.personal.finance.data

import androidx.room.AutoMigration
import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor

@Database(
    entities = [
        AccountEntity::class, CategoryEntity::class, EntryEntity::class, SettingEntity::class,
        ChatMessageEntity::class, ConsultantNoteEntity::class,
        ConversationEntity::class, ChatSectionEntity::class, ApiUsageEntity::class,
        RepeatingEntity::class, FxRateEntity::class,
    ],
    version = 6,
    exportSchema = true,
    // Each version only adds tables, so Room can upgrade existing data by itself.
    // 2: the Consultant's chat and notes. 3: the chat list, sections and API usage.
    // 4: repeating entries, and which reply saved each note. 5: subcategories.
    // 6: currencies for accounts, exchange rates, and what arrived in a transfer between currencies.
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3), AutoMigration(from = 3, to = 4), AutoMigration(from = 4, to = 5), AutoMigration(from = 5, to = 6)],
)
@ConstructedBy(AppDatabaseConstructor::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun entryDao(): EntryDao
    abstract fun accountDao(): AccountDao
    abstract fun categoryDao(): CategoryDao
    abstract fun settingDao(): SettingDao
    abstract fun chatDao(): ChatDao
    abstract fun noteDao(): NoteDao
    abstract fun conversationDao(): ConversationDao
    abstract fun usageDao(): UsageDao
    abstract fun backupDao(): BackupDao
    abstract fun repeatingDao(): RepeatingDao
    abstract fun rateDao(): RateDao

    companion object {
        const val FILE_NAME = "finance.db"
    }
}

/** Room generates the actual implementation for each platform. */
@Suppress("NO_ACTUAL_FOR_EXPECT", "EXPECT_ACTUAL_CLASSIFIERS_ARE_IN_BETA_WARNING")
expect object AppDatabaseConstructor : RoomDatabaseConstructor<AppDatabase> {
    override fun initialize(): AppDatabase
}
