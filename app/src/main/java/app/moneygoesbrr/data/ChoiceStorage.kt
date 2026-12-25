package app.moneygoesbrr.data

import android.content.SharedPreferences
import androidx.core.content.edit
import app.moneygoesbrr.advice.AlertKind
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

/** Small choices the app remembers. */
class ChoiceStorage(private val prefs: SharedPreferences) {
    private val hiddenNow = MutableStateFlow(prefs.getBoolean(HIDDEN, false))

    /** Whether amounts are blurred. */
    val hidden: StateFlow<Boolean> = hiddenNow.asStateFlow()

    fun setHidden(value: Boolean) {
        prefs.edit { putBoolean(HIDDEN, value) }
        hiddenNow.value = value
    }

    /** Whether the person agreed to send totals to Google for advice. */
    var adviceAllowed: Boolean
        get() = prefs.getBoolean(ADVICE, false)
        set(value) = prefs.edit { putBoolean(ADVICE, value) }

    /** Whether they agreed to send their saving goals too. People who agreed before 1.4 are asked again. */
    var goalAdviceAllowed: Boolean
        get() = prefs.getBoolean(GOAL_ADVICE, false)
        set(value) = prefs.edit { putBoolean(GOAL_ADVICE, value) }

    // Entries such as "2026-12 OVER_HALF". Only one month is kept.
    private val closed = MutableStateFlow(prefs.getStringSet(CLOSED, null).orEmpty().toSet())

    fun closedAlerts(month: YearMonth): Flow<Set<AlertKind>> = closed.map { all ->
        AlertKind.entries.filter { "$month $it" in all }.toSet()
    }

    /** Closes one kind of alert for the rest of [month]. */
    fun closeAlert(kind: AlertKind, month: YearMonth) {
        val value = closed.value.filter { it.startsWith("$month ") }.toSet() + "$month $kind"
        prefs.edit { putStringSet(CLOSED, value) }
        closed.value = value
    }

    /** The ids of entries that were recorded by themselves, and that the person wasn't told about yet. */
    var untold: Set<Long>
        get() = prefs.getStringSet(UNTOLD, null).orEmpty().map { it.toLong() }.toSet()
        set(value) = prefs.edit { putStringSet(UNTOLD, value.map { "$it" }.toSet()) }

    /** Lets every closed alert show again. */
    fun forgetClosedAlerts() {
        prefs.edit { remove(CLOSED) }
        closed.value = emptySet()
    }

    private companion object {
        const val HIDDEN = "hide_amounts"
        const val ADVICE = "advice_allowed"
        const val GOAL_ADVICE = "goal_advice_allowed"
        const val UNTOLD = "untold_entries"
        const val CLOSED = "closed_alerts"
    }
}
