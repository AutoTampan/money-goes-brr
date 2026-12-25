package app.moneygoesbrr.ui

import androidx.compose.ui.test.*
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.moneygoesbrr.TODAY
import app.moneygoesbrr.TestApp
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SavingScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val app = TestApp(compose)

    private fun setMoney(amount: Long) = runBlocking { app.graph.repo.setTotal(amount, TODAY) }
    private fun goal(name: String, month: YearMonth? = null) = runBlocking { app.graph.repo.saveGoal(0, name, 5_000_000, month) }
    private val goals get() = runBlocking { app.graph.repo.goals().first().associate { it.goal.name to it.saved } }
    private val money get() = runBlocking { app.graph.repo.money().first() }
    private fun tap(text: String) = compose.onNode(hasText(text) and hasClickAction()).performClick()
    private fun openSaving() {
        app.waitForText("Saving")
        tap("Saving")
        app.waitForText("Total saved")
    }

    @Test fun makingAGoalAndSavingForIt() {
        setMoney(2_100_000)
        app.start()
        openSaving()
        app.waitForText("What are you saving for?")
        tap("New goal")
        app.waitForText("How much do you need?")
        compose.onNodeWithText("Save").assertIsNotEnabled()
        app.field("What are you saving for?").performTextInput("Laptop")
        app.field("How much do you need?").performTextInput("5000000")
        tap("Set a month")
        app.waitForText("March 2027")
        compose.onNodeWithContentDescription("Later month").performClick()
        app.waitForText("April 2027")
        tap("Save")
        app.waitForText("Rp1.250.000 a month to get it by April")
        app.add("add 1,3jt to laptop")
        app.waitForText("Saved Rp1.300.000 for Laptop")
        app.waitForText("You have Rp800.000 left to spend")
        app.waitForText("Rp925.000 a month to get it by April")
        app.waitForText("26%")
        tap("Undo")
        app.waitUntilGone("Saved Rp1.300.000 for Laptop")
        app.waitForText("0%")
        assertEquals(mapOf("Laptop" to 0L), goals)
    }

    @Test fun savingWorksFromHomeAndSpendingFromSaving() {
        goal("Laptop")
        app.start()
        app.add("coffee 15k, nabung 100k")
        app.waitForText("Saved Rp100.000 for Laptop")
        app.waitForText("Saved 1 entry")
        compose.onAllNodesWithText("Undo").assertCountEquals(1)
        tap("Undo")
        app.waitFor { app.entries.isEmpty() && goals["Laptop"] == 0L }
        openSaving()
        app.add("coffee 15k")
        app.waitForText("Saved 1 entry")
    }

    @Test fun asksHowMuchAndWhichGoal() {
        goal("Laptop"); goal("Bali")
        app.start()
        app.add("add 100 to saving")
        app.waitForText("How much was “add 100 to saving”?")
        app.field("Amount for add 100 to saving").performTextInput("100k")
        compose.onNodeWithContentDescription("Save amount").performClick()
        app.waitForText("Save Rp100.000 for which goal?")
        tap("Bali")
        app.waitForText("Saved Rp100.000 for Bali")
        app.waitUntilGone("Save Rp100.000 for which goal?")
        assertEquals(mapOf("Laptop" to 0L, "Bali" to 100_000L), goals)
    }

    @Test fun withoutAGoalItOffersOneAndKeepsTheText() {
        app.start()
        app.add("nabung 100k")
        app.waitForText("You don’t have a goal yet")
        app.field("What did you spend or get?").assertTextContains("nabung 100k")
        tap("New goal")
        app.waitForText("How much do you need?")
    }

    @Test fun takingOutTooMuch() {
        goal("Laptop")
        app.record("add 100k to laptop")
        app.start()
        app.add("take 150k from laptop")
        app.waitForText("Laptop has Rp100.000. Nothing was changed.")
        assertEquals(100_000L, goals["Laptop"])
    }

    @Test fun undoAfterTheMoneyLeftAgain() {
        goal("Laptop")
        app.start()
        app.add("add 100k to laptop")
        app.waitForText("Saved Rp100.000 for Laptop")
        app.record("take 60k from laptop")
        tap("Undo")
        app.waitForText("This can’t be undone")
        assertEquals(40_000L, goals["Laptop"])
    }

    @Test fun theGoalPage() {
        setMoney(1_000_000)
        goal("Laptop")
        app.start()
        openSaving()
        tap("Laptop")
        app.waitForText("Nothing saved yet")
        compose.onNodeWithText("Take out").assertIsNotEnabled()
        tap("Add money")
        app.field("Amount").performTextInput("300000")
        tap("Save")
        app.waitForText("+Rp300.000")
        tap("Take out")
        app.field("Amount").performTextInput("300001")
        compose.onNodeWithText("Save").assertIsNotEnabled()
        app.field("Amount").performTextReplacement("50000")
        tap("Save")
        app.waitForText("-Rp50.000")
        assertEquals(750_000L, money)

        tap("I bought it")
        app.waitForText("Your savings pay for it.")
        app.field("Price").performTextReplacement("400000")
        app.waitForText("Your savings pay first, and Rp150.000 comes out of “Your money”.")
        tap("Save")
        app.waitForText("Bought “Laptop”")
        app.waitForText("Total saved")
        app.waitFor { goals.isEmpty() && money == 600_000L }
        assertEquals(listOf(400_000L to 250_000L), app.entries.map { it.amount to it.fromGoal })
        tap("Undo")
        app.waitFor { goals["Laptop"] == 250_000L && app.entries.isEmpty() && money == 750_000L }
    }

    @Test fun deletingAGoalGivesTheMoneyBack() {
        setMoney(1_000_000)
        goal("Laptop")
        app.record("add 100k to laptop")
        app.start()
        openSaving()
        tap("Laptop")
        app.waitForText("Edit")
        tap("Edit")
        app.waitForText("Edit goal")
        tap("Delete")
        app.waitForText("The Rp100.000 in it goes back to “Your money”.")
        tap("Delete")
        app.waitForText("Deleted “Laptop”")
        app.waitForText("What are you saving for?")
        assertEquals(1_000_000L, money)
        tap("Undo")
        app.waitFor { goals["Laptop"] == 100_000L }
    }

    @Test fun aNameCanBeUsedOnce() {
        goal("Laptop")
        app.start()
        openSaving()
        tap("New goal")
        app.waitForText("How much do you need?")
        app.field("What are you saving for?").performTextInput("laptop")
        app.field("How much do you need?").performTextInput("5")
        tap("Save")
        app.waitForText("You already have laptop")
    }

    @Test fun adviceAboutAGoalAsksAgainFirst() {
        app.graph.choices.adviceAllowed = true // Agreed before there were goals.
        goal("Laptop", YearMonth.of(2027, 4))
        app.ai.willAdvise("Save Rp1.250.000 a month.")
        app.start()
        app.add("am i on track for my laptop")
        app.waitForText("Before your first advice")
        assertEquals(0, app.ai.advised.size)
        tap("OK, ask")
        app.waitForText("Save Rp1.250.000 a month.")
        val facts = app.ai.advised.single().second["saving_goals"]!!.jsonArray.single().jsonObject
        assertEquals("Rp1.250.000", facts["needed_per_month"]!!.jsonPrimitive.content)
    }

    @Test fun hidingCoversSaving() {
        goal("Laptop", YearMonth.of(2027, 4))
        app.graph.choices.setHidden(true)
        app.start()
        openSaving()
        app.add("add 100k to laptop")
        app.waitForText("Saved hidden amount for Laptop")
        app.waitForText("2%")
        compose.onAllNodesWithText("Rp", substring = true).assertCountEquals(0)
        app.graph.choices.setHidden(false)
    }

    @Test fun backLeavesSavingForHome() {
        app.start()
        openSaving()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        app.waitForText("Set your money")
    }
}
