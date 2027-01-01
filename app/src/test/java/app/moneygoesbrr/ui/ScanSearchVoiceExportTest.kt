package app.moneygoesbrr.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.activity.result.ActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.TakePicture
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.moneygoesbrr.FakePhone
import app.moneygoesbrr.TODAY
import app.moneygoesbrr.TestApp
import app.moneygoesbrr.ai.AiEntry
import app.moneygoesbrr.ai.AiException
import app.moneygoesbrr.ai.AiProblem
import app.moneygoesbrr.data.VoiceLanguage
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScanSearchVoiceExportTest {
    @get:Rule val compose = createComposeRule()
    private val app = TestApp(compose)
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val receipt = File("../helper/test/pictures/receipt.jpg")
    private val gallery = FakePhone { contract, _ -> if (contract is PickVisualMedia) Uri.fromFile(receipt) else error("$contract") }

    private fun tap(text: String) = compose.onNode(hasText(text) and hasClickAction()).performClick()
    private fun press(description: String) = compose.onNodeWithContentDescription(description).performClick()
    private fun willFind(vararg entries: AiEntry) { app.ai.scan = { entries.toList() } }
    private val shop = AiEntry("Toko Maju", 30_500, "OUT", "Shopping", "2026-12-24")
    private fun scan(source: String = "Choose a picture") {
        press("Scan a receipt")
        app.waitForText(source)
        tap(source)
    }

    @Test fun aPictureIsSavedOnlyAfterACheck() {
        willFind(shop, AiEntry("Budi", 150_000, "IN", "Other", "2026-12-24"))
        app.start(gallery)
        press("Scan a receipt")
        app.waitForText("Let the AI read your pictures?")
        tap("OK, use it")
        app.waitForText("Choose a picture")
        tap("Choose a picture")
        app.waitForText("Found in your picture")
        assertTrue(app.entries.isEmpty())
        assertEquals(1, app.ai.pictures.size)
        compose.onNodeWithText("Save 2 entries").assertExists()
        compose.onNodeWithText("Budi").performScrollTo().performClick()
        app.waitForText("Save 1 entry")
        tap("Save 1 entry")
        app.waitForText("Saved 1 entry")
        assertEquals("Toko Maju" to 30_500L, app.entries.single().let { it.description to it.amount })
        app.waitUntilGone("Found in your picture")
        compose.onNodeWithText("Undo").performScrollTo().performClick()
        app.waitFor { app.entries.isEmpty() }
        // Asked once.
        scan()
        app.waitForText("Found in your picture")
        compose.onNodeWithText("Don’t save").performScrollTo().performClick()
        app.waitUntilGone("Found in your picture")
        assertTrue(app.entries.isEmpty())
    }

    @Test fun refusingSendsNothing() {
        app.start(gallery)
        press("Scan a receipt")
        app.waitForText("Let the AI read your pictures?")
        tap("Cancel")
        app.waitUntilGone("Let the AI read your pictures?")
        compose.onNodeWithText("Choose a picture").assertDoesNotExist()
        assertTrue(app.ai.pictures.isEmpty())
    }

    @Test fun aPhotoIsDeletedAfterwards() {
        app.graph.choices.allowScan(google = false)
        willFind(shop)
        app.start(FakePhone { contract, input ->
            assertTrue(contract is TakePicture)
            context.contentResolver.openOutputStream(input as Uri)!!.use { it.write(receipt.readBytes()) }
            true
        })
        scan("Take a photo")
        app.waitForText("Found in your picture")
        assertFalse(File(context.cacheDir, "pictures/receipt.jpg").exists())
    }

    @Test fun aFailedPictureCanBeTriedAgain() {
        app.graph.choices.allowScan(google = false)
        app.ai.scan = { throw AiException(AiProblem.UNREACHABLE) }
        app.start(gallery)
        scan()
        app.waitForText("Try again")
        willFind(shop)
        tap("Try again")
        app.waitForText("Found in your picture")
        assertEquals(2, app.ai.pictures.size)
    }

    @Test fun aPictureWithoutMoneySaysSo() {
        app.graph.choices.allowScan(google = false)
        willFind()
        app.start(gallery)
        scan()
        app.waitForText("No money found in that picture")
    }

    @Test fun aKnownEntryIsNotChosen() {
        app.graph.choices.allowScan(google = false)
        app.record("coffee 15k")
        willFind(AiEntry("Kopi", 15_000, "OUT", "Food & drink", "$TODAY"))
        app.start(gallery)
        scan()
        app.waitForText("Already recorded?")
        compose.onNodeWithText("Save 0 entries").assertIsNotEnabled()
    }

    private val asked = mutableListOf<Intent>()
    private fun hears(text: String?) = FakePhone { _, input ->
        asked += input as Intent
        if (text == null) ActivityResult(Activity.RESULT_CANCELED, null)
        else ActivityResult(Activity.RESULT_OK, Intent().putStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS, arrayListOf(text)))
    }

    @Test fun voiceFillsTheBox() {
        app.start(hears("kopi lima belas ribu"))
        press("Say it")
        app.waitForText("Indonesian")
        tap("Indonesian")
        app.waitForText("kopi 15.000")
        assertEquals("id-ID", asked.single().getStringExtra(RecognizerIntent.EXTRA_LANGUAGE))
        assertTrue(app.entries.isEmpty())
        press("Add")
        app.waitFor { app.entries.size == 1 }
        assertEquals(15_000, app.entries.single().amount)
        // Asked once.
        press("Say it")
        app.waitFor { asked.size == 2 }
    }

    @Test fun voiceAlsoAsksForAdvice() {
        app.graph.choices.setVoice(VoiceLanguage.ENGLISH)
        app.start(hears("can I buy shoes for three hundred thousand"))
        tap("Advice")
        press("Say it")
        app.waitForText("can I buy shoes for 300.000")
        compose.onNodeWithContentDescription("Ask").assertExists()
    }

    @Test fun aPhoneThatCannotListenSaysSo() {
        app.graph.choices.setVoice(VoiceLanguage.ENGLISH)
        app.start(FakePhone { _, _ -> throw ActivityNotFoundException() })
        press("Say it")
        app.waitForText("This phone can’t listen here. Try the microphone on your keyboard.")
    }

    @Test fun searchLooksInEveryMonth() {
        app.record("coffee 15k, parking 5k")
        app.today = TODAY.minusMonths(2)
        app.record("Coffee beans 90k")
        app.today = TODAY
        app.start()
        tap("History")
        app.waitForText("parking")
        fun search(text: String) = app.field("Search all your entries").performTextReplacement(text)
        search("coffee")
        app.waitForText("2 entries, Rp105.000 spent")
        compose.onNodeWithText("25 October").assertExists()
        compose.onNodeWithText("parking").assertDoesNotExist()
        search("15.000")
        app.waitForText("1 entry, Rp15.000 spent")
        search("transport")
        app.waitForText("1 entry, Rp5.000 spent")
        search("zebra")
        app.waitForText("Nothing found for “zebra”", substring = true)
        press("Clear search")
        app.waitForText("Today, Friday 25")
    }

    private fun openExport() {
        press("Settings")
        app.waitForText("Export to Excel or CSV")
        compose.onNodeWithText("Export to Excel or CSV").performClick()
        app.waitForText("Save file")
    }

    @Test fun exportsAFile() {
        app.record("coffee 15k")
        val file = File(context.cacheDir, "out")
        val names = mutableListOf<Any?>()
        app.start(FakePhone { contract, input ->
            assertTrue(contract is CreateDocument)
            names += input
            file.writeText("")
            Uri.fromFile(file)
        })
        openExport()
        tap("Save file")
        app.waitForText("Exported 1 entry")
        assertEquals("PK", file.readText().take(2))
        tap("CSV")
        tap("All")
        tap("Save file")
        app.waitFor { names.size == 2 && file.readText().contains("coffee") }
        assertEquals(listOf("money-goes-brr-2026-12.xlsx", "money-goes-brr-all.csv"), names)
    }

    @Test fun nothingToExport() {
        app.start(FakePhone { _, _ -> error("No file is needed") })
        openExport()
        tap("Save file")
        app.waitForText("There are no entries to export")
    }
}
