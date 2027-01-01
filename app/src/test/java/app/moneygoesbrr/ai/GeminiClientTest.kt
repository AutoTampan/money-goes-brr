package app.moneygoesbrr.ai

import app.moneygoesbrr.model.Chat
import app.moneygoesbrr.model.ChatMessage
import app.moneygoesbrr.model.ChatNotes
import app.moneygoesbrr.testCategories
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
import mockwebserver3.SocketEffect
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class GeminiClientTest {
    private val server = MockWebServer()
    private var key: String? = "secret-key"
    private lateinit var client: GeminiClient

    @Before fun start() {
        server.start()
        val http = OkHttpClient.Builder().callTimeout(500, TimeUnit.MILLISECONDS).build()
        client = GeminiClient(http, server.url("/"), { key }, { "some-model" })
    }

    @After fun stop() = server.close()

    private fun read() = runBlocking {
        client.read("zorp 10k", testCategories, listOf("Laptop"), LocalDate.of(2026, 12, 25))
    }

    private fun problem(response: MockResponse): AiProblem? {
        server.enqueue(response)
        return try { read(); null } catch (e: AiException) { e.problem }
    }

    private fun answer(text: String) = MockResponse(body =
        """{"candidates":[{"content":{"parts":[{"text":"thinking","thought":true},{"text":${JsonPrimitive(text)}}]}}]}""")

    @Test fun readsAGoodAnswer() {
        server.enqueue(answer("""{"kind":"ENTRIES","entries":[{"description":"zorp","amount":10000,"direction":"OUT","category":"Fun","date":"2026-12-25"}]}"""))
        assertEquals(AiLine(LineKind.ENTRIES, listOf(AiEntry("zorp", 10_000, "OUT", "Fun", "2026-12-25"))), read())

        val request = server.takeRequest()
        assertEquals("/v1beta/models/some-model:generateContent", request.target)
        assertEquals("secret-key", request.headers["x-goog-api-key"])
        val body = request.body!!.utf8()
        assertTrue(body.contains("zorp 10k") && body.contains("Food & drink") && body.contains("Laptop") && body.contains("2026-12-25"))
        assertFalse(body.contains("secret-key"))
    }

    @Test fun knowsQuestions() {
        server.enqueue(answer("""{"kind":"question","entries":[]}"""))
        assertEquals(AiLine(LineKind.QUESTION, emptyList()), read())
        server.enqueue(answer("""{"kind":"maybe","entries":[]}"""))
        assertEquals(AiLine(LineKind.UNSURE, emptyList()), read())
    }

    private val day = LocalDate.of(2026, 12, 25)
    private val memory = Chat(
        listOf(ChatMessage(7, true, "hi", day.minusDays(1)), ChatMessage(8, false, "Hello!", day.minusDays(1))),
        ChatNotes("Wants a laptop.", 6),
    )
    private val used = mutableListOf<Pair<String, JsonObject>>()
    private fun converse() = runBlocking {
        client.converse(ChatRequest("how much was coffee", day, buildJsonObject { put("money_now", "Rp2.100.000") }, memory)) { name, args ->
            used += name to args
            buildJsonObject { put("spent", "Rp40.000") }
        }
    }
    private fun sent() = Json.parseToJsonElement(server.takeRequest().body!!.utf8()).jsonObject
    private fun JsonObject.contents() = getValue("contents").jsonArray.map { it.jsonObject }

    private val call = """{"functionCall":{"id":"c1","name":"look_up","args":{"words":["coffee","kopi"]}},"thoughtSignature":"sig"}"""
    private fun calls(vararg parts: String) =
        MockResponse(body = """{"candidates":[{"content":{"role":"model","parts":[${parts.joinToString()}]}}]}""")

    @Test fun sendsTheChatAndWhatItRemembers() {
        server.enqueue(answer("Hi again."))
        assertEquals("Hi again.", converse())
        val contents = sent().contents()
        assertEquals(listOf("user", "model", "user"), contents.map { it["role"]!!.jsonPrimitive.content })
        val last = contents.last().toString()
        assertTrue(listOf("how much was coffee", "Rp2.100.000", "Wants a laptop.").all(last::contains))
    }

    @Test fun looksThingsUp() {
        server.enqueue(calls(call, """{"functionCall":{"name":"calculate"}}"""))
        server.enqueue(answer("You spent Rp40.000."))
        assertEquals("You spent Rp40.000.", converse())
        assertEquals(listOf("look_up", "calculate"), used.map { it.first })
        assertEquals("""["coffee","kopi"]""", used.first().second["words"].toString())
        server.takeRequest()
        val (asked, results) = sent().contents().takeLast(2)
        // Gemini refuses its own call without the signature.
        assertEquals(Json.parseToJsonElement(call), asked["parts"]!!.jsonArray.first())
        assertEquals("user", results["role"]!!.jsonPrimitive.content)
        val given = results["parts"]!!.jsonArray.map { it.jsonObject["functionResponse"]!!.jsonObject }
        assertEquals(listOf("look_up", "calculate"), given.map { it["name"]!!.jsonPrimitive.content })
        assertEquals("c1", given.first()["id"]!!.jsonPrimitive.content)
        assertEquals("Rp40.000", given.first()["response"]!!.jsonObject["spent"]!!.jsonPrimitive.content)
    }

    @Test fun stopsLookingThingsUpInTheEnd() {
        repeat(5) { server.enqueue(calls(call)) }
        assertEquals(AiProblem.NO_ANSWER, try { converse(); null } catch (e: AiException) { e.problem })
        assertEquals(5, server.requestCount)
        repeat(4) { assertFalse("toolConfig" in sent()) }
        assertTrue(sent()["toolConfig"].toString().contains("NONE"))
    }

    @Test fun makesNotes() {
        server.enqueue(answer("Wants a laptop by April."))
        assertEquals("Wants a laptop by April.", runBlocking { client.summarize(memory) })
        val body = sent().contents().single().toString()
        assertTrue(body.contains("Wants a laptop.") && body.contains("Hello!"))
    }

    @Test fun noKeySendsNothing() {
        for (missing in listOf(null, "")) {
            key = missing
            val problem = try { read(); null } catch (e: AiException) { e.problem }
            assertEquals(AiProblem.NO_KEY, problem)
        }
        assertEquals(0, server.requestCount)
    }

    @Test fun namesTheProblem() {
        assertEquals(AiProblem.BAD_KEY, problem(MockResponse(code = 401)))
        assertEquals(AiProblem.BAD_KEY, problem(MockResponse(code = 403)))
        assertEquals(AiProblem.BAD_KEY, problem(MockResponse(code = 400,
            body = """{"error":{"message":"API key not valid. Please pass a valid API key."}}""")))
        assertEquals(AiProblem.UNREACHABLE, problem(MockResponse(code = 400, body = "{}")))
        assertEquals(AiProblem.NO_MODEL, problem(MockResponse(code = 404)))
        assertEquals(AiProblem.LIMIT, problem(MockResponse(code = 429)))
        assertEquals(AiProblem.UNREACHABLE, problem(MockResponse(code = 500)))
        assertEquals(AiProblem.UNREACHABLE, problem(answer("not json")))
        assertEquals(AiProblem.UNREACHABLE, problem(MockResponse(body = "{}")))
        assertEquals(AiProblem.UNREACHABLE,
            problem(MockResponse.Builder().onResponseStart(SocketEffect.CloseSocket()).build()))
        assertEquals(AiProblem.UNREACHABLE,
            problem(MockResponse.Builder().headersDelay(2, TimeUnit.SECONDS).build()))
    }

    @Test fun aKeyThatCannotBeSentIsABadKey() {
        key = "ключ"
        assertEquals(AiProblem.BAD_KEY, try { read(); null } catch (e: AiException) { e.problem })
    }

    @Test fun readsAPicture() {
        server.enqueue(answer("""{"entries":[{"description":"Toko Maju","amount":15000,"direction":"OUT","category":"Fun","date":"2026-12-24"}]}"""))
        val found = runBlocking { client.scan(byteArrayOf(-1, -40, -1, 0, 7), testCategories, day) }
        assertEquals(listOf(AiEntry("Toko Maju", 15_000, "OUT", "Fun", "2026-12-24")), found)
        val (picture, facts) = sent().contents().single()["parts"]!!.jsonArray.map { it.jsonObject }
        assertEquals("""{"mimeType":"image/jpeg","data":"/9j/AAc="}""", picture["inlineData"].toString())
        assertTrue(facts.toString().contains("2026-12-25") && facts.toString().contains("Food & drink"))
    }

    private fun divide() = runBlocking { client.divide(buildJsonObject { put("salary", "Rp5.000.000") }) }

    @Test fun dividesASalary() {
        server.enqueue(answer("""{"parts":[{"name":"Fun","amount":500000,"kind":"SPEND","categories":["Fun"],"goal":"","why":"Less."}],"message":""}"""))
        assertEquals(AiPlan(listOf(AiPart("Fun", 500_000, "SPEND", listOf("Fun"), "", "Less."))), divide())
        val sent = sent().toString()
        assertTrue(sent.contains("Rp5.000.000") && sent.contains("APPLICATION_JSON"))
        server.enqueue(answer("no plan"))
        val problem = try { divide(); null } catch (e: AiException) { e.problem }
        assertEquals(AiProblem.NO_ANSWER, problem)
    }
}
