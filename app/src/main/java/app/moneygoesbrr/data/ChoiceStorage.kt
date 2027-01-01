package app.moneygoesbrr.data

import android.content.SharedPreferences
import androidx.core.content.edit
import app.moneygoesbrr.advice.AlertKind
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

/** [tag] is how Android calls it. */
enum class VoiceLanguage(val tag: String, val label: String) { INDONESIAN("id-ID", "Indonesian"), ENGLISH("en-US", "English") }

/** Small choices the app remembers. */
class ChoiceStorage(private val prefs: SharedPreferences) {
    private val hiddenNow = MutableStateFlow(prefs.getBoolean(HIDDEN, false))

    /** Whether amounts are blurred. */
    val hidden: StateFlow<Boolean> = hiddenNow.asStateFlow()

    fun setHidden(value: Boolean) {
        prefs.edit { putBoolean(HIDDEN, value) }
        hiddenNow.value = value
    }

    private val widgetMoneyNow = MutableStateFlow(prefs.getBoolean(WIDGET_MONEY, false))

    /** Whether the home screen widget shows the total. Not until they ask, because others can see that screen. */
    val widgetMoney: StateFlow<Boolean> = widgetMoneyNow.asStateFlow()

    fun setWidgetMoney(value: Boolean) {
        prefs.edit { putBoolean(WIDGET_MONEY, value) }
        widgetMoneyNow.value = value
    }

    /**
     * Whether the person agreed that the advice chat sends their records to Google. People who agreed to
     * send only totals, before the chat, are asked again.
     */
    var chatAllowed: Boolean
        get() = prefs.getBoolean(CHAT, false)
        set(value) = prefs.edit { putBoolean(CHAT, value) }

    /** Whether the person agreed that Google gets what a salary plan needs. */
    var planAllowed: Boolean
        get() = prefs.getBoolean(PLAN, false)
        set(value) = prefs.edit { putBoolean(PLAN, value) }

    private val skippedNow = MutableStateFlow(prefs.getString(SKIPPED, null))

    /** The first day of the salary that the person chose not to divide now. */
    val skippedPlan: StateFlow<String?> = skippedNow.asStateFlow()

    fun setSkippedPlan(from: LocalDate?) {
        prefs.edit { putString(SKIPPED, from?.toString()) }
        skippedNow.value = from?.toString()
    }

    private val planAsksNow = MutableStateFlow(prefs.getBoolean(PLAN_ASKS, true))

    /** Whether Home asks to divide a new salary. Not after someone deleted their plan, until they make one again. */
    val planAsks: StateFlow<Boolean> = planAsksNow.asStateFlow()

    fun setPlanAsks(value: Boolean) {
        prefs.edit { putBoolean(PLAN_ASKS, value) }
        planAsksNow.value = value
    }

    /** Whether the person agreed that the free AI gets what it needs, for the chat and for lines it reads. */
    var freeAiAllowed: Boolean
        get() = prefs.getBoolean(FREE_AI, false)
        set(value) = prefs.edit { putBoolean(FREE_AI, value) }

    /** Whether the person agreed that Google, or else the free AI, gets the pictures they choose. */
    fun scanAllowed(google: Boolean) = prefs.getBoolean(if (google) SCAN_GOOGLE else SCAN_FREE, false)
    fun allowScan(google: Boolean) = prefs.edit { putBoolean(if (google) SCAN_GOOGLE else SCAN_FREE, true) }

    private val voiceNow = MutableStateFlow(prefs.getString(VOICE, null)?.let { name -> VoiceLanguage.entries.find { it.name == name } })

    /** What the person speaks to the voice button, or null until they chose. */
    val voice: StateFlow<VoiceLanguage?> = voiceNow.asStateFlow()

    fun setVoice(language: VoiceLanguage) {
        prefs.edit { putString(VOICE, language.name) }
        voiceNow.value = language
    }

    /** A random code that says nothing about the phone. The free AI counts today's questions with it. */
    @get:Synchronized
    val phoneCode: String
        get() = prefs.getString(PHONE, null)
            ?: UUID.randomUUID().toString().also { prefs.edit { putString(PHONE, it) } }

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

    private val closedRecapNow = MutableStateFlow(prefs.getString(RECAP, null))

    /** The month whose recap the person closed last, such as 2026-12. */
    val closedRecap: StateFlow<String?> = closedRecapNow.asStateFlow()

    fun closeRecap(month: YearMonth?) {
        prefs.edit { putString(RECAP, month?.toString()) }
        closedRecapNow.value = month?.toString()
    }

    private val damagedNow = MutableStateFlow(prefs.getBoolean(DAMAGED, false))

    /** Whether the records were damaged and Android deleted them, until the person restored a copy or starts over. */
    val damaged: StateFlow<Boolean> = damagedNow.asStateFlow()

    fun setDamaged(value: Boolean) {
        // Written at once, because the app may close right after it finds the damage.
        prefs.edit(commit = true) { putBoolean(DAMAGED, value) }
        damagedNow.value = value
    }

    /** Lets every closed alert show again. */
    fun forgetClosedAlerts() {
        prefs.edit { remove(CLOSED) }
        closed.value = emptySet()
    }

    private companion object {
        const val HIDDEN = "hide_amounts"
        const val WIDGET_MONEY = "widget_money"
        const val UNTOLD = "untold_entries"
        const val FREE_AI = "free_ai_allowed"
        const val SCAN_GOOGLE = "scan_google_allowed"
        const val SCAN_FREE = "scan_free_allowed"
        const val VOICE = "voice_language"
        const val PHONE = "phone_code"
        const val PLAN = "plan_allowed"
        const val PLAN_ASKS = "plan_asks"
        const val SKIPPED = "skipped_plan"
        const val CHAT = "chat_allowed"
        const val RECAP = "closed_recap"
        const val CLOSED = "closed_alerts"
        const val DAMAGED = "records_damaged"
    }
}
