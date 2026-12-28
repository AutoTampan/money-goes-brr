package app.moneygoesbrr.ui.repeats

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
import app.moneygoesbrr.model.Repeat
import app.moneygoesbrr.model.RepeatDraft
import app.moneygoesbrr.model.nextTime
import app.moneygoesbrr.text.readRupiahField
import java.time.LocalDate
import kotlinx.coroutines.flow.SharingStarted.Companion.WhileSubscribed
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class RepeatsViewModel(private val graph: AppGraph) : ViewModel() {
    val today: LocalDate get() = graph.today()

    /** Null until loaded. */
    val repeats = combine(graph.repo.repeats(), graph.repo.categories()) { repeats, categories ->
        repeats.mapNotNull { repeat -> categories.find { it.id == repeat.categoryId }?.let { repeat to it } }
    }.stateIn(viewModelScope, WhileSubscribed(5_000), null)
}

/** What the form holds. It survives Android closing the app in the background. */
data class RepeatFields(
    val direction: Direction, val amount: String, val description: String, val categoryId: Long, val day: Int,
)

class RepeatFormViewModel(private val graph: AppGraph, private val saved: SavedStateHandle, private val id: Long) : ViewModel() {
    val today: LocalDate get() = graph.today()
    val editing = id != 0L
    private var original: Repeat? = null
    private var working = false

    var categories by mutableStateOf(emptyList<Category>())
        private set

    /** Null until loaded. */
    var fields by mutableStateOf<RepeatFields?>(null)
        private set
    val amount: Long? get() = fields?.let { readRupiahField(it.amount) }

    /** The day it is recorded next, if it is saved like this. */
    val next: LocalDate? get() = fields?.let { nextTime(it.day, today, original) }

    init {
        viewModelScope.launch(graph.saving) {
            categories = graph.repo.categories().first()
            val repeat = graph.repo.repeat(id)
            original = repeat
            fields = restored() ?: when (repeat) {
                null -> RepeatFields(Direction.IN, "", "", usual(Direction.IN), today.dayOfMonth)
                else -> RepeatFields(repeat.direction, "${repeat.amount}", repeat.description, repeat.categoryId, repeat.day)
            }
        }
    }

    fun change(new: RepeatFields) {
        val old = fields ?: return
        // Money in and money out have different categories.
        val fixed = if (new.direction == old.direction) new else new.copy(categoryId = usual(new.direction))
        fields = fixed
        saved[KEY] = arrayListOf(
            fixed.direction.name, fixed.amount, fixed.description, "${fixed.categoryId}", "${fixed.day}",
        )
    }

    fun save(done: () -> Unit) {
        val fields = fields ?: return
        val amount = amount ?: return
        val description = fields.description.trim().ifEmpty { categories.first { it.id == fields.categoryId }.name }
        work {
            graph.repo.saveRepeat(id, RepeatDraft(amount, fields.direction, description, fields.categoryId, fields.day), today)
            done()
        }
    }

    fun delete(done: (Repeat) -> Unit) = work {
        // It may have recorded something since this page opened, so Undo needs it as it is now.
        val repeat = graph.repo.repeat(id)
        graph.repo.deleteRepeat(id)
        repeat?.let(done)
    }

    /** Called from the Undo message, after this page is gone. */
    fun undoDelete(repeat: Repeat): suspend () -> Unit {
        val repo = graph.repo
        return { repo.restoreRepeat(repeat) }
    }

    /** Most repeating money is salary or bills. */
    private fun usual(direction: Direction): Long {
        val key = if (direction == Direction.IN) "salary" else "bills"
        return (categories.find { it.builtInKey == key } ?: categories.first { it.isOther && it.direction == direction }).id
    }

    private fun restored(): RepeatFields? {
        val (direction, amount, description, category, day) = saved.get<ArrayList<String>>(KEY) ?: return null
        val way = Direction.valueOf(direction)
        val id = category.toLong().takeIf { id -> categories.any { it.id == id } }
        return RepeatFields(way, amount, description, id ?: usual(way), day.toInt())
    }

    /** Runs once. The page closes afterwards, and a second tap while it does must do nothing. */
    private fun work(block: suspend () -> Unit) {
        if (working) return
        working = true
        viewModelScope.launch(graph.saving) {
            try { block() } catch (e: SQLiteException) { working = false; throw e }
        }
    }

    private companion object { const val KEY = "repeat" }
}
