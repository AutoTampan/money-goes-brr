package app.moneygoesbrr.ui

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.moneygoesbrr.TODAY
import app.moneygoesbrr.TestApp
import app.moneygoesbrr.advice.Advisor
import app.moneygoesbrr.ai.AiException
import app.moneygoesbrr.ai.AiProblem
import app.moneygoesbrr.ai.TOOL_LOOK_UP
import app.moneygoesbrr.model.ChatNotes
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AdviceScreenTest {
    @get:Rule val compose = createComposeRule()
    private val app = TestApp(compose)
    private val chat get() = runBlocking { app.graph.chat.messages().first().map { it.text } }

    private fun tap(text: String) = compose.onNode(hasText(text) and hasClickAction()).performClick()
    private fun open(allowed: Boolean = true) {
        app.graph.choices.freeAiAllowed = allowed
        app.start()
        app.waitForText("Advice")
        tap("Advice")
    }
    private fun ask(question: String) {
        app.field("Ask about your money").performTextReplacement(question)
        compose.onNodeWithContentDescription("Ask").performClick()
    }

    @Test fun oneChatThatRemembers() {
        app.record("coffee 15k")
        app.ai.tools = listOf(TOOL_LOOK_UP to JsonObject(emptyMap()))
        app.ai.advice = { "You spent Rp15.000 on coffee." }
        open()
        app.waitForText("Ask about your money")
        ask("how much was coffee")
        app.waitForText("You spent Rp15.000 on coffee.")
        app.waitForText("Today, 25 December")
        assertEquals("Rp15.000", app.ai.results.single()["spent"]!!.jsonPrimitive.content)

        app.ai.tools = emptyList()
        app.ai.advice = { "Still Rp15.000." } // Known from the chat now.
        ask("and now?")
        app.waitForText("Still Rp15.000.")
        assertEquals(listOf("how much was coffee", "You spent Rp15.000 on coffee."),
            app.ai.asked.last().memory.messages.map { it.text })
        app.waitUntil("Today, 25 December", 1)
        assertEquals(1, app.entries.size)
    }

    @Test fun asksBeforeSendingAnything() {
        app.ai.advice = { "Going well." }
        open(allowed = false)
        app.waitForText("How’s my month going?")
        tap("How’s my month going?")
        app.waitForText("Use the free AI?")
        tap("Cancel")
        app.waitUntilGone("Use the free AI?")
        assertEquals(0, app.ai.asked.size)
        app.field("Ask about your money").assertTextContains("How’s my month going?")
        compose.onNodeWithContentDescription("Ask").performClick()
        app.waitForText("OK, use it")
        tap("OK, use it")
        app.waitForText("Going well.")
    }

    /** Agreeing to one AI is not agreeing to the other. */
    @Test fun asksAgainForGemini() {
        runBlocking { app.graph.keys.setKey("my-secret") }
        app.ai.advice = { "Going well." }
        open()
        ask("how is my month")
        app.waitForText("Before your first question")
        assertEquals(0, app.ai.asked.size)
        tap("OK, ask")
        app.waitForText("Going well.")
        assertTrue(app.graph.choices.chatAllowed)
    }

    @Test fun saysWhenTheFreeQuestionsAreUsedUp() {
        app.ai.advice = { throw AiException(AiProblem.FREE_LIMIT) }
        open()
        ask("can i buy shoes 300k")
        app.waitForText("You’ve used your free questions for today.", substring = true)
        tap("Use a key")
        app.waitForText("Get a free key")
    }

    @Test fun aFailedQuestionStaysInTheBox() {
        app.ai.advice = { throw AiException(AiProblem.LIMIT) }
        open()
        ask("can i buy shoes 300k")
        app.waitForText("Free limit reached. Try again later. Your text is still here.")
        app.field("Ask about your money").assertTextContains("can i buy shoes 300k")
        assertEquals(emptyList<String>(), chat)
    }

    @Test fun madeUpAmountsAreNotShown() {
        app.ai.advice = { "You spent Rp7.654.321." }
        open()
        ask("how much was coffee")
        app.waitForText("It gave no clear answer. Try again.", substring = true)
        assertEquals(emptyList<String>(), chat)
    }

    @Test fun deletingTheRecordsEmptiesTheChatToo() {
        val answer = CompletableDeferred<String>()
        app.ai.advice = { answer.await() }
        open()
        ask("hi")
        app.waitForText("Looking at your money…")
        runBlocking { app.graph.chat.add("old", "Old answer.", TODAY); app.graph.chat.setNotes(ChatNotes("x", 1)); app.graph.reset() }
        app.waitUntilGone("Looking at your money…")
        answer.complete("Too late.")
        app.waitForText("What did I spend the most on?")
        assertEquals(emptyList<String>(), chat)
        assertEquals(null, runBlocking { app.graph.chat.memory().notes })
    }

    @Test fun aLongChatBecomesNotes() {
        runBlocking { repeat(Advisor.LONG / 2) { app.graph.chat.add("question $it", "Answer $it.", TODAY) } }
        app.ai.advice = { "Sure." }
        open()
        ask("one more")
        app.waitForText("Sure.")
        app.waitFor { runBlocking { app.graph.chat.memory().notes != null } }
        val memory = runBlocking { app.graph.chat.memory() }
        assertEquals("Wants a laptop.", memory.notes!!.text)
        assertEquals(Advisor.RECENT, memory.messages.size)
        assertEquals("Sure.", memory.messages.last().text)
        // The person still has all of it.
        assertEquals(Advisor.LONG + 2, chat.size)
        ask("and more")
        app.waitFor { app.ai.asked.size == 2 }
        assertEquals("Wants a laptop.", app.ai.asked.last().memory.notes!!.text)
        assertEquals(1, app.ai.summarized.size)
    }

    @Test fun aBackupBringsTheChatBack() = runBlocking {
        app.graph.chat.add("hi", "Hello!", TODAY)
        val saved = app.graph.repo.snapshot()
        app.graph.reset()
        app.graph.repo.replaceAll(saved)
        assertEquals(listOf("hi", "Hello!"), chat)
        app.graph.repo.replaceAll(saved.copy(chat = null)) // From before there was a chat.
        assertTrue(chat.isNotEmpty())
    }
}
