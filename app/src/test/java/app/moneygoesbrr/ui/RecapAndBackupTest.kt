package app.moneygoesbrr.ui

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.moneygoesbrr.TODAY
import app.moneygoesbrr.TestApp
import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.model.Draft
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RecapAndBackupTest {
    @get:Rule val compose = createComposeRule()
    private val app = TestApp(compose)

    private fun spend(amount: Long, key: String, day: LocalDate) = runBlocking {
        val category = app.graph.repo.snapshot().categories.first { it.builtInKey == key }
        app.graph.repo.add(listOf(Draft(amount, Direction.OUT, key, category.id, day)))
    }

    private fun twoMonths() {
        spend(200_000, "food", LocalDate.of(2026, 11, 2))
        spend(300_000, "food", TODAY)
        spend(50_000, "fun", TODAY)
    }

    @Test fun aNewMonthStartsWithTheRecapOfTheLast() {
        twoMonths()
        app.today = LocalDate.of(2027, 1, 1)
        app.start()
        app.waitForText("December recap")
        compose.onNodeWithText("You spent Rp350.000").assertExists()
        compose.onNodeWithText("Rp150.000 more than in November").assertExists()
        compose.onNodeWithText("+Rp100.000").assertExists()
        compose.onNodeWithContentDescription("Close recap").performClick()
        app.waitUntilGone("December recap")
        // It stays on the page of its own month.
        compose.onNodeWithContentDescription("Previous month").performClick()
        app.waitForText("December recap")
        compose.onNodeWithContentDescription("Close recap").assertDoesNotExist()
    }

    @Test fun seeMonthOpensTheMonth() {
        twoMonths()
        app.today = LocalDate.of(2027, 1, 7)
        app.start()
        app.waitForText("See month")
        compose.onNodeWithText("See month").performClick()
        app.waitForText("December 2026")
        app.waitUntilGone("See month")
        compose.onNodeWithText("December recap").assertExists()
    }

    @Test fun theRecapLeavesAfterAWeek() {
        twoMonths()
        app.today = LocalDate.of(2027, 1, 8)
        app.start()
        app.waitForText("Nothing recorded yet")
        compose.onNodeWithText("December recap").assertDoesNotExist()
    }

    @Test fun settingsShowTheAutomaticBackup() {
        app.record("coffee 15k")
        runBlocking { app.graph.autoBackup.turnOn("phone") }
        app.start()
        compose.onNodeWithContentDescription("Settings").performClick()
        app.waitForText("Automatic")
        compose.onNodeWithText("Backup and reset").performClick()
        app.waitForText("Last copy: ", substring = true)
        compose.onNodeWithText("This copy is on this phone", substring = true).assertExists()
        compose.onNodeWithText("Turn off").performClick()
        app.waitForText("Choose a place")
        assertFalse(app.graph.autoBackup.state.value.on)
    }

    @Test fun aResetLeavesTheLastCopyAlone() {
        app.record("coffee 15k")
        runBlocking {
            app.graph.autoBackup.turnOn("drive")
            app.graph.reset()
            app.graph.autoBackup.update().let { app.waitFor { it.isCompleted } }
        }
        assertEquals(1, app.places.writes)
        assertFalse(app.graph.autoBackup.state.value.on)
    }
}
