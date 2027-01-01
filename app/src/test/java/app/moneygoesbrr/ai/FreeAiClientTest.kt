package app.moneygoesbrr.ai

import app.moneygoesbrr.model.Chat
import app.moneygoesbrr.model.ChatMessage
import app.moneygoesbrr.model.ChatNotes
import app.moneygoesbrr.testCategories
import java.io.File
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class FreeAiClientTest {
    private val server = MockWebServer()
    private lateinit var client: FreeAiClient

    @Before fun start() {
        server.start()
        val http = OkHttpClient.Builder().callTimeout(500, TimeUnit.MILLISECONDS).build()
        client = FreeAiClient(http, server.url("/")) { "phone-code" }
    }

    @After fun stop() = server.close()

    private val day = LocalDate.of(2026, 12, 25)
    private val memory = Chat(
        listOf(ChatMessage(7, true, "hi", day.minusDays(1)), ChatMessage(8, false, "Hello!", day.minusDays(1))),
        ChatNotes("Wants a laptop.", 6),
    )
    private val used = mutableListOf<Pair<String, JsonObject>>()
    private fun converse(memory: Chat = this.memory) = runBlocking {
        client.converse(ChatRequest("how much was coffee", day, buildJsonObject { put("money_now", "Rp2.100.000") }, memory)) { name, args ->
            used += name to args
            buildJsonObject { put("spent", "Rp40.000") }
        }
    }
    private fun read() = runBlocking { client.read("zorp 10k", testCategories, listOf("Laptop"), day) }
    private fun answer(text: String) = MockResponse(body = """{"text":${JsonPrimitive(text)},"calls":[]}""")
    private val looksUp =
        MockResponse(body = """{"text":"","calls":[{"id":"c1","name":"look_up","arguments":"{\"words\":[\"kopi\"]}"}]}""")

    @Test fun readsALine() {
        server.enqueue(answer("""{"kind":"ENTRIES","entries":[{"description":"zorp","amount":10000,"direction":"OUT","category":"Fun","date":"2026-12-25"}]}"""))
        assertEquals(AiLine(LineKind.ENTRIES, listOf(AiEntry("zorp", 10_000, "OUT", "Fun", "2026-12-25"))), read())
        val request = server.takeRequest()
        assertEquals("/read", request.target)
        assertEquals("phone-code", request.headers["x-phone"])
        val body = request.body!!.utf8()
        assertTrue(listOf("zorp 10k", "Food & drink", "Laptop", "2026-12-25", "friday").all(body::contains))
    }

    @Test fun readsAPicture() {
        server.enqueue(answer("""{"entries":[{"description":"Toko Maju","amount":15000,"direction":"OUT","category":"Fun","date":"2026-12-24"}]}"""))
        val picture = byteArrayOf(-1, -40, -1, 0, 7)
        val found = runBlocking { client.scan(picture, testCategories, day) }
        assertEquals(listOf(AiEntry("Toko Maju", 15_000, "OUT", "Fun", "2026-12-24")), found)
        val request = server.takeRequest()
        assertEquals("/scan", request.target)
        val body = Json.parseToJsonElement(request.body!!.utf8()).jsonObject
        assertEquals(setOf("today", "categories_out", "categories_in", "picture"), body.keys)
        assertEquals("/9j/AAc=", body["picture"]!!.jsonPrimitive.content)
    }

    @Test fun looksThingsUpAsOneQuestion() {
        server.enqueue(looksUp)
        server.enqueue(answer("You spent Rp40.000."))
        assertEquals("You spent Rp40.000.", converse())
        assertEquals("""["kopi"]""", used.single().second["words"].toString())
        val (first, second) = List(2) { server.takeRequest() }
        assertEquals("/chat", first.target)
        assertEquals(first.headers["x-question"], second.headers["x-question"])
        val messages = Json.parseToJsonElement(second.body!!.utf8()).jsonObject["messages"]!!.jsonArray.map { it.jsonObject }
        assertEquals(listOf("user", "assistant", "user", "assistant", "tool"), messages.map { it["role"]!!.jsonPrimitive.content })
        assertTrue(listOf("how much was coffee", "Rp2.100.000", "Wants a laptop.").all(messages[2].toString()::contains))
        assertEquals("c1", messages[4]["id"]!!.jsonPrimitive.content)
        assertTrue(messages[4].toString().contains("Rp40.000"))
    }

    @Test fun stopsLookingThingsUpInTheEnd() {
        repeat(5) { server.enqueue(looksUp) }
        assertEquals(AiProblem.NO_ANSWER, try { converse(); null } catch (e: AiException) { e.problem })
        val last = List(5) { Json.parseToJsonElement(server.takeRequest().body!!.utf8()).jsonObject["last"]!!.jsonPrimitive.content }
        assertEquals(listOf("false", "false", "false", "false", "true"), last)
    }

    @Test fun aLongChatStaysSmallEnough() {
        server.enqueue(answer("Sure."))
        converse(Chat(List(100) { ChatMessage(it + 1L, it % 2 == 0, "m$it", day) }, null))
        val sent = Json.parseToJsonElement(server.takeRequest().body!!.utf8()).jsonObject["messages"]!!.jsonArray
        assertEquals(41, sent.size)
        assertEquals("user", sent.first().jsonObject["role"]!!.jsonPrimitive.content)
    }

    @Test fun makesNotes() {
        server.enqueue(answer("Wants a laptop by April."))
        assertEquals("Wants a laptop by April.", runBlocking { client.summarize(memory) })
        val request = server.takeRequest()
        assertEquals("/notes", request.target)
        assertTrue(request.body!!.utf8().contains("Hello!"))
    }

    @Test fun namesTheProblem() {
        fun problem(response: MockResponse): AiProblem? {
            server.enqueue(response)
            return try { read(); null } catch (e: AiException) { e.problem }
        }
        fun refused(code: Int, reason: String) = problem(MockResponse(code = code, body = """{"error":"$reason"}"""))
        assertEquals(AiProblem.FREE_LIMIT, refused(429, "phone"))
        assertEquals(AiProblem.FREE_USED_UP, refused(429, "everyone"))
        assertEquals(AiProblem.FREE_USED_UP, refused(429, "network"))
        assertEquals(AiProblem.FREE_OFF, refused(503, "off"))
        assertEquals(AiProblem.FREE_BUSY, refused(503, "busy"))
        assertEquals(AiProblem.TOO_LONG, refused(413, "long"))
        assertEquals(AiProblem.FREE_BUSY, problem(MockResponse(code = 429, body = "<html>error 1027</html>")))
        assertEquals(AiProblem.NO_ANSWER, problem(answer("not json")))
        assertEquals(AiProblem.UNREACHABLE, problem(MockResponse(body = "{}")))
        assertEquals(AiProblem.UNREACHABLE, problem(MockResponse.Builder().headersDelay(2, TimeUnit.SECONDS).build()))
    }

    /** Both AIs follow the same rules, so a change to one belongs in the other too. */
    @Test fun theHelperHasTheSameInstructions() {
        val helper = File("../helper/src/prompts.js").readText()
        listOf(GeminiClient.INSTRUCTION, GeminiClient.CHAT, GeminiClient.NOTES, GeminiClient.SCAN).forEach {
            assertTrue(it.lines().first(), helper.contains("`$it`"))
        }
    }

    @Test fun aKeyDecidesWhichAiAnswers() = runBlocking {
        class Named(val name: String) : AiReader {
            override suspend fun read(line: String, categories: List<app.moneygoesbrr.model.Category>, goals: List<String>, today: LocalDate) =
                AiLine(LineKind.QUESTION, emptyList())
            override suspend fun converse(request: ChatRequest, tool: suspend (String, JsonObject) -> JsonObject) = name
            override suspend fun summarize(chat: Chat) = name
            override suspend fun scan(picture: ByteArray, categories: List<app.moneygoesbrr.model.Category>, today: LocalDate) =
                listOf(AiEntry(name, 1, "OUT", "Fun", "$today"))
        }
        suspend fun chosen(key: Boolean, allowed: Boolean) = try {
            ChosenAi({ key }, { allowed }, Named("gemini"), Named("free")).summarize(memory)
        } catch (e: AiException) { e.problem.name }
        assertEquals("gemini", chosen(key = true, allowed = false))
        assertEquals("free", chosen(key = false, allowed = true))
        assertEquals("ASK_FIRST", chosen(key = false, allowed = false))
    }
}
