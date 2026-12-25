package app.moneygoesbrr.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.moneygoesbrr.advice.share
import app.moneygoesbrr.model.Direction.OUT
import app.moneygoesbrr.model.Draft
import app.moneygoesbrr.model.MoveDraft
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GoalRepositoryTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = AppDatabase.inMemory(context)
    private var clock = 1L
    private val repo = MoneyRepository(db) { clock++ }
    private val today = LocalDate.of(2026, 12, 25)

    @After fun close() = db.close()

    private suspend fun category(name: String) = repo.categories().first().first { it.name == name }.id
    private suspend fun goal(name: String = "Laptop", target: Long = 5_000_000) = repo.saveGoal(0, name, target, null)
    private suspend fun move(goal: Long, amount: Long, day: LocalDate = today) =
        repo.save(emptyList(), listOf(MoveDraft(goal, amount, day)))
    private suspend fun spend(amount: Long) =
        repo.add(listOf(Draft(amount, OUT, "x", category("Fun"), today)))
    private suspend fun money() = repo.money().first()
    private suspend fun share() = repo.month(YearMonth.from(today)).first().share(money()!!)
    private suspend fun saved() = repo.goals().first().associate { it.goal.name to it.saved }

    @Test fun savingIsNotSpending() = runBlocking {
        repo.setTotal(2_000_000, today)
        spend(500_000)
        val before = share()
        val laptop = goal()
        move(laptop, 100_000)
        assertEquals(1_400_000L, money())
        assertEquals(mapOf("Laptop" to 100_000L), saved())
        assertEquals(before, share())
        assertEquals(500_000L, repo.month(YearMonth.from(today)).first().spent)
        move(laptop, -30_000)
        assertEquals(1_430_000L, money())
        assertEquals(before, share())
    }

    @Test fun aGoalNeverGoesBelowZero() = runBlocking {
        val laptop = goal()
        val first = move(laptop, 100_000)
        val problem = assertThrows(NotEnoughException::class.java) {
            runBlocking { repo.save(listOf(Draft(5, OUT, "x", category("Fun"), today)), listOf(MoveDraft(laptop, -100_001, today))) }
        }
        assertEquals("Laptop" to 100_000L, problem.goal to problem.has)
        assertEquals(0, repo.snapshot().entries.size)
        move(laptop, -60_000)
        assertThrows(NotEnoughException::class.java) { runBlocking { repo.undo(first) } }
        assertEquals(mapOf("Laptop" to 40_000L), saved())
    }

    @Test fun undoTakesBackBoth() = runBlocking {
        val all = repo.save(listOf(Draft(5, OUT, "x", category("Fun"), today)), listOf(MoveDraft(goal(), 100, today)))
        repo.undo(all)
        assertEquals(mapOf("Laptop" to 0L), saved())
        assertEquals(0, repo.snapshot().entries.size)
    }

    @Test fun buyingForLess() = runBlocking {
        repo.setTotal(5_000_000, today)
        val laptop = goal()
        move(laptop, 4_000_000)
        spend(100_000)
        val before = share()
        val closed = repo.buyGoal(laptop, 3_000_000, category("Shopping"), today)
        assertEquals(1_900_000L, money())
        assertEquals(before, share())
        assertEquals(emptyMap<String, Long>(), saved())
        val month = repo.month(YearMonth.from(today)).first()
        assertEquals(3_100_000L to 100_000L, month.spent to month.ownSpending)
        assertEquals("Laptop", repo.snapshot().entries.last().description)
        repo.reopen(closed)
        assertEquals(900_000L, money())
        assertEquals(mapOf("Laptop" to 4_000_000L), saved())
        assertEquals(1, repo.snapshot().entries.size)
    }

    @Test fun buyingForMoreCountsOnlyTheRest() = runBlocking {
        repo.setTotal(5_000_000, today)
        val laptop = goal()
        move(laptop, 1_000_000)
        repo.buyGoal(laptop, 3_000_000, category("Shopping"), today)
        assertEquals(2_000_000L, money())
        assertEquals(0.4, share()!!, 0.0001)
    }

    @Test fun closingGivesBackWhatWasSavedBeforeTheTotal() = runBlocking {
        val laptop = goal()
        move(laptop, 100_000)
        repo.setTotal(500_000, today) // What is left besides the goal.
        val closed = repo.closeGoal(laptop, today)
        assertEquals(600_000L, money())
        repo.reopen(closed)
        assertEquals(500_000L, money())
        assertThrows(GoalGoneException::class.java) { runBlocking { move(99, 5) } }
        Unit
    }

    @Test fun savingOnAnEarlierDayIsAlreadyInTheTotal() = runBlocking {
        repo.setTotal(500_000, today)
        move(goal(), 100_000, today.minusDays(1))
        assertEquals(500_000L, money())
    }

    @Test fun names() = runBlocking {
        val laptop = goal()
        listOf("laptop ", " ").forEach {
            assertThrows(it, IllegalArgumentException::class.java) { runBlocking { goal(it) } }
        }
        repo.saveGoal(laptop, "LAPTOP", 1, YearMonth.of(2027, 4))
        repo.closeGoal(laptop, today)
        goal() // A finished goal doesn't keep its name.
        assertEquals(setOf("Laptop"), saved().keys)
    }

    @Test fun editingAPurchaseKeepsItsSavingsInRange() = runBlocking {
        val laptop = goal()
        move(laptop, 100)
        repo.buyGoal(laptop, 100, category("Shopping"), today)
        val entry = repo.snapshot().entries.single()
        assertEquals(100L, entry.fromGoal)
        repo.update(entry.copy(amount = 40))
        assertEquals(40L, repo.entry(entry.id)!!.fromGoal)
    }

    @Test fun backupsCarryGoals() = runBlocking {
        repo.setTotal(1_000, today)
        val undo = move(goal(), 300)
        repo.buyGoal(goal("Bag"), 50, category("Shopping"), today)
        val saved = repo.snapshot()
        repo.closeGoal(saved.goals.first().id, today)
        repo.replaceAll(saved)
        assertEquals(mapOf("Laptop" to 300L), saved())
        assertEquals(650L, money())
        assertEquals(saved.goals, repo.snapshot().goals)
        repo.undo(undo) // An old Undo can't touch a restored move.
        assertEquals(mapOf("Laptop" to 300L), saved())
    }

    /** A database file exactly as version 1.1 made it. */
    @Test fun updatingFromVersionTwoKeepsEverything() = runBlocking {
        context.deleteDatabase("old2.db")
        val file = context.getDatabasePath("old2.db").apply { parentFile!!.mkdirs() }
        val schema = Json.parseToJsonElement(File("schemas/app.moneygoesbrr.data.AppDatabase/2.json").readText())
            .jsonObject["database"]!!.jsonObject
        fun sql(from: JsonObject, table: String) =
            from["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", table)
        SQLiteDatabase.openOrCreateDatabase(file, null).use { old ->
            schema["entities"]!!.jsonArray.map { it.jsonObject }.forEach { entity ->
                val table = entity["tableName"]!!.jsonPrimitive.content
                old.execSQL(sql(entity, table))
                entity["indices"]?.jsonArray?.forEach { old.execSQL(sql(it.jsonObject, table)) }
            }
            schema["setupQueries"]!!.jsonArray.forEach { old.execSQL(it.jsonPrimitive.content) }
            old.execSQL("INSERT INTO categories VALUES (1, 'Food & drink', 'OUT', 0, 'food'), (2, 'Other', 'OUT', 1, 'other_out')")
            old.execSQL("INSERT INTO entries VALUES (1, 15000, 'OUT', 'coffee', 1, '2026-12-25', 5)")
            old.execSQL("INSERT INTO money VALUES (1, 100000, '2026-12-25', 3)")
            old.version = 2
        }
        val updated = AppDatabase.open(context, "old2.db")
        val new = MoneyRepository(updated) { 10 }
        assertEquals(listOf("coffee" to 15_000L), new.snapshot().entries.map { it.description to it.amount })
        assertEquals(85_000L, new.money().first())
        new.save(emptyList(), listOf(MoveDraft(new.saveGoal(0, "Laptop", 5, null), 5_000, today)))
        assertEquals(80_000L, new.money().first())
        updated.close()
    }
}
