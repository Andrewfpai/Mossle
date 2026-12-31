package com.personal.finance.consultant

/**
 * The Claude models the Consultant can use. Any API key works with all of them: the app names the
 * model in each request. Only current models that support everything the Consultant sends
 * (system messages mid-chat, structured replies, effort) are offered.
 */
enum class ClaudeModel(val id: String, val label: String, val note: String) {
    OPUS("claude-opus-5-6", "Opus 5.6", "Thoughtful and careful. The default."),
    SONNET("claude-sonnet-5-6", "Sonnet 5.6", "Nearly as good, about half the price."),
    HAIKU("claude-haiku-5-5", "Haiku 5.5", "Quick and very cheap, for simple questions."),
    FABLE("claude-fable-5-2", "Fable 5.2", "The most capable, and the most expensive."),
    ;

    companion object {
        val DEFAULT = OPUS
        fun fromId(id: String?): ClaudeModel = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

/** How hard Claude thinks before it answers: more effort is slower and costs more. */
enum class ClaudeEffort(val key: String, val label: String, val note: String) {
    LOW("low", "Low", "Fastest and cheapest. Fine for quick checks."),
    MEDIUM("medium", "Medium", "A good balance for everyday questions. The default."),
    HIGH("high", "High", "Thinks it through more, for plans and bigger choices."),
    XHIGH("xhigh", "Extra high", "Slower, for tricky money questions."),
    MAX("max", "Max", "As much thinking as it can. Slowest and priciest."),
    ;

    companion object {
        val DEFAULT = MEDIUM
        fun fromKey(key: String?): ClaudeEffort = entries.firstOrNull { it.key == key } ?: DEFAULT
    }
}
