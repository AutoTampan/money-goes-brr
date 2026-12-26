package app.moneygoesbrr.advice

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.moneygoesbrr.FakeAi
import app.moneygoesbrr.ai.AiException
import app.moneygoesbrr.ai.AiPart
import app.moneygoesbrr.ai.AiPlan
import app.moneygoesbrr.ai.AiProblem
import app.moneygoesbrr.ai.ChosenAi
import app.moneygoesbrr.data.AppDatabase
import app.moneygoesbrr.data.MoneyRepository
import app.moneygoesbrr.model.Direction.OUT
import app.moneygoesbrr.model.Draft
import app.moneygoesbrr.model.Gone
import app.moneygoesbrr.model.Pay
import app.moneygoesbrr.model.PlanPart
import app.moneygoesbrr.model.RepeatDraft
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SalaryPlannerTest {
    private val db = AppDatabase.inMemory(ApplicationProvider.getApplicationContext<Context>())
    private val repo = MoneyRepository(db)
    private val ai = FakeAi()
    private val today = LocalDate.of(2026, 12, 25)
    private val planner = SalaryPlanner(repo, ai) { today }
    private val pay = Pay(5_000_000, today, LocalDate.of(2027, 1, 25), true)

    @After fun close() = db.close()

    private suspend fun id(name: String) = repo.categories().first().first { it.name == name }.id
    private fun spend(name: String, amount: Long, category: String, why: String = "") = AiPart(name, amount, "SPEND", listOf(category), "", why)

    @Test fun dividesOnlyWhatIsLeft() = runBlocking {
        val gone = Gone(mapOf(id("Transport") to 1_000_000L), 200_000)
        repeat(2) { ai.plans += AiPlan(listOf(spend("Fun", 3_900_000L - it * 100_000, "Fun"))) }
        assertEquals(3_800_000, planner.plan(pay, null, gone = gone).parts.single().amount)
        val facts = ai.facts.last().toString()
        assertTrue(facts, """"salary":"Rp3.800.000"""" in facts && """"days_left":31""" in facts)
        assertTrue(facts, """"already_spent":{"Transport":"Rp1.000.000","put into goals":"Rp200.000"}""" in facts)
    }

    @Test fun sendsTheFactsAndChecksTheAnswer() = runBlocking {
        val goal = repo.saveGoal(0, "Laptop", 5_000_000, YearMonth.of(2027, 4))
        repo.saveRepeat(0, RepeatDraft(1_200_000, OUT, "kos", id("Bills"), 1), today)
        repo.add(listOf(Draft(900_000, OUT, "food", id("Food & drink"), today.minusDays(59))))
        ai.plans += AiPlan(listOf(
            spend("Bills", 1_500_000, "bills", "Kos Rp1.200.000. Netflix Rp54.000."),
            AiPart("Food", 1_000_000, "SPEND", listOf("Food & drink", "Bills", "Pizza")),
            AiPart("Laptop goal", 1_000_000, "SAVE", goal = "laptop"), spend("Nothing", 100, "Pizza"), spend("Fun", 0, "Fun"),
        ))
        val plan = planner.plan(pay, null)
        val bills = id("Bills")
        // The amount it made up is gone, and so are parts that can't be counted.
        assertEquals(listOf(
            PlanPart("Bills", 1_500_000, setOf(bills), why = "Kos Rp1.200.000"), PlanPart("Food", 1_000_000, setOf(id("Food & drink"))),
            PlanPart("Laptop goal", 1_000_000, saving = true, goalId = goal),
        ), plan.parts)
        val facts = ai.facts.single().toString()
        assertTrue(facts, listOf(""""salary":"Rp5.000.000"""", "kos", "Rp1.250.000", """"Food & drink":"Rp450.000"""").all { it in facts })
    }

    @Test fun asksOnceMoreWhenItDoesNotFit() = runBlocking {
        ai.plans += AiPlan(listOf(spend("Fun", 6_000_000, "Fun")))
        ai.plans += AiPlan(listOf(spend("Fun", 400_000, "Fun")))
        assertEquals(400_000L, planner.plan(pay, null).parts.single().amount)
        assertTrue("Rp1.000.000 more" in ai.facts.last()["problem"].toString())

        repeat(2) { ai.plans += AiPlan(listOf(spend("Fun", 6_000_000, "Fun"))) }
        val problem = try { planner.plan(pay, null); null } catch (e: AiException) { e.problem }
        assertEquals(AiProblem.NO_ANSWER, problem)
    }

    @Test fun aChangeMaySayHowMuchMoved() = runBlocking {
        val old = listOf(PlanPart("Fun", 500_000, setOf(id("Fun"))))
        ai.plans += AiPlan(listOf(spend("Fun", 300_000, "Fun")), "The other Rp200.000 is kept free now. You save Rp77.000.")
        assertEquals("The other Rp200.000 is kept free now.", planner.plan(pay, null, PlanChange("make fun 300k", old)).message)
        assertTrue("make fun 300k" in ai.facts.single().toString())
    }

    @Test fun neverUsesTheFreeAi() = runBlocking {
        val free = FakeAi()
        val chosen = ChosenAi({ false }, { true }, ai, free)
        val problem = try { chosen.divide(JsonObject(emptyMap())); null } catch (e: AiException) { e.problem }
        assertEquals(AiProblem.NO_KEY, problem)
        assertEquals(0, free.facts.size + ai.facts.size)
    }
}
