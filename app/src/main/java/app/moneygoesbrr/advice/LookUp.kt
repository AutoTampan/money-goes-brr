package app.moneygoesbrr.advice

import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.model.Entry
import app.moneygoesbrr.model.MAX_AMOUNT
import app.moneygoesbrr.model.Snapshot
import app.moneygoesbrr.text.formatRupiah
import app.moneygoesbrr.text.readAmount
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeParseException
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

private const val MOST_ENTRIES = 40
private const val MOST_MONTHS = 24

/** An answer that tells the AI what to do differently. */
private fun problem(text: String) = buildJsonObject { put("error", text) }

private fun JsonObject.text(name: String): String? =
    (get(name) as? JsonPrimitive)?.contentOrNull?.trim()?.ifEmpty { null }

/**
 * Searches the records for the AI. Every total is added up here, over all matches, so the AI never has
 * to. [args] come from the AI, so anything may be missing or wrong.
 */
fun lookUp(args: JsonObject, all: Snapshot): JsonObject {
    val from: LocalDate?
    val to: LocalDate?
    try {
        from = args.text("from")?.let(LocalDate::parse)
        to = args.text("to")?.let(LocalDate::parse)
    } catch (_: DateTimeParseException) {
        return problem("Write dates as YYYY-MM-DD.")
    }
    val category = args.text("category")
    val names = all.categories.associate { it.id to it.name }
    if (category != null && names.values.none { it.equals(category, ignoreCase = true) }) {
        return problem("There is no such category. The categories are: ${names.values.distinct().joinToString()}.")
    }
    val direction = args.text("direction")?.let { text -> Direction.entries.find { it.name == text.uppercase() } }
    val words = (args["words"] as? JsonArray).orEmpty()
        .mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim()?.ifEmpty { null } }

    fun inPeriod(day: LocalDate) = (from == null || day >= from) && (to == null || day <= to)
    val found = all.entries.filter { entry ->
        val name = names[entry.categoryId].orEmpty()
        inPeriod(entry.date) && (direction == null || entry.direction == direction) &&
            (category == null || name.equals(category, ignoreCase = true)) &&
            (words.isEmpty() || words.any { entry.description.contains(it, true) || name.contains(it, true) })
    }
    val newest = compareByDescending<Entry> { it.date }.thenByDescending { it.createdAt }.thenByDescending { it.id }
    val shown = found.sortedWith(if (args.text("sort") == "largest") compareByDescending<Entry> { it.amount }.then(newest) else newest)
        .take(MOST_ENTRIES)

    return buildJsonObject {
        put("entries_found", found.size)
        put("spent", formatRupiah(found.total(Direction.OUT)))
        put("received", formatRupiah(found.total(Direction.IN)))
        all.entries.minOfOrNull { it.date }?.let { put("records_start_on", "$it") }
        if (category == null) putJsonArray("by_category") {
            found.groupBy { it.categoryId }.entries.sortedByDescending { group -> group.value.sumOf { it.amount } }
                .forEach { (id, entries) ->
                    addJsonObject {
                        put("category", names[id])
                        put("direction", entries.first().direction.name)
                        put("total", formatRupiah(entries.sumOf { it.amount }))
                    }
                }
        }
        val months = found.groupBy { YearMonth.from(it.date) }.toSortedMap()
        if (months.size > 1) putJsonArray("by_month") {
            months.entries.toList().takeLast(MOST_MONTHS).forEach { (month, entries) ->
                addJsonObject {
                    put("month", "$month")
                    put("spent", formatRupiah(entries.total(Direction.OUT)))
                    put("received", formatRupiah(entries.total(Direction.IN)))
                }
            }
        }
        putJsonArray("entries") {
            shown.forEach {
                addJsonObject {
                    put("date", "${it.date}")
                    put("description", it.description)
                    put("amount", formatRupiah(it.amount))
                    put("direction", it.direction.name)
                    put("category", names[it.categoryId])
                }
            }
        }
        if (found.size > shown.size) put("entries_not_shown", found.size - shown.size)
        // Saving isn't spending, so it only belongs in an answer about everything in a period.
        if (category == null && direction == null && words.isEmpty()) {
            val goals = all.goals.associate { it.id to it.name }
            val moves = all.moves.filter { !it.bought && inPeriod(it.day) }
            if (moves.isNotEmpty()) putJsonArray("put_into_saving_goals") {
                moves.groupBy { it.goalId }.forEach { (id, own) ->
                    addJsonObject {
                        put("goal", goals[id])
                        put("total", formatRupiah(own.sumOf { it.amount }))
                    }
                }
            }
        }
    }
}

private fun List<Entry>.total(direction: Direction) = filter { it.direction == direction }.sumOf { it.amount }

/**
 * Does one sum for the AI. An amount it hands in must be in [known], or a made-up one would come back
 * looking like a real one. Small numbers can be counts, such as 12 months.
 */
fun calculate(args: JsonObject, known: Set<Long>): JsonObject {
    fun number(name: String) = args.text(name)?.let { it.toDoubleOrNull() ?: readAmount(it)?.toDouble() }
        ?.takeIf { abs(it) <= MAX_AMOUNT }
    val a = number("a") ?: return problem("a must be a number.")
    val b = number("b") ?: return problem("b must be a number.")
    if (listOf(a, b).any { abs(it) >= 1_000 && abs(it).roundToLong() !in known }) {
        return problem("Use only amounts from the figures, the look-ups and what the person wrote.")
    }
    val result = when (args.text("operation")) {
        "add" -> a + b
        "subtract" -> a - b
        "multiply" -> a * b
        "divide" -> if (b == 0.0) return problem("b can't be 0.") else a / b
        "percent" -> return if (b == 0.0) problem("b can't be 0.") else buildJsonObject { put("percent", percent(a / b)) }
        else -> return problem("operation must be add, subtract, multiply, divide or percent.")
    }
    if (abs(result) > MAX_AMOUNT) return problem("That is too large.")
    return buildJsonObject {
        put("as_money", formatRupiah(result.roundToLong()))
        if (abs(result) < 1_000) put("as_number", String.format(Locale.ROOT, "%.1f", result))
    }
}
