package com.personal.finance.domain

import com.personal.finance.data.EntryEntity
import com.personal.finance.data.EntryType
import com.personal.finance.money.Money
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EntrySuggestionsTest {
    private val tz = TimeZone.of("Asia/Shanghai")
    private val now = LocalDateTime(2026, 12, 25, 15, 0).toInstant(tz)
    private var nextId = 1L

    private fun entry(note: String, yuan: Long, day: Int, hour: Int, category: Long = 1, type: EntryType = EntryType.EXPENSE): EntryEntity {
        val at = LocalDateTime(2026, 12, day, hour, 0).toInstant(tz).toEpochMilliseconds()
        return EntryEntity(nextId++, type, yuan * 100, category, 1, null, note, at, at, at)
    }

    private val history = listOf(
        entry("Milk tea", 16, 24, 15, category = 2),
        entry("milk tea ", 16, 22, 16, category = 2),
        entry("Milk tea", 18, 20, 14, category = 2),
        entry("Baozi breakfast", 8, 24, 8),
        entry("Baozi breakfast", 8, 23, 8),
        entry("Baozi breakfast", 8, 22, 8),
        entry("Metro", 4, 24, 9, category = 3),
        entry("Movie", 45, 10, 19, category = 4),
        entry("Salary", 2000, 1, 10, category = 9, type = EntryType.INCOME),
    )

    @Test
    fun nothingTypedPrefersHabitsAtThisTimeOfDay() {
        val s = EntrySuggestions.suggest(history, EntryType.EXPENSE, "", now, tz)
        assertEquals("Milk tea", s.first().note) // 3 times, all in the afternoon
        assertTrue(s.none { it.note == "Movie" || it.note == "Metro" }, "one-off entries aren't habits: $s")
    }

    @Test
    fun usualAmountAndLatestDetails() {
        val tea = EntrySuggestions.suggest(history, EntryType.EXPENSE, "", now, tz).first { it.note == "Milk tea" }
        assertEquals(Money.yuan(16), tea.amount)
        assertEquals(2L, tea.categoryId)
        assertEquals(3, tea.count)
    }

    @Test
    fun typingMatchesStartsOfWords() {
        assertEquals(listOf("Movie", "Metro").sorted(), EntrySuggestions.suggest(history, EntryType.EXPENSE, "m", now, tz).map { it.note }.filter { it != "Milk tea" }.sorted())
        assertEquals(listOf("Milk tea"), EntrySuggestions.suggest(history, EntryType.EXPENSE, "TEA", now, tz).map { it.note })
        assertEquals(listOf("Salary"), EntrySuggestions.suggest(history, EntryType.INCOME, "sal", now, tz).map { it.note })
        assertTrue(EntrySuggestions.suggest(history, EntryType.EXPENSE, "pizza", now, tz).isEmpty())
    }

    @Test
    fun exactNoteFindsLatest() {
        assertEquals(2L, EntrySuggestions.exact(history, EntryType.EXPENSE, " MILK  tea")?.categoryId)
        assertNull(EntrySuggestions.exact(history, EntryType.EXPENSE, "milk"))
    }
}
