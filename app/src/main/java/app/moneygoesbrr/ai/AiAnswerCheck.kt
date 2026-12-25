package app.moneygoesbrr.ai

import app.moneygoesbrr.model.Ask
import app.moneygoesbrr.model.Category
import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.model.Draft
import app.moneygoesbrr.model.Goal
import app.moneygoesbrr.model.MoveDraft
import app.moneygoesbrr.model.SavingAsk
import app.moneygoesbrr.text.findAmounts
import java.time.LocalDate
import java.time.format.DateTimeParseException

/** [asks] are entries without a sure amount or goal. [unused] are amounts no entry used. */
data class CheckedAnswer(
    val drafts: List<Draft>, val asks: List<Ask>, val unused: List<Long>, val moves: List<MoveDraft> = emptyList(),
)

/** Keeps only what the typed [line] supports. The AI can't add or change an amount. */
fun checkAnswer(
    line: String,
    answer: List<AiEntry>,
    categories: List<Category>,
    goals: List<Goal>,
    today: LocalDate,
): CheckedAnswer {
    val unused = findAmounts(line).map { it.value }.toMutableList()
    if (answer.isEmpty()) return CheckedAnswer(emptyList(), listOf(Ask(line.trim())), emptyList())

    val drafts = mutableListOf<Draft>()
    val asks = mutableListOf<Ask>()
    val moves = mutableListOf<MoveDraft>()
    for (entry in answer) {
        val way = entry.direction.trim().uppercase()
        if (way == AI_SAVE || way == AI_TAKE) {
            val out = way == AI_TAKE
            val goal = goals.find { it.name.equals(entry.category.trim(), ignoreCase = true) }
            val amount = entry.amount.takeIf(unused::remove)
            val day = parseDate(entry.date)?.takeIf { it <= today } ?: today
            if (goal != null && amount != null) moves += MoveDraft(goal.id, if (out) -amount else amount, day)
            // Never guess the goal here, even if there is only one: the line may name something else.
            else asks += Ask(entry.description.trim().ifEmpty { line.trim() }, date = "$day", saving = SavingAsk(out, goal?.id, amount))
            continue
        }
        val direction = Direction.entries.find { it.name.equals(entry.direction.trim(), ignoreCase = true) }
        val date = parseDate(entry.date)
        if (direction == null || date == null || date > today) {
            asks += Ask(entry.description.trim().ifEmpty { line.trim() })
            continue
        }
        val sameDirection = categories.filter { it.direction == direction }
        val category = sameDirection.find { it.name.equals(entry.category.trim(), ignoreCase = true) }
            ?: sameDirection.first { it.isOther }
        val description = entry.description.trim().ifEmpty { category.name }
        if (unused.remove(entry.amount)) {
            drafts += Draft(entry.amount, direction, description, category.id, date)
        } else {
            asks += Ask(description, direction, category.id, "$date")
        }
    }
    return CheckedAnswer(drafts, asks, unused, moves)
}

private fun parseDate(text: String): LocalDate? =
    try { LocalDate.parse(text.trim()) } catch (_: DateTimeParseException) { null }
