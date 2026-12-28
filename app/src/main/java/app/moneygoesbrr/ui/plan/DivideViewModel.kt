package app.moneygoesbrr.ui.plan

import android.database.sqlite.SQLiteException
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.moneygoesbrr.AppGraph
import app.moneygoesbrr.advice.PlanChange
import app.moneygoesbrr.advice.SuggestedPlan
import app.moneygoesbrr.ai.AiException
import app.moneygoesbrr.ai.AiProblem
import app.moneygoesbrr.model.Category
import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.model.Gone
import app.moneygoesbrr.model.GoalProgress
import app.moneygoesbrr.model.Pay
import app.moneygoesbrr.model.PlanPart
import app.moneygoesbrr.model.PlanProgress
import app.moneygoesbrr.model.SalaryPlan
import app.moneygoesbrr.model.sameAsLast
import app.moneygoesbrr.model.simpleSplit
import app.moneygoesbrr.model.total
import app.moneygoesbrr.model.with
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Where the parts come from. */
enum class Way { AI, SIMPLE, HAND }

/**
 * What dividing needs to know. [gone] is already spent, and can't be divided. [startedAt] is when a plan in use started,
 * and is null for a new one.
 */
data class DivideFacts(
    val pay: Pay, val last: PlanProgress?, val categories: List<Category>, val goals: List<GoalProgress>, val hasKey: Boolean,
    val gone: Gone, val startedAt: Long?,
) {
    val editing: Boolean get() = startedAt != null
    val toDivide: Long get() = pay.amount - gone.total
}

/**
 * What the person has now. [before] is what the last change by typing replaced. [reviewing] shows how the last
 * plan went first. It survives Android closing the app in the background.
 */
@Serializable
data class DivideDraft(
    val way: Way, val parts: List<PlanPart>, val before: List<PlanPart>? = null, val said: String = "", val message: String = "",
    val earlier: List<String> = emptyList(), val reviewing: Boolean = false,
)

class DivideViewModel(private val graph: AppGraph, private val saved: SavedStateHandle) : ViewModel() {
    /** Null until loaded. */
    var facts by mutableStateOf<DivideFacts?>(null)
        private set
    var draft by mutableStateOf(saved.get<String>(DRAFT)?.let { Json.decodeFromString<DivideDraft>(it) })
        private set
    var text by mutableStateOf("")
        private set
    var busy by mutableStateOf(false)
        private set
    var problem by mutableStateOf<AiProblem?>(null)
        private set
    var needsConsent by mutableStateOf(false)
        private set

    private var asking: Job? = null
    private var saving = false

    /** What the person made each way, so trying another way loses nothing. */
    private val made = mutableMapOf<Way, DivideDraft>()

    val free: Long get() = (facts?.toDivide ?: 0) - draft?.parts.orEmpty().total

    init { viewModelScope.launch(graph.saving) { load() } }

    private suspend fun load() {
        val state = graph.repo.planState(graph.today()).first()
        val plan = state.now?.plan
        val pay = if (plan == null) state.pay ?: return else {
            // The salary may have been corrected after it was divided.
            val amount = state.pay?.takeIf { it.from == plan.from }?.amount ?: plan.salary
            Pay(amount, plan.from, plan.until, arrived = true)
        }
        val hasKey = graph.keys.key() != null
        val loaded = DivideFacts(
            pay, state.last, graph.repo.categories().first().filter { it.direction == Direction.OUT },
            graph.repo.goals().first(), hasKey, state.now?.gone ?: state.gone, plan?.startedAt,
        )
        facts = loaded
        if (draft != null) return
        when {
            plan != null -> keep(DivideDraft(Way.HAND, plan.parts))
            else -> {
                val last = state.last
                keep(if (last != null) DivideDraft(Way.HAND, sameAsLast(last), reviewing = true) else simple(loaded))
                if (hasKey) choose(Way.AI)
            }
        }
    }

    /** The person may have added a key on the way. */
    fun refresh() {
        viewModelScope.launch(graph.saving) {
            val old = facts ?: return@launch
            val hasKey = graph.keys.key() != null
            if (hasKey == old.hasKey) return@launch
            facts = old.copy(hasKey = hasKey)
            if (hasKey && !old.editing) choose(Way.AI)
        }
    }

    private fun simple(facts: DivideFacts) =
        DivideDraft(Way.SIMPLE, simpleSplit(facts.toDivide, facts.categories, facts.goals))

    private fun keep(value: DivideDraft) {
        draft = value
        saved[DRAFT] = Json.encodeToString(value)
    }

    fun type(value: String) { text = value }

