package com.personal.finance.ui

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.minus

private fun String.titleCase() = lowercase().replaceFirstChar { it.uppercase() }

/** "Thu 24 Dec". */
fun LocalDate.shortLabel(): String = "${dayOfWeek.name.titleCase().take(3)} $dayOfMonth ${month.name.titleCase().take(3)}"

/** "December". */
fun LocalDate.monthName(): String = month.name.titleCase()

/** "Today", "Yesterday", or null for other days. */
fun LocalDate.relativeName(today: LocalDate): String? = when (this) {
    today -> "Today"
    today.minus(1, DateTimeUnit.DAY) -> "Yesterday"
    else -> null
}

/** "Today", "Yesterday", or "Tue 22 Dec". */
fun LocalDate.pickerLabel(today: LocalDate): String = relativeName(today) ?: shortLabel()

/** "12:42". */
fun LocalTime.hhmm(): String = "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"
