package app.moneygoesbrr.advice

import app.moneygoesbrr.model.CategoryTotal
import app.moneygoesbrr.model.Goal
import app.moneygoesbrr.model.GoalMove
import app.moneygoesbrr.model.GoalProgress
import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.model.MonthSummary
import app.moneygoesbrr.model.Repeat
import app.moneygoesbrr.testCategories
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyFactsTest {
    private val summary = MonthSummary(450_000, 6_000_000, listOf(
        CategoryTotal(testCategories[0], 240_000), CategoryTotal(testCategories[1], 210_000)))
    private fun facts(question: String, money: Long? = 1_550_000, usual: Long? = 18_000) =
        moneyFacts(question, LocalDate.of(2026, 12, 25), summary, money, usual)
    private fun fact(name: String, question: String = "can i buy headphones 300k", money: Long? = 1_550_000, usual: Long? = 18_000) =
        facts(question, money, usual)[name]?.jsonPrimitive?.content

    @Test fun worksOutThePurchase() {
        assertEquals("Rp1.250.000", fact("money_left_if_spent"))
        assertEquals("about 17 days of usual spending", fact("amount_in_question_equals"))
        assertEquals("23%", fact("share_of_money_spent_this_month"))
        assertEquals("Rp48.000", fact("saved_by_cutting_biggest_category_by_a_fifth"))
        assertEquals("-Rp450.000", fact("money_left_if_spent", "can i buy a phone 2jt"))
    }

    @Test fun leavesOutWhatItDoesNotKnow() {
        assertNull(fact("money_now", money = null))
        assertNull(fact("money_left_if_spent", money = null))
        assertNull(fact("amount_in_question_equals", usual = null))
        assertNull(fact("amount_in_question", "how is my month"))
    }

    @Test fun knowsTheGoals() {
        val today = LocalDate.of(2026, 12, 25)
        val laptop = GoalProgress(Goal(1, "Laptop", 5_000_000, YearMonth.of(2027, 4)), 1_200_000)
        fun goal(perMonth: Long?) = moneyFacts("am i on track", today, summary, 0, null, listOf(GoalFigures(laptop, perMonth)))
            .getValue("saving_goals").jsonArray.single().jsonObject.mapValues { it.value.jsonPrimitive.content }
        assertEquals("Rp950.000", goal(null)["needed_per_month"])
        assertEquals("Rp3.800.000", goal(null)["still_needed"])
        assertNull(goal(null)["on_track"])
        assertEquals("false", goal(949_999)["on_track"])
        assertEquals("true", goal(950_000)["on_track"])
        assertNull(facts("x")["saving_goals"])
    }

    @Test fun knowsWhatRepeats() {
        val today = LocalDate.of(2026, 12, 25)
        val salary = Repeat(1, 6_000_000, Direction.IN, "gaji", 8, 28, LocalDate.of(2026, 12, 28))
        val known = moneyFacts("when is payday", today, summary, 0, null, repeats = listOf(salary))
            .getValue("repeats_every_month").jsonArray.single().jsonObject
        assertEquals("Rp6.000.000", known["amount"]!!.jsonPrimitive.content)
        assertEquals("2026-12-28", known["next"]!!.jsonPrimitive.content)
    }

    @Test fun averageSaving() {
        val today = LocalDate.of(2026, 12, 25)
        fun move(amount: Long, daysAgo: Long) = GoalMove(1, 1, amount, today.minusDays(daysAgo), 1)
        assertNull(savedPerMonth(emptyList(), today))
        assertNull(savedPerMonth(listOf(move(100, 12)), today))
        assertEquals(100L, savedPerMonth(listOf(move(100, 13)), today))
        assertEquals(150L, savedPerMonth(listOf(move(200, 59), move(100, 3)), today))
    }

    private fun check(answer: String, question: String) =
        checkAdvice(answer, amounts(question) + amounts(facts(question).toString()))

    @Test fun dropsSentencesWithMadeUpAmounts() {
        val question = "can i buy headphones 300k"
        assertEquals("You’d have Rp1.250.000 left. Maybe wait.", check(
            "You’d have Rp1.250.000 left. In a year that is Rp9.999.000! **Maybe wait.**", question))
        assertEquals("Rp300.000 is fine.", check("Rp300.000 is fine.", question))
        assertEquals("You’d be Rp450.000 short.", check("You’d be Rp450.000 short.", "can i buy a phone 2jt"))
    }

    @Test fun keepsShortLists() = assertEquals(
        "Biggest:\n• Food, Rp240.000\n• Transport",
        check("## Biggest:\n\n- Food, Rp240.000\n* Bills, Rp7.000.000\n- Transport", "what was biggest"),
    )
}
