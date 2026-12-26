package com.personal.finance.data

/** What the top half of the Home card shows. Picked by swiping in Settings. */
enum class CardTop(val key: String, val title: String) {
    LEFT("left", "Left to spend"),
    SPENT("spent", "Spent this month"),
    TODAY("today", "Spent today"),
    ACCOUNTS("accounts", "In your accounts"),
    ;

    companion object {
        fun fromKey(key: String?): CardTop? = entries.firstOrNull { it.key == key }
    }
}

/**
 * What the bottom half of the Home card shows. Mixed freely with any top. (The weekly strip was
 * dropped: the 10-day pages under the card already show those totals. Its old key reads as the default.)
 */
enum class CardBottom(val key: String, val title: String) {
    LAST_7_DAYS("last7", "Last 7 days"),
    CATEGORIES("categories", "Top categories"),
    ACCOUNTS("accounts", "Accounts"),
    NONE("none", "Nothing"),
    ;

    companion object {
        fun fromKey(key: String?): CardBottom? = entries.firstOrNull { it.key == key }
    }
}

/** How the Home card looks, all chosen in Settings. Home shows exactly this one card. */
data class HomeCardSettings(
    val top: CardTop = CardTop.LEFT,
    val bottom: CardBottom = CardBottom.CATEGORIES,
    /** The bar under the budget figures (Left to spend, Spent this month). */
    val showPaceBar: Boolean = true,
)
