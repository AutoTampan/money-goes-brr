package app.moneygoesbrr.data

import androidx.room.withTransaction
import app.moneygoesbrr.model.Category
import app.moneygoesbrr.model.CategoryTotal
import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.model.Draft
import app.moneygoesbrr.model.Entry
import app.moneygoesbrr.model.MonthSummary
import app.moneygoesbrr.model.Snapshot
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class MoneyRepository(
    private val db: AppDatabase,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val dao = db.money()

    fun categories(): Flow<List<Category>> = dao.categories().map { rows -> rows.map { it.toModel() } }

    fun month(month: YearMonth): Flow<MonthSummary> = combine(
        categories(), dao.totals(month.atDay(1), month.atEndOfMonth()),
    ) { categories, rows ->
        val byId = categories.associateBy { it.id }
        // The two queries can be a moment apart, so a total may name a category that just left.
        val totals = rows.mapNotNull { row -> byId[row.categoryId]?.let { CategoryTotal(it, row.total) } }
        val (spending, income) = totals.partition { it.category.direction == Direction.OUT }
        MonthSummary(spending.sumOf { it.total }, income.sumOf { it.total }, spending)
    }

    fun entries(month: YearMonth, categoryId: Long?): Flow<List<Entry>> =
        dao.entries(month.atDay(1), month.atEndOfMonth(), categoryId)
            .map { rows -> rows.map { it.toModel() } }

    fun entriesById(ids: List<Long>): Flow<List<Entry>> =
        dao.entriesById(ids).map { rows -> rows.map { it.toModel() } }

    suspend fun entry(id: Long): Entry? = dao.entry(id)?.toModel()

    /** The category each description last had, by lower-case description. */
    suspend fun history(): Map<String, Long> =
        dao.usedCategories().associate { it.description.lowercase() to it.categoryId }

    suspend fun add(drafts: List<Draft>): List<Long> = db.withTransaction {
        val now = clock()
        dao.insertEntries(drafts.map {
            EntryRow(0, it.amount, it.direction, it.description, it.categoryId, it.date, now)
                .withExistingCategory()
        })
    }

    suspend fun update(entry: Entry) = db.withTransaction {
        dao.updateEntry(entry.toRow().withExistingCategory())
    }

    suspend fun delete(ids: List<Long>) = dao.deleteEntries(ids)

    /** Puts back an entry that was deleted, with the same id. */
    suspend fun restore(entry: Entry) {
        db.withTransaction { dao.insertEntries(listOf(entry.toRow().withExistingCategory())) }
    }

    suspend fun addCategory(name: String, direction: Direction) = db.withTransaction {
        val clean = checkName(name, direction, exceptId = null)
        dao.insertCategories(listOf(CategoryRow(0, clean, direction, false, null)))
    }

    suspend fun renameCategory(id: Long, name: String) = db.withTransaction {
        val category = category(id)
        dao.updateCategory(category.copy(name = checkName(name, category.direction, exceptId = id)))
    }

    /** Deletes the category and moves its entries to Other. */
    suspend fun deleteCategory(id: Long) = db.withTransaction {
        val category = category(id)
        require(!category.isOther) { "Other can't be deleted" }
        dao.moveEntries(from = id, to = other(category.direction).id)
        dao.deleteCategory(id)
    }

    suspend fun snapshot(): Snapshot = db.withTransaction {
        Snapshot(dao.categoriesNow().map { it.toModel() }, dao.allEntries().map { it.toModel() })
    }

    /**
     * Replaces every record. Entries get new ids, so an Undo that still points at an old id
     * can't touch a restored entry.
     */
    suspend fun replaceAll(snapshot: Snapshot) = db.withTransaction {
        dao.deleteAllEntries()
        dao.deleteAllCategories()
        dao.insertCategories(snapshot.categories.map {
            CategoryRow(it.id, it.name, it.direction, it.isOther, it.builtInKey)
        })
        dao.insertEntries(snapshot.entries.map { it.copy(id = 0).toRow() })
        Unit
    }

    private suspend fun category(id: Long): CategoryRow =
        requireNotNull(dao.categoriesNow().find { it.id == id }) { "This category no longer exists" }

    private suspend fun other(direction: Direction): CategoryRow =
        dao.categoriesNow().first { it.isOther && it.direction == direction }

    private suspend fun checkName(name: String, direction: Direction, exceptId: Long?): String {
        val clean = name.trim()
        require(clean.isNotEmpty()) { "Type a name" }
        val taken = dao.categoriesNow().any {
            it.id != exceptId && it.direction == direction && it.name.equals(clean, ignoreCase = true)
        }
        require(!taken) { "You already have $clean" }
        return clean
    }

    /** A category can be deleted while an entry waits for the AI or for Undo. */
    private suspend fun EntryRow.withExistingCategory(): EntryRow {
        val exists = dao.categoriesNow().any { it.id == categoryId && it.direction == direction }
        return if (exists) this else copy(categoryId = other(direction).id)
    }
}

private fun CategoryRow.toModel() = Category(id, name, direction, isOther, builtInKey)
private fun EntryRow.toModel() = Entry(id, amount, direction, description, categoryId, date, createdAt)
private fun Entry.toRow() = EntryRow(id, amount, direction, description, categoryId, date, createdAt)
