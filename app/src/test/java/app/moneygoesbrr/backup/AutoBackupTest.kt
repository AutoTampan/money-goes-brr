package app.moneygoesbrr.backup

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.moneygoesbrr.TODAY
import app.moneygoesbrr.data.AppDatabase
import app.moneygoesbrr.data.MoneyRepository
import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.model.Draft
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Pretend files. Places that start with "phone" are on the phone. */
class FakePlaces : BackupPlaces {
    val files = mutableMapOf<String, String>()
    val kept = mutableSetOf<String>()
    var writes = 0
    var works = true

    /** Writing stops halfway, after the old copy is already gone. */
    var breaks = false

    override fun keep(place: String) { kept += place }
    override fun letGo(place: String) { kept -= place }
    override fun write(place: String, text: String) {
        if (!works || place !in kept) throw IOException()
        if (breaks) {
            files[place] = text.take(text.length / 2)
            throw IOException()
        }
        writes++
        files[place] = text
    }
    override fun onThisPhone(place: String) = place.startsWith("phone")
}

@RunWith(AndroidJUnit4::class)
class AutoBackupTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val prefs = context.getSharedPreferences("auto-backup", Context.MODE_PRIVATE)
    private val repo = MoneyRepository(AppDatabase.inMemory(context))
    private val places = FakePlaces()
    private var time = 1_000L
    private fun start() = AutoBackup(prefs, places, repo::snapshot, CoroutineScope(Dispatchers.Default)) { time }
    private val backup = start()

    private suspend fun spend(amount: Long) {
        val food = repo.snapshot().categories.first { it.builtInKey == "food" }
        repo.add(listOf(Draft(amount, Direction.OUT, "coffee", food.id, TODAY)))
    }
    private fun entriesIn(place: String) = BackupCodec.decode(places.files.getValue(place)).entries.size

    @Test fun doesNothingUntilItIsTurnedOn() = runBlocking {
        spend(15_000)
        backup.update().join()
        assertEquals(0, places.writes)
        assertFalse(backup.state.value.on)
    }

    @Test fun savesAtOnceAndThenOnlyAfterAChange() = runBlocking {
        spend(15_000)
        assertTrue(backup.turnOn("drive"))
        assertEquals(1, entriesIn("drive"))
        backup.update().join()
        assertEquals(1, places.writes)
        spend(5_000)
        time = 2_000
        backup.update().join()
        assertEquals(2, entriesIn("drive"))
        assertEquals(AutoBackupState(savedAt = 2_000), backup.state.value)
    }

    @Test fun staysOnAfterTheAppStartsAgain() = runBlocking {
        backup.turnOn("phone")
        val again = start()
        assertTrue(again.state.value.on && again.state.value.onThisPhone)
        spend(5_000)
        again.update().join()
        assertEquals(1, entriesIn("phone"))
    }

    @Test fun aPlaceThatFailsIsNotUsed() = runBlocking {
        backup.turnOn("drive")
        places.works = false
        assertFalse(backup.turnOn("other"))
        assertEquals(setOf("drive"), places.kept)
        places.works = true
        spend(5_000)
        backup.update().join()
        assertEquals(1, entriesIn("drive"))
        assertTrue(backup.turnOn("other"))
        assertEquals(setOf("other"), places.kept)
    }

    @Test fun triesAgainAndWarnsAfterThreeDays() = runBlocking {
        backup.turnOn("drive")
        spend(5_000)
        places.works = false
        backup.update().join()
        assertTrue(backup.state.value.failing)
        assertFalse(backup.state.value.stopped)
        time += 3 * 24 * 60 * 60 * 1000L
        backup.update().join()
        assertTrue(backup.state.value.stopped)
        places.works = true
        backup.update().join()
        assertEquals(1, entriesIn("drive"))
        assertFalse(backup.state.value.failing || backup.state.value.stopped)
    }

    @Test fun turningItOffKeepsTheFile() = runBlocking {
        spend(5_000)
        backup.turnOn("drive")
        backup.turnOff()
        repo.deleteAll()
        backup.update().join()
        assertEquals(1, entriesIn("drive"))
        assertEquals(AutoBackupState(), backup.state.value)
        assertEquals(emptySet<String>(), places.kept)
    }

    @Test fun aHalfWrittenCopyIsReplacedEvenWhenTheChangeWasUndone() = runBlocking {
        spend(15_000)
        backup.turnOn("drive")
        spend(5_000)
        places.breaks = true
        backup.update().join()
        // Now the records are the same as in the last good copy, but that copy is gone.
        repo.delete(listOf(repo.snapshot().entries.last().id))
        places.breaks = false
        start().update().join()
        assertEquals(1, entriesIn("drive"))
    }

    @Test fun choosingTheSamePlaceAgainSaysWhenItBreaks() = runBlocking {
        spend(15_000)
        backup.turnOn("drive")
        places.breaks = true
        assertFalse(backup.turnOn("drive"))
        assertTrue(backup.state.value.failing)
        places.breaks = false
        backup.update().join()
        assertEquals(1, entriesIn("drive"))
        assertFalse(backup.state.value.failing)
    }
}
