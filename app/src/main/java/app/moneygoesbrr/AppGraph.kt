package app.moneygoesbrr

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import app.moneygoesbrr.ai.AiReader
import app.moneygoesbrr.ai.GeminiClient
import app.moneygoesbrr.data.AppDatabase
import app.moneygoesbrr.data.ChoiceStorage
import app.moneygoesbrr.data.Cipher
import app.moneygoesbrr.data.KeyStorage
import app.moneygoesbrr.data.KeystoreCipher
import app.moneygoesbrr.data.MoneyRepository
import app.moneygoesbrr.data.ThemeStorage
import app.moneygoesbrr.record.EntryRecorder
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient

/** The objects the whole app shares. */
class AppGraph(
    db: AppDatabase,
    prefs: SharedPreferences,
    cipher: Cipher,
    ai: (KeyStorage) -> AiReader,
    val today: () -> LocalDate,
) {
    val repo = MoneyRepository(db)
    val keys = KeyStorage(prefs, cipher)
    val theme = ThemeStorage(prefs)
    val choices = ChoiceStorage(prefs)
    val ai = ai(keys)
    val recorder = EntryRecorder(repo, this.ai, today)
}

class MoneyApp : Application() {
    val graph by lazy {
        AppGraph(
            db = AppDatabase.open(this),
            prefs = getSharedPreferences("settings", Context.MODE_PRIVATE),
            cipher = KeystoreCipher,
            ai = { keys ->
                GeminiClient(
                    OkHttpClient.Builder().callTimeout(15, TimeUnit.SECONDS)
                        .retryOnConnectionFailure(false).build(),
                    "https://generativelanguage.googleapis.com/".toHttpUrl(),
                    keys::key, keys::model,
                )
            },
            today = LocalDate::now,
        )
    }
}
