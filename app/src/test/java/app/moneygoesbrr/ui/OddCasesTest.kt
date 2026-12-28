package app.moneygoesbrr.ui

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.moneygoesbrr.TestApp
import app.moneygoesbrr.backup.BackupCodec
import app.moneygoesbrr.ui.settings.SettingsViewModel
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Things that happen rarely, and must not lose records or close the app. */
@RunWith(AndroidJUnit4::class)
class OddCasesTest {
    @get:Rule val compose = createComposeRule()
    private val app = TestApp(compose)

    @Test fun restoringForgetsQuestionsAboutTheOldRecords() {
        val backup = runBlocking { BackupCodec.encode(app.graph.repo.snapshot()) }
        app.start()
        app.add("lunch")
        app.waitForText("How much was “lunch”?")
        val settings = SettingsViewModel(app.graph)
        runBlocking {
            settings.checkBackup(backup)
            settings.confirmRestore()
        }
        app.waitUntilGone("How much was “lunch”?")
    }

    @Test fun anErrorInAnotherAppDoesNotCloseThisOne() {
        val settings = SettingsViewModel(app.graph)
        settings.saveBackup { throw IllegalStateException("Drive is confused") }
        app.waitFor { settings.message == "Couldn’t save the backup" }
        settings.messageShown()
        settings.openBackup { throw UnsupportedOperationException() }
        app.waitFor { settings.message == "Couldn’t open that file" }
    }

    @Test fun historyFollowsTheCalendar() {
        app.record("coffee 15k")
        app.start()
        compose.onNodeWithText("History").performClick()
        app.waitForText("December 2026")
        compose.onNodeWithContentDescription("Home").performClick()
        app.today = LocalDate.of(2027, 1, 1)
        app.add("tea 5k")
        app.waitForText("January 2027")
        compose.onNodeWithText("History").performClick()
        app.waitForText("Today, Friday 1")
    }

    @Test fun historyDropsTheFilterOfADeletedCategory() {
        app.record("coffee 15k, parking 5k")
        app.start()
        compose.onNodeWithText("History").performClick()
        app.waitForText("parking")
        compose.onAllNodesWithText("Transport").onFirst().performClick()
        app.waitUntilGone("coffee")
        runBlocking { app.graph.repo.deleteCategory(2) }
        app.waitForText("coffee")
        app.waitForText("parking")
    }

    @Test fun hugeAmountsAddUp() {
        app.start()
        repeat(3) { app.record("coffee 999999999999") }
        app.record("got paid 999999999999")
        app.waitForText("-Rp2.999.999.999.997 spent")
        assertTrue(app.entries.all { it.amount == 999_999_999_999 })
    }

    /** "Rp1.380.000" without its last zero looks like another amount. */
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w384dp-h800dp-xhdpi")
    @Test fun largeTextDoesNotCutOffAmounts() {
        RuntimeEnvironment.setFontScale(2f)
        app.record("rent 1380000")
        app.record("shoes 320k")
        app.start()
        app.waitForText("Rp1.380.000")
        val amounts = compose.onAllNodes(hasText("Rp", substring = true), useUnmergedTree = true).fetchSemanticsNodes()
        assertTrue(amounts.size > 3)
        amounts.forEach { node ->
            val layouts = mutableListOf<TextLayoutResult>()
            node.config[SemanticsActions.GetTextLayoutResult].action!!(layouts)
            val text = layouts.single()
            // Real letters, so the end of a line shows if it fits in its place.
            assertTrue("${text.layoutInput.text}", text.lineCount == 1 && text.getLineRight(0) <= text.size.width + 1)
        }
    }
}
