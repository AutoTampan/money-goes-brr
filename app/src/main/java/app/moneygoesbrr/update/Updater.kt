package app.moneygoesbrr.update

import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class Step { OFFERED, NEEDS_PERMISSION, DOWNLOADING, INSTALLING, DOWNLOAD_FAILED, INSTALL_FAILED }

sealed interface UpdateState {
    data object NotChecked : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data object CheckFailed : UpdateState

    /** [closed] hides it on the main screen until the app starts again. Settings still shows it. */
    data class Ready(
        val update: AppUpdate, val step: Step = Step.OFFERED, val progress: Float = 0f, val closed: Boolean = false,
    ) : UpdateState
}

enum class InstallResult { NEEDS_CONFIRMATION, CANCELLED, FAILED }

/** Hands a downloaded file to Android. The result comes back through [Updater.onInstall]. */
interface UpdateInstaller {
    /** Whether the person lets this app install updates. Android asks for that once. */
    fun allowed(): Boolean
    fun askPermission()

    /** Throws [IOException] when Android doesn't take the file. */
    suspend fun install(file: File)
}

/**
 * Looks for a newer version and installs it when the person taps Update.
 * Use it on the main thread. Without a [source], it never finds anything.
 */
class Updater(
    private val source: UpdateSource?,
    private val installer: UpdateInstaller,
    private val installed: Long,
    private val file: File,
    private val scope: CoroutineScope,
    private val clock: () -> Long,
) {
    private val now = MutableStateFlow<UpdateState>(UpdateState.NotChecked)
    val state: StateFlow<UpdateState> = now.asStateFlow()

    private var job: Job? = null
    private var checkedAt: Long? = null
    private var confirming = false

    /** Call when the app comes to the front. */
    fun onOpen() {
        val ready = now.value as? UpdateState.Ready
        when {
            ready?.step == Step.NEEDS_PERMISSION -> if (installer.allowed()) update()
            // Android's question can be swiped away without telling the app, so offer the button again.
            ready?.step == Step.INSTALLING -> if (confirming) step(Step.OFFERED)
            checkedAt.let { it == null || clock() - it >= CHECK_EVERY_MS } -> check()
        }
    }

    fun check() {
        if (job?.isActive == true) return
        val source = source ?: run { now.value = UpdateState.UpToDate; return }
        val before = now.value
        if (before is UpdateState.Ready && before.step == Step.INSTALLING) return
        if (before !is UpdateState.Ready) now.value = UpdateState.Checking
        job = scope.launch {
            now.value = try {
                val latest = source.latest()
                checkedAt = clock()
                when {
                    latest.versionCode <= installed -> UpdateState.UpToDate
                    before is UpdateState.Ready && before.update == latest -> before
                    else -> UpdateState.Ready(latest)
                }
            } catch (_: IOException) {
                before as? UpdateState.Ready ?: UpdateState.CheckFailed
            }
        }
    }

    fun close() {
        (now.value as? UpdateState.Ready)?.let { now.value = it.copy(closed = true) }
    }

    fun update() {
        val ready = now.value as? UpdateState.Ready ?: return
        val source = source ?: return
        if (ready.step == Step.DOWNLOADING || ready.step == Step.INSTALLING) return
        if (!installer.allowed()) {
            step(Step.NEEDS_PERMISSION)
            return
        }
        job?.cancel()
        confirming = false
        now.value = ready.copy(step = Step.DOWNLOADING, progress = 0f)
        job = scope.launch {
            try {
                source.download(ready.update, file) { done ->
                    // Keeps "closed" if the person closes the card meanwhile. This runs on the download thread.
                    now.update { if (it is UpdateState.Ready) it.copy(progress = done) else it }
                }
            } catch (_: IOException) {
                file.delete()
                step(Step.DOWNLOAD_FAILED)
                return@launch
            }
            step(Step.INSTALLING)
            try {
                installer.install(file)
            } catch (_: IOException) {
                step(Step.INSTALL_FAILED)
            } finally {
                file.delete()
            }
        }
    }

    fun askPermission() = installer.askPermission()

    /** When the update works, Android closes the app, so there is no result for that. */
    fun onInstall(result: InstallResult) {
        when (result) {
            InstallResult.NEEDS_CONFIRMATION -> confirming = true
            InstallResult.CANCELLED -> step(Step.OFFERED)
            InstallResult.FAILED -> step(Step.INSTALL_FAILED)
        }
    }

    private fun step(step: Step) {
        (now.value as? UpdateState.Ready)?.let { now.value = it.copy(step = step) }
    }

    private companion object { const val CHECK_EVERY_MS = 6 * 60 * 60 * 1000L }
}
