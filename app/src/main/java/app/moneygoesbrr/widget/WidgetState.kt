package app.moneygoesbrr.widget

import androidx.compose.ui.graphics.toArgb
import app.moneygoesbrr.AppGraph
import app.moneygoesbrr.advice.share
import app.moneygoesbrr.data.ThemeChoice
import app.moneygoesbrr.ui.parts.color
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** One category. [share] is its part of the month's spending. */
data class WidgetSlice(val name: String, val color: Int, val share: Double)

/** What the person has. While it is hidden, the widget doesn't get the amount at all. */
sealed interface WidgetMoney {
    /** No money came in yet, and there is no total either. */
    data object Unknown : WidgetMoney
    data object Hidden : WidgetMoney
    data class Shown(val amount: Long) : WidgetMoney
}

/**
 * What the widget shows. [spent] is the part of the money spent this month, or null when the app can't tell.
 */
data class WidgetState(
    val month: YearMonth, val spent: Double?, val slices: List<WidgetSlice>, val theme: ThemeChoice,
    val money: WidgetMoney,
)

fun AppGraph.widgetState(): Flow<WidgetState> {
    val month = YearMonth.from(today())
    return combine(
        repo.month(month), repo.money(), theme.choice, choices.widgetMoney,
    ) { summary, money, theme, showMoney ->
        WidgetState(
            month, money?.let(summary::share),
            summary.spending.map {
                WidgetSlice(it.category.name, it.category.color.toArgb(), it.total.toDouble() / summary.spent)
            },
            theme,
            when {
                money == null -> WidgetMoney.Unknown
                showMoney -> WidgetMoney.Shown(money)
                else -> WidgetMoney.Hidden
            },
        )
    }
}
