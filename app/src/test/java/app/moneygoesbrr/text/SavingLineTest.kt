package app.moneygoesbrr.text

import app.moneygoesbrr.model.Goal
import app.moneygoesbrr.text.SavingRead.Move
import app.moneygoesbrr.text.SavingRead.NeedsAi
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class SavingLineTest {
    private val today = LocalDate.of(2026, 12, 25)
    private val laptop = Goal(1, "Laptop", 5_000_000, null)
    private val bali = Goal(2, "Bali trip", 3_000_000, null)
    private fun read(line: String, vararg goals: Goal = arrayOf(laptop, bali)) = readSaving(line, goals.toList(), today)

    @Test fun clearLines() {
        val cases = mapOf(
            "add 100k to laptop" to Move(laptop, 100_000, false, today),
            "Add Rp100.000 to my LAPTOP" to Move(laptop, 100_000, false, today),
            "nabung 100rb buat laptop" to Move(laptop, 100_000, false, today),
            "nabung 50rb" to Move(null, 50_000, false, today),
            "add 100k to saving" to Move(null, 100_000, false, today),
            "simpan 1jt ke tabungan bali trip" to Move(bali, 1_000_000, false, today),
            "save 50k yesterday" to Move(null, 50_000, false, today.minusDays(1)),
            "take 50k from laptop" to Move(laptop, 50_000, true, today),
            "ambil 50rb dari tabungan" to Move(null, 50_000, true, today),
        )
        cases.forEach { (line, move) -> assertEquals(line, move, read(line)) }
    }

    @Test fun unclearAmounts() {
        listOf("add 100 to saving", "add to saving", "nabung").forEach {
            assertEquals(it, Move(null, null, false, today), read(it))
        }
        assertEquals(Move(laptop, null, false, today), read("add 100 to laptop"))
    }

    @Test fun otherLinesAreNotSaving() =
        listOf("coffee 15k", "laptop 5jt", "beli laptop 5jt", "take away food 50k", "add milk 20k", "put 10k")
            .forEach { assertEquals(it, null, read(it)) }

    @Test fun anythingElseIsForTheAi() =
        listOf(
            "add 100k to laptop bag", "add 100k to laptop and bali trip", "move 50k, take it and add to laptop",
            "save 100k on shoes", "add 100k 50k to laptop", "add 100k to laptop from salary",
        ).forEach { assertEquals(it, NeedsAi, read(it)) }

    @Test fun theLongestNameWins() {
        val bag = Goal(3, "Laptop bag", 1, null)
        assertEquals(Move(bag, 100_000, false, today), read("add 100k to laptop bag", laptop, bag))
        val odd = Goal(4, "PS5 (slim)", 1, null)
        assertEquals(Move(odd, 100_000, false, today), read("add 100k to ps5 (slim)", odd))
    }
}
