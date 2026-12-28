package app.moneygoesbrr

import android.content.Context
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import app.moneygoesbrr.ai.AiEntry
import app.moneygoesbrr.ai.AiException
import app.moneygoesbrr.ai.AiLine
import app.moneygoesbrr.ai.AiPlan
import app.moneygoesbrr.ai.AiProblem
import app.moneygoesbrr.ai.AiReader
import app.moneygoesbrr.ai.ChatRequest
import app.moneygoesbrr.ai.LineKind
import app.moneygoesbrr.backup.FakePlaces
import app.moneygoesbrr.data.AppDatabase
import app.moneygoesbrr.data.Cipher
import app.moneygoesbrr.model.Category
import app.moneygoesbrr.model.Chat
import app.moneygoesbrr.ui.AppRoot
import app.moneygoesbrr.update.FakeUpdates
import java.time.LocalDate
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject

object FakeCipher : Cipher {
    override fun encrypt(plain: ByteArray) = byteArrayOf(9) + plain.map { (it.toInt() xor 7).toByte() }
    override fun decrypt(data: ByteArray): ByteArray {
        require(data.isNotEmpty() && data[0] == 9.toByte())
        return data.drop(1).map { (it.toInt() xor 7).toByte() }.toByteArray()
    }
}

class FakeAi : AiReader {
    var answer: suspend () -> List<AiEntry> = { error("The AI should not be asked") }
    var kind = LineKind.ENTRIES
    var advice: suspend () -> String = { error("No advice was expected") }
    val asked = mutableListOf<ChatRequest>()
    /** Tools it uses before each answer, with what came back. */
    var tools = emptyList<Pair<String, JsonObject>>()
    val results = mutableListOf<JsonObject>()
    val summarized = mutableListOf<Chat>()

    override suspend fun read(line: String, categories: List<Category>, goals: List<String>, today: LocalDate) =
        AiLine(kind, answer())
    override suspend fun converse(request: ChatRequest, tool: suspend (String, JsonObject) -> JsonObject): String {
        asked += request
        tools.forEach { (name, args) -> results += tool(name, args) }
        return advice()
    }
    override suspend fun summarize(chat: Chat): String {
        summarized += chat
        return "Wants a laptop."
    }

    /** Its plans, one for each time it is asked. */
    val plans = ArrayDeque<AiPlan>()
    val facts = mutableListOf<JsonObject>()
    override suspend fun divide(facts: JsonObject): AiPlan {
        this.facts += facts
        return plans.removeFirstOrNull() ?: throw AiException(AiProblem.UNREACHABLE)
    }

    /** The next line is a question, and gets [text] as its advice. */
    fun willAdvise(text: String) {
        kind = LineKind.QUESTION
        answer = { emptyList() }
        advice = { text }
    }
}

val TODAY: LocalDate = LocalDate.of(2026, 12, 25)

/** The whole app on an in-memory database, on 25 December 2026. */
class TestApp(private val compose: ComposeContentTestRule) {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    var today = TODAY
    val ai = FakeAi()
    val updates = FakeUpdates(context.cacheDir, MainScope())
    val places = FakePlaces()
    private val db = AppDatabase.inMemory(context)
    val graph = AppGraph(
        db = db,
        prefs = context.getSharedPreferences("ui-test", Context.MODE_PRIVATE),
        cipher = FakeCipher,
        gemini = { ai },
        freeAi = { ai },
        today = { today },
        updater = updates.updater,
        places = places,
        version = "1.2",
    )
    init { graph.choices.freeAiAllowed = true }
    val entries get() = runBlocking { graph.repo.snapshot().entries }

    /** Leaves no room to save anything, or gives it back. */
    fun fillPhone(full: Boolean = true) {
        val sql = db.openHelper.writableDatabase
        fun number(pragma: String) = sql.query("PRAGMA $pragma").use { it.moveToFirst(); it.getLong(0) }
        number("max_page_count=${if (full) number("page_count") else 1_000_000}")
    }

    fun start(intro: Boolean = false) = compose.setContent { AppRoot(graph, playIntro = intro) }

    fun record(line: String) = runBlocking { graph.recorder.record(line) }

    fun type(line: String) = field("What did you spend or get?").performTextReplacement(line)

    fun add(line: String) {
        type(line)
        compose.onNodeWithContentDescription("Add").performClick()
    }

    fun field(label: String): SemanticsNodeInteraction = compose.onNode(
        hasSetTextAction() and hasContentDescription(label),
    )

    fun waitForText(text: String, substring: Boolean = false) = compose.waitUntil(5_000) {
        compose.onAllNodesWithText(text, substring).fetchSemanticsNodes().isNotEmpty()
    }

    fun waitUntilGone(text: String) = compose.waitUntil(5_000) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty()
    }

    fun waitForSpent(amount: String) = compose.waitUntil(5_000) {
        compose.onAllNodes(hasTestTag("spent") and hasText(amount)).fetchSemanticsNodes().isNotEmpty()
    }

    fun waitUntil(text: String, count: Int) = compose.waitUntil(5_000) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes().size == count
    }

    fun waitFor(what: () -> Boolean) = compose.waitUntil(5_000) {
        compose.waitForIdle()
        what()
    }
}
