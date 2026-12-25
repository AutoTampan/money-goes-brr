package app.moneygoesbrr.model

import java.time.LocalDate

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
)

data class CategoryTotal(val category: Category, val total: Long)

/** One month added up. [spending] has only categories with entries, largest first. */
data class MonthSummary(val spent: Long, val received: Long, val spending: List<CategoryTotal>)

/** Everything a backup holds. */
data class Snapshot(val categories: List<Category>, val entries: List<Entry>)
