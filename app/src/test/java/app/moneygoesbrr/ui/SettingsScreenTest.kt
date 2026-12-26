package app.moneygoesbrr.ui

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.moneygoesbrr.backup.BackupCodec
import app.moneygoesbrr.data.ThemeChoice
import app.moneygoesbrr.ui.settings.SettingsViewModel
import kotlinx.coroutines.runBlocking
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.moneygoesbrr.TODAY
import app.moneygoesbrr.TestApp
import app.moneygoesbrr.advice.AlertKind
import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.model.MoveDraft
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class SettingsScreenTest {
    @get:Rule val compose = createComposeRule()
    private val app = TestApp(compose)

    private fun openSettings() {
        app.start()
        compose.onNodeWithContentDescription("Settings").performClick()
        app.waitForText("Theme")
    }

    private fun openPage(row: String, ready: String) {
        openSettings()
        tap(row)
        app.waitForText(ready)
    }

    private fun openCategories() = openPage("Categories", "Fun")
    private fun openKey() = openPage("AI", "Add key")
    private fun openRecords() = openPage("Backup and reset", "Delete all records")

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

    @Test fun offersTheWidgetWhereThePhoneCanAddIt() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        shadowOf(AppWidgetManager.getInstance(context)).setRequestPinAppWidgetSupported(true)
        openSettings()
        compose.onNodeWithText("Add home screen widget").performScrollTo().assertHasClickAction()
    }

    @Test fun renamesACategory() {
        openCategories()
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
        openCategories()
        tap("Fun")
        tap("Delete")
        app.waitForText("Its entries will move to Other.")
        tap("Delete")
        app.waitUntilGone("Fun")
    }

    @Test fun otherCannotBeOpened() {
        openCategories()
        compose.onAllNodesWithText("Other").onFirst().assertHasNoClickAction()
    }

    @Test fun addsACategory() {
        openCategories()
        tap("Add category")
        app.field("Name").performTextInput("Pets")
        tap("Save")
        app.waitForText("Pets")
    }

    @Test fun savesTheKeyWithoutShowingIt() {
        openKey()
        tap("Add key")
        app.field("Gemini key").performTextInput("my-secret")
        tap("Save")
        app.waitForText("The app uses Gemini, with your own key.", substring = true)
        assertEquals("my-secret", runBlocking { app.graph.keys.key() })
        compose.onNodeWithText("my-secret", substring = true).assertDoesNotExist()
        tap("Change key")
        compose.onNodeWithText("Save").assertIsNotEnabled()
        tap("Remove")
        app.waitForText("Add key")
        assertEquals(null, runBlocking { app.graph.keys.key() })
    }

    @Test fun theListSaysHowThingsAreSet() {
        openPage("AI", "Add key")
        tap("Add key")
        app.field("Gemini key").performTextInput("my-secret")
        tap("Save")
        app.waitForText("Change key")
        compose.onNodeWithContentDescription("Back").performClick()
        app.waitForText("Gemini")
        app.waitForText("9") // Categories.
        compose.onNodeWithText("None").assertExists() // Repeating money.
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

    @Test fun resetAsksThenDeletesEveryRecord() {
        app.record("gaji 5jt, coffee 15k")
        runBlocking {
            val goal = app.graph.repo.saveGoal(0, "Laptop", 1_000_000, null)
            app.graph.repo.save(emptyList(), listOf(MoveDraft(goal, 100_000, TODAY)))
            app.graph.repo.setTotal(2_000_000, TODAY)
            app.graph.repo.addCategory("Pets", Direction.OUT)
            app.graph.keys.setKey("my-secret")
            app.graph.choices.closeAlert(AlertKind.OVER_HALF, YearMonth.from(TODAY))
        }
        openRecords()
        tap("Delete all records")
        app.waitForText("This deletes 2 entries and 1 saving goal", substring = true)
        tap("Cancel")
        app.waitUntilGone("Delete all")
        assertEquals(2, app.entries.size)

        tap("Delete all records")
        app.waitForText("Delete all")
        tap("Delete all")
        app.waitForText("All records deleted")
        val left = runBlocking { app.graph.repo.snapshot() }
        assertEquals(emptyList<Any>(), left.entries + left.goals + left.moves)
        assertEquals(null, left.total)
        assertEquals(null, runBlocking { app.graph.repo.money().first() })
        assertEquals(true, left.categories.any { it.name == "Pets" })
        assertEquals("my-secret", runBlocking { app.graph.keys.key() })
        assertEquals(emptySet<Any>(), runBlocking { app.graph.choices.closedAlerts(YearMonth.from(TODAY)).first() })
    }

    @Test fun resetAlsoClearsTheMainPage() {
        app.start()
        app.add("coffee 15k, parking")
        app.waitForText("How much was “parking”?")
        compose.onNodeWithContentDescription("Settings").performClick()
        app.waitForText("Theme")
        tap("Backup and reset")
        app.waitForText("Delete all records")
        tap("Delete all records")
        app.waitForText("Delete all")
        tap("Delete all")
        app.waitForText("All records deleted")
        compose.onNodeWithContentDescription("Back").performClick()
        app.waitForText("Theme")
        compose.onNodeWithContentDescription("Back").performClick()
        app.waitForSpent("Rp0")
        app.waitUntilGone("How much was “parking”?")
        app.waitUntilGone("coffee")
    }

    @Test fun resetWithNothingToDelete() {
        openRecords()
        tap("Delete all records")
        app.waitForText("There is nothing to delete")
        compose.onNodeWithText("Delete all").assertDoesNotExist()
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
