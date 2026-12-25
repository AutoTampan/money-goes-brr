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
