package app.moneygoesbrr.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.moneygoesbrr.NOT_SAVED
import app.moneygoesbrr.TODAY
import app.moneygoesbrr.TestApp
import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.model.RepeatDraft
import app.moneygoesbrr.ui.parts.MOST_TYPED
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** What people see when the phone is full or the records were damaged. */
@RunWith(AndroidJUnit4::class)
class HardTimesScreenTest {
    @get:Rule val compose = createComposeRule()
    private val app = TestApp(compose)

    /** Long enough that it doesn't fit in the space that is left in the file. */
    private val long = "coffee " + "a".repeat(4_900) + " 15k"

    @Test fun aFullPhoneSaysSoAndKeepsTheText() {
        app.record("coffee 5k")
        app.start()
        app.fillPhone()
        app.add(long)
        app.waitForText(NOT_SAVED)
        assertEquals(1, app.entries.size)
        // With room again, the same text saves with one tap.
        app.fillPhone(false)
        compose.onNodeWithContentDescription("Add").performClick()
        app.waitFor { app.entries.size == 2 }
    }

    @Test fun repeatingMoneyWaitsWhileThePhoneIsFull() {
        runBlocking {
            app.graph.repo.saveRepeat(0, RepeatDraft(5_000, Direction.OUT, "a".repeat(4_900), 1, 1), TODAY)
        }
        app.today = TODAY.plusMonths(1)
        app.fillPhone()
        app.start()
        app.waitForText(NOT_SAVED)
        app.fillPhone(false)
        runBlocking { app.graph.recordDue() }
        assertEquals(1, app.entries.size)
    }

    @Test fun damagedRecordsAreToldAndStartingOverKeepsTheLastCopy() {
        app.record("coffee 5k")
        runBlocking { app.graph.autoBackup.turnOn("drive") }
        val copy = app.places.files["drive"]
        app.graph.choices.setDamaged(true)
        app.start()
        app.waitForText("Your records were damaged")
        compose.onNodeWithText("Start over").performScrollTo().performClick()
        app.waitUntilGone("Your records were damaged")
        assertFalse(app.graph.autoBackup.state.value.on)
        assertEquals(copy, app.places.files["drive"])
    }

    @Test fun restoringABackupEndsTheDamage() = runBlocking {
        app.record("coffee 5k")
        val copy = app.graph.repo.snapshot()
        app.graph.choices.setDamaged(true)
        app.graph.restore(copy)
        assertFalse(app.graph.choices.damaged.value)
    }

    @Test fun aHugePasteIsRefusedWhole() {
        app.start()
        app.type("coffee 15k")
        app.type("a".repeat(MOST_TYPED + 1))
        compose.onNodeWithText("coffee 15k").assertExists()
    }
}
