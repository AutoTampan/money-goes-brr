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

    /**
     * Whether the person agreed that the advice chat sends their records to Google. People who agreed to
     * send only totals, before the chat, are asked again.
     */
    var chatAllowed: Boolean
        get() = prefs.getBoolean(CHAT, false)
        set(value) = prefs.edit { putBoolean(CHAT, value) }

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

    /** Lets every closed alert show again. */
    fun forgetClosedAlerts() {
        prefs.edit { remove(CLOSED) }
        closed.value = emptySet()
    }

    private companion object {
        const val HIDDEN = "hide_amounts"
        const val CHAT = "chat_allowed"
        const val CLOSED = "closed_alerts"
    }
}
