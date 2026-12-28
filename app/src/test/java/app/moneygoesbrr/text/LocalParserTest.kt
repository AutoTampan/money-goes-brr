package app.moneygoesbrr.text

import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.model.Draft
import app.moneygoesbrr.model.PartResult
import app.moneygoesbrr.model.PartResult.AskAmount
import app.moneygoesbrr.model.PartResult.NeedsAi
import app.moneygoesbrr.model.PartResult.Ready
import app.moneygoesbrr.testCategories
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalParserTest {
    private val today = LocalDate.of(2027, 1, 1)
    private fun parse(
        part: String,
        history: Map<String, Long> = emptyMap(),
        categories: List<app.moneygoesbrr.model.Category> = testCategories,
    ): PartResult = LocalParser(categories, history).parse(part, today)

    private fun out(amount: Long, what: String, category: Long, date: LocalDate = today) =
        Ready(Draft(amount, Direction.OUT, what, category, date))

    @Test fun readsSimpleParts() {
        assertEquals(out(15_000, "coffee", 1), parse("coffee 15k rupiah"))
        assertEquals(out(15_000, "Kopi", 1, LocalDate.of(2026, 12, 31)), parse("Kopi kemarin 15rb"))
        assertEquals(out(5_000, "parking", 2), parse("today parking 5 ribu"))
        assertEquals(out(5_000, "parkir", 2), parse("parkir hari ini Rp 5.000"))
        assertEquals(out(30_000, "2 coffees", 1), parse("2 coffees 30k"))
        assertEquals(Ready(Draft(6_000_000, Direction.IN, "got paid", 8, today)), parse("got paid 6jt"))
        assertEquals(out(350_000, "bayar listrik", 3), parse("bayar listrik 350rb"))
        assertEquals(out(5_000, "paid parking", 2), parse("paid parking 5k"))
        assertEquals(out(50_000, "tax 2025", 3), parse("tax 2025 50k"))
    }

    @Test fun asksWhenAMillionHasMoreBehindIt() {
        // 1.200.000 or 1.000.200? Never record 1.000.000.
        assertTrue(parse("rent 1jt 200") is AskAmount)
        assertEquals(out(1_200_000, "rent", 3), parse("rent 1,2jt"))
    }

    @Test fun readsMoneyComingIn() {
        fun got(amount: Long, what: String) = Ready(Draft(amount, Direction.IN, what, 9, today))
        assertEquals(got(500_000, "masuk"), parse("masuk 500rb"))
        assertEquals(got(1_000_000, "uang masuk"), parse("uang masuk 1jt"))
        assertEquals(got(500_000, "add"), parse("add 500k"))
        assertEquals(got(500_000, "tambah uang"), parse("tambah uang 500k"))
        // Anything more needs the AI, and only words for money don't say which way it went.
        listOf("masuk zorp 50k", "add zorp 50k", "uang 50k").forEach { assertEquals(it, NeedsAi(it), parse(it)) }
    }

    @Test fun asksWhenThereIsNoClearAmount() {
        assertEquals(AskAmount("coffee"), parse("coffee"))
        assertEquals(AskAmount("coffee 15"), parse("coffee 15"))
        assertEquals(AskAmount("laptop 5m"), parse("laptop 5m"))
    }

    @Test fun leavesHarderPartsToTheAi() {
        listOf(
            "tax 5000 50k", "zorp 10k", "lunch on the 24th 50k", "lunch on 24 50k",
            "coffee the day before yesterday 20k", "makan semalam 20k", "makan tadi malam 20k",
            "gaji suster 2jt", "paid salary 2jt", "bayar gaji 2jt", "returned shoes 200k",
            "lunch money from mom 50k", "coffee last monday 15k", "15k", "kopi 25/12 15rb",
            "coffee 3 days ago 10k", "kopi senin 10rb", "coffee 3 december 10k",
            "coffee gojek 20k", "refund coffee 15k", "coffee yesterday today 15k",
        ).forEach { assertEquals(it, NeedsAi(it), parse(it)) }
    }

    @Test fun historyWins() {
        assertEquals(out(10_000, "zorp", 6), parse("zorp 10k", mapOf("zorp" to 6L)))
        assertEquals(out(10_000, "Coffee", 6), parse("Coffee 10k", mapOf("coffee" to 6L)))
        assertEquals("a category that is gone is ignored",
            NeedsAi("zorp 10k"), parse("zorp 10k", mapOf("zorp" to 99L)))
    }

    @Test fun renamedCategoryStillMatches() {
        val renamed = testCategories.map { if (it.id == 1L) it.copy(name = "Makan") else it }
        assertEquals(out(15_000, "coffee", 1), parse("coffee 15k", categories = renamed))
    }

    @Test fun deletedCategoryFallsBackToOther() {
        val without = testCategories.filter { it.id != 1L }
        assertEquals(out(15_000, "coffee", 7), parse("coffee 15k", categories = without))
    }

    @Test fun everyCategoryHasEnoughWords() {
        assertEquals(emptyList<String>(), listOf("food", "transport", "bills", "shopping", "health", "fun")
            .filter { key -> WORDS.values.count { it == key } < 15 })
    }
}
