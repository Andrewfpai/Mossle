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
