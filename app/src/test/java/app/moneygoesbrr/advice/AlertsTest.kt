package app.moneygoesbrr.advice

import app.moneygoesbrr.advice.AlertKind.*
import app.moneygoesbrr.model.CategoryTotal
import app.moneygoesbrr.model.MonthSummary
import app.moneygoesbrr.testCategories
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AlertsTest {
    private fun month(vararg totals: Long) =
        MonthSummary(totals.sum(), 0, totals.mapIndexed { index, total -> CategoryTotal(testCategories[index], total) })
    private fun kind(summary: MonthSummary, money: Long?, count: Int = 4, vararg closed: AlertKind) =
        alertFor(summary, money, count, closed.toSet())?.kind

    @Test fun theShareOfTheDesign() = assertEquals(0.54, spentShare(2_470_000, 2_100_000)!!, 0.005)

    @Test fun noShareOfNothing() {
        assertNull(spentShare(0, 0))
        assertNull(spentShare(10, -20))
    }

    @Test fun limits() {
        val even = month(50, 50)
        assertNull(kind(even, 100))
        assertEquals(OVER_HALF, kind(even, 99))
        assertEquals(OVER_HALF, kind(even, 25))
        assertEquals(OVER_80, kind(even, 24))
        assertEquals(OVER_80, kind(even, 0))
        assertEquals(BELOW_ZERO, kind(even, -1))
        assertNull(kind(even, null))
        assertNull(kind(month(), 0))
    }

    @Test fun oneCategoryNeedsFiveEntries() {
        assertNull(kind(month(60, 40), null, 4))
        assertEquals(ONE_CATEGORY, kind(month(60, 40), null, 5))
        assertNull(kind(month(50, 50), null, 9))
    }

    @Test fun savingsAndWhatTheyPaidForDoNotCount() {
        val bought = MonthSummary(150, 0, listOf(
            CategoryTotal(testCategories[0], 100, fromGoals = 100), CategoryTotal(testCategories[1], 50)), movedToGoals = 30)
        assertEquals(0.5, bought.share(20)!!, 0.001)
        assertNull(kind(bought, 20))
        assertEquals("Transport", alertFor(bought, 20, 5, emptySet())!!.category!!.category.name)
    }

    @Test fun closing() {
        val month = month(60, 40)
        assertNull(kind(month, 24, 4, OVER_80))
        assertEquals(ONE_CATEGORY, kind(month, 24, 5, OVER_80))
        assertEquals(OVER_80, kind(month, 24, 5, OVER_HALF))
    }
}
