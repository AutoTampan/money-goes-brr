package app.moneygoesbrr.data

import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** [AUTO] follows the phone. */
enum class ThemeChoice { AUTO, LIGHT, DARK }

class ThemeStorage(private val prefs: SharedPreferences) {
    private val current = MutableStateFlow(
        ThemeChoice.entries.find { it.name == prefs.getString(THEME, null) } ?: ThemeChoice.AUTO,
    )
    val choice: StateFlow<ThemeChoice> = current.asStateFlow()

    fun set(value: ThemeChoice) {
        prefs.edit { putString(THEME, value.name) }
        current.value = value
    }

    private companion object { const val THEME = "theme" }
}
