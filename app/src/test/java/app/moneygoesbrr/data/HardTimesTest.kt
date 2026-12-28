package app.moneygoesbrr.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.moneygoesbrr.TODAY
import app.moneygoesbrr.backup.AutoBackup
import app.moneygoesbrr.backup.BackupCodec
import app.moneygoesbrr.backup.FakePlaces
import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.model.Draft
import app.moneygoesbrr.model.MoveDraft
import java.io.File
import java.time.YearMonth
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The records file when the phone dies while saving, when storage damages it, and after many years. */
@RunWith(AndroidJUnit4::class)
class HardTimesTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private fun coffee(amount: Long, daysAgo: Long = 0) = Draft(amount, Direction.OUT, "coffee", 1, TODAY.minusDays(daysAgo))

    @Test fun aSaveThatIsCutOffIsWholeOrNotThere() = runBlocking {
        context.deleteDatabase("wal.db")
        val db = AppDatabase.open(context, "wal.db")
        val repo = MoneyRepository(db)
        val goal = repo.saveGoal(0, "Laptop", 1_000_000, null)
        // Each save has five entries and five moves, so a part of one would show.
        repeat(40) { repo.save(List(5) { coffee(1_000) }, List(5) { MoveDraft(goal, 10, TODAY) }) }
        val file = context.getDatabasePath("wal.db")
        val main = file.readBytes()
        val log = File("${file.path}-wal").readBytes()
        val random = Random(3)
        val seen = mutableSetOf<Int>()
        repeat(150) {
            context.deleteDatabase("cut.db")
            val cut = context.getDatabasePath("cut.db").apply { writeBytes(main) }
            val rubbish = random.nextBytes(if (it % 2 == 0) 500 else 0)
            File("${cut.path}-wal").writeBytes(log.copyOf(random.nextInt(log.size)) + rubbish)
            var damaged = false
            val after = AppDatabase.open(context, "cut.db") { damaged = true }
            val records = MoneyRepository(after).snapshot()
            assertFalse(damaged)
            assertEquals(records.entries.size, records.moves.size)
            assertEquals(0, records.entries.size % 5)
            seen += records.entries.size
            after.close()
        }
        assertTrue("The cuts were at different saves", seen.size > 3)
        db.close()
    }

    @Test fun damagedRecordsDoNotReplaceTheLastCopy() = runBlocking {
        for (kind in listOf("start", "middle")) {
            val name = "damaged-$kind.db"
            context.deleteDatabase(name)
            val choices = ChoiceStorage(context.getSharedPreferences(name, Context.MODE_PRIVATE))
            val places = FakePlaces()
            fun open() = AppDatabase.open(context, name) { choices.setDamaged(true) }
            fun backup(repo: MoneyRepository) = AutoBackup(
                context.getSharedPreferences(name, Context.MODE_PRIVATE), places, repo::snapshot,
                CoroutineScope(Dispatchers.Default), { choices.damaged.value },
            )
            val before = open()
            val repo = MoneyRepository(before)
            repeat(300) { repo.add(listOf(coffee(1_000L + it))) }
            assertTrue(backup(repo).turnOn("drive"))
            before.close()

            val file = context.getDatabasePath(name)
            val bytes = file.readBytes()
            if (kind == "start") bytes.fill(7, 0, 100) else Random(1).nextBytes(bytes, 8_192, bytes.size)
            file.writeBytes(bytes)

            val after = open()
            val again = MoneyRepository(after)
            // Leaving the app is what saves a copy, and here it is also the first to read the records.
            backup(again).update().join()
            assertTrue(kind, choices.damaged.value)
            again.add(listOf(coffee(5)))
            backup(again).update().join()
            assertEquals(kind, 300, BackupCodec.decode(places.files.getValue("drive")).entries.size)
            after.close()
        }
    }

    @Test fun staysFastAfterTwentyYears() = runBlocking {
        context.deleteDatabase("years.db")
        val db = AppDatabase.open(context, "years.db")
        val repo = MoneyRepository(db)
        // Ten entries a day.
        repo.add((0L until 73_000).map { coffee(1_000 + it, daysAgo = it / 10) })
        val month = YearMonth.from(TODAY)
        fun millis(block: suspend () -> Unit): Long {
            val start = System.nanoTime()
            runBlocking { block() }
            return (System.nanoTime() - start) / 1_000_000
        }
        // Far above what they take here, so this fails only when something goes through everything again and again.
        val slow = mapOf<String, suspend () -> Unit>(
            "add" to { repo.add(listOf(coffee(1))) },
            "month" to { repo.month(month).first() },
            "money" to { repo.money().first() },
            "history" to { repo.history() },
            "plan" to { repo.planState(TODAY).first() },
            "backup" to { BackupCodec.decode(BackupCodec.encode(repo.snapshot())) },
        ).mapValues { millis(it.value) }.filterValues { it > 5_000 }
        assertEquals(emptyMap<String, Long>(), slow)
        // A copy that is longer than this can't be restored.
        assertTrue(BackupCodec.encode(repo.snapshot()).length < 50_000_000)
        db.close()
    }
}
