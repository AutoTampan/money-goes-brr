package app.moneygoesbrr.update

import java.io.File
import java.io.IOException
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class UpdateClientTest {
    @get:Rule val folder = TemporaryFolder()
    private val server = MockWebServer()
    private lateinit var client: UpdateClient

    // SHA-256 of "hello".
    private val hello = AppUpdate(
        4, "1.3", "money-goes-brr-1.3.apk", 5, "2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824",
    )

    @Before fun start() {
        server.start()
        client = UpdateClient(OkHttpClient(), server.url("/main/updates/"))
    }

    @After fun stop() = server.close()

    private fun latest() = runBlocking { client.latest() }

    private fun download(update: AppUpdate, body: String): String {
        server.enqueue(MockResponse(body = body))
        val file = File(folder.root, "update.apk")
        val seen = mutableListOf<Float>()
        runBlocking { client.download(update, file) { seen += it } }
        assertEquals(1f, seen.last())
        return file.readText()
    }

    @Test fun readsTheNewestVersion() {
        server.enqueue(MockResponse(body = """{"versionCode":4,"versionName":"1.3","file":"money-goes-brr-1.3.apk",
            "size":5,"sha256":"${hello.sha256}","notes":"","later":true}"""))
        assertEquals(hello, latest())
        assertEquals("/main/updates/latest.json", server.takeRequest().target)
    }

    @Test fun missingOrUnreadableIsAProblem() {
        server.enqueue(MockResponse(code = 404))
        assertThrows(IOException::class.java) { latest() }
        server.enqueue(MockResponse(body = "<html>"))
        assertThrows(IOException::class.java) { latest() }
    }

    @Test fun downloads() {
        assertEquals("hello", download(hello, "hello"))
        assertEquals("/main/updates/money-goes-brr-1.3.apk", server.takeRequest().target)
    }

    @Test fun refusesADamagedFile() {
        for (body in listOf("hellO", "hell", "hello there")) {
            assertThrows(IOException::class.java) { download(hello, body) }
        }
    }

    @Test fun refusesAFileFromSomewhereElse() {
        for (name in listOf("../../x.apk", "https://example.com/x.apk", "x.txt", "..apk")) {
            assertThrows(IOException::class.java) { download(hello.copy(file = name), "hello") }
        }
        assertEquals(0, server.requestCount)
    }
}
