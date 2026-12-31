package com.personal.finance.backup

import com.personal.finance.data.AccountEntity
import com.personal.finance.data.AccountKind
import com.personal.finance.data.ApiUsageEntity
import com.personal.finance.data.CategoryEntity
import com.personal.finance.data.ChatMessageEntity
import com.personal.finance.data.ChatRole
import com.personal.finance.data.ChatSectionEntity
import com.personal.finance.data.ConsultantNoteEntity
import com.personal.finance.data.ConversationEntity
import com.personal.finance.data.EntryEntity
import com.personal.finance.data.EntryType
import com.personal.finance.data.SettingEntity
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class BackupCodecTest {
    private val data = BackupData(
        accounts = listOf(AccountEntity(1, "WeChat Pay", AccountKind.WECHAT, 50000, 0, false), AccountEntity(2, "Cash", AccountKind.CASH, 0, 1, true)),
        categories = listOf(CategoryEntity(1, "Jajan", "jajan", EntryType.EXPENSE, 0, false)),
        entries = listOf(
            EntryEntity(1, EntryType.EXPENSE, 1600, 1, 1, null, "Milk tea, large \"less ice\"", 1_766_650_500_000, 1, 2),
            EntryEntity(2, EntryType.TRANSFER, 10000, null, 1, 2, "奶茶", 1_766_650_600_000, 3, 4),
        ),
        settings = listOf(SettingEntity("budget_fen", "150000")),
        messages = listOf(ChatMessageEntity(1, 7, ChatRole.ASSISTANT, "{}", "[{\"type\":\"text\"}]", true, 5)),
        notes = listOf(ConsultantNoteEntity(1, "No coffee cuts", 6)),
        conversations = listOf(ConversationEntity(7, "Plan", 1, 5, 6)),
        sections = listOf(ChatSectionEntity(1, "Plans", 0)),
        usage = listOf(ApiUsageEntity(1, 7, "claude-opus-5-6", 10, 20, 30, 40, 5)),
        exportedAt = 123,
    )

    @Test
    fun roundTripKeepsEverything() {
        assertEquals(data, BackupCodec.decode(BackupCodec.encode(data)))
    }

    @Test
    fun hashIgnoresTimeButNotContent() {
        assertEquals(BackupCodec.contentHash(data), BackupCodec.contentHash(data.copy(exportedAt = 999)))
        assertNotEquals(BackupCodec.contentHash(data), BackupCodec.contentHash(data.copy(notes = emptyList())))
    }

    @Test
    fun rejectsOtherFilesAndBrokenLinks() {
        assertFailsWith<BackupException> { BackupCodec.decode("hello") }
        assertFailsWith<BackupException> { BackupCodec.decode("{\"app\":\"other\"}") }
        val broken = data.copy(entries = data.entries + data.entries[0].copy(id = 3, accountId = 99))
        assertFailsWith<BackupException> { BackupCodec.decode(BackupCodec.encode(broken)) }
    }

    @Test
    fun csvQuotesAndSignsAmounts() {
        val csv = BackupCodec.csv(data.entries, data.categories, data.accounts, TimeZone.of("Asia/Shanghai"))
        val lines = csv.removePrefix("\uFEFF").trim().split("\r\n")
        assertEquals("Date,Time,Type,Amount,Currency,Category,Account,To account,Note", lines[0])
        assertTrue(lines[1].startsWith("2025-12-25,") && lines[1].endsWith("100.00,CNY,,WeChat Pay,Cash,奶茶"), lines[1])
        assertTrue(lines[2].endsWith("Expense,-16.00,CNY,Jajan,WeChat Pay,,\"Milk tea, large \"\"less ice\"\"\""), lines[2])
    }
}
