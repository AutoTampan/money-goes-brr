package app.moneygoesbrr.advice

import app.moneygoesbrr.model.Category
import app.moneygoesbrr.model.CategoryTotal
import app.moneygoesbrr.model.MonthSummary
import java.time.LocalDate
import java.time.YearMonth

/** How much more, or less when it is below zero, went to [category] than the month before. */
data class Change(val category: Category, val amount: Long)

/** What changed since the month before. [up] and [down] are the categories that changed the most. */
data class Comparison(val difference: Long, val up: Change?, val down: Change?)

/** How a finished month went. */
data class Recap(
    val month: YearMonth, val spent: Long, val biggest: CategoryTotal,
    /** Null when there is no whole month before it. */
    val comparison: Comparison?,
    /** The app was first used during the month before, so comparing would mislead. */
    val beforeIsPartial: Boolean,
)

/** Someone who starts in the first days of a month still has most of it. */
private const val STARTED_EARLY = 7

/** The recap of [month], or null when nothing was spent. [firstSpending] is the first day with spending. */
fun recapOf(month: YearMonth, summary: MonthSummary, before: MonthSummary, firstSpending: LocalDate?): Recap? {
    val biggest = summary.spending.maxByOrNull { it.total } ?: return null
    val startedIn = firstSpending != null && YearMonth.from(firstSpending) == month.minusMonths(1)
    val partial = startedIn && firstSpending.dayOfMonth > STARTED_EARLY
    return Recap(
        month, summary.spent, biggest,
        if (partial || before.spent == 0L) null else compare(summary, before), partial,
    )
}

private fun compare(now: MonthSummary, before: MonthSummary): Comparison {
    val totals = now.spending.associate { it.category.id to it.total }
    val old = before.spending.associate { it.category.id to it.total }
    val changes = (now.spending + before.spending).map { it.category }.distinctBy { it.id }
        .map { Change(it, (totals[it.id] ?: 0) - (old[it.id] ?: 0)) }
    return Comparison(
        now.spent - before.spent,
        changes.maxByOrNull { it.amount }?.takeIf { it.amount > 0 }, changes.minByOrNull { it.amount }?.takeIf { it.amount < 0 },
    )
}
