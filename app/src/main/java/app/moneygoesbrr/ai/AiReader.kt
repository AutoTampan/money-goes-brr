package app.moneygoesbrr.ai

import app.moneygoesbrr.model.Category
import java.time.LocalDate
import kotlinx.serialization.Serializable

/** One entry as the AI describes it. Nothing in it is trusted until [checkAnswer]. */
@Serializable
data class AiEntry(
    val description: String,
    val amount: Long,
    val direction: String,
    val category: String,
    val date: String,
)

enum class AiProblem { NO_KEY, BAD_KEY, NO_MODEL, LIMIT, UNREACHABLE }

class AiException(val problem: AiProblem, cause: Throwable? = null) : Exception(problem.name, cause)

interface AiReader {
    /** Throws [AiException] when there is no usable answer. */
    suspend fun read(line: String, categories: List<Category>, today: LocalDate): List<AiEntry>
}
