package app.moneygoesbrr.ui.month

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.moneygoesbrr.AppGraph
import app.moneygoesbrr.Consent
import app.moneygoesbrr.advice.Alert
import app.moneygoesbrr.advice.AlertKind
import app.moneygoesbrr.advice.Recap
import app.moneygoesbrr.advice.alertFor
import app.moneygoesbrr.ai.AiException
import app.moneygoesbrr.ai.AiProblem
import app.moneygoesbrr.data.NotEnoughException
import app.moneygoesbrr.data.Saved
import app.moneygoesbrr.model.Ask
import app.moneygoesbrr.model.Category
import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.model.Entry
import app.moneygoesbrr.model.Goal
import app.moneygoesbrr.model.GoalMove
import app.moneygoesbrr.model.GoalProgress
import app.moneygoesbrr.model.MonthSummary
import app.moneygoesbrr.record.Found
import app.moneygoesbrr.record.RecordResult
import app.moneygoesbrr.text.readAmount
import java.io.IOException
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted.Companion.WhileSubscribed
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** What the last Add did. It stays on screen until the next one. */
data class Recorded(
    val entries: List<Pair<Entry, Category>> = emptyList(), val moves: List<Pair<GoalMove, Goal>> = emptyList(),
) {
    val isEmpty get() = entries.isEmpty() && moves.isEmpty()
}

/** The pages of the bottom bar. Home and Saving share the typing box and everything it shows. */
enum class Tab { HOME, SAVING, ADVICE, PLAN, HISTORY }

/** Why a saving line or an Undo did nothing. */
sealed interface Notice {
    data object NoGoal : Notice
    data class NotEnough(val goal: String, val has: Long) : Notice
    data class CannotUndo(val goal: String) : Notice

    /** The AI saw no money in the picture. */
    data object NothingFound : Notice
    data object BadPicture : Notice
}

/** A question on screen. [latest] ones came from the last Add, so Undo removes them too. */
@Serializable
data class OpenAsk(val id: Int, val ask: Ask, val latest: Boolean) {
    /** False when only the goal is missing. */
    val needsAmount: Boolean get() = ask.saving?.amount == null
}

