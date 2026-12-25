package app.moneygoesbrr.ai

import app.moneygoesbrr.model.Category
import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.model.Draft
import app.moneygoesbrr.text.findAmounts
import java.time.LocalDate
import java.time.format.DateTimeParseException

/** [asks] are descriptions without a sure amount. [unused] are amounts no entry used. */
data class CheckedAnswer(val drafts: List<Draft>, val asks: List<String>, val unused: List<Long>)

/** Keeps only what the typed [line] supports. The AI can't add or change an amount. */
fun checkAnswer(
    line: String,
    answer: List<AiEntry>,
    categories: List<Category>,
    today: LocalDate,
): CheckedAnswer {
    val unused = findAmounts(line).map { it.value }.toMutableList()
    if (answer.isEmpty()) return CheckedAnswer(emptyList(), listOf(line.trim()), emptyList())

    val drafts = mutableListOf<Draft>()
    val asks = mutableListOf<String>()
    for (entry in answer) {
        val direction = Direction.entries.find { it.name.equals(entry.direction.trim(), ignoreCase = true) }
        val date = parseDate(entry.date)
        if (direction == null || date == null || date > today || !unused.remove(entry.amount)) {
            asks += entry.description.trim().ifEmpty { line.trim() }
            continue
        }
        val sameDirection = categories.filter { it.direction == direction }
        val category = sameDirection.find { it.name.equals(entry.category.trim(), ignoreCase = true) }
            ?: sameDirection.first { it.isOther }
        drafts += Draft(
            entry.amount, direction, entry.description.trim().ifEmpty { category.name }, category.id, date,
        )
    }
    return CheckedAnswer(drafts, asks, unused)
}

private fun parseDate(text: String): LocalDate? =
    try { LocalDate.parse(text.trim()) } catch (_: DateTimeParseException) { null }
