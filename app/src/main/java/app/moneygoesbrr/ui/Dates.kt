package app.moneygoesbrr.ui

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun format(pattern: String) = DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH)
private val monthName = format("MMMM yyyy")
private val monthOnly = format("MMMM")
private val dayInMonth = format("EEEE d")
private val dayAndMonth = format("d MMMM")
private val fullDate = format("d MMMM yyyy")

fun YearMonth.title(): String = format(monthName)

/** "December". */
fun YearMonth.name(): String = format(monthOnly)

/** "Today, Friday 25", for a list that is already about one month. */
fun LocalDate.dayTitle(today: LocalDate): String = prefix(today) + format(dayInMonth)

/** "Today, 25 December". */
fun LocalDate.fullTitle(today: LocalDate): String =
    prefix(today) + format(if (year == today.year) dayAndMonth else fullDate)

private fun LocalDate.prefix(today: LocalDate) = when (this) {
    today -> "Today, "
    today.minusDays(1) -> "Yesterday, "
    else -> ""
}
