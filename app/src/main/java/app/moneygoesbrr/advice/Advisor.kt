package app.moneygoesbrr.advice

import app.moneygoesbrr.ai.AiException
import app.moneygoesbrr.ai.AiProblem
import app.moneygoesbrr.ai.AiReader
import app.moneygoesbrr.ai.ChatRequest
import app.moneygoesbrr.ai.TOOL_CALCULATE
import app.moneygoesbrr.ai.TOOL_LOOK_UP
import app.moneygoesbrr.data.ChatRepository
import app.moneygoesbrr.data.MoneyRepository
import app.moneygoesbrr.model.ChatNotes
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Answers questions in the one advice chat. It reads the records and never changes them. */
class Advisor(
    private val repo: MoneyRepository, private val chat: ChatRepository, private val ai: AiReader,
    private val today: () -> LocalDate,
) {
    /** Adds the question and its answer to the chat, and gives the id of the answer. Throws [AiException]. */
    suspend fun ask(question: String): Long {
        val day = today()
        val figures = figures(question, day)
        val memory = chat.memory()
        // The answer may only hold amounts that are in one of these.
        val known = (memory.messages.map { it.text } + memory.notes?.text.orEmpty() + question + figures.toString())
            .flatMap(::amounts).toMutableSet()
        val raw = ai.converse(ChatRequest(question, day, figures, memory)) { tool, args ->
            when (tool) {
                TOOL_LOOK_UP -> lookUp(args, repo.snapshot())
                TOOL_CALCULATE -> calculate(args, known)
                else -> buildJsonObject { put("error", "There is no such tool.") }
            }.also { known += amounts(it.toString()) }
        }
        val answer = checkAdvice(raw, known).ifEmpty { throw AiException(AiProblem.NO_ANSWER) }
        return chat.add(question, answer, day)
    }

    /**
     * Turns the older part of a long chat into notes, so each question stays small enough to send. The
     * person still sees every message. Without an answer from the AI, a later question tries again.
     */
    suspend fun shorten() {
        val memory = chat.memory()
        if (memory.messages.size <= LONG) return
        val old = memory.messages.dropLast(RECENT)
        val sources = old.map { it.text } + memory.notes?.text.orEmpty()
        val notes = try {
            checkAdvice(ai.summarize(memory.copy(messages = old)), sources.flatMap(::amounts).toSet())
        } catch (_: AiException) {
            return
        }
        if (notes.isNotEmpty()) chat.setNotes(ChatNotes(notes, old.last().id))
    }

    private suspend fun figures(question: String, day: LocalDate): JsonObject = moneyFacts(
        question, day, repo.month(YearMonth.from(day)).first(), repo.money().first(), repo.usualPerDay(day),
        repo.goals().first().map { GoalFigures(it, savedPerMonth(repo.movesOf(it.goal.id).first(), day)) },
        repo.repeats().first(),
    )

    companion object {
        /** How many messages are sent in full before the older ones become notes, and how many stay. */
        const val LONG = 40
        const val RECENT = 20
    }
}
