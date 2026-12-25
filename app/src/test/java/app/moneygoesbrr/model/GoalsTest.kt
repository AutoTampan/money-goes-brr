package app.moneygoesbrr.model

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GoalsTest {
    private val today = LocalDate.of(2026, 12, 25)
    private fun laptop(saved: Long, month: YearMonth? = YearMonth.of(2027, 4)) =
        GoalProgress(Goal(1, "Laptop", 5_000_000, month), saved)

    @Test fun theAmountsOfTheDesign() {
        assertEquals("Rp950.000 a month to get it by April", goalNote(laptop(1_200_000), today))
        assertEquals("Rp925.000 a month to get it by April", goalNote(laptop(1_300_000), today))
        assertEquals("No date set", goalNote(laptop(1_300_000, null), today))
    }

    @Test fun roundsUpToAThousand() = assertEquals(1_250_000L, neededPerMonth(laptop(1), today))

    @Test fun edges() {
        assertEquals("You made it", goalNote(laptop(5_000_000), today))
        assertEquals("You made it", goalNote(laptop(6_000_000, YearMonth.of(2026, 1)), today))
        assertEquals("The date has passed", goalNote(laptop(0, YearMonth.of(2026, 11)), today))
        assertEquals("Rp4.999.500 more to get it this month", goalNote(laptop(500, YearMonth.of(2026, 12)), today))
        assertEquals("Rp417.000 a month to get it by December 2027", goalNote(laptop(0, YearMonth.of(2027, 12)), today))
        assertNull(neededPerMonth(laptop(0, null), today))
    }
}
