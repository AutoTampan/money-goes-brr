package app.moneygoesbrr.ui.form

import android.database.sqlite.SQLiteException
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.moneygoesbrr.AppGraph
import app.moneygoesbrr.model.Category
import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.model.Draft
import app.moneygoesbrr.model.Entry
import app.moneygoesbrr.text.readRupiahField
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** What the form holds. It survives Android closing the app in the background. */
data class Fields(
    val direction: Direction, val amount: String, val description: String, val categoryId: Long, val date: LocalDate,
    val repeats: Boolean = false,
)

class FormViewModel(
    private val graph: AppGraph,
    private val saved: SavedStateHandle,
    entryId: Long,
) : ViewModel() {
    val today: LocalDate get() = graph.today()
    val editing = entryId != 0L
    private var original: Entry? = null
    private var working = false

    var categories by mutableStateOf(emptyList<Category>())
        private set

    /** Null until loaded. */
    var fields by mutableStateOf<Fields?>(null)
        private set

    /** The entry was deleted somewhere else, so there is nothing to edit. */
    var missing by mutableStateOf(false)
        private set

    val amount: Long? get() = fields?.let { readRupiahField(it.amount) }

    init {
        viewModelScope.launch(graph.saving) {
            categories = graph.repo.categories().first()
            original = if (editing) graph.repo.entry(entryId) else null
            val entry = original
            missing = editing && entry == null
            fields = restored() ?: when {
                entry != null ->
                    Fields(entry.direction, "${entry.amount}", entry.description, entry.categoryId, entry.date)
                else -> Fields(Direction.OUT, "", "", other(Direction.OUT), today)
            }
        }
    }

    fun change(new: Fields) {
        val old = fields ?: return
        // Money in and money out have different categories.
        val fixed = if (new.direction == old.direction) new else new.copy(categoryId = other(new.direction))
        fields = fixed
        saved[KEY] = arrayListOf(
            fixed.direction.name, fixed.amount, fixed.description, "${fixed.categoryId}", "${fixed.date}", "${fixed.repeats}",
        )
    }

    fun save(done: () -> Unit) {
        val fields = fields ?: return
        val amount = amount ?: return
        work { save(fields, amount, done) }
    }

    private suspend fun save(fields: Fields, amount: Long, done: () -> Unit) {
        val description = fields.description.trim().ifEmpty { categories.first { it.id == fields.categoryId }.name }
        when (val entry = original) {
            null -> {
                val draft = Draft(amount, fields.direction, description, fields.categoryId, fields.date)
                if (fields.repeats) graph.repo.addRepeating(draft, today) else graph.repo.add(listOf(draft))
            }
            else -> graph.repo.update(entry.copy(
                amount = amount, direction = fields.direction, description = description,
                categoryId = fields.categoryId, date = fields.date,
            ))
        }
        done()
    }

    fun delete(done: (Entry) -> Unit) {
        val entry = original ?: return
        work {
            graph.repo.delete(listOf(entry.id))
            done(entry)
        }
    }

    /** Called from the Undo message, after this page is gone. */
    fun undoDelete(entry: Entry): suspend () -> Unit {
        val repo = graph.repo
        return { repo.restore(entry) }
    }

    private fun other(direction: Direction) = categories.first { it.isOther && it.direction == direction }.id

    private fun restored(): Fields? {
        val kept = saved.get<ArrayList<String>>(KEY) ?: return null
        val (direction, amount, description, category, date) = kept
        val id = category.toLong().takeIf { id -> categories.any { it.id == id } }
        val way = Direction.valueOf(direction)
        return Fields(way, amount, description, id ?: other(way), LocalDate.parse(date), kept.getOrNull(5).toBoolean())
    }

    /** Runs once. The page closes afterwards, and a second tap while it does must do nothing. */
    private fun work(block: suspend () -> Unit) {
        if (working) return
        working = true
        viewModelScope.launch(graph.saving) {
            try { block() } catch (e: SQLiteException) { working = false; throw e }
        }
    }

    private companion object { const val KEY = "fields" }
}
