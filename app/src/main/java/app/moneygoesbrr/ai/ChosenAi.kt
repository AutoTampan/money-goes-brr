package app.moneygoesbrr.ai

import app.moneygoesbrr.model.Category
import app.moneygoesbrr.model.Chat
import java.time.LocalDate
import kotlinx.serialization.json.JsonObject

/** Gemini for someone with a key of their own, and the free AI for everyone else, once they agreed to it. */
class ChosenAi(
    private val hasKey: suspend () -> Boolean, private val freeAllowed: () -> Boolean,
    private val gemini: AiReader, private val free: AiReader,
) : AiReader {
    private suspend fun chosen(): AiReader = when {
        hasKey() -> gemini
        freeAllowed() -> free
        else -> throw AiException(AiProblem.ASK_FIRST)
    }

    override suspend fun read(line: String, categories: List<Category>, goals: List<String>, today: LocalDate) =
        chosen().read(line, categories, goals, today)

    override suspend fun converse(request: ChatRequest, tool: suspend (String, JsonObject) -> JsonObject) =
        chosen().converse(request, tool)

    override suspend fun summarize(chat: Chat) = chosen().summarize(chat)

    /** The person agrees to this apart from lines and questions, because a picture can show much more. */
    override suspend fun scan(picture: ByteArray, categories: List<Category>, today: LocalDate) =
        (if (hasKey()) gemini else free).scan(picture, categories, today)

    /** Never the free AI, which is too limited for this. */
    override suspend fun divide(facts: JsonObject) = if (hasKey()) gemini.divide(facts) else super.divide(facts)
}
