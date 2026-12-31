package com.personal.finance.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import com.personal.finance.data.AccountKind

/**
 * The stroke icons from the design files (24×24 grid, 1.6 stroke, round caps and joins).
 * The SVG path data is copied as-is from the design HTML files; tint them with Icon(tint = ...).
 * Salary, Allowance and Gift are new, drawn in the same style.
 */
object FinanceIcons {
    // Navigation
    val Home = strokeIcon("Home", "M4 10.5 12 4l8 6.5V19a1 1 0 0 1-1 1h-4.5v-5.5h-5V20H5a1 1 0 0 1-1-1z")
    val Reports = strokeIcon("Reports", "M5 20v-8M10 20V5M15 20v-6M20 20V9M3 20h18")
    val Consultant = strokeIcon(
        "Consultant",
        "M5 5h14a1 1 0 0 1 1 1v9.5a1 1 0 0 1-1 1h-6.8L8 20v-3.5H5a1 1 0 0 1-1-1V6a1 1 0 0 1 1-1zM8.5 11h.01M12 11h.01M15.5 11h.01",
    )
    val Settings = strokeIcon("Settings", "M4 8h8.5M17.5 8H20M4 16h2.5M11.5 16H20", circle(15f, 8f, 2.4f), circle(9f, 16f, 2.4f))
    val Plus = strokeIcon("Plus", "M12 5v14M5 12h14", strokeWidth = 2.2f)

    // Controls
    val Close = strokeIcon("Close", "M6 6l12 12M18 6 6 18")
    val ChevronDown = strokeIcon("ChevronDown", "m7 10 5 5 5-5")
    val Calendar = strokeIcon("Calendar", rect(4f, 5.5f, 16f, 14.5f, 2f), "M4 10h16M8.5 3.5v4M15.5 3.5v4")
    val Tag = strokeIcon("Tag", "M4 4h7l9 9-7 7-9-9z", circle(8.5f, 8.5f, 1.3f))
    val Backspace = strokeIcon("Backspace", "M9 6h11v12H9l-5-6zM12.5 9.5l5 5M17.5 9.5l-5 5")
    val ArrowRight = strokeIcon("ArrowRight", "M5 12h14M13 6l6 6-6 6")
    val ChevronRight = strokeIcon("ChevronRight", "m10 6 6 6-6 6")
    val ChevronLeft = strokeIcon("ChevronLeft", "m14 6-6 6 6 6")
    val ArrowUp = strokeIcon("ArrowUp", "M12 19V5M6 11l6-6 6 6", strokeWidth = 2f)
    val NewChat = strokeIcon("NewChat", "M12 20h8M16.5 3.5a2.1 2.1 0 0 1 3 3L7 19l-4 1 1-4z")
    val Bookmark = strokeIcon("Bookmark", "M7 4h10a1 1 0 0 1 1 1v15l-6-4-6 4V5a1 1 0 0 1 1-1z")
    val Chats = strokeIcon("Chats", "M4 7h16M4 12h16M4 17h10")
    val Folder = strokeIcon("Folder", "M3.5 7A1.5 1.5 0 0 1 5 5.5h4l2 2h8A1.5 1.5 0 0 1 20.5 9v8.5A1.5 1.5 0 0 1 19 19H5a1.5 1.5 0 0 1-1.5-1.5z")
    val FolderPlus = strokeIcon("FolderPlus", "M3.5 7A1.5 1.5 0 0 1 5 5.5h4l2 2h8A1.5 1.5 0 0 1 20.5 9v8.5A1.5 1.5 0 0 1 19 19H5a1.5 1.5 0 0 1-1.5-1.5zM12 10.5v5M9.5 13h5")
    val Search = strokeIcon("Search", circle(11f, 11f, 6f), "M20 20l-4.5-4.5")
    val More = strokeIcon("More", "M6 12h.01M12 12h.01M18 12h.01", strokeWidth = 2.6f)
    val Usage = strokeIcon("Usage", "M4 19.5h16M7 16v-4M12 16V8M17 16v-6")
    val Trash = strokeIcon("Trash", "M4.5 7h15M9.5 7V4.5h5V7M6.5 7l.9 12.1a1 1 0 0 0 1 .9h7.2a1 1 0 0 0 1-.9L17.5 7M10 11v5M14 11v5")
    val Cloud = strokeIcon("Cloud", "M7 18.5a4.5 4.5 0 0 1-.4-9A6 6 0 0 1 18 9a4.8 4.8 0 0 1-.5 9.5z")
    val CloudDone = strokeIcon("CloudDone", "M7 18.5a4.5 4.5 0 0 1-.4-9A6 6 0 0 1 18 9a4.8 4.8 0 0 1-.5 9.5zM9.5 13.5l2 2 3.5-3.5")
    val CloudOff = strokeIcon("CloudOff", "M7 18.5a4.5 4.5 0 0 1-.4-9 6 6 0 0 1 2.2-3.3M11.5 5a6 6 0 0 1 6.5 4 4.8 4.8 0 0 1 2.4 8.3M4 4l16 16")
    val Download = strokeIcon("Download", "M12 4v11M7.5 10.5 12 15l4.5-4.5M5 19.5h14")
    val Upload = strokeIcon("Upload", "M12 15V4M7.5 8.5 12 4l4.5 4.5M5 19.5h14")
    val Table = strokeIcon("Table", rect(4f, 5f, 16f, 14f, 2f), "M4 10h16M4 14.5h16M10 10v9")
    val Repeat = strokeIcon("Repeat", "M4 11V9.5A2.5 2.5 0 0 1 6.5 7H19M16 4l3 3-3 3M20 13v1.5a2.5 2.5 0 0 1-2.5 2.5H5M8 20l-3-3 3-3")
    /** Two coins, one behind the other: currencies. */
    val Currency = strokeIcon("Currency", circle(9.5f, 9.5f, 5.5f), "M14.6 7.6a5.5 5.5 0 1 1-7 7")
    val Key = strokeIcon("Key", circle(8f, 15.5f, 3.5f), "M10.6 13 19 4.5M16 7.5l2.5 2.5M13.5 10l2 2")

