package com.personal.finance.backup

import com.personal.finance.ui.hhmm
import com.personal.finance.ui.shortLabel
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** Words for the backup status: "Backed up just now", "Waiting for internet", … */
object BackupText {
    fun status(status: CloudStatus, nowMillis: Long, tz: TimeZone): String = when (status) {
        CloudStatus.Off -> "Off"
        is CloudStatus.Uploading -> "Backing up…"
        is CloudStatus.UpToDate -> "Backed up ${ago(status.at, nowMillis, tz)}"
        is CloudStatus.Offline -> "Waiting for internet" + (status.lastAt?.let { " · last ${ago(it, nowMillis, tz)}" } ?: "")
        is CloudStatus.Failed -> "Not backed up: ${status.message}"
    }

    /** "just now", "5 min ago", "3 h ago", then "on Tue 22 Dec at 09:12". */
    fun ago(atMillis: Long, nowMillis: Long, tz: TimeZone): String {
        val minutes = (nowMillis - atMillis) / 60_000
        return when {
            minutes < 1 -> "just now"
            minutes < 60 -> "$minutes min ago"
            minutes < 12 * 60 -> "${minutes / 60} h ago"
            else -> {
                val at = Instant.fromEpochMilliseconds(atMillis).toLocalDateTime(tz)
                "on ${at.date.shortLabel()} at ${at.time.hhmm()}"
            }
        }
    }

    /** "156 entries, 4 accounts, 8 categories and 3 chats". */
    fun contents(data: BackupData): String {
        fun n(count: Int, one: String, many: String) = if (count == 1) "1 $one" else "$count $many"
        return listOf(
            n(data.entries.size, "entry", "entries"),
            n(data.accounts.size, "account", "accounts"),
            n(data.categories.size, "category", "categories"),
            n(data.conversations.size, "chat", "chats"),
        ).let { it.dropLast(1).joinToString(", ") + " and " + it.last() }
    }
}
