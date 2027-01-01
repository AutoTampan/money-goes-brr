package app.moneygoesbrr.record

import app.moneygoesbrr.ai.AiEntry
import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.model.Entry
import app.moneygoesbrr.testCategories
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FoundTest {
    private val today = LocalDate.of(2026, 12, 25)
    private fun entry(amount: Long, direction: String = "OUT", category: String = "Fun", date: String = "2026-12-24", what: String = "x") =
        AiEntry(what, amount, direction, category, date)
    private fun check(vararg answer: AiEntry, recorded: List<Entry> = emptyList()) = checkFound(answer.toList(), testCategories, recorded, today)

    @Test fun keepsOnlyWhatCanBeAnEntry() {
        assertEquals(emptyList<Found>(), check(entry(0), entry(-5), entry(Long.MAX_VALUE), entry(5_000, "SAVE")))
        val found = check(entry(5_000, "in", "Nonsense", "2027-03-01", "  ")).single()
        val other = testCategories.first { it.isOther && it.direction == Direction.IN }
        assertEquals(Found(5_000, Direction.IN, other.name, other.id, "2026-12-25"), found)
        assertEquals("2026-12-25", check(entry(5_000, date = "24 Des")).single().date)
        assertEquals(100, check(entry(5_000, what = "a".repeat(900))).single().description.length)
    }

    @Test fun marksWhatIsRecordedAlreadyOnce() {
        val recorded = Entry(1, 20_000, Direction.OUT, "kopi", 1, LocalDate.of(2026, 12, 24), 0)
        val found = check(entry(20_000), entry(20_000), entry(20_000, "IN"), entry(20_000, date = "2026-12-23"), recorded = listOf(recorded))
        assertEquals(listOf(true, false, false, false), found.map { it.known })
        assertTrue(found.all { it.chosen != it.known })
    }
}
