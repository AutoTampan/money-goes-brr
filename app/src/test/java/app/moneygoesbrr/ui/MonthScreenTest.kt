package app.moneygoesbrr.ui

import app.moneygoesbrr.ai.AiEntry
import app.moneygoesbrr.ai.AiException
import app.moneygoesbrr.ai.AiProblem
import kotlinx.coroutines.CompletableDeferred
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.moneygoesbrr.TestApp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MonthScreenTest {
    @get:Rule val compose = createComposeRule()
    private val app = TestApp(compose)

    @Test fun addingCoffee() {
        app.start()
        app.waitForText("Nothing recorded yet")
        app.add("coffee 15k")
        app.waitForText("Saved 1 entry")
        app.waitForText("Food & drink")
        app.waitForSpent("Rp15.000")
        assertEquals("", app.field("What did you spend or get?").fetchSemanticsNode()
            .config[androidx.compose.ui.semantics.SemanticsProperties.EditableText].text)
    }

    @Test fun undo() {
        app.start()
        app.add("coffee 15k, parking 5k")
        app.waitForText("Saved 2 entries")
        compose.onNodeWithText("Undo").performClick()
        app.waitFor { app.entries.isEmpty() }
        app.waitUntilGone("Saved 2 entries")
        app.waitForSpent("Rp0")
    }

    @Test fun aiCannotBeReached() {
        app.ai.answer = { throw AiException(AiProblem.UNREACHABLE) }
        app.start()
        app.add("zorp 10k")
        app.waitForText("AI can’t be reached")
        compose.onNodeWithText("Check your internet. Your text is still here.").assertExists()
        app.field("What did you spend or get?").assertTextContains("zorp 10k")
        assertEquals(0, app.entries.size)
    }

    @Test fun missingKeyLeadsToSettings() {
        app.ai.answer = { throw AiException(AiProblem.NO_KEY) }
        app.start()
        app.add("zorp 10k")
        app.waitForText("No Gemini key yet. Your text is still here.")
        compose.onNodeWithText("Add key").performClick()
        app.waitForText("Theme")
    }

    @Test fun addTwiceSavesOnce() {
        val slow = CompletableDeferred<List<AiEntry>>()
        app.ai.answer = { slow.await() }
        app.start()
        app.add("zorp 10k")
        app.waitForText("Reading it…")
        compose.onNodeWithContentDescription("Add").assertIsNotEnabled().performClick()
        slow.complete(listOf(AiEntry("zorp", 10_000, "OUT", "Fun", "2026-12-25")))
        app.waitForText("Saved 1 entry")
        assertEquals(1, app.entries.size)
    }

    @Test fun answeringAQuestion() {
        app.start()
        app.add("coffee 15k, parking")
        app.waitForText("How much was “parking”?")
        compose.onNodeWithContentDescription("Save amount").assertIsNotEnabled()
        app.field("Amount for parking").performTextInput("5k")
        compose.onNodeWithContentDescription("Save amount").performClick()
        app.waitForText("Saved 2 entries")
        app.waitUntilGone("How much was “parking”?")
        assertEquals(listOf("coffee" to 15_000L, "parking" to 5_000L), app.entries.map { it.description to it.amount })
    }

    @Test fun questionsStayUntilAnsweredOrClosed() {
        app.start()
        app.add("coffee 15k, parking")
        app.waitForText("How much was “parking”?")
        app.add("lunch 20k, tea, tea")
        app.waitUntil("How much was “tea”?", 2)
        compose.onNodeWithText("How much was “parking”?").assertExists()
        compose.onNodeWithText("Undo").performScrollTo().performClick()
        app.waitUntil("How much was “tea”?", 0)
        assertEquals(listOf("coffee"), app.entries.map { it.description })
        compose.onNodeWithContentDescription("Skip parking").performScrollTo().performClick()
        app.waitUntilGone("How much was “parking”?")
    }

    @Test @org.robolectric.annotation.Config(qualifiers = "w360dp-h420dp") fun questionIsInView() {
        app.start()
        app.add("coffee 15")
        app.waitForText("How much was “coffee 15”?")
        compose.mainClock.advanceTimeBy(1_500)
        app.field("Amount for coffee 15").assertIsDisplayed().assertIsFocused()
    }

    @Test fun showsNumbersThatWereNotUsed() {
        app.ai.answer = { listOf(AiEntry("tax", 50_000, "OUT", "Bills", "2026-12-25")) }
        app.start()
        app.add("tax 5000 50k")
        app.waitForText("Not recorded: 5.000")
    }

    @Test fun movesBetweenMonths() {
        app.record("coffee 15k")
        app.start()
        app.waitForText("Food & drink")
        compose.onNodeWithContentDescription("Next month").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Previous month").performClick()
        app.waitForText("November 2026")
        app.waitForText("Nothing recorded yet")
        compose.onNodeWithContentDescription("Next month").performClick()
        app.waitForText("Food & drink")
    }

    @Test fun introPlaysThenGoesAway() {
        compose.mainClock.autoAdvance = false
        app.start(intro = true)
        compose.mainClock.advanceTimeBy(1_500)
        compose.onNodeWithTag("intro").assertExists()
        compose.mainClock.advanceTimeBy(2_500)
        compose.onNodeWithTag("intro").assertDoesNotExist()
    }

    @Test fun tapSkipsTheIntro() {
        compose.mainClock.autoAdvance = false
        app.start(intro = true)
        compose.mainClock.advanceTimeBy(300)
        compose.onNodeWithTag("intro").performClick()
        compose.mainClock.advanceTimeBy(600)
        compose.onNodeWithTag("intro").assertDoesNotExist()
    }
}