    fun choose(way: Way) {
        val facts = facts ?: return
        val now = draft ?: return
        if (busy) return
        problem = null
        if (!now.reviewing) made[now.way] = now
        made[way]?.let { return keep(it) }
        when (way) {
            Way.SIMPLE -> keep(simple(facts))
            Way.HAND -> keep(DivideDraft(Way.HAND, emptyList()))
            Way.AI -> if (graph.choices.planAllowed) askForPlan() else needsConsent = true
        }
    }

    fun agree() {
        graph.choices.planAllowed = true
        needsConsent = false
        if (text.isBlank()) askForPlan() else change()
    }

    fun refuse() { needsConsent = false }

    private fun askForPlan() {
        val facts = facts ?: return
        ask {
            val plan = graph.planner.plan(facts.pay, facts.last, gone = facts.gone)
            keep(DivideDraft(Way.AI, plan.parts, message = plan.message, reviewing = draft?.reviewing == true))
        }
    }

    /** Asks the AI to change the parts the way the person typed. */
    fun change() {
        val facts = facts ?: return
        val now = draft ?: return
        val wish = text.trim()
        if (wish.isEmpty() || busy) return
        if (!graph.choices.planAllowed) {
            needsConsent = true
            return
        }
        ask {
            val plan: SuggestedPlan = graph.planner.plan(facts.pay, facts.last, PlanChange(wish, now.parts, now.earlier), facts.gone)
            text = ""
            keep(now.copy(
                parts = plan.parts, before = now.parts, said = wish, message = plan.message.ifEmpty { "Done." },
                earlier = (now.earlier + wish).takeLast(MOST_EARLIER),
            ))
        }
    }

    private fun ask(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        problem = null
        asking = viewModelScope.launch(graph.saving) {
            try { block() } catch (e: AiException) { problem = e.problem } finally { busy = false }
        }
    }

    /** Takes back the last change by typing. */
    fun undo() {
        val now = draft ?: return
        val before = now.before ?: return
        if (!busy) keep(now.copy(parts = before, before = null, said = "", message = "", earlier = now.earlier.dropLast(1)))
    }

    /** From how the last plan went to the parts of the new one. */
    fun seeParts() { draft?.let { keep(it.copy(reviewing = false)) } }

    /** Changes [old], or adds a part when it is null. */
    fun setPart(old: PlanPart?, new: PlanPart) = edit { it.with(old, new) }

    fun remove(part: PlanPart) = edit { it - part }

    private fun edit(block: (List<PlanPart>) -> List<PlanPart>) {
        val now = draft ?: return
        // Its answer would put the old parts back.
        if (!busy) keep(now.copy(parts = block(now.parts), before = null, said = "", message = ""))
    }

    fun use(done: () -> Unit) = save(draft?.parts.orEmpty(), done)

    /** Uses the last plan again, or shows its parts when they don't fit in this salary. */
    fun sameAgain(done: () -> Unit) {
        val facts = facts ?: return
        val parts = sameAsLast(facts.last ?: return)
        asking?.cancel()
        if (parts.total <= facts.toDivide) return save(parts, done)
        keep(DivideDraft(Way.HAND, parts))
    }

    private fun save(parts: List<PlanPart>, done: () -> Unit) {
        val facts = facts ?: return
        val pay = facts.pay
        // Runs once. The page closes afterwards, and a second tap while it does must do nothing.
        if (saving || parts.total > facts.toDivide) return
        saving = true
        viewModelScope.launch(graph.saving) {
            // After a plan for a whole salary, everything since payday counts in the parts.
            val started = facts.startedAt ?: if (facts.last != null) 0 else graph.repo.now()
            try {
                graph.repo.savePlan(SalaryPlan(pay.from, pay.until, pay.amount, parts, started))
            } catch (e: SQLiteException) {
                saving = false
                throw e
            }
            graph.choices.setPlanAsks(true)
            done()
        }
    }

    /** Deletes the plan in use, and gives it as it was saved. Everything recorded stays. */
    fun delete(done: (SalaryPlan) -> Unit) {
        if (saving) return
        saving = true
        asking?.cancel()
        viewModelScope.launch(graph.saving) {
            val plan = graph.repo.planState(graph.today()).first().now?.plan
            try {
                if (plan != null) {
                    graph.repo.deletePlan(plan)
                    graph.choices.setPlanAsks(false)
                    done(plan)
                }
            } finally {
                saving = false
            }
        }
    }

    /** Called from the Undo message, after this page is gone. */
    fun undoDelete(plan: SalaryPlan): suspend () -> Unit {
        val graph = graph
        return {
            graph.repo.savePlan(plan)
            graph.choices.setPlanAsks(true)
        }
    }

    private companion object {
        const val DRAFT = "draft"
        const val MOST_EARLIER = 10
    }
}
