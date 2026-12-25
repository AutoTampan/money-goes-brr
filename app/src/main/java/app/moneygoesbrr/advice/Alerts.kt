package app.moneygoesbrr.advice

import app.moneygoesbrr.model.CategoryTotal
import app.moneygoesbrr.model.MonthSummary
import kotlin.math.roundToInt

/** Most serious first. */
enum class AlertKind { BELOW_ZERO, OVER_80, OVER_HALF, ONE_CATEGORY }

/** [share] is the part of the money, or of the spending for [AlertKind.ONE_CATEGORY]. */
data class Alert(val kind: AlertKind, val share: Double = 0.0, val category: CategoryTotal? = null)

/** This month's spending as a part of what there would be without it. Null when that is nothing. */
fun spentShare(spent: Long, money: Long): Double? =
    (money + spent).takeIf { it > 0 }?.let { spent.toDouble() / it }

/**
 * The part of the money that was spent this month. Saving doesn't change it, and neither does spending
 * that savings paid for.
 */
fun MonthSummary.share(money: Long): Double? = spentShare(ownSpending, money + movedToGoals)

/** A share as people read it, such as 54%. */
fun percent(share: Double): String =
    (share * 100).roundToInt().let { if (it == 0 && share > 0) "<1%" else "$it%" }

private const val ENOUGH_ENTRIES = 5

/**
 * The one alert to show for this month. Closing a money alert hides only that one, so a more serious
 * one still shows, but a milder one doesn't take its place.
 */
fun alertFor(summary: MonthSummary, money: Long?, spendingCount: Int, closed: Set<AlertKind>): Alert? {
    val share = money?.let(summary::share) ?: 0.0
    val aboutMoney = when {
        money != null && money < 0 -> Alert(AlertKind.BELOW_ZERO)
        share > 0.8 -> Alert(AlertKind.OVER_80, share)
        share > 0.5 -> Alert(AlertKind.OVER_HALF, share)
        else -> null
    }
    fun CategoryTotal.own() = total - fromGoals
    val top = summary.spending.maxByOrNull { it.own() }
        ?.takeIf { spendingCount >= ENOUGH_ENTRIES && it.own() * 2 > summary.ownSpending }
    val aboutCategory = top?.let { Alert(AlertKind.ONE_CATEGORY, it.own().toDouble() / summary.ownSpending, it) }
    return listOfNotNull(aboutMoney, aboutCategory).firstOrNull { it.kind !in closed }
}