/** The month travels with its totals, so the two never show out of step. */
data class MonthTotals(
    val month: YearMonth,
    val summary: MonthSummary,
    val latest: List<Pair<Entry, Category>>,
    val spendingCount: Int,
    /** Null for an earlier month, or before money came in or the person set a total. */
    val money: Long?,
    val isCurrent: Boolean,
)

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
                    entries.count { it.direction == Direction.OUT && it.amount > it.fromGoal }, money.takeIf { current }, current,
                )
            }
        }
        .stateIn(viewModelScope, WhileSubscribed(5_000), null)

    val updater = graph.updater
    val hidden = graph.choices.hidden
    val choices = graph.choices
    val alert: StateFlow<Alert?> = month
        .flatMapLatest { month -> combine(totals, graph.choices.closedAlerts(month)) { totals, closed ->
            totals?.takeIf { it.isCurrent && it.month == month }
                ?.let { alertFor(it.summary, it.money, it.spendingCount, closed) }
        } }
        .stateIn(viewModelScope, WhileSubscribed(5_000), null)

    /**
     * How the month on screen went, once it is over. In the first days of a new month, it is about the last one,
     * until the person closes it.
     */
    val recap: StateFlow<Recap?> = month
        .flatMapLatest { month ->
            val today = graph.today()
            val last = month.minusMonths(1)
            when {
                month != YearMonth.from(today) -> graph.repo.recap(month)
                today.dayOfMonth > RECAP_DAYS -> flowOf(null)
                else -> combine(graph.repo.recap(last), graph.choices.closedRecap) { recap, closed ->
                    recap.takeIf { closed != "$last" }
                }
            }
        }
        .stateIn(viewModelScope, WhileSubscribed(5_000), null)

    fun closeRecap(recap: Recap) = graph.choices.closeRecap(recap.month)

    val autoBackup = graph.autoBackup.state

    /** Whether the records were damaged and are gone. */
    val damaged = graph.choices.damaged

    fun startOver() { viewModelScope.launch(graph.saving) { graph.startOver() } }

    /** Whether the money starts from a total the person typed. */
    val hasTotal: StateFlow<Boolean> = graph.repo.hasTotal().stateIn(viewModelScope, WhileSubscribed(5_000), false)

    val goals: StateFlow<List<GoalProgress>?> = graph.repo.goals().stateIn(viewModelScope, WhileSubscribed(5_000), null)
    val tab: StateFlow<Tab> = saved.getStateFlow(TAB, Tab.HOME)

    fun show(tab: Tab) { saved[TAB] = tab }

    private val savedIds = saved.getStateFlow(IDS, longArrayOf())
    private val savedMoves = saved.getStateFlow(MOVES, longArrayOf())
    val recorded: StateFlow<Recorded> = combine(
        savedIds.flatMapLatest { graph.repo.entriesById(it.toList()) }, graph.repo.categories(),
        savedMoves.flatMapLatest { graph.repo.movesById(it.toList()) }, graph.repo.goals(),
    ) { entries, categories, moves, goals ->
        Recorded(
            entries.mapNotNull { entry -> categories.find { it.id == entry.categoryId }?.let { entry to it } },
            moves.mapNotNull { move -> goals.find { it.goal.id == move.goalId }?.let { move to it.goal } },
        )
    }.stateIn(viewModelScope, WhileSubscribed(5_000), Recorded())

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
    var notice by mutableStateOf<Notice?>(null)
        private set
    /** A line that may be spending or a question. The person decides. */
    var unsure by mutableStateOf<String?>(null)
        private set

    /** A question on its way to the advice chat. */
    var question by mutableStateOf<String?>(null)
        private set
    var busy by mutableStateOf(false)
        private set

    /** Whether to ask first if the free AI may read the line. */
    var needsConsent by mutableStateOf(false)
        private set

    /** What to do once the person agreed. */
    private var again: () -> Unit = {}

    fun agree() {
        graph.agree(Consent.FREE_AI)
        needsConsent = false
        again()
    }

    fun refuse() { needsConsent = false }

    val categories: StateFlow<List<Category>> = graph.repo.categories().stateIn(viewModelScope, WhileSubscribed(5_000), emptyList())

    /** What the last picture had in it, until the person saves it or not. */
    var found by mutableStateOf(saved.get<String>(FOUND)?.let { Json.decodeFromString<List<Found>>(it) }.orEmpty())
        private set

    /** What to ask before the AI gets a picture, or null. */
    var scanConsent by mutableStateOf<Consent?>(null)
        private set

    /** Whether the person is choosing between the camera and their pictures. */
    var picking by mutableStateOf(false)
        private set
    var readsPicture by mutableStateOf(false)
        private set

    /** A picture the AI couldn't be reached for, so nobody has to take it again. */
    private var unread: ByteArray? = null
    val canRetry: Boolean get() = problem != null && unread != null

    fun startScan() {
        viewModelScope.launch(graph.saving) {
            scanConsent = graph.missingScanConsent()
            picking = scanConsent == null
        }
    }

    fun agreeToScan() {
        scanConsent?.let(graph::agreeToScan)
        scanConsent = null
        picking = true
    }

    fun refuseScan() { scanConsent = null }

    fun closePicking() { picking = false }

    /** Reads the picture that [load] gives. Nothing is saved until [saveFound]. */
    fun scan(load: () -> ByteArray) = work {
        readsPicture = true
        try {
            val picture = withContext(Dispatchers.IO) { load() }
            unread = picture
            val read = graph.scan(picture)
            unread = null
            keepFound(read)
            if (read.isEmpty()) notice = Notice.NothingFound
        } catch (_: IOException) {
            notice = Notice.BadPicture
        } catch (e: AiException) {
            problem = e.problem
        } finally {
            readsPicture = false
        }
    }

    fun retryScan() { unread?.let { picture -> scan { picture } } }

    private fun keepFound(value: List<Found>) {
        found = value
        saved[FOUND] = Json.encodeToString(value)
    }

    fun toggleFound(index: Int) = keepFound(found.mapIndexed { i, one -> if (i == index) one.copy(chosen = !one.chosen) else one })

    fun dropFound() = keepFound(emptyList())

    fun saveFound() = work {
        val ids = graph.repo.add(found.filter { it.chosen }.map { it.toDraft() })
        keepFound(emptyList())
        showSaved(ids, emptyList())
    }

    /** The newest entries are on screen now, with one Undo for all of them. */
    private fun showSaved(ids: List<Long>, moves: List<Long>) {
        saved[IDS] = ids.toLongArray()
        saved[MOVES] = moves.toLongArray()
        refreshToday()
        saved[MONTH] = YearMonth.from(today).toString()
    }

    init { viewModelScope.launch(graph.saving) { graph.resets.drop(1).collect { forgetAll() } } }

    /** After a reset, nothing about the old records stays on screen. */
    private fun forgetAll() {
        type("")
        keepAsks(emptyList())
        saved[IDS] = longArrayOf()
        saved[MOVES] = longArrayOf()
        unused = emptyList()
        keepFound(emptyList())
        unread = null
        problem = null
        question = null
    }

    fun type(value: String) {
        text = value
        saved[TEXT] = value
        if (value != unsure) unsure = null
        notice = null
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
        again = { add(spent) }
        work {
            unsure = null
            when (val result = graph.recorder.record(line, spent)) {
                RecordResult.Question -> ask(line)
                RecordResult.Unsure -> unsure = line
                is RecordResult.Done -> {
                    type("")
                    val next = (asks.maxOfOrNull { it.id } ?: 0) + 1
                    keepAsks(asks.map { it.copy(latest = false) } +
                        result.asks.mapIndexed { index, ask -> OpenAsk(next + index, ask, latest = true) })
                    unused = result.unused
                    showSaved(result.savedIds, result.moveIds)
                }
                else -> explain(result)
            }
        }
    }

    /** Says why nothing was saved. The text stays in the box. */
    private fun explain(result: RecordResult) = when (result) {
        is RecordResult.AiFailed -> if (result.problem == AiProblem.ASK_FIRST) needsConsent = true else problem = result.problem
        is RecordResult.NotEnough -> notice = Notice.NotEnough(result.goal, result.has)
        RecordResult.NoGoal -> notice = Notice.NoGoal
        is RecordResult.Done, RecordResult.Question, RecordResult.Unsure -> error("Handled by the caller")
    }

    /** Asks in the advice chat, without reading the line first. */
    fun ask(line: String) {
        question = line
        unsure = null
        if (text == line) type("")
        show(Tab.ADVICE)
    }

    /** The advice chat has the question now. */
    fun questionTaken() { question = null }

    fun setTotal(amount: Long) = work { graph.repo.setTotal(amount, graph.today()) }

    fun clearTotal() = work { graph.repo.clearTotal() }

    fun toggleHidden() = graph.choices.setHidden(!hidden.value)

    fun closeAlert(kind: AlertKind) = graph.choices.closeAlert(kind, YearMonth.from(today))

    fun answer(open: OpenAsk, typed: String) {
        val amount = readAmount(typed) ?: return
        again = { answer(open, typed) }
        work { finish(open, graph.recorder.answer(open.ask, amount)) }
    }

    /** The answer to "which goal?" */
    fun choose(open: OpenAsk, goalId: Long) = work { finish(open, graph.recorder.choose(open.ask, goalId)) }

    private fun finish(open: OpenAsk, result: RecordResult) {
        if (result !is RecordResult.Done) return explain(result)
        // An amount can be answered while its goal is still a question.
        val next = result.asks.singleOrNull()
        keepAsks(asks.mapNotNull { if (it.id != open.id) it else next?.let { ask -> it.copy(ask = ask) } })
        saved[IDS] = savedIds.value + result.savedIds
        saved[MOVES] = savedMoves.value + result.moveIds
    }

    fun skip(open: OpenAsk) = keepAsks(asks.filter { it.id != open.id })

    fun undo() = work {
        // Money in a goal that has ended since can't be taken back, so only what is on screen counts.
        val shown = recorded.value
        try {
            graph.repo.undo(Saved(shown.entries.map { it.first.id }, shown.moves.map { it.first.id }))
        } catch (e: NotEnoughException) {
            notice = Notice.CannotUndo(e.goal)
            return@work
        }
        saved[IDS] = longArrayOf()
        saved[MOVES] = longArrayOf()
        keepAsks(asks.filterNot { it.latest })
        unused = emptyList()
    }

    /** One thing at a time, so a second tap can't save twice. */
    private fun work(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        problem = null
        notice = null
        viewModelScope.launch(graph.saving) {
            try { block() } finally { busy = false }
        }
    }

    private companion object {
        const val LATEST = 3
        const val RECAP_DAYS = 7
        const val MONTH = "month"
        const val IDS = "ids"
        const val MOVES = "moves"
        const val TAB = "tab"
        const val TEXT = "text"
        const val ASKS = "asks"
        const val FOUND = "found"
    }
}
