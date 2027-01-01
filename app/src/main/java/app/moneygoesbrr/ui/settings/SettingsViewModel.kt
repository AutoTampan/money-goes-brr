package app.moneygoesbrr.ui.settings

import android.database.sqlite.SQLiteException
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.moneygoesbrr.AppGraph
import app.moneygoesbrr.NOT_SAVED
import app.moneygoesbrr.ai.DEFAULT_MODEL
import app.moneygoesbrr.backup.BackupCodec
import app.moneygoesbrr.backup.BadBackupException
import app.moneygoesbrr.backup.reached
import app.moneygoesbrr.data.ThemeChoice
import app.moneygoesbrr.data.VoiceLanguage
import app.moneygoesbrr.export.ExportFormat
import app.moneygoesbrr.export.ExportPeriod
import app.moneygoesbrr.export.entriesIn
import app.moneygoesbrr.export.export
import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.model.Snapshot
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.ProviderException
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted.Companion.WhileSubscribed
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsViewModel(private val graph: AppGraph) : ViewModel() {
    val today: LocalDate get() = graph.today()
    val updater = graph.updater
    val version = graph.version
    val theme = graph.theme.choice
    val categories = graph.repo.categories().stateIn(viewModelScope, WhileSubscribed(5_000), emptyList())

    /** How many things repeat every month. Null until loaded. */
    val repeats = graph.repo.repeats().map { it.size }.stateIn(viewModelScope, WhileSubscribed(5_000), null)

    /** Null until loaded. */
    var hasKey by mutableStateOf<Boolean?>(null)
        private set
    var modelName by mutableStateOf(DEFAULT_MODEL)
        private set

    /** Shown once at the bottom of the screen, then cleared. */
    var message by mutableStateOf<String?>(null)
        private set
    var restoreQuestion by mutableStateOf<String?>(null)
        private set
    private var toRestore: Snapshot? = null

    init { viewModelScope.launch(graph.saving) { loadKey() } }

    suspend fun loadKey() {
        hasKey = graph.keys.key() != null
        modelName = graph.keys.model()
    }

    fun messageShown() { message = null }

    fun chooseTheme(choice: ThemeChoice) = graph.theme.set(choice)

    fun saveKey(value: String?) {
        viewModelScope.launch(graph.saving) {
            try {
                graph.keys.setKey(value)
            } catch (_: GeneralSecurityException) {
                message = "This phone couldn’t store the key"
            } catch (_: ProviderException) {
                message = "This phone couldn’t store the key"
            }
            loadKey()
        }
    }

    fun saveModel(value: String) {
        viewModelScope.launch(graph.saving) {
            graph.keys.setModel(value)
            loadKey()
        }
    }

    /** These give the reason when a name can't be used, or null when it worked. */
    suspend fun addCategory(name: String, direction: Direction) = reason { graph.repo.addCategory(name, direction) }
    suspend fun renameCategory(id: Long, name: String) = reason { graph.repo.renameCategory(id, name) }

    private suspend fun reason(block: suspend () -> Unit): String? =
        try { block(); null } catch (e: IllegalArgumentException) { e.message } catch (_: SQLiteException) { NOT_SAVED }

    fun deleteCategory(id: Long) {
        viewModelScope.launch(graph.saving) { reason { graph.repo.deleteCategory(id) }?.let { message = it } }
    }

    suspend fun backupText(): String = withContext(Dispatchers.Default) { BackupCodec.encode(graph.repo.snapshot()) }

    fun saveBackup(write: (String) -> Unit) {
        viewModelScope.launch(graph.saving) {
            message = try {
                val text = backupText()
                withContext(Dispatchers.IO) { reached { write(text) } }
                "Backup saved"
            } catch (_: IOException) {
                "Couldn’t save the backup"
            }
        }
    }

    /** Goes on with [save] only when there is something to put in the file. */
    fun ifAny(period: ExportPeriod, save: () -> Unit) {
        viewModelScope.launch(graph.saving) {
            if (entriesIn(period, graph.repo.snapshot(), today).isEmpty()) message = "There are no entries to export" else save()
        }
    }

    fun export(period: ExportPeriod, format: ExportFormat, write: (ByteArray) -> Unit) {
        viewModelScope.launch(graph.saving) {
            val all = graph.repo.snapshot()
            val entries = entriesIn(period, all, today)
            message = try {
                val bytes = withContext(Dispatchers.Default) { export(format, entries, all) }
                withContext(Dispatchers.IO) { reached { write(bytes) } }
                "Exported ${entries(entries.size)}"
            } catch (_: IOException) {
                "Couldn’t save the file"
            }
        }
    }

    val voice = graph.choices.voice

    fun chooseVoice(language: VoiceLanguage) = graph.choices.setVoice(language)

    val autoBackup = graph.autoBackup.state

    fun turnOnAutoBackup(place: String) {
        viewModelScope.launch(graph.saving) {
            message = if (graph.autoBackup.turnOn(place)) "Automatic backup is on" else "Couldn’t save there. Try another place."
        }
    }

    fun turnOffAutoBackup() {
        viewModelScope.launch(graph.saving) {
            graph.autoBackup.turnOff()
            message = "Automatic backup is off. Your last copy stays."
        }
    }

    fun openBackup(read: () -> String) {
        viewModelScope.launch(graph.saving) {
            val text = try {
                withContext(Dispatchers.IO) { reached(read) }
            } catch (_: IOException) {
                message = "Couldn’t open that file"
                return@launch
            }
            checkBackup(text)
        }
    }

    /** Checks the file first. Nothing changes until [confirmRestore]. */
    suspend fun checkBackup(text: String) {
        val snapshot = try {
            withContext(Dispatchers.Default) { BackupCodec.decode(text) }
        } catch (_: BadBackupException) {
            message = "This isn’t a money goes brr backup"
            return
        }
        val current = graph.repo.snapshot()
        val now = current.entries.size
        toRestore = snapshot
        restoreQuestion = "Replace ${entries(now)} on this phone with ${snapshot.entries.size} from the backup?" +
            if (current.goals.any { !it.closed }) " Your saving goals are replaced too." else ""
    }

    fun cancelRestore() {
        toRestore = null
        restoreQuestion = null
    }

    suspend fun confirmRestore() {
        val snapshot = toRestore ?: return
        cancelRestore()
        graph.restore(snapshot)
        message = "Restored ${entries(snapshot.entries.size)}"
    }

    fun restore() { viewModelScope.launch(graph.saving) { confirmRestore() } }

    /** What a reset would delete, or null until [askReset] and after an answer. */
    var resetQuestion by mutableStateOf<String?>(null)
        private set

    fun askReset() {
        viewModelScope.launch(graph.saving) {
            val now = graph.repo.snapshot()
            val goals = now.goals.count { !it.closed }
            if (now.entries.isEmpty() && now.goals.isEmpty() && now.total == null && now.repeats.isEmpty() &&
                now.chat?.messages.isNullOrEmpty()
            ) {
                message = "There is nothing to delete"
                return@launch
            }
            val what = listOfNotNull(
                entries(now.entries.size),
                if (goals == 0) null else if (goals == 1) "1 saving goal" else "$goals saving goals",
            ).joinToString(" and ")
            resetQuestion = "This deletes $what, and “your money” and the advice chat start over. " +
                (if (now.repeats.isEmpty()) "" else "Your repeating money stops too. ") + "You can’t undo it. " +
                (if (autoBackup.value.on) "Automatic backup turns off, so its last copy stays as it is. " else "") +
                "To keep a copy, cancel and save a backup first."
        }
    }

    fun cancelReset() { resetQuestion = null }

    fun reset() {
        if (resetQuestion == null) return
        resetQuestion = null
        viewModelScope.launch(graph.saving) {
            graph.reset()
            message = "All records deleted"
        }
    }

    private fun entries(count: Int) = if (count == 1) "1 entry" else "$count entries"
}
