package app.moneygoesbrr.record

import app.moneygoesbrr.ai.AiException
import app.moneygoesbrr.ai.AiProblem
import app.moneygoesbrr.ai.AiReader
import app.moneygoesbrr.ai.LineKind
import app.moneygoesbrr.ai.checkAnswer
import app.moneygoesbrr.data.MoneyRepository
import app.moneygoesbrr.model.Ask
import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.model.Draft
import app.moneygoesbrr.model.PartResult
import app.moneygoesbrr.text.LocalParser
import app.moneygoesbrr.text.looksLikeQuestion
import app.moneygoesbrr.text.namesADay
import app.moneygoesbrr.text.splitLine
import app.moneygoesbrr.text.withoutAmounts
import java.time.LocalDate
import kotlinx.coroutines.flow.first

sealed interface RecordResult {
    /** [asks] still need an amount. [unused] are typed amounts that were not recorded. */
    data class Done(val savedIds: List<Long>, val asks: List<Ask>, val unused: List<Long>) : RecordResult

    /** The line is a money question. Nothing was saved. */
    data object Question : RecordResult

    /** It could be spending or a question. Nothing was saved. */
    data object Unsure : RecordResult

    /** Nothing was saved. */
    data class AiFailed(val problem: AiProblem) : RecordResult
}

/** Turns a typed line into saved entries, asking the AI only when a part needs it. */
class EntryRecorder(
    private val repo: MoneyRepository,
    private val ai: AiReader,
    private val today: () -> LocalDate,
) {
    /** With [spent], the person has said that the line is not a question. */
    suspend fun record(line: String, spent: Boolean = false): RecordResult {
        val today = today()
        val categories = repo.categories().first()
        val parser = LocalParser(categories, repo.history())
        val pieces = splitLine(line)
        val parts = pieces.map { parser.parse(it, today) }
        // In "yesterday coffee 15k and lunch 20k" the day most likely belongs to both.
        val sharedDay = pieces.any(::namesADay) && !pieces.all(::namesADay)

        val maybeQuestion = !spent && looksLikeQuestion(line)

        if (!maybeQuestion && !sharedDay && parts.none { it is PartResult.NeedsAi }) {
            val drafts = parts.filterIsInstance<PartResult.Ready>().map { it.draft }
            val asks = parts.filterIsInstance<PartResult.AskAmount>().map { Ask(it.text) }
            return RecordResult.Done(save(drafts), asks, emptyList())
        }
        val answer = try {
            ai.read(line.trim(), categories, today)
        } catch (e: AiException) {
            return RecordResult.AiFailed(e.problem)
        }
        if (!spent && answer.kind == LineKind.QUESTION) return RecordResult.Question
        if (!spent && answer.kind == LineKind.UNSURE) return RecordResult.Unsure
        val checked = checkAnswer(line, answer.entries, categories, today)
        return RecordResult.Done(save(checked.drafts), checked.asks, checked.unused)
    }

    /** Records what the person typed after "How much was …?". */
    suspend fun answer(ask: Ask, amount: Long): RecordResult {
        val today = today()
        val categories = repo.categories().first()
        if (ask.direction != null && ask.categoryId != null && ask.date != null) {
            val draft = Draft(amount, ask.direction, ask.text, ask.categoryId, LocalDate.parse(ask.date))
            return RecordResult.Done(save(listOf(draft)), emptyList(), emptyList())
        }
        val description = withoutAmounts(ask.text)
        val line = "$description Rp$amount".trim()
        val part = LocalParser(categories, repo.history()).parse(line, today)
        if (part is PartResult.Ready) return RecordResult.Done(save(listOf(part.draft)), emptyList(), emptyList())

        val answer = try {
            ai.read(line, categories, today)
        } catch (e: AiException) {
            return RecordResult.AiFailed(e.problem)
        }
        // The amount is certain here, so record it even if the rest of the answer is no use.
        val drafts = checkAnswer(line, answer.entries, categories, today).drafts.ifEmpty {
            val other = categories.first { it.isOther && it.direction == Direction.OUT }
            listOf(Draft(amount, Direction.OUT, description.ifEmpty { other.name }, other.id, today))
        }
        return RecordResult.Done(save(drafts), emptyList(), emptyList())
    }

    private suspend fun save(drafts: List<Draft>): List<Long> =
        if (drafts.isEmpty()) emptyList() else repo.add(drafts)
}
