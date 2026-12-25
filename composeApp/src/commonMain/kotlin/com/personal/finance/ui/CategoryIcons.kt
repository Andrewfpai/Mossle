package com.personal.finance.ui

import androidx.compose.ui.graphics.vector.ImageVector

/** One icon a category can use. [key] is what the database stores; never change a key once shipped. */
class CategoryIconDef(val key: String, val label: String, val icon: ImageVector)

class CategoryIconGroup(val title: String, val icons: List<CategoryIconDef>)

private fun def(key: String, label: String, vararg paths: String) = CategoryIconDef(key, label, strokeIcon(label, *paths))

private fun def(key: String, label: String, icon: ImageVector) = CategoryIconDef(key, label, icon)

/**
 * Every category icon, grouped the way the picker shows them. All are drawn on the same
 * 24×24 grid with the 1.6 stroke the rest of the app uses. The first eleven keys are the
 * originals from the design and must keep working.
 */
val categoryIconGroups: List<CategoryIconGroup> = listOf(
    CategoryIconGroup(
        "Food and drink",
        listOf(
            def("food", "Meal", FinanceIcons.Food),
            def("jajan", "Snack", FinanceIcons.Jajan),
            def("coffee", "Coffee", "M5 9h11v5a5 5 0 0 1-5 5h-1a5 5 0 0 1-5-5zM16 10.5h1.5a2.5 2.5 0 0 1 0 5H16M8.5 3.5v3M12.5 3.5v3"),
            def("noodles", "Noodles", "M4 12h16a8 8 0 0 1-16 0zM9 20h6M14 4l-3 8M18.5 4.5 14 12"),
            def("groceries", "Groceries", "M3.5 9.5h17l-1.8 9.2a1.5 1.5 0 0 1-1.5 1.3H6.8a1.5 1.5 0 0 1-1.5-1.3zM8 9.5l3-5.5M16 9.5l-3-5.5M9 13v3.5M12 13v3.5M15 13v3.5"),
            def("fruit", "Fruit", "M12 7.5c-2-1.5-7-1.3-7 4.5 0 4 2.5 8 4.5 8 1 0 1.5-.5 2.5-.5s1.5.5 2.5.5c2 0 4.5-4 4.5-8 0-5.8-5-6-7-4.5zM12 7.5c0-2 1-3.5 2.5-4"),
            def("beer", "Drinks", "M6 8h9v11a1 1 0 0 1-1 1H7a1 1 0 0 1-1-1zM15 10h2a2 2 0 0 1 2 2v3a2 2 0 0 1-2 2h-2M9 11v6M12 11v6M6 8a2.5 2.5 0 0 1 4.5-2 2.5 2.5 0 0 1 4.5 2"),
            def("cake", "Dessert", "M4.5 12h15v8h-15zM4.5 15.5c2.5 1.5 5 1.5 7.5 0s5-1.5 7.5 0M12 12V8.5M12 6.5c-.8-.8-.8-1.8 0-3 .8 1.2.8 2.2 0 3z"),
            def("takeout", "Delivery", "M5 9h14l-1.2 10.2a1 1 0 0 1-1 .8H7.2a1 1 0 0 1-1-.8zM4 9l2-4.5h12L20 9M10 13h4"),
        ),
    ),
    CategoryIconGroup(
        "Getting around",
        listOf(
            def("transport", "Metro", FinanceIcons.Transport),
            def("bus", "Bus", rect(5f, 3.5f, 14f, 15f, 2.5f), "M5 7.5h14M5 12.5h14M8 21v-2.5M16 21v-2.5M8.5 15.5h.01M15.5 15.5h.01"),
            def("car", "Car", "M5 16.5V12l1.8-4.6A1.5 1.5 0 0 1 8.2 6.5h7.6a1.5 1.5 0 0 1 1.4.9L19 12v4.5zM5 12h14M7 16.5V19M17 16.5V19M8 14.2h.01M16 14.2h.01"),
            def("taxi", "Taxi", "M5 16.5V12l1.8-4.6A1.5 1.5 0 0 1 8.2 6.5h7.6a1.5 1.5 0 0 1 1.4.9L19 12v4.5zM5 12h14M7 16.5V19M17 16.5V19M10 6.5l.5-2.5h3l.5 2.5"),
            def("bike", "Bike", circle(6f, 16f, 3.5f), circle(18f, 16f, 3.5f), "M6 16l4-7h5l3 7M10 9l2.5 7H6M14 6.5h2.5"),
            def("plane", "Flight", "M10.5 3.5c0-.8.7-1 1.5-1s1.5.2 1.5 1V9l7 4v2l-7-2v4.5l2 1.5v1.5l-3.5-1-3.5 1V19l2-1.5V13l-7 2v-2l7-4z"),
            def("train", "Train", rect(6f, 3f, 12f, 14f, 2.5f), "M6 9.5h12M12 3v6.5M9 21l1.5-4M15 21l-1.5-4M9 13.5h.01M15 13.5h.01"),
            def("fuel", "Fuel", "M5 20V5.5A1.5 1.5 0 0 1 6.5 4h6A1.5 1.5 0 0 1 14 5.5V20M3.5 20h12M5 10h9M14 8.5l3 2.5v6.5a1.5 1.5 0 0 0 3 0V9l-3-3"),
            def("parking", "Parking", rect(4.5f, 4.5f, 15f, 15f, 3f), "M10 16V8h2.8a2.3 2.3 0 0 1 0 4.6H10"),
        ),
    ),
    CategoryIconGroup(
        "Home and bills",
        listOf(
            def("bills", "Rent", FinanceIcons.Bills),
            def("electricity", "Electricity", "M13 3 5.5 13.5H12L11 21l7.5-10.5H12z"),
            def("water", "Water", "M12 3.5c3 4 6 7.2 6 10.5a6 6 0 0 1-12 0c0-3.3 3-6.5 6-10.5z"),
            def("wifi", "Internet", "M3.5 9.5a12 12 0 0 1 17 0M6.5 12.5a7.8 7.8 0 0 1 11 0M9.3 15.4a3.8 3.8 0 0 1 5.4 0M12 18.5h.01"),
            def("phone", "Phone", rect(7f, 3f, 10f, 18f, 2.5f), "M11 18h2"),
            def("subscriptions", "Subscriptions", FinanceIcons.Subscriptions),
            def("laundry", "Laundry", rect(4.5f, 3.5f, 15f, 17f, 2f), circle(12f, 13f, 4f), "M8 7h.01M11 7h.01"),
            def("repair", "Repairs", "M14.5 4.5a4 4 0 0 0-5 5L4 15l2.5 2.5L12 12a4 4 0 0 0 5-5l-2.5 2.5-2-2z"),
            def("furniture", "Furniture", "M5 11V8.5A2.5 2.5 0 0 1 7.5 6h9A2.5 2.5 0 0 1 19 8.5V11M3.5 13a1.5 1.5 0 0 1 3 0v1.5h11V13a1.5 1.5 0 0 1 3 0v4.5h-17zM6 17.5V19M18 17.5V19"),
        ),
    ),
    CategoryIconGroup(
        "Shopping",
        listOf(
            def("shopping", "Shopping", FinanceIcons.Shopping),
            def("cart", "Online", "M3 4.5h2.5l2 10h10l2-7H6.5", circle(9.5f, 18.5f, 1.3f), circle(16.5f, 18.5f, 1.3f)),
            def("clothes", "Clothes", "M9 4 4 6.5l1.5 4 2-.5V20h9V10l2 .5 1.5-4L15 4a3 3 0 0 1-6 0z"),
            def("shoes", "Shoes", "M3.5 17.5V8.5h4l1.5 3 5 1.5 5 1.5a2 2 0 0 1 1.5 2v1zM3.5 15h17M9 11.5l1.5-1M11.5 12.3l1.5-1"),
            def("beauty", "Beauty", "M9 11h6v9H9zM9.5 11V7.5l5-3V11M8 15h8"),
            def("electronics", "Electronics", "M5.5 6.5a1 1 0 0 1 1-1h11a1 1 0 0 1 1 1V15h-13zM3 15h18l-1 3H4z"),
            def("gift", "Gift", FinanceIcons.Gift),
            def("pet", "Pet", circle(8f, 7.5f, 1.6f), circle(16f, 7.5f, 1.6f), circle(4.8f, 12f, 1.5f), circle(19.2f, 12f, 1.5f), "M12 11.5c-2.5 0-5 3.5-5 5.5 0 1.5 1.2 2 2.5 2 1 0 1.5-.5 2.5-.5s1.5.5 2.5.5c1.3 0 2.5-.5 2.5-2 0-2-2.5-5.5-5-5.5z"),
            def("star", "Treat", "M12 4l2.4 5 5.4.7-4 3.7 1 5.4-4.8-2.6-4.8 2.6 1-5.4-4-3.7 5.4-.7z"),
        ),
    ),
    CategoryIconGroup(
        "Fun",
        listOf(
            def("movie", "Movies", rect(3.5f, 6f, 17f, 13f, 2f), "M3.5 10h17M7 6l2 4M12 6l2 4M17 6l2 4"),
            def("game", "Games", "M7.5 8h9a4 4 0 0 1 4 4.5l-.5 3.5a2.3 2.3 0 0 1-4 1L14.5 15h-5L8 17a2.3 2.3 0 0 1-4-1l-.5-3.5a4 4 0 0 1 4-4.5zM8 11v3M6.5 12.5h3M15.5 12h.01M17.5 13.5h.01"),
            def("music", "Music", "M9 18V6l10-2v12", circle(6.5f, 18f, 2.5f), circle(16.5f, 16f, 2.5f)),
            def("karaoke", "KTV", rect(9f, 3.5f, 6f, 10f, 3f), "M6 11a6 6 0 0 0 12 0M12 17v3.5M9 20.5h6"),
            def("travel", "Travel", rect(4f, 7.5f, 16f, 12f, 2f), "M9 7.5v-2a1 1 0 0 1 1-1h4a1 1 0 0 1 1 1v2M8 7.5v12M16 7.5v12"),
            def("ticket", "Tickets", "M4 7.5A1.5 1.5 0 0 1 5.5 6h13A1.5 1.5 0 0 1 20 7.5V10a2 2 0 0 0 0 4v2.5a1.5 1.5 0 0 1-1.5 1.5h-13A1.5 1.5 0 0 1 4 16.5V14a2 2 0 0 0 0-4zM14 6v2M14 11v2M14 16v2"),
            def("sport", "Sport", circle(12f, 12f, 8f), "M12 4v16M4 12h16M6.3 6.3c3 3 3 8.4 0 11.4M17.7 6.3c-3 3-3 8.4 0 11.4"),
            def("camera", "Photos", "M4 8.5A1.5 1.5 0 0 1 5.5 7H8l1.5-2h5L16 7h2.5A1.5 1.5 0 0 1 20 8.5v9a1.5 1.5 0 0 1-1.5 1.5h-13A1.5 1.5 0 0 1 4 17.5z", circle(12f, 12.5f, 3.3f)),
            def("plant", "Hobby", "M5 19c0-8 5-13 14-13 0 9-5 13-11.5 13M5 19c2.5-4 5.5-6.5 9-8"),
        ),
    ),
    CategoryIconGroup(
        "Health",
        listOf(
            def("health", "Health", "M12 19.5s-7.5-4.6-7.5-9.8A4.2 4.2 0 0 1 12 7.2a4.2 4.2 0 0 1 7.5 2.5c0 5.2-7.5 9.8-7.5 9.8zM7 12h2.5l1.2-2 1.8 4 1.2-2H17"),
            def("medicine", "Medicine", "M8.6 20.4a4 4 0 0 1-5.7-5.7l9.2-9.1a4 4 0 0 1 5.7 5.7zM7.5 10.2l5.7 5.6"),
            def("hospital", "Doctor", rect(4f, 4f, 16f, 16f, 3f), "M12 8v8M8 12h8"),
            def("gym", "Gym", "M6.5 8v8M17.5 8v8M4 10v4M20 10v4M6.5 12h11"),
            def("haircut", "Haircut", circle(6.5f, 17f, 2.5f), circle(17.5f, 17f, 2.5f), "M8.3 15.3 18 4.5M15.7 15.3 6 4.5"),
        ),
    ),
    CategoryIconGroup(
        "Study and work",
        listOf(
            def("study", "Books", FinanceIcons.Study),
            def("school", "School", "M2.5 9.5 12 5l9.5 4.5L12 14zM6.5 11.5v4c0 1.5 2.5 3 5.5 3s5.5-1.5 5.5-3v-4M21.5 9.5v5"),
            def("stationery", "Stationery", "M15.5 4.5l4 4L9 19H5v-4zM13 7l4 4"),
            def("printing", "Printing", "M7 9V4h10v5M7 17H5a1 1 0 0 1-1-1v-6a1 1 0 0 1 1-1h14a1 1 0 0 1 1 1v6a1 1 0 0 1-1 1h-2M7 14h10v6H7z"),
            def("software", "Software", "M8.5 8l-4 4 4 4M15.5 8l4 4-4 4M13.5 5.5l-3 13"),
        ),
    ),
    CategoryIconGroup(
        "People",
        listOf(
            def("family", "Family", circle(9f, 8f, 3f), circle(17f, 9f, 2.3f), "M3.5 19.5c0-3.3 2.5-5.5 5.5-5.5s5.5 2.2 5.5 5.5M14.5 14.3c.8-.5 1.6-.8 2.5-.8 2.2 0 3.5 1.8 3.5 4.5"),
            def("love", "Date", "M12 19.5s-7.5-4.6-7.5-9.8A4.2 4.2 0 0 1 12 7.2a4.2 4.2 0 0 1 7.5 2.5c0 5.2-7.5 9.8-7.5 9.8z"),
            def("baby", "Kids", circle(12f, 12f, 8f), "M9.5 11h.01M14.5 11h.01M9.5 14.5c1.4 1.3 3.6 1.3 5 0M12 4c-1 1.5 0 3 1.5 2.5"),
            def("hongbao", "Red envelope", rect(5.5f, 3.5f, 13f, 17f, 2f), "M5.5 8.5c2 2 4.2 3 6.5 3s4.5-1 6.5-3", circle(12f, 11.5f, 1.6f)),
        ),
    ),
    CategoryIconGroup(
        "Money",
        listOf(
            def("salary", "Salary", FinanceIcons.Salary),
            def("allowance", "Allowance", FinanceIcons.Allowance),
            def("savings", "Savings", "M5 7.5c0-1.4 3.1-2.5 7-2.5s7 1.1 7 2.5-3.1 2.5-7 2.5-7-1.1-7-2.5zM5 7.5V12c0 1.4 3.1 2.5 7 2.5s7-1.1 7-2.5V7.5M5 12v4.5C5 17.9 8.1 19 12 19s7-1.1 7-2.5V12"),
            def("invest", "Investing", "M4 19.5h16M5.5 15l4-4 3 3 6-6.5M14.5 7.5h4v4"),
            def("crypto", "Crypto", circle(12f, 12f, 8f), "M10 8h3a2 2 0 0 1 0 4h-3zM10 12h3.5a2 2 0 0 1 0 4H10zM10 8v8M11 6.5V8M11 16v1.5"),
            def("interest", "Interest", "M18 6 6 18", circle(7.5f, 7.5f, 2f), circle(16.5f, 16.5f, 2f)),
            def("refund", "Refund", "M8 5 4.5 8.5 8 12M4.5 8.5h10a5 5 0 0 1 0 10H9"),
            def("fees", "Fees", "M6 3.5h12v17l-2-1.3-2 1.3-2-1.3-2 1.3-2-1.3-2 1.3zM9 8h6M9 11.5h6M9 15h3"),
            def("other", "Other", FinanceIcons.Other),
        ),
    ),
)

private val iconsByKey: Map<String, CategoryIconDef> = categoryIconGroups.flatMap { it.icons }.associateBy { it.key }

/** Category icon by the key stored in the database. Unknown keys fall back to "Other". */
fun categoryIcon(key: String): ImageVector = iconsByKey[key]?.icon ?: FinanceIcons.Other

/** The icon's name, for screen readers. */
fun categoryIconLabel(key: String): String = iconsByKey[key]?.label ?: "Other"
