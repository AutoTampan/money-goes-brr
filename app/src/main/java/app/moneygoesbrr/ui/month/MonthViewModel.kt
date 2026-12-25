package app.moneygoesbrr.ui.month

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.moneygoesbrr.AppGraph
import app.moneygoesbrr.ai.AiProblem
import app.moneygoesbrr.model.Ask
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
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** What the last Add did. It stays on screen until the next one. */
data class Recorded(val entries: List<Pair<Entry, Category>>)

/** A question on screen. [latest] ones came from the last Add, so Undo removes them too. */
@Serializable
data class OpenAsk(val id: Int, val ask: Ask, val latest: Boolean)

/** The month travels with its totals, so the two never show out of step. */
data class MonthTotals(val month: YearMonth, val summary: MonthSummary)

@OptIn(ExperimentalCoroutinesApi::class)
class MonthViewModel(private val graph: AppGraph, private val saved: SavedStateHandle) : ViewModel() {
    var today: LocalDate by mutableStateOf(graph.today())
        private set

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

    /** Questions stay until they are answered or closed. */
    var asks by mutableStateOf(
        saved.get<String>(ASKS)?.let { Json.decodeFromString<List<OpenAsk>>(it) }.orEmpty(),
    )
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

    private fun keepAsks(value: List<OpenAsk>) {
        asks = value
        saved[ASKS] = Json.encodeToString(value)
    }

    /** The app can stay open past midnight, and past the end of a month. */
    fun refreshToday() {
        val before = YearMonth.from(today)
        today = graph.today()
        if (monthText.value == "$before") saved[MONTH] = YearMonth.from(today).toString()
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
                    val next = (asks.maxOfOrNull { it.id } ?: 0) + 1
                    keepAsks(asks.map { it.copy(latest = false) } +
                        result.asks.mapIndexed { index, ask -> OpenAsk(next + index, ask, latest = true) })
                    unused = result.unused
                    saved[IDS] = result.savedIds.toLongArray()
                    refreshToday()
                    saved[MONTH] = YearMonth.from(today).toString()
                }
                is RecordResult.AiFailed -> problem = result.problem
            }
        }
    }

    fun answer(open: OpenAsk, typed: String) {
        val amount = readAmount(typed) ?: return
        work {
            when (val result = graph.recorder.answer(open.ask, amount)) {
                is RecordResult.Done -> {
                    skip(open)
                    saved[IDS] = savedIds.value + result.savedIds
                }
                is RecordResult.AiFailed -> problem = result.problem
            }
        }
    }

    fun skip(open: OpenAsk) = keepAsks(asks.filter { it.id != open.id })

    fun undo() = work {
        graph.repo.delete(savedIds.value.toList())
        saved[IDS] = longArrayOf()
        keepAsks(asks.filterNot { it.latest })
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
        const val ASKS = "asks"
    }
}
