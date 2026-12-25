package app.moneygoesbrr.ui

import app.moneygoesbrr.backup.BackupCodec
import app.moneygoesbrr.data.ThemeChoice
import app.moneygoesbrr.ui.settings.SettingsViewModel
import kotlinx.coroutines.runBlocking
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.moneygoesbrr.TestApp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsScreenTest {
    @get:Rule val compose = createComposeRule()
    private val app = TestApp(compose)

    private fun openSettings() {
        app.start()
        compose.onNodeWithContentDescription("Settings").performClick()
        app.waitForText("Theme")
        app.waitForText("Fun")
    }

    private fun tap(text: String) {
        val node = compose.onNodeWithText(text)
        runCatching { node.performScrollTo() }
        node.performClick()
    }

    @Test fun changesTheTheme() {
        openSettings()
        tap("Light")
        compose.onNodeWithText("Light").assertIsSelected()
        assertEquals(ThemeChoice.LIGHT, app.graph.theme.choice.value)
    }

    @Test fun renamesACategory() {
        openSettings()
        tap("Fun")
        app.field("Name").performTextReplacement("bills")
        tap("Save")
        app.waitForText("You already have bills")
        app.field("Name").performTextReplacement("Hobbies")
        tap("Save")
        app.waitForText("Hobbies")
        app.waitUntilGone("Fun")
    }

    @Test fun deletesACategoryAfterAsking() {
        openSettings()
        tap("Fun")
        tap("Delete")
        app.waitForText("Its entries will move to Other.")
        tap("Delete")
        app.waitUntilGone("Fun")
    }

    @Test fun otherCannotBeOpened() {
        openSettings()
        compose.onAllNodesWithText("Other").onFirst().assertHasNoClickAction()
    }

    @Test fun addsACategory() {
        openSettings()
        compose.onNodeWithContentDescription("Add category").performScrollTo().performClick()
        app.field("Name").performTextInput("Pets")
        tap("Save")
        app.waitForText("Pets")
    }

    @Test fun savesTheKeyWithoutShowingIt() {
        openSettings()
        tap("Add")
        app.field("Gemini key").performTextInput("my-secret")
        tap("Save")
        app.waitForText("Key saved.", substring = true)
        assertEquals("my-secret", runBlocking { app.graph.keys.key() })
        compose.onNodeWithText("my-secret", substring = true).assertDoesNotExist()
        tap("Change")
        compose.onNodeWithText("Save").assertIsNotEnabled()
        tap("Remove")
        app.waitForText("Add")
        assertEquals(null, runBlocking { app.graph.keys.key() })
    }

    @Test fun restoreAsksFirst() {
        app.record("coffee 15k, parking 5k")
        val model = SettingsViewModel(app.graph)
        val backup = runBlocking { model.backupText() }
        app.record("lunch 20k")
        runBlocking { model.checkBackup(backup) }
        assertEquals("Replace 3 entries on this phone with 2 from the backup?", model.restoreQuestion)
        assertEquals(3, app.entries.size)
        runBlocking { model.confirmRestore() }
        assertEquals(2, app.entries.size)
    }

    @Test fun badFileKeepsRecords() {
        app.record("coffee 15k")
        runBlocking { app.graph.keys.setKey("my-secret") }
        val model = SettingsViewModel(app.graph)
        runBlocking { model.checkBackup("hello") }
        assertEquals(null, model.restoreQuestion)
        assertEquals("This isn’t a money goes brr backup", model.message)
        assertEquals(1, app.entries.size)
        assertEquals(false, runBlocking { model.backupText() }.contains("my-secret"))
        assertEquals(1, BackupCodec.decode(runBlocking { model.backupText() }).entries.size)
    }
}
