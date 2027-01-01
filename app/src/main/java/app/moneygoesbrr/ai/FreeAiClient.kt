package app.moneygoesbrr.ai

import app.moneygoesbrr.model.Category
import app.moneygoesbrr.model.Chat
import java.io.IOException
import java.time.LocalDate
import java.util.Base64
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.put
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * The AI for people without a key of their own. It asks the helper in the helper folder, which has the
 * instructions and the daily limits. [phone] is a random code, only used to count the questions of one phone.
 */
class FreeAiClient(
    private val http: OkHttpClient, private val baseUrl: HttpUrl, private val phone: () -> String,
) : AiReader {

    override suspend fun read(
        line: String, categories: List<Category>, goals: List<String>, today: LocalDate,
    ): AiLine {
        val answer = send("read", lineFacts(line, categories, goals, today)).text
        return try {
            json.decodeFromString<ReadLine>(answer).toModel()
        } catch (e: SerializationException) {
            throw AiException(AiProblem.NO_ANSWER, e)
        }
    }

    override suspend fun converse(request: ChatRequest, tool: suspend (String, JsonObject) -> JsonObject): String {
        // The helper counts everything with the same code as one question.
        val question = newCode()
        val messages = request.memory.messages.takeLast(MOST_MESSAGES)
            .mapTo(mutableListOf()) { Message(if (it.mine) "user" else "assistant", it.told()) }
        messages += Message("user", request.told())
        repeat(MOST_ROUNDS) { round ->
            val reply = send("chat", buildJsonObject {
                put("messages", json.encodeToJsonElement(messages))
                put("last", round == MOST_ROUNDS - 1)
            }, question)
            if (reply.calls.isEmpty()) return reply.text
            messages += Message("assistant", reply.text, reply.calls)
            for (call in reply.calls) {
                val args = try {
                    json.parseToJsonElement(call.arguments) as? JsonObject
                } catch (_: SerializationException) {
                    null
                }
                messages += Message("tool", tool(call.name, args ?: JsonObject(emptyMap())).toString(), id = call.id)
            }
        }
        throw AiException(AiProblem.NO_ANSWER)
    }

    override suspend fun summarize(chat: Chat): String = send("notes", chat.told()).text

    override suspend fun scan(picture: ByteArray, categories: List<Category>, today: LocalDate): List<AiEntry> {
        val body = JsonObject(pictureFacts(categories, today) + ("picture" to JsonPrimitive(Base64.getEncoder().encodeToString(picture))))
        val answer = send("scan", body, http = patient).text
        return try {
            json.decodeFromString<ReadPicture>(answer).entries
        } catch (e: SerializationException) {
            throw AiException(AiProblem.NO_ANSWER, e)
        }
    }

    /** A picture takes longer to send. */
    private val patient by lazy { http.newBuilder().callTimeout(http.callTimeoutMillis * 3L, TimeUnit.MILLISECONDS).build() }

    private suspend fun send(
        path: String, body: JsonObject, question: String = newCode(), http: OkHttpClient = this.http,
    ): Reply {
        val request = Request.Builder().url(baseUrl.newBuilder().addPathSegment(path).build())
            .header("x-phone", phone()).header("x-question", question)
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()
        return try {
            runInterruptible(Dispatchers.IO) { send(request, http) }
        } catch (e: IOException) {
            throw AiException(AiProblem.UNREACHABLE, e)
        } catch (e: SerializationException) {
            throw AiException(AiProblem.UNREACHABLE, e)
        }
    }

    private fun send(request: Request, http: OkHttpClient): Reply = http.newCall(request).execute().use { response ->
        val text = response.body.string()
        if (response.isSuccessful) return json.decodeFromString<Reply>(text)
        // Cloudflare itself can also refuse, with a page instead of a reason.
        val reason = try { json.decodeFromString<Refusal>(text).error } catch (_: SerializationException) { "" }
        throw AiException(when (reason) {
            "phone" -> AiProblem.FREE_LIMIT
            "network", "everyone" -> AiProblem.FREE_USED_UP
            "off" -> AiProblem.FREE_OFF
            "long" -> AiProblem.TOO_LONG
            else -> AiProblem.FREE_BUSY
        })
    }

    private fun newCode() = UUID.randomUUID().toString()

    @Serializable private data class Message(
        val role: String, val content: String, val calls: List<Call> = emptyList(), val id: String? = null,
    )
    @Serializable private data class Call(val id: String, val name: String, val arguments: String)
    @Serializable private data class Reply(val text: String, val calls: List<Call> = emptyList())
    @Serializable private data class Refusal(val error: String)

    private companion object {
        /** Enough for all of a chat, unless making notes of it failed for a while. */
        const val MOST_MESSAGES = 40
        val json = Json { ignoreUnknownKeys = true }
    }
}
