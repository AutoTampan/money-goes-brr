package app.moneygoesbrr.ai

import app.moneygoesbrr.model.Category
import app.moneygoesbrr.model.Chat
import app.moneygoesbrr.model.ChatMessage
import app.moneygoesbrr.model.Direction
import java.time.LocalDate
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

// What every AI gets to see. The instructions in GeminiClient explain it to the AI.

/** How often the AI may look something up for one answer, and then the answer itself. */
internal const val MOST_ROUNDS = 5

/** A line to read. */
internal fun lineFacts(line: String, categories: List<Category>, goals: List<String>, today: LocalDate): JsonObject {
    fun names(direction: Direction) =
        JsonArray(categories.filter { it.direction == direction }.map { JsonPrimitive(it.name) })
    return buildJsonObject {
        put("today", "$today")
        put("weekday", today.dayOfWeek.name.lowercase())
        put("categories_out", names(Direction.OUT))
        put("categories_in", names(Direction.IN))
        put("goals", JsonArray(goals.map(::JsonPrimitive)))
        put("line", line)
    }
}

/** What goes with a picture. */
internal fun pictureFacts(categories: List<Category>, today: LocalDate): JsonObject =
    JsonObject(lineFacts("", categories, emptyList(), today).filterKeys { it in setOf("today", "categories_out", "categories_in") })

/** An earlier message, as the AI sees it. */
internal fun ChatMessage.told(): String =
    if (mine) buildJsonObject { put("day", "$day"); put("question", text) }.toString() else text

/** The question to answer now, with how things are. */
internal fun ChatRequest.told(): String = buildJsonObject {
    put("day", "$today")
    put("weekday", today.dayOfWeek.name.lowercase())
    memory.notes?.let { put("notes", it.text) }
    put("figures", figures)
    put("question", question)
}.toString()

/** The part of a chat that becomes notes. */
internal fun Chat.told(): JsonObject = buildJsonObject {
    notes?.let { put("notes", it.text) }
    putJsonArray("messages") {
        messages.forEach {
            addJsonObject {
                put("day", "${it.day}")
                put("from", if (it.mine) "person" else "helper")
                put("text", it.text)
            }
        }
    }
}
