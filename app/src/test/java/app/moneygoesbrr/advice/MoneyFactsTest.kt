package app.moneygoesbrr.advice

import app.moneygoesbrr.model.CategoryTotal
import app.moneygoesbrr.model.MonthSummary
import app.moneygoesbrr.testCategories
import java.time.LocalDate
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
        assertEquals("about 17", fact("amount_in_days_of_usual_spending"))
        assertEquals("23%", fact("share_of_money_spent_this_month"))
        assertEquals("Rp48.000", fact("saved_by_cutting_biggest_category_by_a_fifth"))
        assertEquals("-Rp450.000", fact("money_left_if_spent", "can i buy a phone 2jt"))
    }

    @Test fun leavesOutWhatItDoesNotKnow() {
        assertNull(fact("money_now", money = null))
        assertNull(fact("money_left_if_spent", money = null))
        assertNull(fact("amount_in_days_of_usual_spending", usual = null))
        assertNull(fact("amount_in_question", "how is my month"))
    }

    @Test fun dropsSentencesWithMadeUpAmounts() {
        val question = "can i buy headphones 300k"
        assertEquals("You’d have Rp1.250.000 left. Maybe wait.", checkAdvice(
            "You’d have Rp1.250.000 left. In a year that is Rp9.999.000! **Maybe wait.**", question, facts(question)))
        assertEquals("Rp300.000 is fine.", checkAdvice("Rp300.000 is fine.", question, facts(question)))
        val phone = "can i buy a phone 2jt"
        assertEquals("You’d be Rp450.000 short.", checkAdvice("You’d be Rp450.000 short.", phone, facts(phone)))
    }
}
