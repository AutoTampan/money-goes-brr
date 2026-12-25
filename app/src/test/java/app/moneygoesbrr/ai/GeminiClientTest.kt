package app.moneygoesbrr.ai

import app.moneygoesbrr.testCategories
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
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

    private val facts = buildJsonObject { put("money_now", "Rp2.100.000"); put("money_left_if_spent", "Rp1.800.000") }
    private fun advise() = runBlocking { client.advise("can i buy headphones 300k", facts) }

    @Test fun givesAdvice() {
        server.enqueue(answer("**You can.** You’d have Rp1.800.000 left."))
        assertEquals("You can. You’d have Rp1.800.000 left.", advise())
        val body = server.takeRequest().body!!.utf8()
        assertTrue(body.contains("headphones 300k") && body.contains("Rp2.100.000"))
    }

    @Test fun adviceWithNothingUsableIsAProblem() {
        for (text in listOf("", "Save Rp7.654.321 a day.")) {
            server.enqueue(answer(text))
            assertEquals(AiProblem.NO_ANSWER, try { advise(); null } catch (e: AiException) { e.problem })
        }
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
}
