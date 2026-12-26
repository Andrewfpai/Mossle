package com.personal.finance.data

/** What a fresh install starts with. Everything here is editable later. */
object Defaults {
    val expenseCategories = listOf(
        "Food" to "food",
        "Jajan" to "jajan",
        "Transport" to "transport",
        "Shopping" to "shopping",
        "Study" to "study",
        "Bills" to "bills",
        "Subscriptions" to "subscriptions",
        "Other" to "other",
    )

    val incomeCategories = listOf(
        "Allowance" to "allowance",
        "Salary" to "salary",
        "Gift" to "gift",
        "Other" to "other",
    )

    /**
     * Ready-made categories to add with one tap, so nothing needs typing: main categories, each
     * with the subcategories suggested inside it.
     */
    val expenseGroups = listOf(
        group("Food", "food", "Meals" to "food", "Snacks" to "jajan", "Coffee" to "coffee", "Groceries" to "groceries",
            "Delivery" to "takeout", "Drinks" to "beer", "Dessert" to "cake", "Fruit" to "fruit"),
        group("Transport", "transport", "Metro" to "transport", "Bus" to "bus", "Taxi" to "taxi", "Bike" to "bike",
            "Car" to "car", "Fuel" to "fuel", "Parking" to "parking", "Trains" to "train", "Flights" to "plane"),
        group("Home & bills", "bills", "Rent" to "bills", "Electricity" to "electricity", "Water" to "water",
            "Internet" to "wifi", "Phone" to "phone", "Laundry" to "laundry", "Repairs" to "repair", "Furniture" to "furniture"),
        group("Shopping", "shopping", "Online" to "cart", "Clothes" to "clothes", "Shoes" to "shoes",
            "Beauty" to "beauty", "Electronics" to "electronics", "Household" to "furniture"),
        group("Subscriptions", "subscriptions", "Streaming" to "movie", "Music" to "music", "Apps" to "software",
            "Games" to "game", "Phone plan" to "phone"),
        group("Fun", "star", "Movies" to "movie", "Games" to "game", "KTV" to "karaoke", "Tickets" to "ticket",
            "Hobbies" to "plant", "Photos" to "camera", "Treats" to "star"),
        group("Travel", "travel", "Hotels" to "travel", "Flights" to "plane", "Trains" to "train", "Tours" to "ticket", "Souvenirs" to "gift"),
        group("Health", "health", "Medicine" to "medicine", "Doctor" to "hospital", "Gym" to "gym", "Sport" to "sport", "Haircut" to "haircut"),
        group("Study", "study", "Books" to "study", "School" to "school", "Stationery" to "stationery",
            "Printing" to "printing", "Courses" to "software"),
        group("People", "family", "Family" to "family", "Gifts" to "gift", "Dates" to "love", "Kids" to "baby",
            "Pets" to "pet", "Red envelopes" to "hongbao"),
        group("Fees", "fees", "Bank fees" to "fees", "Tax" to "fees", "Fines" to "fees"),
        group("Other", "other"),
    )

    val incomeGroups = listOf(
        group("Salary", "salary", "Bonus" to "star", "Overtime" to "salary"),
        group("Allowance", "allowance"),
        group("Side income", "software", "Freelance" to "software", "Part-time job" to "school", "Sold items" to "cart"),
        group("Gifts", "gift", "Red envelopes" to "hongbao", "Family" to "family"),
        group("Investments", "invest", "Interest" to "interest", "Dividends" to "invest", "Crypto" to "crypto", "Savings" to "savings"),
        group("Refunds", "refund"),
        group("Scholarship", "study"),
        group("Other", "other"),
    )

    fun groups(kind: EntryType): List<CategoryGroupTemplate> = if (kind == EntryType.INCOME) incomeGroups else expenseGroups

    /** Ready-made main categories. */
    fun templates(kind: EntryType): List<CategoryTemplate> = groups(kind).map { CategoryTemplate(it.name, it.iconKey) }

    /**
     * Subcategory ideas for [parent]: the ones suggested for it first (matched by name, then icon),
     * then the rest, without repeats.
     */
    fun subTemplates(parent: CategoryEntity): List<CategoryGroupTemplate> {
        val all = groups(parent.kind)
        val own = all.firstOrNull { it.name.equals(parent.name.trim(), ignoreCase = true) }
            ?: all.firstOrNull { it.iconKey == parent.iconKey && it.subs.isNotEmpty() }
        val seen = own?.subs.orEmpty().map { it.name.lowercase() }.toMutableSet()
        val rest = all.filter { it !== own && it.subs.isNotEmpty() }.mapNotNull { g ->
            g.subs.filter { seen.add(it.name.lowercase()) }.takeIf { it.isNotEmpty() }?.let { g.copy(subs = it) }
        }
        return listOfNotNull(own?.copy(name = "Suggested for ${parent.name}")) + rest
    }

    private fun group(name: String, iconKey: String, vararg subs: Pair<String, String>) =
        CategoryGroupTemplate(name, iconKey, subs.map { CategoryTemplate(it.first, it.second) })

    fun categories(): List<CategoryEntity> =
        expenseCategories.mapIndexed { i, (name, icon) ->
            CategoryEntity(name = name, iconKey = icon, kind = EntryType.EXPENSE, sortOrder = i)
        } + incomeCategories.mapIndexed { i, (name, icon) ->
            CategoryEntity(name = name, iconKey = icon, kind = EntryType.INCOME, sortOrder = i)
        }

    fun accounts(): List<AccountEntity> = listOf(
        AccountEntity(name = "WeChat Pay", kind = AccountKind.WECHAT, sortOrder = 0),
        AccountEntity(name = "Alipay", kind = AccountKind.ALIPAY, sortOrder = 1),
        AccountEntity(name = "Cash", kind = AccountKind.CASH, sortOrder = 2),
        AccountEntity(name = "Bank card", kind = AccountKind.BANK, sortOrder = 3),
    )
}

/** A ready-made category: a name and one of the category icons. */
data class CategoryTemplate(val name: String, val iconKey: String)

/** A ready-made main category and the subcategories suggested inside it. */
data class CategoryGroupTemplate(val name: String, val iconKey: String, val subs: List<CategoryTemplate>)
