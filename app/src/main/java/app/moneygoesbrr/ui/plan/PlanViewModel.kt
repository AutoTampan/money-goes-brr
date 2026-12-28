package app.moneygoesbrr.ui.plan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.moneygoesbrr.AppGraph
import app.moneygoesbrr.data.GoalException
import app.moneygoesbrr.model.Category
import app.moneygoesbrr.model.Entry
import app.moneygoesbrr.model.MoveDraft
import app.moneygoesbrr.model.PartProgress
import app.moneygoesbrr.model.Pay
import app.moneygoesbrr.model.PlanPart
import app.moneygoesbrr.model.PlanState
import app.moneygoesbrr.model.runningLow
import app.moneygoesbrr.ui.Message
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted.Companion.WhileSubscribed
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** [low] is the part to warn about, and [skipped] means that Home doesn't ask to divide this salary. */
data class PlanPage(
    val today: LocalDate, val state: PlanState, val categories: List<Category>, val low: PartProgress?, val skipped: Boolean,
)

/** How the salary is divided, for the Plan page and the card on Home. */
@OptIn(ExperimentalCoroutinesApi::class)
class PlanViewModel(private val graph: AppGraph) : ViewModel() {
    private val today = MutableStateFlow(graph.today())
    private var moving = false

    /** Null until loaded. */
    val page: StateFlow<PlanPage?> = today.flatMapLatest { day ->
        combine(graph.repo.planState(day), graph.repo.categories(), graph.choices.skippedPlan, graph.choices.planAsks) { state, categories, skipped, asks ->
            PlanPage(
                day, state, categories, state.now?.let { runningLow(it, day, categories) },
                !asks || skipped != null && skipped == state.pay?.from.toString(),
            )
        }
    }.stateIn(viewModelScope, WhileSubscribed(5_000), null)

    /** The app can stay open past midnight, and past payday. */
    fun refreshToday() { today.value = graph.today() }

    fun notNow(pay: Pay) = graph.choices.setSkippedPlan(pay.from)

    /** Records [entry] as the salary, so the plan finds it. */
    fun useAsSalary(entry: Entry, show: (Message) -> Unit) {
        val category = page.value?.state?.salaryCategory ?: return
        val repo = graph.repo
        viewModelScope.launch(graph.saving) {
            val now = repo.entry(entry.id) ?: return@launch
            repo.update(now.copy(categoryId = category))
            show(Message("${now.description} is your salary now", "Undo") {
                repo.entry(now.id)?.let { repo.update(it.copy(categoryId = now.categoryId)) }
            })
        }
    }

    /** Puts what is still missing from [part] into its goal. */
    fun putIn(part: PlanPart) {
        val goal = part.goalId ?: return
        if (moving) return
        moving = true
        viewModelScope.launch(graph.saving) {
            try {
                // Read again, so a second tap finds nothing left to move.
                val now = graph.repo.planState(today.value).first().now?.parts?.find { it.part == part }
                if (now != null && now.left > 0 && !now.ended) {
                    graph.repo.save(emptyList(), listOf(MoveDraft(goal, now.left, today.value)))
                }
            } catch (_: GoalException) {
                // It ended just now, and the page is about to say so.
            } finally {
                moving = false
            }
        }
    }
}
