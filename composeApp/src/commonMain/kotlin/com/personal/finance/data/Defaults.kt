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

    /** Ready-made categories to add with one tap, so nothing needs typing. */
    val expenseTemplates = listOf(
        CategoryTemplate("Food", "food"), CategoryTemplate("Snacks", "jajan"), CategoryTemplate("Coffee", "coffee"),
        CategoryTemplate("Groceries", "groceries"), CategoryTemplate("Delivery", "takeout"), CategoryTemplate("Drinks", "beer"),
        CategoryTemplate("Dessert", "cake"), CategoryTemplate("Transport", "transport"), CategoryTemplate("Taxi", "taxi"),
        CategoryTemplate("Car", "car"), CategoryTemplate("Fuel", "fuel"), CategoryTemplate("Parking", "parking"),
        CategoryTemplate("Flights", "plane"), CategoryTemplate("Trains", "train"), CategoryTemplate("Rent", "bills"),
        CategoryTemplate("Bills", "bills"), CategoryTemplate("Electricity", "electricity"), CategoryTemplate("Water", "water"),
        CategoryTemplate("Internet", "wifi"), CategoryTemplate("Phone", "phone"), CategoryTemplate("Subscriptions", "subscriptions"),
        CategoryTemplate("Laundry", "laundry"), CategoryTemplate("Repairs", "repair"), CategoryTemplate("Home", "furniture"),
        CategoryTemplate("Shopping", "shopping"), CategoryTemplate("Online shopping", "cart"), CategoryTemplate("Clothes", "clothes"),
        CategoryTemplate("Shoes", "shoes"), CategoryTemplate("Beauty", "beauty"), CategoryTemplate("Electronics", "electronics"),
        CategoryTemplate("Gifts", "gift"), CategoryTemplate("Pets", "pet"), CategoryTemplate("Movies", "movie"),
        CategoryTemplate("Games", "game"), CategoryTemplate("Music", "music"), CategoryTemplate("KTV", "karaoke"),
        CategoryTemplate("Travel", "travel"), CategoryTemplate("Tickets", "ticket"), CategoryTemplate("Sport", "sport"),
        CategoryTemplate("Hobbies", "plant"), CategoryTemplate("Health", "health"), CategoryTemplate("Medicine", "medicine"),
        CategoryTemplate("Doctor", "hospital"), CategoryTemplate("Gym", "gym"), CategoryTemplate("Haircut", "haircut"),
        CategoryTemplate("Books", "study"), CategoryTemplate("Study", "study"), CategoryTemplate("School", "school"),
        CategoryTemplate("Stationery", "stationery"), CategoryTemplate("Software", "software"), CategoryTemplate("Family", "family"),
        CategoryTemplate("Dates", "love"), CategoryTemplate("Kids", "baby"), CategoryTemplate("Red envelopes", "hongbao"),
        CategoryTemplate("Fees", "fees"), CategoryTemplate("Other", "other"),
    )

    val incomeTemplates = listOf(
        CategoryTemplate("Salary", "salary"), CategoryTemplate("Allowance", "allowance"), CategoryTemplate("Bonus", "star"),
        CategoryTemplate("Freelance", "software"), CategoryTemplate("Part-time job", "school"), CategoryTemplate("Scholarship", "study"),
        CategoryTemplate("Gift", "gift"), CategoryTemplate("Red envelopes", "hongbao"), CategoryTemplate("Investments", "invest"),
        CategoryTemplate("Interest", "interest"), CategoryTemplate("Savings", "savings"), CategoryTemplate("Crypto", "crypto"),
        CategoryTemplate("Refunds", "refund"), CategoryTemplate("Sold items", "cart"), CategoryTemplate("Family", "family"),
        CategoryTemplate("Other", "other"),
    )

    fun templates(kind: EntryType): List<CategoryTemplate> = if (kind == EntryType.INCOME) incomeTemplates else expenseTemplates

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
