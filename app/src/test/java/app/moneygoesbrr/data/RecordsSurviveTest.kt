package app.moneygoesbrr.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.moneygoesbrr.TODAY
import app.moneygoesbrr.backup.BackupCodec
import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.model.Draft
import app.moneygoesbrr.model.MAX_AMOUNT
import app.moneygoesbrr.model.MoveDraft
import app.moneygoesbrr.model.PlanPart
import app.moneygoesbrr.model.RepeatDraft
import app.moneygoesbrr.model.SalaryPlan
import app.moneygoesbrr.model.Snapshot
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import kotlin.random.Random
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Records must come through an update and a backup unchanged, whatever was done with them before. */
@RunWith(AndroidJUnit4::class)
class RecordsSurviveTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    /** What the app shows of the records, which must be the same after a backup is restored. */
    private suspend fun shown(repo: MoneyRepository) = listOf(
        repo.money().first(), repo.goals().first(), repo.month(YearMonth.from(TODAY)).first(),
        repo.recap(YearMonth.from(TODAY)).first(), repo.planState(TODAY).first(),
        repo.entries(YearMonth.from(TODAY), null).first().map { it.copy(id = 0) },
        repo.repeats().first().map { it.copy(id = 0) },
    ).map { it.toString().replace(Regex("""Entry\(id=\d+"""), "Entry(") }

    /** A backup gives new ids to these. */
    private fun Snapshot.withoutIds() = copy(
        entries = entries.map { it.copy(id = 0) }, moves = moves.map { it.copy(id = 0) }, repeats = repeats.map { it.copy(id = 0) },
    )

    private suspend fun assertBackupWorks(repo: MoneyRepository, what: String) {
        val before = repo.snapshot()
        val read = try { BackupCodec.decode(BackupCodec.encode(before)) } catch (e: Exception) { throw AssertionError(what, e) }
        assertEquals(what, before, read)
        val db = AppDatabase.inMemory(context)
        val other = MoneyRepository(db)
        // Another phone already has records of its own.
        other.add(listOf(Draft(1, Direction.OUT, "old", 1, TODAY)))
        other.saveGoal(0, "Old", 5, null)
        other.replaceAll(read)
        assertEquals(what, before.withoutIds(), other.snapshot().withoutIds())
        assertEquals(what, shown(repo), shown(other))
        db.close()
    }

    /** Values for the columns of any version. Each row fits the others. */
    private val samples = mapOf(
        "categories" to listOf("1,'Food & drink','OUT',0,'food'", "2,'Other','OUT',1,'other_out'", "3,'Gaji','IN',0,'salary'",
            "4,'Other','IN',1,'other_in'", "9,'Kucing 🐈','OUT',0,NULL"),
        "entries" to listOf("1,15000,'OUT','kopi \"susu\"',1,'2026-12-25',5", "7,5000000,'IN','gaji',3,'2026-12-01',6",
            "8,999999999999,'IN','lotre 🎉',4,'2025-02-28',7", "9,1,'OUT','x',9,'2026-11-30',8"),
        "money" to listOf("1,250000,'2026-12-20',5"),
        "goals" to listOf("1,'Laptop',7000000,'2027-08',0", "2,'Old bike',100,NULL,1"),
        "moves" to listOf("1,1,300000,'2026-12-03',9,0", "2,2,100,'2026-12-03',9,0", "3,2,-100,'2026-12-04',10,1"),
        "repeats" to listOf("1,5000000,'IN','gaji',3,31,'2027-01-31'"),
        "chat" to listOf("1,1,'can i?','2026-12-24'", "2,0,'Yes.','2026-12-24'"),
        "chat_notes" to listOf("1,'Wants a laptop.',1"),
        "plans" to listOf("'2026-12-01','2027-01-01',5000000,'[{\"name\":\"Food\",\"amount\":1000000,\"categoryIds\":[1]}]'"),
    )

    @Test fun everyOlderVersionKeepsItsRecords() = runBlocking {
        for (version in 1..6) {
            val name = "old$version.db"
            context.deleteDatabase(name)
            val file = context.getDatabasePath(name).apply { parentFile!!.mkdirs() }
            val schema = Json.parseToJsonElement(File("schemas/app.moneygoesbrr.data.AppDatabase/$version.json").readText())
                .jsonObject["database"]!!.jsonObject
            fun sql(from: JsonObject, table: String) =
                from["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", table)
            val counts = mutableMapOf<String, Int>()
            SQLiteDatabase.openOrCreateDatabase(file, null).use { old ->
                val tables = schema["entities"]!!.jsonArray.map { it.jsonObject }.associateBy { it["tableName"]!!.jsonPrimitive.content }
                tables.forEach { (table, entity) ->
                    old.execSQL(sql(entity, table))
                    entity["indices"]?.jsonArray?.forEach { old.execSQL(sql(it.jsonObject, table)) }
                }
                schema["setupQueries"]!!.jsonArray.forEach { old.execSQL(it.jsonPrimitive.content) }
                samples.filterKeys { it in tables }.forEach { (table, rows) ->
                    val columns = tables.getValue(table)["fields"]!!.jsonArray.size
                    rows.forEach { row ->
                        // Savings that paid for an entry are new in version 3.
                        val extra = if (table == "entries" && columns == 8) ",0" else ""
                        old.execSQL("INSERT INTO $table VALUES ($row$extra)")
                    }
                    counts[table] = rows.size
                }
                old.version = version
            }
            val db = AppDatabase.open(context, name)
            val repo = MoneyRepository(db)
            val now = repo.snapshot()
            assertEquals("version $version", counts, mapOf(
                "categories" to now.categories.size, "entries" to now.entries.size, "money" to listOfNotNull(now.total).size,
                "goals" to now.goals.size, "moves" to now.moves.size, "repeats" to now.repeats.size,
                "chat" to now.chat!!.messages.size, "chat_notes" to listOfNotNull(now.chat!!.notes).size, "plans" to now.plans.size,
            ).filterKeys { it in counts })
            assertEquals("kopi \"susu\"", now.entries.first().description)
            assertEquals("Kucing 🐈", now.categories.first { it.id == 9L }.name)
            assertBackupWorks(repo, "version $version")
            db.close()
        }
    }

    @Test fun aBackupHoldsWhateverPeopleDid() = runBlocking {
        repeat(60) { seed -> tryRandomly(seed) }
    }

    private suspend fun tryRandomly(seed: Int) {
        val random = Random(seed)
        val db = AppDatabase.inMemory(context)
        var time = 1_000L
        val repo = MoneyRepository(db) { time++ }
        fun amount() = when (random.nextInt(6)) {
            0 -> MAX_AMOUNT
            1 -> 1L
            else -> random.nextLong(1, 5_000_000)
        }
        fun day() = TODAY.minusDays(random.nextLong(0, 70))
        val words = listOf("kopi", "  ", "\"quote\"", "line\nbreak", "🐈‍⬛", "\\u0000", "ÇA VA", "a".repeat(2_000), "Rp15.000")
        suspend fun category(way: Direction) = repo.categories().first().filter { it.direction == way }.random(random).id
        fun way() = Direction.entries.random(random)
        suspend fun goals() = repo.goals().first()
        repeat(80) { step ->
            try {
                when (random.nextInt(18)) {
                    0, 1, 2, 3 -> { val way = way(); repo.add(listOf(Draft(amount(), way, words.random(random), category(way), day()))) }
                    4 -> repo.saveGoal(0, "goal $step", amount(), YearMonth.from(TODAY).plusMonths(random.nextLong(-3, 9)))
                    5, 6, 7 -> goals().randomOrNull(random)?.let { repo.save(emptyList(), listOf(MoveDraft(it.goal.id, amount(), day()))) }
                    8 -> goals().randomOrNull(random)?.let { repo.save(emptyList(), listOf(MoveDraft(it.goal.id, -amount(), day()))) }
                    9 -> goals().randomOrNull(random)?.let {
                        val closed = repo.closeGoal(it.goal.id, TODAY)
                        if (random.nextBoolean()) repo.reopen(closed)
                    }
                    10 -> goals().randomOrNull(random)?.let {
                        val closed = repo.buyGoal(it.goal.id, amount(), category(Direction.OUT), TODAY)
                        if (random.nextBoolean()) repo.reopen(closed)
                    }
                    11 -> repo.snapshot().entries.randomOrNull(random)?.let {
                        val way = way()
                        repo.update(it.copy(amount = amount(), direction = way, categoryId = category(way), date = day()))
                    }
                    12 -> repo.snapshot().entries.randomOrNull(random)?.let {
                        repo.delete(listOf(it.id))
                        if (random.nextBoolean()) repo.restore(it)
                    }
                    13 -> repo.addCategory("category $step", way())
                    14 -> repo.deleteCategory(repo.categories().first().random(random).id)
                    15 -> {
                        val way = way()
                        repo.saveRepeat(0, RepeatDraft(amount(), way, "repeat", category(way), random.nextInt(1, 32)), TODAY.minusMonths(2))
                        repo.recordDue(TODAY)
                    }
                    16 -> if (random.nextBoolean()) repo.setTotal(amount(), day()) else repo.clearTotal()
                    17 -> {
                        val from = day()
                        val salary = random.nextLong(10, MAX_AMOUNT)
                        repo.savePlan(SalaryPlan(from, from.plusMonths(1), salary, listOf(
                            PlanPart("Food", salary / 3, setOf(category(Direction.OUT)), why = "why"),
                            PlanPart("Goal", salary / 3, saving = true, goalId = goals().randomOrNull(random)?.goal?.id),
                        ).filter { it.amount > 0 }, random.nextLong(0, time)))
                    }
                }
            } catch (_: GoalException) { } catch (_: IllegalArgumentException) { } // It said no, as it should.
        }
        assertTrue(repo.snapshot().entries.isNotEmpty())
        assertBackupWorks(repo, "seed $seed")
        db.close()
    }
}
