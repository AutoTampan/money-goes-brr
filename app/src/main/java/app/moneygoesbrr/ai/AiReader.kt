package app.moneygoesbrr.ai

import app.moneygoesbrr.model.Category
import app.moneygoesbrr.model.Chat
import java.time.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/** The [AiEntry.direction] of money that goes into a saving goal, or comes out of it. */
const val AI_SAVE = "SAVE"
const val AI_TAKE = "TAKE"

/**
 * One entry as the AI describes it. Nothing in it is trusted until [checkAnswer]. For [AI_SAVE] and
 * [AI_TAKE], the category is the name of a goal.
 */
@Serializable
data class AiEntry(
    val description: String,
    val amount: Long,
    val direction: String,
    val category: String,
    val date: String,
)

/** Searches the entries. */
const val TOOL_LOOK_UP = "look_up"
/** Does one sum. */
const val TOOL_CALCULATE = "calculate"

/** [figures] are how things are now, and [memory] is what was said before. */
data class ChatRequest(val question: String, val today: LocalDate, val figures: JsonObject, val memory: Chat)

/** What the AI found in a picture. */
@Serializable
internal data class ReadPicture(val entries: List<AiEntry>)

enum class LineKind { ENTRIES, QUESTION, UNSURE }

/** What a typed line is. [entries] are what it records if it is not a question. */
data class AiLine(val kind: LineKind, val entries: List<AiEntry>)

/** The answer to reading a line, as the AI writes it. */
@Serializable
internal data class ReadLine(val kind: String, val entries: List<AiEntry>) {
    // A kind it made up is as good as not knowing.
    fun toModel() = AiLine(LineKind.entries.find { it.name == kind.trim().uppercase() } ?: LineKind.UNSURE, entries)
}

const val AI_SPEND = "SPEND"

/** One part of a salary as the AI describes it. [categories] are for [AI_SPEND], and [goal] is for [AI_SAVE]. */
@Serializable
data class AiPart(
    val name: String, val amount: Long, val kind: String, val categories: List<String> = emptyList(),
    val goal: String = "", val why: String = "",
)

/** Nothing in it is trusted until the planner checked it. */
@Serializable
data class AiPlan(val parts: List<AiPart>, val message: String = "")

enum class AiProblem {
    NO_KEY, BAD_KEY, NO_MODEL, LIMIT, UNREACHABLE, NO_ANSWER,
    /** The person hasn't agreed to use the free AI yet. */
    ASK_FIRST,
    /** This phone has used its free questions for today. */
    FREE_LIMIT,
    /** Everyone together has used the free AI for today. */
    FREE_USED_UP,
    FREE_BUSY, FREE_OFF, TOO_LONG,
}

class AiException(val problem: AiProblem, cause: Throwable? = null) : Exception(problem.name, cause)

interface AiReader {
    /** Throws [AiException] when there is no usable answer. */
    suspend fun read(line: String, categories: List<Category>, goals: List<String>, today: LocalDate): AiLine

    /**
     * Answers a question in the advice chat. [tool] runs a tool the AI asks for, by name and with its
     * arguments, and gives what the AI gets back. Throws [AiException] when there is no usable answer.
     */
    suspend fun converse(request: ChatRequest, tool: suspend (String, JsonObject) -> JsonObject): String

    /** Condenses a part of the chat, with the notes from before it, into new notes. Throws [AiException]. */
    suspend fun summarize(chat: Chat): String

    /** Finds what was paid or received in a picture, a JPEG of a receipt or a screenshot. Throws [AiException]. */
    suspend fun scan(picture: ByteArray, categories: List<Category>, today: LocalDate): List<AiEntry>

    /** Divides a salary, from what [facts] say. Only Gemini can, with the person's own key. Throws [AiException]. */
    suspend fun divide(facts: JsonObject): AiPlan = throw AiException(AiProblem.NO_KEY)
}
