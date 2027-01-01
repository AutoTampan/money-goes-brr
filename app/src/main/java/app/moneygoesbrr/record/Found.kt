package app.moneygoesbrr.record

import app.moneygoesbrr.ai.AiEntry
import app.moneygoesbrr.model.Category
import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.model.Draft
import app.moneygoesbrr.model.Entry
import app.moneygoesbrr.model.MAX_AMOUNT
import java.time.LocalDate
import java.time.format.DateTimeParseException
import kotlinx.serialization.Serializable

private const val LONGEST_DESCRIPTION = 100

/**
 * Something the AI read in a picture. Unlike a typed line, nothing on the phone can check the amount, so it is
 * saved only after the person looked at it. [date] is ISO text. [known] means that the records already have
 * an entry like it.
 */
@Serializable
data class Found(
    val amount: Long, val direction: Direction, val description: String, val categoryId: Long, val date: String,
    val known: Boolean = false, val chosen: Boolean = !known,
) {
    fun toDraft() = Draft(amount, direction, description, categoryId, LocalDate.parse(date))
}

/** Keeps what can be an entry, in the order of the picture. */
fun checkFound(answer: List<AiEntry>, categories: List<Category>, entries: List<Entry>, today: LocalDate): List<Found> {
    // Each entry explains only one line, so two coffees on a list are both there when only one was recorded.
    val recorded = entries.map { Triple(it.date, it.amount, it.direction) }.toMutableList()
    return answer.mapNotNull { entry ->
        val direction = Direction.entries.find { it.name.equals(entry.direction.trim(), ignoreCase = true) }
        if (direction == null || entry.amount !in 1..MAX_AMOUNT) return@mapNotNull null
        val date = try { LocalDate.parse(entry.date.trim()) } catch (_: DateTimeParseException) { today }.coerceAtMost(today)
        val fitting = categories.filter { it.direction == direction }
        val category = fitting.find { it.name.equals(entry.category.trim(), ignoreCase = true) } ?: fitting.first { it.isOther }
        val description = entry.description.replace(Regex("""\s+"""), " ").trim().take(LONGEST_DESCRIPTION).ifEmpty { category.name }
        Found(entry.amount, direction, description, category.id, "$date", recorded.remove(Triple(date, entry.amount, direction)))
    }
}
