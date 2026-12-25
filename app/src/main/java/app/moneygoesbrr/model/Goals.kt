package app.moneygoesbrr.model

import app.moneygoesbrr.text.formatRupiah
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Something to save for. A [closed] goal was bought or deleted, and holds nothing. */
data class Goal(val id: Long, val name: String, val target: Long, val month: YearMonth?, val closed: Boolean = false)

/** Money that went into a goal, or out of it when negative. [bought] is money that paid for the goal. */
data class GoalMove(
    val id: Long, val goalId: Long, val amount: Long, val day: LocalDate, val at: Long, val bought: Boolean = false,
)

/** A move that is ready to save. */
data class MoveDraft(val goalId: Long, val amount: Long, val day: LocalDate)

data class GoalProgress(val goal: Goal, val saved: Long) {
    val missing: Long get() = (goal.target - saved).coerceAtLeast(0)
    val share: Double get() = saved.toDouble() / goal.target
}

private const val STEP = 1_000L

/** Months until the goal's month, and 1 during it. Null without a month, or when it has passed. */
fun monthsLeft(goal: Goal, today: LocalDate): Long? = goal.month?.let {
    ChronoUnit.MONTHS.between(YearMonth.from(today), it).takeIf { left -> left >= 0 }?.coerceAtLeast(1)
}

/** What to save each month to get there in time, rounded up to Rp1.000. */
fun neededPerMonth(progress: GoalProgress, today: LocalDate): Long? {
    val months = monthsLeft(progress.goal, today) ?: return null
    val perMonth = (progress.missing + months - 1) / months
    return (perMonth + STEP - 1) / STEP * STEP
}

private fun format(pattern: String) = DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH)

/** The one line under a goal's progress bar. */
fun goalNote(progress: GoalProgress, today: LocalDate): String {
    val month = progress.goal.month
    val needed = neededPerMonth(progress, today)
    return when {
        progress.missing == 0L -> "You made it"
        month == null -> "No date set"
        needed == null -> "The date has passed"
        month == YearMonth.from(today) -> "${formatRupiah(progress.missing)} more to get it this month"
        else -> {
            // "April" is clear for the next eleven months.
            val name = month.format(format(if (month < YearMonth.from(today).plusYears(1)) "MMMM" else "MMMM yyyy"))
            "${formatRupiah(needed)} a month to get it by $name"
        }
    }
}
