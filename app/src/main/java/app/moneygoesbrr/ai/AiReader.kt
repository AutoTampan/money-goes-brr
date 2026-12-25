package app.moneygoesbrr.ai

import app.moneygoesbrr.model.Category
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

enum class LineKind { ENTRIES, QUESTION, UNSURE }

/** What a typed line is. [entries] are what it records if it is not a question. */
data class AiLine(val kind: LineKind, val entries: List<AiEntry>)

enum class AiProblem { NO_KEY, BAD_KEY, NO_MODEL, LIMIT, UNREACHABLE, NO_ANSWER }

class AiException(val problem: AiProblem, cause: Throwable? = null) : Exception(problem.name, cause)

interface AiReader {
    /** Throws [AiException] when there is no usable answer. */
    suspend fun read(line: String, categories: List<Category>, goals: List<String>, today: LocalDate): AiLine

    /** Answers a money question from [facts] only. Throws [AiException] when there is no usable answer. */
    suspend fun advise(question: String, facts: JsonObject): String
}
