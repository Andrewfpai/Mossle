package com.personal.finance.domain

import com.personal.finance.data.EntryEntity
import com.personal.finance.data.EntryType
import com.personal.finance.money.Money
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.pow

/** A past entry worth repeating: tapping it fills in the note, category, account and usual amount. */
data class Suggestion(
    val note: String,
    val type: EntryType,
    /** The amount used most often for this note (the latest one on a tie). */
    val amount: Money,
    val categoryId: Long?,
    val accountId: Long,
    val toAccountId: Long?,
    /** How many times it was logged in the look-back window. */
    val count: Int,
)

/**
 * Suggestions for the Add screen, learned from what was logged before:
 * with nothing typed, the things usually bought around this time of day (milk tea in the afternoon);
 * while typing a note, past notes that match, so "mi" offers "Milk tea · ¥16".
 * Recent and frequent entries rank first.
 */
object EntrySuggestions {
    const val LOOKBACK_DAYS = 120
    private const val HALF_LIFE_DAYS = 30.0
    private const val NEAR_HOURS = 2

    fun suggest(
        entries: List<EntryEntity>,
        type: EntryType,
        query: String,
        now: Instant,
        tz: TimeZone,
        limit: Int = 5,
    ): List<Suggestion> {
        val from = now.toEpochMilliseconds() - LOOKBACK_DAYS * DAY_MS
        val nowHour = now.toLocalDateTime(tz).hour
        val q = normalize(query)

        val groups = entries
            .asSequence()
            .filter { it.type == type && it.note.isNotBlank() && it.occurredAt in from..now.toEpochMilliseconds() }
            .groupBy { normalize(it.note) }

        return groups
            .mapNotNull { (key, group) ->
                val match = when {
                    q.isEmpty() -> 1.0
                    key.startsWith(q) -> 3.0
                    key.split(' ').any { it.startsWith(q) } -> 2.0
                    q in key -> 1.0
                    else -> return@mapNotNull null
                }
                var score = 0.0
                for (e in group) {
                    val ageDays = (now.toEpochMilliseconds() - e.occurredAt).toDouble() / DAY_MS
                    val recency = 0.5.pow(ageDays / HALF_LIFE_DAYS)
                    val hour = Instant.fromEpochMilliseconds(e.occurredAt).toLocalDateTime(tz).hour
                    val near = hourDistance(hour, nowHour) <= NEAR_HOURS
                    // With nothing typed, time of day matters most; while typing, the words do.
                    score += recency * if (near) (if (q.isEmpty()) 3.0 else 1.5) else 1.0
                }
                // A single old entry isn't a habit: wait for a second one before offering it unasked.
                if (q.isEmpty() && group.size < 2) return@mapNotNull null
                val latest = group.maxBy { it.occurredAt }
                val usual = group
                    .groupBy { it.amountFen }
                    .maxWith(compareBy<Map.Entry<Long, List<EntryEntity>>> { it.value.size }.thenBy { g -> g.value.maxOf { it.occurredAt } })
                    .key
                Scored(
                    Suggestion(
                        note = latest.note.trim(),
                        type = type,
                        amount = Money(usual),
                        categoryId = latest.categoryId,
                        accountId = latest.accountId,
                        toAccountId = latest.toAccountId,
                        count = group.size,
                    ),
                    score * match,
                )
            }
            .sortedWith(compareByDescending<Scored> { it.score }.thenBy { it.suggestion.note })
            .take(limit)
            .map { it.suggestion }
    }

    /** The past entry whose note is exactly [note] (ignoring case and spaces), to pick its category as you type. */
    fun exact(entries: List<EntryEntity>, type: EntryType, note: String): EntryEntity? {
        val key = normalize(note)
        if (key.isEmpty()) return null
        return entries.filter { it.type == type && normalize(it.note) == key }.maxByOrNull { it.occurredAt }
    }

    internal fun normalize(text: String): String = text.trim().lowercase().replace(Regex("\\s+"), " ")

    private fun hourDistance(a: Int, b: Int): Int = abs(a - b).let { min(it, 24 - it) }

    private data class Scored(val suggestion: Suggestion, val score: Double)

    private const val DAY_MS = 86_400_000L
}
