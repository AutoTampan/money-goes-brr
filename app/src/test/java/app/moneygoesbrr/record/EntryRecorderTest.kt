package app.moneygoesbrr.record

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.moneygoesbrr.ai.AiEntry
import app.moneygoesbrr.ai.AiException
import app.moneygoesbrr.ai.AiProblem
import app.moneygoesbrr.ai.AiLine
import app.moneygoesbrr.ai.AiReader
import app.moneygoesbrr.ai.ChatRequest
import app.moneygoesbrr.ai.LineKind
import app.moneygoesbrr.data.AppDatabase
import app.moneygoesbrr.data.MoneyRepository
import app.moneygoesbrr.model.Ask
import app.moneygoesbrr.model.Category
import app.moneygoesbrr.model.Chat
import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.model.SavingAsk
import app.moneygoesbrr.record.RecordResult.AiFailed
import app.moneygoesbrr.record.RecordResult.Done
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EntryRecorderTest {
    private val today = LocalDate.of(2026, 12, 25)
    private val db = AppDatabase.inMemory(ApplicationProvider.getApplicationContext())
    private val repo = MoneyRepository(db)
    private val asked = mutableListOf<String>()
    private var answer: () -> List<AiEntry> = { error("The AI should not be asked") }
    private var kind = LineKind.ENTRIES
    private val ai = object : AiReader {
        override suspend fun scan(picture: ByteArray, categories: List<app.moneygoesbrr.model.Category>, today: LocalDate): List<AiEntry> = error("No picture here")
        override suspend fun read(line: String, categories: List<Category>, goals: List<String>, today: LocalDate): AiLine {
            asked += line
            return AiLine(kind, answer())
        }
        override suspend fun converse(request: ChatRequest, tool: suspend (String, JsonObject) -> JsonObject) = error("The recorder never asks for advice")
        override suspend fun summarize(chat: Chat) = error("The recorder never asks for notes")
    }
    private val recorder = EntryRecorder(repo, ai) { today }

    @After fun close() = db.close()

    private fun record(line: String) = runBlocking { recorder.record(line) }
    private fun saved() = runBlocking { repo.snapshot().entries.map { it.description to it.amount } }

    @Test fun simpleLinesNeverNeedTheAi() {
        assertEquals(3, (record("coffee 15k, parking 5 ribu, got paid 6jt") as Done).savedIds.size)
        assertEquals(listOf("coffee" to 15_000L, "parking" to 5_000L, "got paid" to 6_000_000L), saved())
        assertEquals(emptyList<String>(), asked)
    }

    @Test fun asksForAMissingAmount() {
        val done = record("coffee 15k, parking") as Done
        assertEquals(listOf(Ask("parking")), done.asks)
        assertEquals(listOf("coffee" to 15_000L), saved())
        assertEquals(emptyList<String>(), asked)
    }

    @Test fun sendsTheWholeLineOnce() {
        answer = { listOf(AiEntry("coffee", 15_000, "OUT", "Food & drink", "2026-12-25"),
            AiEntry("zorp", 10_000, "OUT", "Fun", "2026-12-24")) }
        assertEquals(2, (record("coffee 15k, zorp 10k") as Done).savedIds.size)
        assertEquals(listOf("coffee 15k, zorp 10k"), asked)
        assertEquals(listOf("coffee" to 15_000L, "zorp" to 10_000L), saved())
    }

    @Test fun savesNothingWhenTheAiFails() {
        answer = { throw AiException(AiProblem.UNREACHABLE) }
        assertEquals(AiFailed(AiProblem.UNREACHABLE), record("coffee 15k, zorp 10k"))
        assertEquals(emptyList<Any>(), saved())
    }

    @Test fun aDaySaidOnceMayMeanTheWholeLine() {
        answer = { emptyList() }
        listOf("yesterday coffee 15k and lunch 20k", "coffee 15k, lunch 20k yesterday").forEach { record(it) }
        assertEquals(2, asked.size)
        record("coffee 15k yesterday, lunch 20k yesterday")
        assertEquals(2, asked.size)
    }

    @Test fun anAnswerKeepsWhatTheAiAlreadyKnew() {
        val friday = LocalDate.of(2026, 12, 18)
        runBlocking { recorder.answer(Ask("shirt", Direction.IN, 9, "$friday"), 200_000) }
        val entry = runBlocking { repo.snapshot().entries.single() }
        assertEquals(listOf(Direction.IN, 9L, friday), listOf(entry.direction, entry.categoryId, entry.date))
    }

    @Test fun aQuestionIsNeverSaved() {
        answer = { emptyList() }
        kind = LineKind.QUESTION
        // Without the check, the phone alone would save this one as coffee.
        assertEquals(RecordResult.Question, record("can i buy coffee 50k"))
        kind = LineKind.UNSURE
        assertEquals(RecordResult.Unsure, record("coffee 50k ga ya"))
        assertEquals(emptyList<Any>(), saved())
    }

    @Test fun thePersonCanSayItWasSpending() {
        kind = LineKind.UNSURE
        answer = { listOf(AiEntry("zorp", 50_000, "OUT", "Fun", "2026-12-25")) }
        assertEquals(RecordResult.Unsure, record("zorp 50k bisa"))
        assertEquals(1, (runBlocking { recorder.record("zorp 50k bisa", spent = true) } as Done).savedIds.size)
        assertEquals(listOf("zorp" to 50_000L), saved())
    }

    @Test fun aLineThatOnlyLooksLikeAQuestionIsSaved() {
        answer = { listOf(AiEntry("coffee", 15_000, "OUT", "Food & drink", "2026-12-25")) }
        record("coffee 15k is it?")
        assertEquals(listOf("coffee" to 15_000L), saved())
    }

    private fun goal(name: String) = runBlocking { repo.saveGoal(0, name, 5_000_000, null) }
    private fun goals() = runBlocking { repo.goals().first().associate { it.goal.name to it.saved } }

    @Test fun savingLinesNeverNeedTheAi() {
        goal("Laptop")
        val done = record("coffee 15k, add 100k to laptop, nabung 20rb") as Done
        assertEquals(1 to 2, done.savedIds.size to done.moveIds.size)
        record("take 50k from laptop")
        assertEquals(mapOf("Laptop" to 70_000L), goals())
        assertEquals(listOf("coffee" to 15_000L), saved())
        assertEquals(emptyList<String>(), asked)
    }

    @Test fun asksForTheAmountAndThenTheGoal() {
        goal("Laptop"); val bali = goal("Bali")
        val first = (record("add 100 to saving") as Done).asks.single()
        assertEquals(SavingAsk(false), first.saving)
        val second = (runBlocking { recorder.answer(first, 100_000) } as Done).asks.single()
        assertEquals(SavingAsk(false, null, 100_000), second.saving)
        assertEquals(1, (runBlocking { recorder.choose(second, bali) } as Done).moveIds.size)
        assertEquals(mapOf("Laptop" to 0L, "Bali" to 100_000L), goals())
    }

    @Test fun savingWithoutAGoalSavesNothing() {
        assertEquals(RecordResult.NoGoal, record("coffee 15k, nabung 100k"))
        assertEquals(emptyList<Any>(), saved())
    }

    @Test fun takingOutTooMuchSavesNothing() {
        goal("Laptop")
        record("add 100k to laptop")
        assertEquals(RecordResult.NotEnough("Laptop", 100_000), record("coffee 15k, take 60k from laptop, take 60k from laptop"))
        assertEquals(emptyList<Any>(), saved())
        assertEquals(mapOf("Laptop" to 100_000L), goals())
    }

    @Test fun theAiNeverPutsMoneyInAGoalTheLineDidNotName() {
        goal("Laptop")
        answer = { listOf(AiEntry("phone", 100_000, "SAVE", "", "2026-12-25")) }
        val done = record("add 100k to phone") as Done
        assertEquals(SavingAsk(false, null, 100_000), done.asks.single().saving)
        assertEquals(mapOf("Laptop" to 0L), goals())
    }

    @Test fun aSavingQuestionIsNotSaved() {
        goal("Laptop")
        answer = { emptyList() }
        kind = LineKind.QUESTION
        listOf("can i add 100k to laptop", "am i on track for my laptop", "should i save 100k").forEach {
            assertEquals(it, RecordResult.Question, record(it))
        }
        assertEquals(mapOf("Laptop" to 0L), goals())
    }

    @Test fun blankLineDoesNothing() =
        assertEquals(Done(emptyList(), emptyList(), emptyList()), record("  "))

    @Test fun remembersACategoryFromBefore() {
        answer = { listOf(AiEntry("zorp", 10_000, "OUT", "Fun", "2026-12-25")) }
        record("zorp 10k")
        record("zorp 12k")
        assertEquals(1, asked.size)
        assertEquals(listOf("zorp" to 10_000L, "zorp" to 12_000L), saved())
    }

    @Test fun answeringAQuestionSavesIt() {
        val cases = listOf("parking" to "parking", "coffee 15" to "coffee", "laptop 5m" to "laptop",
            "2 coffees" to "2 coffees")
        cases.forEach { (ask, _) -> runBlocking { recorder.answer(Ask(ask), 500) } }
        assertEquals(cases.map { it.second to 500L }, saved())
        assertEquals(emptyList<String>(), asked)
    }

    @Test fun answeringAboutAnUnknownThingAsksTheAi() {
        answer = { listOf(AiEntry("zorp", 5_000, "OUT", "Fun", "2026-12-25")) }
        runBlocking { recorder.answer(Ask("zorp"), 5_000) }
        assertEquals(listOf("zorp Rp5000"), asked)
        assertEquals(listOf("zorp" to 5_000L), saved())
    }

    @Test fun anAnswerIsSavedEvenWhenTheAiMakesNoSense() {
        answer = { emptyList() }
        runBlocking { recorder.answer(Ask("zorp 10k"), 5_000) }
        assertEquals(listOf("zorp" to 5_000L), saved())
    }
}