    // Categories
    val Food = strokeIcon("Food", "M4 12h16a8 8 0 0 1-16 0zM9 20h6M9 8.5c0-1.5 1-2 1-3.5M14 8.5c0-1.5 1-2 1-3.5")
    val Jajan = strokeIcon("Jajan", "M7 9h10l-1.2 10.2a1 1 0 0 1-1 .8H9.2a1 1 0 0 1-1-.8zM6 9h12M13 9l2-5.5")
    val Transport = strokeIcon(
        "Transport",
        rect(6f, 3.5f, 12f, 14f, 3f),
        "M6 11h12M9 21l1.5-3.5M15 21l-1.5-3.5M9.5 14.3h.01M14.5 14.3h.01",
    )
    val Shopping = strokeIcon("Shopping", "M5 8h14l-1 12H6zM9 10V7a3 3 0 0 1 6 0v3")
    val Study = strokeIcon("Study", "M4 5.5h6a2 2 0 0 1 2 2V20a2 2 0 0 0-2-2H4zM20 5.5h-6a2 2 0 0 0-2 2V20a2 2 0 0 1 2-2h6z")
    val Bills = strokeIcon("Bills", "M4 10.5 12 4l8 6.5V19a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1zM10 14h4")
    val Subscriptions = strokeIcon("Subscriptions", "M4 11V9a3 3 0 0 1 3-3h12M16 3l3 3-3 3M20 13v2a3 3 0 0 1-3 3H5M8 21l-3-3 3-3")
    val Other = strokeIcon("Other", "M6 12h.01M12 12h.01M18 12h.01", strokeWidth = 2.6f)
    val Salary = strokeIcon("Salary", "M4 8h16v11H4zM9 8V5.5h6V8M4 13h16")
    val Allowance = strokeIcon("Allowance", "M7 4l5 7 5-7M12 11v9M8 13h8M8 16.5h8")
    val Gift = strokeIcon(
        "Gift",
        "M4.5 10.5h15V20h-15zM3.5 7.5h17v3h-17zM12 7.5V20M12 7.5C10.5 4.5 7 4.5 7 6.2s3 1.3 5 1.3zM12 7.5c1.5-3 5-3 5-1.3s-3 1.3-5 1.3z",
    )
    val Transfer = Subscriptions

    // Accounts
    val WeChat = strokeIcon("WeChat", "M5 5h14a1 1 0 0 1 1 1v9.5a1 1 0 0 1-1 1h-6.8L8 20v-3.5H5a1 1 0 0 1-1-1V6a1 1 0 0 1 1-1z")
    val Card = strokeIcon("Card", rect(3.5f, 6f, 17f, 13f, 2f), "M3.5 9.5h17M15.5 14h2")
    val Cash = strokeIcon("Cash", rect(3.5f, 7f, 17f, 10f, 1.5f), circle(12f, 12f, 2.2f))
    val Bank = strokeIcon("Bank", "M4 9.5 12 5l8 4.5M5.5 10v7M10 10v7M14 10v7M18.5 10v7M4 19.5h16")
}

fun accountIcon(kind: AccountKind): ImageVector = when (kind) {
    AccountKind.WECHAT -> FinanceIcons.WeChat
    AccountKind.ALIPAY -> FinanceIcons.Card
    AccountKind.CASH -> FinanceIcons.Cash
    AccountKind.BANK -> FinanceIcons.Bank
    AccountKind.OTHER -> FinanceIcons.Card
}

internal fun circle(cx: Float, cy: Float, r: Float): String =
    "M${cx - r} ${cy}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0"

/** SVG <rect x y width height rx> as path data. */
internal fun rect(x: Float, y: Float, w: Float, h: Float, r: Float): String =
    "M${x + r} ${y}h${w - 2 * r}a$r $r 0 0 1 $r ${r}v${h - 2 * r}a$r $r 0 0 1 ${-r} ${r}" +
        "h${-(w - 2 * r)}a$r $r 0 0 1 ${-r} ${-r}v${-(h - 2 * r)}a$r $r 0 0 1 $r ${-r}z"

internal fun strokeIcon(name: String, vararg paths: String, strokeWidth: Float = 1.6f): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        paths.forEach { d ->
            addPath(
                pathData = addPathNodes(d),
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = strokeWidth,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
    }.build()
