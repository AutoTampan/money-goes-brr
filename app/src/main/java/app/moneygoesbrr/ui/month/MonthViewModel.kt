package app.moneygoesbrr.ui.month

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.moneygoesbrr.AppGraph
import app.moneygoesbrr.ai.AiProblem
import app.moneygoesbrr.model.Category
import app.moneygoesbrr.model.Entry
import app.moneygoesbrr.model.MonthSummary
import app.moneygoesbrr.record.RecordResult
import app.moneygoesbrr.text.readAmount
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted.Companion.WhileSubscribed
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What the last Add did. It stays on screen until the next one. */
data class Recorded(val entries: List<Pair<Entry, Category>>)

/** The month travels with its totals, so the two never show out of step. */
data class MonthTotals(val month: YearMonth, val summary: MonthSummary)

@OptIn(ExperimentalCoroutinesApi::class)
class MonthViewModel(private val graph: AppGraph, private val saved: SavedStateHandle) : ViewModel() {
    val today: LocalDate get() = graph.today()

    private val monthText = saved.getStateFlow(MONTH, YearMonth.from(today).toString())
    val month: StateFlow<YearMonth> = monthText.map(YearMonth::parse)
        .stateIn(viewModelScope, WhileSubscribed(5_000), YearMonth.parse(monthText.value))
    val totals: StateFlow<MonthTotals?> = month
        .flatMapLatest { month -> graph.repo.month(month).map { MonthTotals(month, it) } }
        .stateIn(viewModelScope, WhileSubscribed(5_000), null)

    private val savedIds = saved.getStateFlow(IDS, longArrayOf())
    val recorded: StateFlow<Recorded> = savedIds
        .flatMapLatest { graph.repo.entriesById(it.toList()) }
        .combine(graph.repo.categories()) { entries, categories ->
            Recorded(entries.mapNotNull { entry ->
                categories.find { it.id == entry.categoryId }?.let { entry to it }
            })
        }
        .stateIn(viewModelScope, WhileSubscribed(5_000), Recorded(emptyList()))

    var text by mutableStateOf(saved.get<String>(TEXT).orEmpty())
        private set
    var asks by mutableStateOf(emptyList<String>())
        private set
    var unused by mutableStateOf(emptyList<Long>())
        private set
    var problem by mutableStateOf<AiProblem?>(null)
        private set
    var busy by mutableStateOf(false)
        private set

    fun type(value: String) {
        text = value
        saved[TEXT] = value
    }

    fun moveMonth(by: Long) {
        val moved = month.value.plusMonths(by)
        if (moved <= YearMonth.from(today)) saved[MONTH] = moved.toString()
    }

    fun add() {
        if (text.isBlank()) return
        work {
            when (val result = graph.recorder.record(text)) {
                is RecordResult.Done -> {
                    type("")
                    asks = result.asks.distinct()
                    unused = result.unused
                    saved[IDS] = result.savedIds.toLongArray()
                    saved[MONTH] = YearMonth.from(today).toString()
                }
                is RecordResult.AiFailed -> problem = result.problem
            }
        }
    }

    fun answer(ask: String, typed: String) {
        val amount = readAmount(typed) ?: return
        work {
            when (val result = graph.recorder.answer(ask, amount)) {
                is RecordResult.Done -> {
                    asks = asks - ask
                    saved[IDS] = savedIds.value + result.savedIds
                }
                is RecordResult.AiFailed -> problem = result.problem
            }
        }
    }

    fun undo() = work {
        graph.repo.delete(savedIds.value.toList())
        saved[IDS] = longArrayOf()
        asks = emptyList()
        unused = emptyList()
    }

    /** One thing at a time, so a second tap can't save twice. */
    private fun work(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        problem = null
        viewModelScope.launch {
            try { block() } finally { busy = false }
        }
    }

    private companion object {
        const val MONTH = "month"
        const val IDS = "ids"
        const val TEXT = "text"
    }
}
