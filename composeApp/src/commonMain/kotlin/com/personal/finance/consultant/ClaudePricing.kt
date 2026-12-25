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

    data class Rates(val input: Long, val output: Long, val cacheWrite: Long, val cacheRead: Long)

    private val OPUS_5_6 = Rates(input = 400, output = 2000, cacheWrite = 500, cacheRead = 20)

    /** Matched by prefix, so a dated id still finds its model. Models not listed use Opus 5.6's rates. */
    private val rates = listOf(
        "claude-opus-5-6" to OPUS_5_6,
        "claude-opus-5-5" to Rates(input = 400, output = 2000, cacheWrite = 500, cacheRead = 20),
        "claude-opus-4-8" to Rates(input = 500, output = 2500, cacheWrite = 625, cacheRead = 50),
    )

    fun ratesFor(model: String): Rates = rates.firstOrNull { model.startsWith(it.first) }?.second ?: OPUS_5_6

    /** Estimated cost in millionths of a US dollar. */
    fun microDollars(usage: ApiUsageEntity): Long {
        val r = ratesFor(usage.model)
        val centTokens = usage.inputTokens * r.input + usage.outputTokens * r.output +
            usage.cacheWriteTokens * r.cacheWrite + usage.cacheReadTokens * r.cacheRead
        // cents per million tokens × tokens ÷ 100 = millionths of a dollar
        return centTokens / 100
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
