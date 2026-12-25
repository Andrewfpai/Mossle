package com.personal.finance.consultant

import com.personal.finance.data.ApiUsageEntity
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus

/** Claude usage added up over a span, for the usage view in Settings. */
data class UsageSummary(
    /** Responses Anthropic sent back (a retried answer counts twice, since both were billed). */
    val replies: Int,
    val inputTokens: Long,
    val outputTokens: Long,
    val cacheReadTokens: Long,
    val cacheWriteTokens: Long,
    val microDollars: Long,
) {
    /** Everything Claude read: new input plus what came from or went into the cache. */
    val readTokens: Long get() = inputTokens + cacheReadTokens + cacheWriteTokens

    val averageMicroDollars: Long get() = if (replies == 0) 0 else microDollars / replies

    companion object {
        fun of(usage: List<ApiUsageEntity>): UsageSummary = UsageSummary(
            replies = usage.size,
            inputTokens = usage.sumOf { it.inputTokens },
            outputTokens = usage.sumOf { it.outputTokens },
            cacheReadTokens = usage.sumOf { it.cacheReadTokens },
            cacheWriteTokens = usage.sumOf { it.cacheWriteTokens },
            microDollars = ClaudePricing.microDollars(usage),
        )

        /** Usage in the calendar month that starts on [firstOfMonth] (Anthropic bills by calendar month). */
        fun month(usage: List<ApiUsageEntity>, firstOfMonth: LocalDate, timeZone: TimeZone): UsageSummary {
            val from = firstOfMonth.atStartOfDayIn(timeZone).toEpochMilliseconds()
            val to = firstOfMonth.plus(1, DateTimeUnit.MONTH).atStartOfDayIn(timeZone).toEpochMilliseconds()
            return of(usage.filter { it.createdAt in from until to })
        }
    }
}

/** "12,400" or "1.2M" for token counts. */
fun formatTokens(n: Long): String = when {
    n >= 1_000_000 -> {
        val tenths = (n + 50_000) / 100_000
        "${tenths / 10}.${tenths % 10}M"
    }
    else -> com.personal.finance.money.groupThousands(n)
}
