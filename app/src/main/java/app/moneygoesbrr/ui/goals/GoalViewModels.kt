package app.moneygoesbrr.ui.goals

import android.database.sqlite.SQLiteException
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.moneygoesbrr.AppGraph
import app.moneygoesbrr.data.Closed
import app.moneygoesbrr.data.GoalException
import app.moneygoesbrr.model.Category
import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.model.GoalMove
import app.moneygoesbrr.model.GoalProgress
import app.moneygoesbrr.model.MoveDraft
import app.moneygoesbrr.text.readRupiahField
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.SharingStarted.Companion.WhileSubscribed
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** [progress] is null when the goal has ended. */
data class GoalPage(val progress: GoalProgress?, val moves: List<GoalMove>, val categories: List<Category>)

class GoalViewModel(private val graph: AppGraph, private val id: Long) : ViewModel() {
    val today: LocalDate get() = graph.today()
    private var working = false

    /** Null until loaded. */
    val page: StateFlow<GoalPage?> = combine(
        graph.repo.goals(), graph.repo.movesOf(id), graph.repo.categories(),
    ) { goals, moves, categories ->
        GoalPage(goals.find { it.goal.id == id }, moves, categories.filter { it.direction == Direction.OUT })
    }.stateIn(viewModelScope, WhileSubscribed(5_000), null)

    /** A negative [amount] takes money out. */
    fun move(amount: Long) = work { graph.repo.save(emptyList(), listOf(MoveDraft(id, amount, today))) }

    fun buy(price: Long, categoryId: Long, done: (Closed) -> Unit) = work { done(graph.repo.buyGoal(id, price, categoryId, today)) }

    private fun work(block: suspend () -> Unit) {
        if (working) return
        working = true
        viewModelScope.launch(graph.saving) {
            // The dialogs only allow what the goal holds, so this is a goal that just changed. The page shows it.
            try { block() } catch (_: GoalException) { } finally { working = false }
        }
    }
}

/** What the goal form holds. It survives Android closing the app in the background. */
data class GoalFields(val name: String = "", val target: String = "", val month: YearMonth? = null)

class GoalFormViewModel(private val graph: AppGraph, private val saved: SavedStateHandle, private val id: Long) : ViewModel() {
    val today: LocalDate get() = graph.today()
    val editing = id != 0L
    private var working = false

    /** Null until loaded. */
    var fields by mutableStateOf<GoalFields?>(null)
        private set

    /** What the goal holds, for the question before deleting it. */
    var held by mutableStateOf(0L)
        private set
    var problem by mutableStateOf<String?>(null)
        private set
    val target: Long? get() = fields?.let { readRupiahField(it.target) }

    init {
        viewModelScope.launch(graph.saving) {
            val progress = graph.repo.goals().first().find { it.goal.id == id }
            held = progress?.saved ?: 0
            fields = restored() ?: progress?.goal?.let { GoalFields(it.name, "${it.target}", it.month) } ?: GoalFields()
        }
    }

    fun change(new: GoalFields) {
        fields = new
        problem = null
        saved[KEY] = arrayListOf(new.name, new.target, new.month?.toString().orEmpty())
    }

    fun save(done: () -> Unit) {
        val fields = fields ?: return
        val target = target ?: return
        work(done) { graph.repo.saveGoal(id, fields.name, target, fields.month) }
    }

    fun delete(done: (Closed) -> Unit) {
        var closed: Closed? = null
        work({ closed?.let(done) }) { closed = graph.repo.closeGoal(id, today) }
    }

    private fun restored(): GoalFields? = saved.get<ArrayList<String>>(KEY)?.let { (name, target, month) ->
        GoalFields(name, target, month.ifEmpty { null }?.let(YearMonth::parse))
    }

    private fun work(done: () -> Unit, block: suspend () -> Unit) {
        if (working) return
        working = true
        viewModelScope.launch(graph.saving) {
            try {
                block()
                done() // The page closes, so a second tap must do nothing.
            } catch (e: IllegalArgumentException) {
                problem = e.message
                working = false
            } catch (e: GoalException) {
                problem = e.message
                working = false
            } catch (e: SQLiteException) {
                working = false
                throw e
            }
        }
    }

    private companion object { const val KEY = "goal" }
}
