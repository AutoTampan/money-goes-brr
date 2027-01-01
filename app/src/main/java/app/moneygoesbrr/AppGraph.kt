package app.moneygoesbrr

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.ApplicationInfo
import android.database.sqlite.SQLiteException
import android.os.SystemClock
import androidx.core.content.pm.PackageInfoCompat
import app.moneygoesbrr.advice.Advisor
import app.moneygoesbrr.advice.SalaryPlanner
import app.moneygoesbrr.ai.AiException
import app.moneygoesbrr.ai.AiReader
import app.moneygoesbrr.ai.ChosenAi
import app.moneygoesbrr.ai.FreeAiClient
import app.moneygoesbrr.ai.GeminiClient
import app.moneygoesbrr.backup.AndroidBackupPlaces
import app.moneygoesbrr.backup.AutoBackup
import app.moneygoesbrr.backup.BackupPlaces
import app.moneygoesbrr.data.AppDatabase
import app.moneygoesbrr.data.ChatRepository
import app.moneygoesbrr.data.ChoiceStorage
import app.moneygoesbrr.data.Cipher
import app.moneygoesbrr.data.KeyStorage
import app.moneygoesbrr.data.KeystoreCipher
import app.moneygoesbrr.data.MoneyRepository
import app.moneygoesbrr.data.ThemeStorage
import app.moneygoesbrr.model.Entry
import app.moneygoesbrr.model.Snapshot
import app.moneygoesbrr.record.EntryRecorder
import app.moneygoesbrr.record.Found
import app.moneygoesbrr.record.checkFound
import app.moneygoesbrr.update.AndroidInstaller
import app.moneygoesbrr.update.UpdateClient
import app.moneygoesbrr.update.Updater
import app.moneygoesbrr.widget.SpendingWidget
import app.moneygoesbrr.widget.widgetState
import java.io.File
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient

/** Who gets the records that an answer needs. */
enum class Consent { GOOGLE, FREE_AI }

const val NOT_SAVED = "Couldn’t save that. Your phone may be out of space."

/** The objects the whole app shares. */
class AppGraph(
    db: AppDatabase,
    prefs: SharedPreferences,
    cipher: Cipher,
    gemini: (KeyStorage) -> AiReader,
    freeAi: (ChoiceStorage) -> AiReader,
    val today: () -> LocalDate,
    val updater: Updater,
    places: BackupPlaces,
    /** The version people see, such as 1.2. */
    val version: String,
) {
    val repo = MoneyRepository(db)
    val keys = KeyStorage(prefs, cipher)
    val theme = ThemeStorage(prefs)
    val choices = ChoiceStorage(prefs)
    val autoBackup = AutoBackup(prefs, places, repo::snapshot, MainScope(), { choices.damaged.value })
    private val ai = ChosenAi({ keys.key() != null }, { choices.freeAiAllowed }, gemini(keys), freeAi(choices))
    val chat = ChatRepository(db)
    val advisor = Advisor(repo, chat, ai, today)
    val planner = SalaryPlanner(repo, ai, today)
    val recorder = EntryRecorder(repo, ai, today)

    private val unsaved = Channel<Unit>(Channel.CONFLATED)

    /** Something wasn't saved, most likely because the phone's storage is full. */
    val notSaved = unsaved.receiveAsFlow()

    /** For every launch that saves something. A full phone then gives a message, and doesn't close the app. */
    val saving = CoroutineExceptionHandler { _, e ->
        if (e is SQLiteException) unsaved.trySend(Unit)
        else Thread.currentThread().let { it.uncaughtExceptionHandler?.uncaughtException(it, e) }
    }

    /** Like [saving], for the scope of a page, which an error would end. */
    suspend fun trySaving(block: suspend () -> Unit) {
        try { block() } catch (_: SQLiteException) { unsaved.trySend(Unit) }
    }

    /** The person goes on without the damaged records. Their last automatic copy stays as it is. */
    suspend fun startOver() {
        autoBackup.turnOff()
        choices.setDamaged(false)
    }

    /** What the person has to agree to before the next question in the chat, or null when they did. */
    suspend fun missingConsent(): Consent? {
        val google = keys.key() != null
        val agreed = if (google) choices.chatAllowed else choices.freeAiAllowed
        return if (agreed) null else if (google) Consent.GOOGLE else Consent.FREE_AI
    }

    /** What the person has to agree to before the AI gets a picture, or null when they did. */
    suspend fun missingScanConsent(): Consent? {
        val google = keys.key() != null
        return if (choices.scanAllowed(google)) null else if (google) Consent.GOOGLE else Consent.FREE_AI
    }

    fun agreeToScan(consent: Consent) = choices.allowScan(consent == Consent.GOOGLE)

    /** Finds what was paid or received in a [picture]. Nothing is saved. Throws [AiException]. */
    suspend fun scan(picture: ByteArray): List<Found> {
        val all = repo.snapshot()
        return checkFound(ai.scan(picture, all.categories, today()), all.categories, all.entries, today())
    }

    fun agree(consent: Consent) = when (consent) {
        Consent.GOOGLE -> choices.chatAllowed = true
        Consent.FREE_AI -> choices.freeAiAllowed = true
    }

    /** Records the repeating money whose day has come. Safe to call at any time and as often as needed. */
    suspend fun recordDue() = recording.withLock { recordNow() }

    /** Also gives what the widget recorded while the app was closed, once. */
    suspend fun recordDueAndTell(): List<Entry> = recording.withLock {
        recordNow()
        val untold = choices.untold
        if (untold.isNotEmpty()) choices.untold = emptySet()
        untold.sorted().mapNotNull { repo.entry(it) }
    }

    private suspend fun recordNow() {
        val entries = repo.recordDue(today())
        if (entries.isNotEmpty()) choices.untold += entries.map { it.id }
    }

    private val recording = Mutex()

    private val resetCount = MutableStateFlow(0)

    /** Goes up with each reset or restore, so an open page can drop what it still shows of the old records. */
    val resets = resetCount.asStateFlow()

    /**
     * Deletes every record. Categories, the theme and the Gemini key stay. Automatic backup turns off first, or
     * it would replace the last copy with nothing.
     */
    suspend fun reset() {
        autoBackup.turnOff()
        repo.deleteAll()
        choices.forgetClosedAlerts()
        choices.closeRecap(null)
        choices.setSkippedPlan(null)
        choices.setPlanAsks(true)
        resetCount.value++
    }

    /** Replaces every record with those of a backup. */
    suspend fun restore(snapshot: Snapshot) {
        repo.replaceAll(snapshot)
        choices.setDamaged(false)
        // Open questions may name a category or goal that is another one now.
        resetCount.value++
        recordDue()
    }
}

