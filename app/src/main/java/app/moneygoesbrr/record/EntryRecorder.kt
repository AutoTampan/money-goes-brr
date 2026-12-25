package app.moneygoesbrr.record

import app.moneygoesbrr.ai.AiException
import app.moneygoesbrr.ai.AiProblem
import app.moneygoesbrr.ai.AiReader
import app.moneygoesbrr.ai.LineKind
import app.moneygoesbrr.ai.checkAnswer
import app.moneygoesbrr.data.GoalGoneException
import app.moneygoesbrr.data.MoneyRepository
import app.moneygoesbrr.data.NotEnoughException
import app.moneygoesbrr.model.Ask
import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.model.Draft
import app.moneygoesbrr.model.MoveDraft
import app.moneygoesbrr.model.PartResult
import app.moneygoesbrr.model.SavingAsk
import app.moneygoesbrr.text.LocalParser
import app.moneygoesbrr.text.SavingRead
import app.moneygoesbrr.text.looksLikeQuestion
import app.moneygoesbrr.text.namesADay
import app.moneygoesbrr.text.readSaving
import app.moneygoesbrr.text.splitLine
import app.moneygoesbrr.text.withoutAmounts
import java.time.LocalDate
import kotlinx.coroutines.flow.first

sealed interface RecordResult {
    /** [asks] still need an amount or a goal. [unused] are typed amounts that were not recorded. */
    data class Done(
        val savedIds: List<Long>, val asks: List<Ask>, val unused: List<Long>, val moveIds: List<Long> = emptyList(),
    ) : RecordResult

    /** The line is about saving, but there is no goal to save for. Nothing was saved. */
    data object NoGoal : RecordResult

    /** The line takes more out of [goal] than the [has] it holds. Nothing was saved. */
    data class NotEnough(val goal: String, val has: Long) : RecordResult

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
        val goals = repo.goals().first().map { it.goal }
        val parser = LocalParser(categories, repo.history())
        val pieces = splitLine(line)
        val saving = pieces.map { readSaving(it, goals, today) }
        val parts = pieces.zip(saving).filter { it.second == null }.map { parser.parse(it.first, today) }
        // In "yesterday coffee 15k and lunch 20k" the day most likely belongs to both.
        val sharedDay = pieces.any(::namesADay) && !pieces.all(::namesADay)

        val maybeQuestion = !spent && looksLikeQuestion(line)

        if (!maybeQuestion && !sharedDay && parts.none { it is PartResult.NeedsAi } && SavingRead.NeedsAi !in saving) {
            val drafts = parts.filterIsInstance<PartResult.Ready>().map { it.draft }
            val asks = parts.filterIsInstance<PartResult.AskAmount>().map { Ask(it.text) }
            val moves = mutableListOf<MoveDraft>()
            val moveAsks = mutableListOf<Ask>()
            pieces.zip(saving).forEach { (piece, read) ->
                if (read !is SavingRead.Move) return@forEach
                if (goals.isEmpty()) return RecordResult.NoGoal
                val goal = read.goal ?: goals.singleOrNull()
                if (goal != null && read.amount != null) moves += move(goal.id, read.amount, read.out, read.day)
                else moveAsks += Ask(piece, date = "${read.day}", saving = SavingAsk(read.out, goal?.id, read.amount))
            }
            return save(drafts, moves, asks + moveAsks, emptyList())
        }
        val answer = try {
            ai.read(line.trim(), categories, goals.map { it.name }, today)
        } catch (e: AiException) {
            return RecordResult.AiFailed(e.problem)
        }
        if (!spent && answer.kind == LineKind.QUESTION) return RecordResult.Question
        if (!spent && answer.kind == LineKind.UNSURE) return RecordResult.Unsure
        val checked = checkAnswer(line, answer.entries, categories, goals, today)
        if (goals.isEmpty() && checked.asks.any { it.saving != null }) return RecordResult.NoGoal
        return save(checked.drafts, checked.moves, checked.asks, checked.unused)
    }

    /** Records what the person typed after "How much was …?". */
    suspend fun answer(ask: Ask, amount: Long): RecordResult {
        val today = today()
        if (ask.saving != null) return finish(ask, ask.saving.copy(amount = amount))
        val categories = repo.categories().first()
        if (ask.direction != null && ask.categoryId != null && ask.date != null) {
            val draft = Draft(amount, ask.direction, ask.text, ask.categoryId, LocalDate.parse(ask.date))
            return save(listOf(draft))
        }
        val description = withoutAmounts(ask.text)
        val line = "$description Rp$amount".trim()
        val part = LocalParser(categories, repo.history()).parse(line, today)
        if (part is PartResult.Ready) return save(listOf(part.draft))

        val answer = try {
            ai.read(line, categories, emptyList(), today)
        } catch (e: AiException) {
            return RecordResult.AiFailed(e.problem)
        }
        // The amount is certain here, so record it even if the rest of the answer is no use.
        val drafts = checkAnswer(line, answer.entries, categories, emptyList(), today).drafts.ifEmpty {
            val other = categories.first { it.isOther && it.direction == Direction.OUT }
            listOf(Draft(amount, Direction.OUT, description.ifEmpty { other.name }, other.id, today))
        }
        return save(drafts)
    }

    /** Records what the person tapped after "Which goal?". */
    suspend fun choose(ask: Ask, goalId: Long): RecordResult = finish(ask, ask.saving!!.copy(goalId = goalId))

    /** Saves the move once everything about it is known. Until then the question stays, with what is known so far. */
    private suspend fun finish(ask: Ask, saving: SavingAsk): RecordResult {
        val day = ask.date?.let(LocalDate::parse) ?: today()
        if (saving.goalId == null || saving.amount == null) {
            return RecordResult.Done(emptyList(), listOf(ask.copy(saving = saving)), emptyList())
        }
        return save(emptyList(), listOf(move(saving.goalId, saving.amount, saving.out, day)))
    }

    private fun move(goalId: Long, amount: Long, out: Boolean, day: LocalDate) =
        MoveDraft(goalId, if (out) -amount else amount, day)

    private suspend fun save(
        drafts: List<Draft>, moves: List<MoveDraft> = emptyList(), asks: List<Ask> = emptyList(),
        unused: List<Long> = emptyList(),
    ): RecordResult {
        val saved = try {
            repo.save(drafts, moves)
        } catch (e: NotEnoughException) {
            return RecordResult.NotEnough(e.goal, e.has)
        } catch (_: GoalGoneException) {
            return RecordResult.NoGoal
        }
        return RecordResult.Done(saved.entryIds, asks, unused, saved.moveIds)
    }
}
