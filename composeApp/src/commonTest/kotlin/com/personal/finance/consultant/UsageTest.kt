package com.personal.finance.consultant

import com.personal.finance.data.ApiUsageEntity
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals

class UsageTest {
    private val tz = TimeZone.of("Asia/Shanghai")

    private fun usage(
        input: Long = 0, output: Long = 0, read: Long = 0, write: Long = 0,
        model: String = "claude-opus-5-6",
        at: LocalDateTime = LocalDateTime(2026, 12, 24, 12, 0),
    ) = ApiUsageEntity(
        conversationId = 1, model = model, inputTokens = input, outputTokens = output,
        cacheReadTokens = read, cacheWriteTokens = write, createdAt = at.toInstant(tz).toEpochMilliseconds(),
    )

    @Test
    fun costFollowsOpus56Prices() {
        // 1M input $4 + 1M output $20 + 1M cache write $5 + 1M cache read $0.20
        val u = usage(input = 1_000_000, output = 1_000_000, read = 1_000_000, write = 1_000_000)
        assertEquals(29_200_000, ClaudePricing.microDollars(u))
        assertEquals("$29.20", ClaudePricing.format(29_200_000))
        // A typical answer: 12k tokens read fresh, 800 written.
        assertEquals(64_000, ClaudePricing.microDollars(usage(input = 12_000, output = 800)))
        assertEquals("$0.06", ClaudePricing.format(64_000))
        assertEquals("under $0.01", ClaudePricing.format(3_000))
        assertEquals("$0.00", ClaudePricing.format(0))
    }

    @Test
    fun fallbackModelUsesItsOwnPrices() {
        assertEquals(5_000_000, ClaudePricing.microDollars(usage(input = 1_000_000, model = "claude-opus-4-8")))
        assertEquals(4_000_000, ClaudePricing.microDollars(usage(input = 1_000_000, model = "claude-something-new")))
    }

    @Test
    fun monthSummaryUsesCalendarMonths() {
        val list = listOf(
            usage(input = 1000, output = 100, at = LocalDateTime(2026, 11, 30, 23, 59)),
            usage(input = 2000, output = 200, read = 500, at = LocalDateTime(2026, 12, 1, 0, 1)),
            usage(input = 3000, output = 300, at = LocalDateTime(2026, 12, 24, 9, 0)),
        )
        val dec = UsageSummary.month(list, LocalDate(2026, 12, 1), tz)
        assertEquals(2, dec.replies)
        assertEquals(5500, dec.readTokens)
        assertEquals(500, dec.outputTokens)
        assertEquals(1, UsageSummary.month(list, LocalDate(2026, 11, 1), tz).replies)
        assertEquals("12,400", formatTokens(12_400))
        assertEquals("1.3M", formatTokens(1_250_000))
    }

    @Test
    fun chatTitleIsTheFirstQuestionCutAtAWord() {
        assertEquals("How am I doing this month?", Consultant.titleFrom("  How am I   doing this month? "))
        assertEquals(
            "Why is December so different from…",
            Consultant.titleFrom("Why is December so different from November, and what should I change?"),
        )
    }
}