class MoneyApp : Application() {
    val graph: AppGraph by lazy {
        AppGraph(
            db = AppDatabase.open(this) { graph.choices.setDamaged(true) },
            prefs = getSharedPreferences("settings", Context.MODE_PRIVATE),
            cipher = KeystoreCipher,
            gemini = { keys ->
                GeminiClient(
                    OkHttpClient.Builder().callTimeout(15, TimeUnit.SECONDS)
                        .retryOnConnectionFailure(false).build(),
                    "https://generativelanguage.googleapis.com/".toHttpUrl(),
                    keys::key, keys::model,
                )
            },
            freeAi = { choices ->
                FreeAiClient(
                    // The helper may try twice before it answers.
                    OkHttpClient.Builder().readTimeout(30, TimeUnit.SECONDS).callTimeout(30, TimeUnit.SECONDS)
                        .retryOnConnectionFailure(false).build(),
                    FREE_AI.toHttpUrl(), choices::phoneCode,
                )
            },
            today = LocalDate::now,
            updater = updater(),
            places = AndroidBackupPlaces(contentResolver),
            version = packageInfo.versionName.orEmpty(),
        )
    }

    /** Draws the home screen widget again after every change, for as long as the app runs. */
    val widgetUpdates: Job by lazy {
        MainScope().launch(Dispatchers.Default) {
            // Only says that something changed. The widget works out the month itself, which may be a new one.
            graph.widgetState().collect { SpendingWidget.refresh(this@MoneyApp, graph) }
        }
    }

    private val packageInfo get() = packageManager.getPackageInfo(packageName, 0)

    private fun updater(): Updater {
        // Android would refuse the update: a debug build has another key, and a trial build another id.
        val testBuild = applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0 || packageName.endsWith(".trial")
        val http = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).build()
        return Updater(
            source = if (testBuild) null else UpdateClient(http, UPDATES.toHttpUrl()),
            installer = AndroidInstaller(this),
            installed = PackageInfoCompat.getLongVersionCode(packageInfo),
            file = File(cacheDir, "update.apk"),
            scope = MainScope(),
            clock = SystemClock::elapsedRealtime,
        )
    }

    private companion object {
        /** Installed apps ask here, so it can't move. The code is in the helper folder. */
        const val FREE_AI = "https://free-ai.money-goes-brr.workers.dev/"

        /** Installed apps look here, so it can't move. */
        const val UPDATES = "https://raw.githubusercontent.com/AutoTampan/money-goes-brr/main/updates/"
    }
}
