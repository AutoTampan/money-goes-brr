package app.moneygoesbrr.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.moneygoesbrr.model.Direction.IN
import app.moneygoesbrr.model.Direction.OUT
import app.moneygoesbrr.model.Draft
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MoneyRepositoryTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var db: AppDatabase
    private lateinit var repo: MoneyRepository
    private var clock = 1L
    private val december = YearMonth.of(2026, 12)

    @Before fun open() {
        db = AppDatabase.inMemory(context)
        repo = MoneyRepository(db) { clock++ }
    }

    @After fun close() = db.close()

    private suspend fun id(name: String, direction: app.moneygoesbrr.model.Direction = OUT) =
        repo.categories().first().first { it.name == name && it.direction == direction }.id

    private suspend fun draft(amount: Long, category: String = "Food & drink", day: Int = 25, what: String = "x") =
        Draft(amount, OUT, what, id(category), LocalDate.of(2026, 12, day))

    @Test fun firstRunHasNineCategories() = runBlocking {
        assertEquals(
            listOf(
                OUT to "Food & drink", OUT to "Transport", OUT to "Bills", OUT to "Shopping",
                OUT to "Health", OUT to "Fun", OUT to "Other", IN to "Salary", IN to "Other",
            ),
            repo.categories().first().map { it.direction to it.name },
        )
    }

    @Test fun monthAddsUp() = runBlocking {
        repo.add(listOf(
            draft(5_000, "Transport"), draft(15_000),
            Draft(6_000_000, IN, "pay", id("Salary", IN), LocalDate.of(2026, 12, 1)),
        ))
        val month = repo.month(december).first()
        assertEquals(20_000, month.spent)
        assertEquals(6_000_000, month.received)
        assertEquals(listOf("Food & drink" to 15_000L, "Transport" to 5_000L),
            month.spending.map { it.category.name to it.total })
    }

    @Test fun entryCountsInItsOwnMonth() = runBlocking {
        repo.add(listOf(draft(15_000, day = 31)))
        assertEquals(15_000, repo.month(december).first().spent)
        assertEquals(0, repo.month(YearMonth.of(2027, 1)).first().spent)
        assertEquals(emptyList<Any>(), repo.entries(YearMonth.of(2027, 1), null).first())
    }

    @Test fun entriesAreNewestFirstAndCanBeFiltered() = runBlocking {
        repo.add(listOf(draft(1, day = 2, what = "a"), draft(2, day = 3, what = "b")))
        repo.add(listOf(draft(3, day = 2, what = "c"), draft(4, "Fun", 2, "d")))
        assertEquals(listOf("b", "d", "c", "a"),
            repo.entries(december, null).first().map { it.description })
        assertEquals(listOf("d"),
            repo.entries(december, id("Fun")).first().map { it.description })
    }

    @Test fun updateDeleteAndRestore() = runBlocking {
        val id = repo.add(listOf(draft(15_000))).single()
        val entry = repo.entry(id)!!
        repo.update(entry.copy(amount = 20_000))
        assertEquals(20_000, repo.month(december).first().spent)
        repo.delete(listOf(id))
        assertNull(repo.entry(id))
        repo.restore(entry)
        assertEquals(entry, repo.entry(id))
    }

    @Test fun historyHasTheLatestCategory() = runBlocking {
        repo.add(listOf(draft(1, "Fun", what = "Zorp")))
        repo.add(listOf(draft(1, "Bills", what = "zorp")))
        assertEquals(mapOf("zorp" to id("Bills")), repo.history())
    }

    @Test fun deletingCategoryMovesEntriesToOther() = runBlocking {
        val entry = repo.add(listOf(draft(15_000, "Fun"))).single()
        repo.deleteCategory(id("Fun"))
        assertEquals(id("Other"), repo.entry(entry)!!.categoryId)
        assertEquals(15_000, repo.month(december).first().spent)
        assertEquals(8, repo.categories().first().size)
    }

    @Test fun otherCannotBeDeleted() = runBlocking {
        val other = id("Other")
        assertThrows(IllegalArgumentException::class.java) { runBlocking { repo.deleteCategory(other) } }
        assertEquals(9, repo.categories().first().size)
    }

    @Test fun badNamesRefused() = runBlocking {
        val fun_ = id("Fun")
        listOf("bills", "  ", " BILLS ").forEach { name ->
            assertThrows(name, IllegalArgumentException::class.java) { runBlocking { repo.addCategory(name, OUT) } }
            assertThrows(name, IllegalArgumentException::class.java) { runBlocking { repo.renameCategory(fun_, name) } }
        }
        repo.addCategory("Bills", IN)
        repo.renameCategory(fun_, "FUN")
    }

    @Test fun newCategoriesComeBeforeOther() = runBlocking {
        repo.addCategory("  Pets ", OUT)
        assertEquals(listOf("Fun", "Pets", "Other", "Salary"),
            repo.categories().first().map { it.name }.subList(5, 9))
    }

    @Test fun renameKeepsEntries() = runBlocking {
        repo.add(listOf(draft(15_000)))
        repo.renameCategory(id("Food & drink"), "Makan")
        assertEquals("Makan", repo.month(december).first().spending.single().category.name)
    }

    @Test fun recordsSurviveReopen() = runBlocking {
        context.deleteDatabase("test.db")
        val first = AppDatabase.open(context, "test.db")
        MoneyRepository(first).add(listOf(draft(15_000)))
        first.close()
        val second = AppDatabase.open(context, "test.db")
        assertEquals(15_000, MoneyRepository(second).month(december).first().spent)
        assertEquals(9, MoneyRepository(second).categories().first().size)
        second.close()
    }

    @Test fun snapshotGoesRoundTrip() = runBlocking {
        repo.addCategory("Pets", OUT)
        repo.add(listOf(draft(15_000, "Pets")))
        val saved = repo.snapshot()
        repo.add(listOf(draft(1)))
        repo.deleteCategory(id("Pets"))
        repo.replaceAll(saved)
        val restored = repo.snapshot()
        assertEquals(saved.categories, restored.categories)
        assertEquals(saved.entries.map { it.copy(id = 0) }, restored.entries.map { it.copy(id = 0) })
    }

    @Test fun restoredEntriesNeverReuseAnId() = runBlocking {
        val backup = repo.apply { add(listOf(draft(15_000))) }.snapshot()
        val typed = repo.add(listOf(draft(1))) + backup.entries.map { it.id }
        repo.replaceAll(backup)
        repo.delete(typed) // What Undo on the month screen would do.
        assertEquals(1, repo.snapshot().entries.size)
    }
}
