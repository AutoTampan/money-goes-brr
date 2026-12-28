package app.moneygoesbrr.backup

import android.content.ContentResolver
import android.content.Intent
import android.content.SharedPreferences
import android.database.sqlite.SQLiteException
import androidx.core.content.edit
import androidx.core.net.toUri
import app.moneygoesbrr.model.Snapshot
import java.io.FileNotFoundException
import java.io.IOException
import java.security.MessageDigest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** The files of other apps, such as Google Drive. A place is the address of one file. */
interface BackupPlaces {
    /** Keeps access to a file the person chose, also after the phone restarts. Throws [IOException]. */
    fun keep(place: String)
    fun letGo(place: String)

    /** Replaces what is in the file. Throws [IOException]. */
    fun write(place: String, text: String)

    /** Whether the file is lost together with the phone. */
    fun onThisPhone(place: String): Boolean
}

/** Runs [block] on a file of another app. That app's own errors arrive here too, and none of them may stop this app. */
internal fun <T> reached(block: () -> T): T = try { block() } catch (e: RuntimeException) { throw IOException(e) }

class AndroidBackupPlaces(private val files: ContentResolver) : BackupPlaces {
    override fun keep(place: String) = reached { files.takePersistableUriPermission(place.toUri(), WRITE) }

    override fun letGo(place: String) {
        // It may be gone already, for example when the other app was removed.
        try { files.releasePersistableUriPermission(place.toUri(), WRITE) } catch (_: SecurityException) { }
    }

    override fun write(place: String, text: String) = reached {
        val out = files.openOutputStream(place.toUri(), "wt") ?: throw FileNotFoundException()
        out.bufferedWriter().use { it.write(text) }
    }

    override fun onThisPhone(place: String) = place.toUri().authority in setOf(
        "com.android.externalstorage.documents", "com.android.providers.downloads.documents",
        "com.android.providers.media.documents",
    )

    private companion object { const val WRITE = Intent.FLAG_GRANT_WRITE_URI_PERMISSION }
}

/**
 * [savedAt] is the time of the last good copy, and null while automatic backup is off. [failing] means that the
 * last try didn't work, and [stopped] that it hasn't worked for days.
 */
data class AutoBackupState(
    val savedAt: Long? = null, val onThisPhone: Boolean = false, val failing: Boolean = false, val stopped: Boolean = false,
) {
    val on get() = savedAt != null
}

/** Keeps one file, which the person chose once, the same as the records. */
class AutoBackup(
    private val prefs: SharedPreferences,
    private val places: BackupPlaces,
    private val snapshot: suspend () -> Snapshot,
    private val scope: CoroutineScope,
    /** Whether the records were lost. The last copy may be all that is left of them, so nothing may replace it. */
    private val damaged: () -> Boolean = { false },
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val now = MutableStateFlow(read(failing = false))
    val state: StateFlow<AutoBackupState> = now.asStateFlow()

    // One at a time, so an older copy can't land on a newer one.
    private val saving = Mutex()

    private val place get() = prefs.getString(PLACE, null)

    private fun read(failing: Boolean): AutoBackupState {
        val place = place ?: return AutoBackupState()
        val savedAt = prefs.getLong(SAVED_AT, 0)
        return AutoBackupState(savedAt, places.onThisPhone(place), failing, failing && clock() - savedAt >= STOPPED_MS)
    }

    /** Saves a first copy to [place]. It turns on, or moves there, only when that worked. */
    suspend fun turnOn(place: String): Boolean = saving.withLock {
        val old = this.place
        try {
            withContext(Dispatchers.IO) { places.keep(place) }
            save(place, text())
        } catch (_: IOException) {
            if (place != old) places.letGo(place) else now.value = read(failing = true)
            return false
        }
        if (old != null && old != place) places.letGo(old)
        true
    }

    /** The file stays as it is. */
    suspend fun turnOff() = saving.withLock {
        place?.let(places::letGo)
        prefs.edit { remove(PLACE); remove(SAVED_AT); remove(SAVED) }
        now.value = read(failing = false)
    }

    /** Call when the app is left, and when it opens, in case the last copy didn't work. */
    fun update(): Job = scope.launch {
        saving.withLock {
            val place = place ?: return@launch
            try {
                val text = text()
                // Reading the records is what finds the damage, so this comes after it.
                if (damaged() || fingerprint(text) == prefs.getString(SAVED, null)) return@launch
                save(place, text)
            } catch (_: IOException) { now.value = read(failing = true) }
        }
    }

    private suspend fun text() = withContext(Dispatchers.Default) {
        try { BackupCodec.encode(snapshot()) } catch (e: SQLiteException) { throw IOException(e) }
    }

    private suspend fun save(place: String, text: String) {
        // Writing may stop halfway, and then the file no longer holds what was saved before.
        if (place == this.place) prefs.edit { remove(SAVED) }
        withContext(Dispatchers.IO) { places.write(place, text) }
        prefs.edit {
            putString(PLACE, place)
            putString(SAVED, fingerprint(text))
            putLong(SAVED_AT, clock())
        }
        now.value = read(failing = false)
    }

    private fun fingerprint(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.encodeToByteArray()).joinToString("") { "%02x".format(it) }

    private companion object {
        const val PLACE = "auto_backup_place"
        const val SAVED = "auto_backup_saved"
        const val SAVED_AT = "auto_backup_saved_at"

        /** Being offline for a day or two is nothing to worry about. */
        const val STOPPED_MS = 3 * 24 * 60 * 60 * 1000L
    }
}
