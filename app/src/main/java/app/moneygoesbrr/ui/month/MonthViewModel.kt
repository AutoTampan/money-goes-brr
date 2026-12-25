package app.moneygoesbrr.ui.month

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.moneygoesbrr.AppGraph
import app.moneygoesbrr.advice.Alert
import app.moneygoesbrr.advice.AlertKind
import app.moneygoesbrr.advice.alertFor
import app.moneygoesbrr.advice.moneyFacts
import app.moneygoesbrr.ai.AiException
import app.moneygoesbrr.ai.AiProblem
import app.moneygoesbrr.model.Ask
import app.moneygoesbrr.model.Category
import app.moneygoesbrr.model.Direction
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
import kotlinx.coroutines.flow.first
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
data class MonthTotals(
    val month: YearMonth,
    val summary: MonthSummary,
    val latest: List<Pair<Entry, Category>>,
    val spendingCount: Int,
    /** Null for an earlier month, or before the person sets a total. */
    val money: Long?,
    val isCurrent: Boolean,
)

/** What the AI answered. Nothing was saved for it. */
data class Advice(val question: String, val answer: String)

@OptIn(ExperimentalCoroutinesApi::class)
class MonthViewModel(private val graph: AppGraph, private val saved: SavedStateHandle) : ViewModel() {
    var today: LocalDate by mutableStateOf(graph.today())
        private set

    private val monthText = saved.getStateFlow(MONTH, YearMonth.from(today).toString())
    val month: StateFlow<YearMonth> = monthText.map(YearMonth::parse)
        .stateIn(viewModelScope, WhileSubscribed(5_000), YearMonth.parse(monthText.value))
    val totals: StateFlow<MonthTotals?> = month
        .flatMapLatest { month ->
            combine(
                graph.repo.month(month), graph.repo.entries(month, null), graph.repo.categories(), graph.repo.money(),
            ) { summary, entries, categories, money ->
                val current = month == YearMonth.from(graph.today())
                MonthTotals(
                    month, summary,
                    entries.take(LATEST).mapNotNull { entry ->
                        categories.find { it.id == entry.categoryId }?.let { entry to it }
                    },
                    entries.count { it.direction == Direction.OUT }, money.takeIf { current }, current,
                )
            }
        }
        .stateIn(viewModelScope, WhileSubscribed(5_000), null)

    val updater = graph.updater
    val hidden = graph.choices.hidden
    val alert: StateFlow<Alert?> = month
        .flatMapLatest { month -> combine(totals, graph.choices.closedAlerts(month)) { totals, closed ->
            totals?.takeIf { it.isCurrent && it.month == month }
                ?.let { alertFor(it.summary, it.money, it.spendingCount, closed) }
        } }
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
    var advice by mutableStateOf<Advice?>(null)
        private set

    /** A line that may be spending or a question. The person decides. */
    var unsure by mutableStateOf<String?>(null)
        private set

    /** A question that waits until the person agrees to send their totals. */
    var needsConsent by mutableStateOf<String?>(null)
        private set
    var busy by mutableStateOf(false)
        private set

    fun type(value: String) {
        text = value
        saved[TEXT] = value
        if (value != unsure) unsure = null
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

    fun add() = add(spent = false)

    /** The answer to "did you spend this, or are you asking?" */
    fun itWasSpent() = add(spent = true)

    fun itWasAQuestion() { unsure?.let(::ask) }

    fun forgetUnsure() { unsure = null }

    private fun add(spent: Boolean) {
        val line = text
        if (line.isBlank()) return
        work {
            unsure = null
            when (val result = graph.recorder.record(line, spent)) {
                RecordResult.Question -> adviseOn(line)
                RecordResult.Unsure -> unsure = line
                is RecordResult.Done -> {
                    type("")
                    val next = (asks.maxOfOrNull { it.id } ?: 0) + 1
                    keepAsks(asks.map { it.copy(latest = false) } +
                        result.asks.mapIndexed { index, ask -> OpenAsk(next + index, ask, latest = true) })
                    unused = result.unused
                    advice = null
                    saved[IDS] = result.savedIds.toLongArray()
                    refreshToday()
                    saved[MONTH] = YearMonth.from(today).toString()
                }
                is RecordResult.AiFailed -> problem = result.problem
            }
        }
    }

    /** Asks for advice without reading the line first. */
    fun ask(question: String) = work { adviseOn(question) }

    fun agree() {
        val question = needsConsent ?: return
        graph.choices.adviceAllowed = true
        needsConsent = null
        ask(question)
    }

    fun refuse() { needsConsent = null }

    fun closeAdvice() { advice = null }

    private suspend fun adviseOn(question: String) {
        if (!graph.choices.adviceAllowed) {
            needsConsent = question
            return
        }
        unsure = null
        val today = graph.today()
        val facts = moneyFacts(
            question, today, graph.repo.month(YearMonth.from(today)).first(), graph.repo.money().first(),
            graph.repo.usualPerDay(today),
        )
        try {
            advice = Advice(question, graph.ai.advise(question, facts))
            if (text == question) type("")
            saved[MONTH] = YearMonth.from(today).toString()
            // Like the next Add, an answer takes the place of what was saved before.
            saved[IDS] = longArrayOf()
            unused = emptyList()
        } catch (e: AiException) {
            problem = e.problem
        }
    }

    fun setTotal(amount: Long) = work { graph.repo.setTotal(amount, graph.today()) }

    fun toggleHidden() = graph.choices.setHidden(!hidden.value)

    fun closeAlert(kind: AlertKind) = graph.choices.closeAlert(kind, YearMonth.from(today))

    fun answer(open: OpenAsk, typed: String) {
        val amount = readAmount(typed) ?: return
        work {
            when (val result = graph.recorder.answer(open.ask, amount)) {
                is RecordResult.Done -> {
                    skip(open)
                    saved[IDS] = savedIds.value + result.savedIds
                }
                is RecordResult.AiFailed -> problem = result.problem
                RecordResult.Question, RecordResult.Unsure -> error("An answer is never a question")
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
        const val LATEST = 3
        const val MONTH = "month"
        const val IDS = "ids"
        const val TEXT = "text"
        const val ASKS = "asks"
    }
}
