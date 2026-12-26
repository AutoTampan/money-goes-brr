package app.moneygoesbrr.ui

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.moneygoesbrr.TODAY
import app.moneygoesbrr.TestApp
import app.moneygoesbrr.ai.AiPart
import app.moneygoesbrr.ai.AiPlan
import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.model.Draft
import app.moneygoesbrr.model.PlanPart
import app.moneygoesbrr.model.SalaryPlan
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlanScreenTest {
    @get:Rule val compose = createComposeRule()
    private val app = TestApp(compose)
    private val repo get() = app.graph.repo

    private fun tap(text: String) = compose.onNode(hasText(text) and hasClickAction()).performClick()
    private fun tapFar(text: String) = compose.onNode(hasText(text) and hasClickAction()).performScrollTo().performClick()
    private fun id(name: String) = runBlocking { repo.categories().first().first { it.name == name }.id }
    private fun salary(on: LocalDate = TODAY) = runBlocking {
        repo.addRepeating(Draft(5_000_000, Direction.IN, "gaji", id("Salary"), on), TODAY)
    }
    private fun laptop() = runBlocking { repo.saveGoal(0, "Laptop", 5_000_000, YearMonth.of(2027, 4)) }
    private val plans get() = runBlocking { repo.snapshot().plans }
    private fun key() = runBlocking { app.graph.keys.setKey("my-secret") }
    private fun spend(name: String, amount: Long, why: String = "") = AiPart(name, amount, "SPEND", listOf(name), "", why)

    @Test fun dividesWithoutAKey() {
        salary(); laptop()
        app.start()
        app.waitForText("Divide your salary?")
        tapFar("Divide it")
        app.waitForText("Needs, 50%")
        app.waitForText("Want a plan made for you?")
        app.waitForText("Tap a part to change it. All of it is divided.")
        tapFar("Wants, 30%")
        app.waitForText("Change part")
        app.field("Amount").performTextReplacement("6000000")
        tap("Save")
        app.waitForText("Rp4.500.000 too much. Make a part smaller.")
        compose.onNodeWithText("Use this plan").assertIsNotEnabled()
        tapFar("Wants")
        app.field("Amount").performTextReplacement("1000000")
        tap("Save")
        app.waitForText("Tap a part to change it. Rp500.000 is kept free.")
        tap("Use this plan")
        app.waitForText("Rp4.000.000 left") // Without the saving part.
        app.waitForText("31 days to go")
        assertEquals(listOf(2_500_000L, 1_000_000L, 1_000_000L), plans.single().parts.map { it.amount })

        app.add("coffee 15k")
        app.waitForText("Rp3.985.000 left")
        tapFar("See plan")
        app.waitForText("Rp15.000 of Rp2.500.000 spent")
        tapFar("Put it in")
        app.waitForText("Rp1.000.000 is in your goal")
        assertEquals(1_000_000L, runBlocking { repo.goals().first().single().saved })
    }

    @Test fun byHandFromNothing() {
        salary()
        app.start()
        app.waitForText("Divide it")
        tapFar("Divide it")
        app.waitForText("By hand")
        tap("By hand")
        app.waitForText("Tap a part to change it. Rp5.000.000 is kept free.")
        tapFar("Add a part")
        app.waitForText("New part")
        app.field("Amount").performTextReplacement("300k")
        compose.onNodeWithText("Add").assertIsNotEnabled()
        tapFar("Fun")
        tap("Add")
        app.waitForText("Tap a part to change it. Rp4.700.000 is kept free.")
        // What was made by hand is still there after a look at the other way.
        tapFar("50/30/20")
        app.waitForText("Needs, 50%")
        tapFar("By hand")
        app.waitForText("Tap a part to change it. Rp4.700.000 is kept free.")
        tap("Use this plan")
        app.waitUntilGone("Use this plan")
        assertEquals(listOf(PlanPart("Fun", 300_000, setOf(id("Fun")))), plans.single().parts)
    }

    @Test fun notNowKeepsTheWayBack() {
        salary()
        app.start()
        app.waitForText("Not now")
        tapFar("Not now")
        app.waitUntilGone("Divide your salary?")
        tap("Plan")
        app.waitForText("Divide your salary")
        tap("Divide it")
        app.waitForText("Needs, 50%")
    }

    @Test fun aPlanCanBeDeletedAndComeBack() {
        salary()
        runBlocking {
            repo.savePlan(SalaryPlan(TODAY, TODAY.plusMonths(1), 5_000_000, listOf(PlanPart("Fun", 300_000, setOf(id("Fun"))))))
        }
        app.start()
        app.waitForText("Plan")
        fun delete() {
            tap("Edit")
            app.waitForText("Delete plan")
            tap("Delete plan")
            app.waitForText("Delete this plan?")
            tap("Delete")
            app.waitForText("Divide it") // The Plan page still offers one.
        }
        tap("Plan")
        app.waitForText("Edit")
        delete()
        assertEquals(0, plans.size)
        assertEquals(1, app.entries.size)
        tap("Undo")
        app.waitForText("Edit")
        assertEquals(1, plans.size)
        delete()
        compose.onNodeWithContentDescription("Home").performClick()
        app.waitForText("Latest")
        compose.onNodeWithText("Divide your salary?").assertDoesNotExist()
    }

    private fun already(spent: Long) = runBlocking {
        val first = LocalDate.of(2026, 12, 1)
        repo.add(listOf(
            Draft(2_000_000, Direction.IN, "masuk", runBlocking { repo.categories().first().first { it.isOther && it.direction == Direction.IN }.id }, first),
            Draft(spent, Direction.OUT, "bensin", id("Transport"), first.plusDays(9)),
        ))
        app.start()
        app.waitForText("Plan")
        tap("Plan")
        app.waitForText("Which one is your salary?")
        tap("masuk")
    }

    @Test fun aSalaryThatIsPartlySpentCanBeDivided() {
        already(1_300_000)
        app.waitForText("masuk is your salary now")
        app.waitForText("Divide it")
        tap("Divide it")
        app.waitForText("Transport Rp1.300.000")
        app.waitForText("Left to divide")
        app.waitForText("Rp700.000")
        app.waitForText("Needs, 50%")
        app.waitForText("Tap a part to change it. All of it is divided.")
        tap("Use this plan")
        app.waitForText("Before this plan")
        app.waitForText("Left until 1 January")
        app.waitForText("Rp0 of Rp350.000 spent")
        app.record("bensin 50k")
        app.waitForText("Rp50.000 of Rp350.000 spent")
        // Changing the plan later still leaves out only what was spent before it.
        tap("Edit")
        app.waitForText("Left to divide")
        tap("Save")
        app.waitForText("Rp50.000 of Rp350.000 spent")
    }

    @Test fun theWrongSalaryCanBeUndone() {
        already(2_000_000)
        app.waitForText("This salary is all spent")
        compose.onNodeWithText("Divide it").assertDoesNotExist()
        tap("Undo")
        app.waitForText("Which one is your salary?")
    }

    @Test fun withoutASalaryItAsksForOne() {
        app.start()
        app.waitForText("Plan")
        tap("Plan")
        app.waitForText("Add your salary")
        tap("Add your salary")
        app.waitForText("Money in")
    }

    @Test fun geminiPlansAndChanges() {
        salary(); key()
        app.ai.plans += AiPlan(listOf(spend("Bills", 1_500_000, "Paid first."), spend("Fun", 500_000)))
        app.start()
        app.waitForText("Divide it")
        tapFar("Divide it")
        app.waitForText("Let Gemini plan your salary?")
        assertEquals(0, app.ai.facts.size)
        tap("OK, plan it")
        app.waitForText("Paid first")
        app.ai.plans += AiPlan(listOf(spend("Bills", 1_500_000), spend("Fun", 300_000)), "The other Rp200.000 is kept free now.")
        app.field("Change the plan").performTextReplacement("make fun 300k")
        compose.onNodeWithContentDescription("Change").performClick()
        app.waitForText("The other Rp200.000 is kept free now.")
        app.waitForText("Was Rp500.000")
        tap("Undo")
        app.waitForText("Tap a part to change it. Rp3.000.000 is kept free.")
        // Without an answer, the wish stays in the box and the plan stays as it is.
        app.field("Change the plan").performTextReplacement("make fun 100k")
        compose.onNodeWithContentDescription("Change").performClick()
        app.waitForText("AI can’t be reached")
        app.field("Change the plan").assertTextContains("make fun 100k")
        tap("50/30/20")
        app.waitForText("Needs, 50%")
    }

    private fun lastPlan(fun_: Long = 300_000) = runBlocking {
        val from = LocalDate.of(2026, 11, 25)
        repo.savePlan(SalaryPlan(from, TODAY, 5_000_000, listOf(PlanPart("Fun", fun_, setOf(id("Fun"))))))
        repo.add(listOf(Draft(380_000, Direction.OUT, "movies", id("Fun"), from.plusDays(3))))
    }

    @Test fun theNextSalaryCanUseTheSamePlan() {
        salary(); lastPlan()
        app.start()
        app.waitForText("Divide it")
        tapFar("Divide it")
        app.waitForText("Rp80.000 over")
        tap("Same as last time")
        app.waitUntilGone("Same as last time")
        assertEquals(TODAY to 300_000L, plans.last().let { it.from to it.parts.single().amount })
    }

    @Test fun geminiLearnsFromTheLastPlan() {
        salary(); lastPlan(); key()
        app.graph.choices.planAllowed = true
        app.ai.plans += AiPlan(listOf(spend("Fun", 380_000)), "Fun was too tight, so it got Rp80.000 more.")
        app.start()
        app.waitForText("Divide it")
        tapFar("Divide it")
        app.waitForText("Fun was too tight, so it got Rp80.000 more.")
        assertTrue(""""over":"Rp80.000"""" in app.ai.facts.single().toString())
        tap("See the new plan")
        app.waitForText("Rp380.000")
        tap("Use this plan")
        app.waitUntilGone("Use this plan")
        assertEquals(380_000L, plans.last().parts.single().amount)
    }

    @Test fun historyHasOtherMonths() {
        runBlocking { repo.add(listOf(Draft(15_000, Direction.OUT, "coffee", id("Food & drink"), LocalDate.of(2026, 11, 3)))) }
        app.start()
        app.waitForText("History")
        tap("History")
        app.waitForText("Nothing recorded yet")
        compose.onNodeWithContentDescription("Previous month").performClick()
        app.waitForText("coffee")
        app.waitForText("November 2026")
    }

    @Test fun deletingAllRecordsDeletesThePlans() {
        salary(); lastPlan()
        runBlocking { app.graph.reset() }
        assertEquals(0, plans.size)
    }
}
