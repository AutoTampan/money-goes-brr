package app.moneygoesbrr.advice

import app.moneygoesbrr.model.Category
import app.moneygoesbrr.model.CategoryTotal
import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.model.MonthSummary
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecapTest {
    private val food = Category(1, "Food", Direction.OUT, false, "food")
    private val fun_ = Category(2, "Fun", Direction.OUT, false, "fun")
    private val bills = Category(3, "Bills", Direction.OUT, false, "bills")
    private val december = YearMonth.of(2026, 12)
    private val longAgo = LocalDate.of(2026, 1, 1)

    private fun spent(vararg totals: Pair<Category, Long>) =
        MonthSummary(totals.sumOf { it.second }, 0, totals.map { CategoryTotal(it.first, it.second) })

    @Test fun comparesWithTheMonthBefore() {
        val recap = recapOf(december, spent(food to 900, bills to 400), spent(food to 500, fun_ to 300, bills to 400), longAgo)!!
        assertEquals(1_300L, recap.spent)
        assertEquals(food, recap.biggest.category)
        assertEquals(Comparison(100, Change(food, 400), Change(fun_, -300)), recap.comparison)
    }

    @Test fun nothingWentUpOrDown() {
        val recap = recapOf(december, spent(food to 500), spent(food to 500), longAgo)!!
        assertEquals(Comparison(0, null, null), recap.comparison)
    }

    @Test fun aMonthWithoutSpendingHasNone() = assertNull(recapOf(december, spent(), spent(food to 500), longAgo))

    @Test fun aHalfMonthIsNotCompared() {
        val now = spent(food to 900)
        val late = recapOf(december, now, spent(food to 100), LocalDate.of(2026, 11, 25))!!
        assertNull(late.comparison)
        assertEquals(true, late.beforeIsPartial)
        val early = recapOf(december, now, spent(food to 100), LocalDate.of(2026, 11, 7))!!
        assertEquals(800L, early.comparison?.difference)
        val first = recapOf(december, now, spent(), LocalDate.of(2026, 12, 25))!!
        assertNull(first.comparison)
        assertEquals(false, first.beforeIsPartial)
    }
}
