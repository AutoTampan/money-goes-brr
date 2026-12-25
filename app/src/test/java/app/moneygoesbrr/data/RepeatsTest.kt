package app.moneygoesbrr.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.moneygoesbrr.model.Direction.IN
import app.moneygoesbrr.model.Direction.OUT
import app.moneygoesbrr.model.Draft
import app.moneygoesbrr.model.RepeatDraft
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RepeatsTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: MoneyRepository
    private var clock = 1L

    @Before fun open() {
        db = AppDatabase.inMemory(ApplicationProvider.getApplicationContext<Context>())
        repo = MoneyRepository(db) { clock++ }
    }

    @After fun close() = db.close()

    private fun day(text: String): LocalDate = LocalDate.parse(text)
    private suspend fun category(name: String) = repo.categories().first().first { it.name == name }.id
    private suspend fun salary(day: Int, amount: Long = 5_000_000) = RepeatDraft(amount, IN, "gaji", category("Salary"), day)
    private suspend fun next() = repo.repeats().first().single().next
    private suspend fun recorded(today: String) = repo.recordDue(day(today)).map { "${it.date}" }

    @Test fun recordsOnItsDayAndOnlyOnce() = runBlocking {
        repo.saveRepeat(0, salary(28), day("2026-12-25"))
        assertEquals(emptyList<String>(), recorded("2026-12-27"))
        assertEquals(listOf("2026-12-28"), recorded("2026-12-28"))
        assertEquals(emptyList<String>(), recorded("2026-12-28"))
        assertEquals(5_000_000L, repo.money().first())
        assertEquals(day("2027-01-28"), next())
    }

    @Test fun savingOnItsDayWaitsForTheNextMonth() = runBlocking {
        repo.saveRepeat(0, salary(25), day("2026-12-25"))
        assertEquals(day("2027-01-25"), next())
    }

    @Test fun missedMonthsAreAllRecorded() = runBlocking {
        repo.saveRepeat(0, salary(31), day("2026-12-25"))
        assertEquals(listOf("2026-12-31", "2027-01-31", "2027-02-28", "2027-03-31"), recorded("2027-04-02"))
        assertEquals(day("2027-04-30"), next())
    }

    @Test fun changingTheDayNeverRecordsAMonthTwice() = runBlocking {
        repo.saveRepeat(0, salary(25), day("2026-12-01"))
        val id = repo.repeats().first().single().id
        repo.recordDue(day("2026-12-25"))
        repo.saveRepeat(id, salary(28), day("2026-12-26"))
        assertEquals(day("2027-01-28"), next())
        // Not recorded yet this month, and the new day has passed.
        repo.saveRepeat(id, salary(5), day("2027-01-10"))
        assertEquals(day("2027-02-05"), next())
        // The day stays, so only the amount changes.
        repo.saveRepeat(id, salary(5, 6_000_000), day("2027-01-11"))
        assertEquals(day("2027-02-05") to 6_000_000L, repo.repeats().first().single().let { it.next to it.amount })
    }

    @Test fun anEntryCanRepeat() = runBlocking {
        val rent = Draft(900_000, OUT, "kos", category("Bills"), day("2026-12-01"))
        repo.addRepeating(rent, day("2026-12-25"))
        assertEquals(1, repo.snapshot().entries.size)
        assertEquals(day("2027-01-01"), next())
    }

    @Test fun aTypedTotalAlreadyHoldsWhatCameBefore() = runBlocking {
        repo.saveRepeat(0, salary(28), day("2026-12-25"))
        repo.setTotal(7_000_000, day("2026-12-30"))
        repo.recordDue(day("2026-12-30"))
        assertEquals(7_000_000L, repo.money().first())
    }

    @Test fun deletingACategoryKeepsTheRepeat() = runBlocking {
        repo.saveRepeat(0, salary(28), day("2026-12-25"))
        repo.deleteCategory(category("Salary"))
        val other = repo.categories().first().first { it.isOther && it.direction == IN }.id
        assertEquals(other, repo.recordDue(day("2026-12-28")).single().categoryId)
    }

    @Test fun backupsAndResetsIncludeRepeats() = runBlocking {
        repo.saveRepeat(0, salary(28), day("2026-12-25"))
        val saved = repo.snapshot()
        repo.deleteAll()
        assertEquals(emptyList<Any>(), repo.repeats().first())
        repo.replaceAll(saved)
        repo.replaceAll(saved)
        assertEquals("gaji" to day("2026-12-28"), repo.repeats().first().single().let { it.description to it.next })
    }

    @Test fun aDeletedRepeatStopsAndCanComeBack() = runBlocking {
        repo.saveRepeat(0, salary(28), day("2026-12-25"))
        val repeat = repo.repeats().first().single()
        repo.deleteRepeat(repeat.id)
        assertEquals(emptyList<String>(), recorded("2026-12-28"))
        repo.restoreRepeat(repeat)
        assertEquals(listOf("2026-12-28"), recorded("2026-12-28"))
    }
}
