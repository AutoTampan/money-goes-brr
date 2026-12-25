package app.moneygoesbrr.advice

import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.model.Entry
import app.moneygoesbrr.model.Goal
import app.moneygoesbrr.model.GoalMove
import app.moneygoesbrr.model.Snapshot
import app.moneygoesbrr.testCategories
import java.time.LocalDate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LookUpTest {
    private val food = testCategories.first { it.builtInKey == "food" }
    private val fun_ = testCategories.first { it.builtInKey == "fun" }
    private val salary = testCategories.first { it.builtInKey == "salary" }
    private var id = 0L
    private fun entry(amount: Long, text: String, day: String, category: Long = food.id, way: Direction = Direction.OUT) =
        Entry(++id, amount, way, text, category, LocalDate.parse(day), id)
    private val all = Snapshot(
        testCategories,
        listOf(
            entry(15_000, "Kopi susu", "2026-11-03"), entry(25_000, "coffee", "2026-12-01"),
            entry(90_000, "cinema", "2026-12-02", fun_.id), entry(5_000_000, "gaji", "2026-12-01", salary.id, Direction.IN),
        ),
        goals = listOf(Goal(1, "Laptop", 5_000_000, null)),
        moves = listOf(
            GoalMove(1, 1, 300_000, LocalDate.parse("2026-12-03"), 1), GoalMove(2, 1, 50_000, LocalDate.parse("2026-11-03"), 1)),
    )

    private fun args(text: String) = Json.parseToJsonElement(text).jsonObject
    private fun find(text: String, from: Snapshot = all) = lookUp(args(text), from)
    private fun JsonObject.text(name: String) = get(name)?.jsonPrimitive?.content
    private fun JsonObject.list(name: String, field: String) =
        get(name)?.jsonArray?.map { it.jsonObject.text(field) }

    @Test fun findsWordsInAnyLanguageAndAddsThemUp() {
        val found = find("""{"words":["coffee","KOPI"]}""")
        assertEquals("Rp40.000", found.text("spent"))
        assertEquals(listOf("coffee", "Kopi susu"), found.list("entries", "description"))
        assertEquals(listOf("Rp15.000", "Rp25.000"), found.list("by_month", "spent"))
        assertNull(found["put_into_saving_goals"])
    }

    @Test fun looksAtOneMonth() {
        val found = find("""{"from":"2026-12-01","to":"2026-12-31"}""")
        assertEquals("Rp115.000" to "Rp5.000.000", found.text("spent") to found.text("received"))
        assertEquals(listOf("Rp300.000"), found.list("put_into_saving_goals", "total"))
        assertNull(found["by_month"])
        assertEquals("2026-11-03", found.text("records_start_on"))
    }

    @Test fun filtersAndSorts() {
        assertEquals(listOf("cinema", "coffee", "Kopi susu"),
            find("""{"direction":"out","sort":"largest"}""").list("entries", "description"))
        assertEquals("1", find("""{"category":"fun"}""").text("entries_found"))
    }

    @Test fun totalsCoverEntriesItDoesNotList() {
        val many = all.copy(entries = List(45) { entry(1_000, "x", "2026-12-05") })
        val found = find("{}", many)
        assertEquals("Rp45.000" to "5", found.text("spent") to found.text("entries_not_shown"))
        assertEquals(40, found["entries"]!!.jsonArray.size)
    }

    @Test fun survivesWrongArguments() {
        assertTrue("error" in find("""{"from":"december"}"""))
        assertTrue(find("""{"category":"Pets"}""").text("error")!!.contains("Food & drink"))
        assertEquals("4", find("""{"words":"coffee","from":null,"direction":["OUT"]}""").text("entries_found"))
        assertEquals("0", find("{}", Snapshot(testCategories, emptyList())).text("entries_found"))
    }

    private fun sum(operation: String, a: String, b: String) =
        calculate(args("""{"operation":"$operation","a":$a,"b":$b}"""), setOf(300_000L, 90_000L))

    @Test fun calculates() {
        assertEquals("Rp390.000", sum("add", "300000", "90000").text("as_money"))
        assertEquals("-Rp210.000", sum("subtract", "90000", "\"Rp300.000\"").text("as_money"))
        assertEquals("Rp3.600.000", sum("multiply", "300000", "12").text("as_money"))
        assertEquals("3.3", sum("divide", "300000", "90000").text("as_number"))
        assertEquals("30%", sum("percent", "90000", "300000").text("percent"))
    }

    @Test fun refusesSumsItCannotTrust() {
        assertTrue("error" in sum("add", "7654321", "0"))
        assertTrue("error" in sum("divide", "300000", "0"))
        assertTrue("error" in sum("multiply", "300000", "\"x\""))
        assertTrue("error" in sum("power", "2", "2"))
        assertTrue("error" in calculate(JsonObject(emptyMap()), emptySet()))
    }
}
