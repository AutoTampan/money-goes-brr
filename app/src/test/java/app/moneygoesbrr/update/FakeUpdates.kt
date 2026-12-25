package app.moneygoesbrr.update

import java.io.File
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope

/** An [Updater] for version code 3, with a pretend server and a pretend phone. */
class FakeUpdates(folder: File, scope: CoroutineScope) : UpdateSource, UpdateInstaller {
    var latest = update(3)
    var online = true
    var allowed = true
    var accepts = true
    var time = 0L
    var checks = 0
    var asked = 0
    val installs = mutableListOf<String>()

    /** Set it to hold the download until it completes. */
    var download: CompletableDeferred<Unit>? = null

    val file = File(folder, "test-update.apk")
    val updater = Updater(this, this, 3, file, scope) { time }

    override suspend fun latest(): AppUpdate {
        checks++
        if (!online) throw IOException()
        return latest
    }

    override suspend fun download(update: AppUpdate, to: File, progress: (Float) -> Unit) {
        if (!online) throw IOException()
        progress(0.4f)
        download?.await()
        to.writeText(update.versionName)
    }

    override fun allowed() = allowed
    override fun askPermission() { asked++ }
    override suspend fun install(file: File) {
        if (!accepts) throw IOException()
        installs += file.readText()
    }

    companion object {
        fun update(code: Long) = AppUpdate(code, "1.${code - 1}", "money-goes-brr-1.${code - 1}.apk", 5, "", "Saving goals.")
    }
}
