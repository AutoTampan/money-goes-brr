package app.moneygoesbrr.ui

import app.moneygoesbrr.ai.AiEntry
import app.moneygoesbrr.ai.AiException
import app.moneygoesbrr.ai.AiProblem
import app.moneygoesbrr.ai.LineKind
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonPrimitive
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.moneygoesbrr.TODAY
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
        compose.mainClock.advanceTimeBy(2_500)
        compose.onNodeWithTag("intro").assertExists()
        compose.mainClock.advanceTimeBy(1_000)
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

    private fun setMoney(amount: Long) = runBlocking { app.graph.repo.setTotal(amount, TODAY) }
    private fun waitForMoney(amount: String) = compose.waitUntil(5_000) {
        compose.onAllNodes(hasTestTag("money") and hasText(amount), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    }

    @Test fun settingYourMoneyAndSpendingIt() {
        app.start()
        app.waitForText("Set your money")
        compose.onNodeWithText("Set your money").performClick()
        app.field("Your money").performTextInput("abc")
        compose.onNodeWithText("Save").assertIsNotEnabled()
        app.field("Your money").performTextReplacement("100000")
        compose.onNodeWithText("Save").performClick()
        waitForMoney("Rp100.000")
        app.add("coffee 15k")
        app.waitForText("You have Rp85.000 left")
        waitForMoney("Rp85.000")
        app.waitForText("-Rp15.000 spent")
        app.waitForText("15% spent")
        compose.onAllNodesWithText("-Rp15.000").assertCountEquals(2) // Saved, and Latest.
        // An earlier month has no total.
        compose.onNodeWithContentDescription("Previous month").performClick()
        app.waitForText("Spent this month")
        compose.onNodeWithText("Set your money").assertDoesNotExist()
    }

    @Test fun yourMoneyComesFromTheEntries() {
        app.start()
        app.waitForText("Set your money")
        app.add("masuk 500rb")
        waitForMoney("Rp500.000")
        app.waitUntilGone("Set your money")
        app.add("coffee 15k")
        waitForMoney("Rp485.000")
        app.waitForText("You have Rp485.000 left")
    }

    @Test fun aTypedTotalCanGoBackToTheEntries() {
        app.record("gaji 500rb")
        app.start()
        waitForMoney("Rp500.000")
        fun openDialog() = compose.onNodeWithTag("money", useUnmergedTree = true).performClick()
        openDialog()
        compose.onNodeWithText("Count from my entries").assertDoesNotExist()
        app.field("Your money").performTextReplacement("900000")
        compose.onNodeWithText("Save").performClick()
        waitForMoney("Rp900.000")
        openDialog()
        compose.onNodeWithText("Count from my entries").performClick()
        waitForMoney("Rp500.000")
        app.waitUntilGone("Count from my entries")
    }

    @Test fun showsTheThreeLatest() {
        app.record("coffee 1k, lunch 2k, tea 3k, parking 4k")
        app.start()
        app.waitForText("Latest")
        app.waitForText("parking")
        compose.onNodeWithText("coffee").assertDoesNotExist()
    }

    @Test fun alertCanBeClosed() {
        setMoney(20_000)
        app.record("coffee 15k")
        app.start()
        app.waitForText("You’ve used 75% of your money this month.")
        compose.onNodeWithContentDescription("Close alert").performScrollTo().performClick()
        app.waitUntilGone("More than half is spent")
        app.add("tea 4k")
        app.waitForText("Almost all is spent")
        app.add("tea 4k")
        app.waitForText("Your money is below zero")
        waitForMoney("-Rp3.000")
    }

    @Test fun aQuestionGetsAdviceAndSavesNothing() {
        setMoney(2_100_000)
        app.ai.willAdvise("You can. You’d have Rp1.800.000 left.")
        app.start()
        app.add("can i buy headphones 300k")
        app.waitForText("Before your first advice")
        assertEquals(0, app.ai.advised.size)
        compose.onNodeWithText("OK, ask").performClick()
        app.waitForText("You can. You’d have Rp1.800.000 left.")
        app.waitForText("AI advice. Nothing was recorded.")
        assertEquals("Rp1.800.000", app.ai.advised.single().second["money_left_if_spent"]!!.jsonPrimitive.content)
        assertEquals(0, app.entries.size)
        app.field("What did you spend or get?").assert(!hasText("can i buy headphones 300k"))
        compose.onNodeWithContentDescription("Close advice").performClick()
        app.waitUntilGone("You can. You’d have Rp1.800.000 left.")
    }

    @Test fun sayingNoSendsNothing() {
        app.ai.willAdvise("x")
        app.start()
        app.add("can i buy headphones 300k")
        app.waitForText("Before your first advice")
        compose.onNodeWithText("Cancel").performClick()
        app.waitUntilGone("Before your first advice")
        app.field("What did you spend or get?").assertTextContains("can i buy headphones 300k")
        assertEquals(0, app.ai.advised.size)
    }

    @Test fun adviceThatFailsKeepsTheText() {
        app.graph.choices.adviceAllowed = true
        app.ai.willAdvise("x")
        app.ai.advice = { throw AiException(AiProblem.LIMIT) }
        app.start()
        app.add("can i buy headphones 300k")
        app.waitForText("Free limit reached. Try again later. Your text is still here.")
        app.field("What did you spend or get?").assertTextContains("can i buy headphones 300k")
    }

    @Test fun theMonthlyCheckUp() {
        app.graph.choices.adviceAllowed = true
        app.record("coffee 15k")
        app.ai.advice = { "Going well." }
        app.start()
        app.waitForText("Get advice")
        compose.onNodeWithText("Get advice").performScrollTo().performClick()
        app.waitForText("Going well.")
        assertEquals("How’s my month going?", app.ai.advised.single().first)
    }

    @Test fun asksWhenItIsNotSure() {
        app.graph.choices.adviceAllowed = true
        app.ai.kind = LineKind.UNSURE
        app.ai.answer = { listOf(AiEntry("zorp", 50_000, "OUT", "Fun", "2026-12-25")) }
        app.ai.advice = { "Maybe." }
        app.start()
        app.add("zorp 50k bisa")
        app.waitForText("Did you spend this, or are you asking?")
        assertEquals(0, app.entries.size)
        compose.onNodeWithText("I’m asking").performClick()
        app.waitForText("Maybe.")
        app.waitUntilGone("Did you spend this, or are you asking?")
        app.add("zorp 50k bisa")
        app.waitForText("Did you spend this, or are you asking?")
        compose.onNodeWithText("I spent it").performClick()
        app.waitForText("Saved 1 entry")
        assertEquals(50_000L, app.entries.single().amount)
    }

    @Test fun hidingAmounts() {
        setMoney(2_100_000)
        app.graph.choices.adviceAllowed = true
        app.ai.willAdvise("You’d have Rp1.800.000 left, or 3 jt less.")
        app.record("coffee 15k")
        app.start()
        app.add("can i buy headphones 300k")
        app.waitForText("Rp1.800.000", substring = true)
        compose.onNodeWithContentDescription("Hide amounts").performClick()
        app.waitForText("You’d have hidden amount left, or hidden amount less.")
        app.waitForText("can i buy headphones hidden amount")
        for (secret in listOf("Rp", "300k", "15.000", "085", "888")) {
            compose.onAllNodesWithText(secret, substring = true).assertCountEquals(0)
        }
        assertEquals(true, app.graph.choices.hidden.value)
        compose.onNodeWithContentDescription("Show amounts").performClick()
        waitForMoney("Rp2.085.000")
    }
}
