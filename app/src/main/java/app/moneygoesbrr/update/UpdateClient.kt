package app.moneygoesbrr.update

import java.io.File
import java.io.IOException
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

/** What `updates/latest.json` in the repository says. tools/publish_update.sh writes it. */
@Serializable
data class AppUpdate(
    val versionCode: Long,
    val versionName: String,
    val file: String,
    val size: Long,
    val sha256: String,
    val notes: String = "",
)

/** Both throw [IOException] when it doesn't work. */
interface UpdateSource {
    suspend fun latest(): AppUpdate
    suspend fun download(update: AppUpdate, to: File, progress: (Float) -> Unit)
}

/** Reads the `updates` folder at [folder], which must end with a slash. */
class UpdateClient(private val http: OkHttpClient, private val folder: HttpUrl) : UpdateSource {

    override suspend fun latest(): AppUpdate = runInterruptible(Dispatchers.IO) {
        get("latest.json").use { response ->
            try {
                json.decodeFromString<AppUpdate>(response.body.string())
            } catch (e: SerializationException) {
                throw IOException("Unreadable latest.json", e)
            }
        }
    }

    override suspend fun download(update: AppUpdate, to: File, progress: (Float) -> Unit) {
        // The file always comes from the same folder, whatever latest.json says.
        if (!fileName.matches(update.file)) throw IOException("Unexpected file name")
        runInterruptible(Dispatchers.IO) {
            val digest = MessageDigest.getInstance("SHA-256")
            var done = 0L
            get(update.file).use { response ->
                val input = response.body.byteStream()
                to.outputStream().use { out ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        done += count
                        if (done > update.size) throw IOException("The file is too big")
                        digest.update(buffer, 0, count)
                        out.write(buffer, 0, count)
                        progress(done.toFloat() / update.size)
                    }
                }
            }
            val sum = digest.digest().joinToString("") { "%02x".format(it) }
            if (done != update.size || !sum.equals(update.sha256, ignoreCase = true)) {
                throw IOException("The file is damaged")
            }
        }
    }

    private fun get(name: String): Response {
        val url = folder.newBuilder().addPathSegment(name).build()
        val response = http.newCall(Request.Builder().url(url).build()).execute()
        if (!response.isSuccessful) {
            response.close()
            throw IOException("HTTP ${response.code}")
        }
        return response
    }

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
        val fileName = Regex("[A-Za-z0-9][A-Za-z0-9._-]*\\.apk")
    }
}
