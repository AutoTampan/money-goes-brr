package app.moneygoesbrr.model

import java.time.LocalDate
import kotlinx.serialization.Serializable

const val MAX_AMOUNT = 999_999_999_999L

enum class Direction { IN, OUT }

/** [builtInKey] never changes, so built-in words still work after a rename. */
data class Category(
    val id: Long,
    val name: String,
    val direction: Direction,
    val isOther: Boolean,
    val builtInKey: String?,
)

/** An entry that is ready to save. */
data class Draft(
    val amount: Long,
    val direction: Direction,
    val description: String,
    val categoryId: Long,
    val date: LocalDate,
)

/**
 * A question about a missing amount. The AI may already know the rest, and then an answer
 * only needs the amount. [date] is ISO text.
 */
@Serializable
data class Ask(
    val text: String,
    val direction: Direction? = null,
    val categoryId: Long? = null,
    val date: String? = null,
    val saving: SavingAsk? = null,
)

/** A saving move that still needs its [amount], its goal, or both. */
@Serializable
data class SavingAsk(val out: Boolean, val goalId: Long? = null, val amount: Long? = null)

sealed interface PartResult {
    data class Ready(val draft: Draft) : PartResult
    data class AskAmount(val text: String) : PartResult
    data class NeedsAi(val text: String) : PartResult
}

data class Entry(
    val id: Long,
    val amount: Long,
    val direction: Direction,
    val description: String,
    val categoryId: Long,
    val date: LocalDate,
    val createdAt: Long,
    /** How much of the amount was paid with money from a saving goal. */
    val fromGoal: Long = 0,
)

/** [fromGoals] is the part of the total that saving goals paid for. */
data class CategoryTotal(val category: Category, val total: Long, val fromGoals: Long = 0)

/** One month added up. [spending] has only categories with entries, largest first. */
data class MonthSummary(
    val spent: Long, val received: Long, val spending: List<CategoryTotal>,
    /** Money put into saving goals this month, less what was taken out again. Purchases don't count. */
    val movedToGoals: Long = 0,
) {
    /** Spending that wasn't paid for with savings. */
    val ownSpending: Long get() = spent - spending.sumOf { it.fromGoals }
}

/** Everything the person had when they set it. Entries saved later, for that [day] or after, change it. */
data class Total(val amount: Long, val day: LocalDate, val setAt: Long)

/** Everything a backup holds. */
data class Snapshot(
    val categories: List<Category>, val entries: List<Entry>, val total: Total? = null,
    val goals: List<Goal> = emptyList(), val moves: List<GoalMove> = emptyList(),
    val repeats: List<Repeat> = emptyList(),
    /** Null in a backup from before there was a chat. */
    val chat: Chat? = null,
    val plans: List<SalaryPlan> = emptyList(),
)
