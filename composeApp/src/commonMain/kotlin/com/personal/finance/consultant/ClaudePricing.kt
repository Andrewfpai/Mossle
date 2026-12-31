package com.personal.finance.consultant

import com.personal.finance.data.ApiUsageEntity

/**
 * Estimates what Claude answers cost, from the token counts the API reports.
 *
 * This is the app's own estimate, not Anthropic's bill: official usage and billing are at
 * console.anthropic.com. Prices are US cents per million tokens, from Anthropic's pricing page
 * (checked 25 Dec 2026). Cache writes use the 5-minute rate, which is what the app asks for.
 */
object ClaudePricing {

    /** Hundredths of a US cent per million tokens ($4 = 40_000), so Haiku's $0.125 fits. */
    data class Rates(val input: Long, val output: Long, val cacheWrite: Long, val cacheRead: Long)

    private val OPUS_5_6 = Rates(input = 40_000, output = 200_000, cacheWrite = 50_000, cacheRead = 2_000)

    /** Matched by prefix, so a dated id still finds its model. Models not listed use Opus 5.6's rates. */
    private val rates = listOf(
        "claude-opus-5-6" to OPUS_5_6,
        "claude-opus-5-5" to OPUS_5_6,
        "claude-opus-4-8" to Rates(input = 50_000, output = 250_000, cacheWrite = 62_500, cacheRead = 5_000),
        "claude-sonnet-5-6" to Rates(input = 20_000, output = 100_000, cacheWrite = 25_000, cacheRead = 1_000),
        "claude-sonnet-5-5" to Rates(input = 20_000, output = 100_000, cacheWrite = 25_000, cacheRead = 1_000),
        "claude-sonnet-5" to Rates(input = 20_000, output = 100_000, cacheWrite = 25_000, cacheRead = 1_000),
        // Haiku 5.5 costs more past 100K tokens in one prompt; the Consultant's prompts stay well under that.
        "claude-haiku-5-5" to Rates(input = 1_000, output = 5_000, cacheWrite = 1_250, cacheRead = 100),
        "claude-fable-5-2" to Rates(input = 80_000, output = 400_000, cacheWrite = 100_000, cacheRead = 2_000),
        "claude-fable-5-1" to Rates(input = 100_000, output = 500_000, cacheWrite = 125_000, cacheRead = 2_500),
    )

    fun ratesFor(model: String): Rates = rates.firstOrNull { model.startsWith(it.first) }?.second ?: OPUS_5_6

    /** Estimated cost in millionths of a US dollar. */
    fun microDollars(usage: ApiUsageEntity): Long {
        val r = ratesFor(usage.model)
        val centTokens = usage.inputTokens * r.input + usage.outputTokens * r.output +
            usage.cacheWriteTokens * r.cacheWrite + usage.cacheReadTokens * r.cacheRead
        // hundredths of a cent per million tokens × tokens ÷ 10,000 = millionths of a dollar
        return centTokens / 10_000
    }

    fun microDollars(usage: Iterable<ApiUsageEntity>): Long = usage.sumOf { microDollars(it) }

    /** "$1.24", "$0.05", or "under $0.01" for a few tokens. */
    fun format(microDollars: Long): String = when {
        microDollars <= 0L -> "$0.00"
        microDollars < 10_000L -> "under $0.01"
        else -> {
            val cents = (microDollars + 5_000) / 10_000
            "$" + (cents / 100) + "." + (cents % 100).toString().padStart(2, '0')
        }
    }
}
