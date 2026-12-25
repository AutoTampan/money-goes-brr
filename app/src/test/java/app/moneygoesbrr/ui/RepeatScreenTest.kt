package app.moneygoesbrr.ui

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.moneygoesbrr.TODAY
import app.moneygoesbrr.TestApp
import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.model.RepeatDraft
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RepeatScreenTest {
    @get:Rule val compose = createComposeRule()
    private val app = TestApp(compose)
    private val repeats get() = runBlocking { app.graph.repo.repeats().first() }

    private fun tap(text: String) {
        val node = compose.onNodeWithText(text)
        runCatching { node.performScrollTo() }
        node.performClick()
    }

    private fun openRepeats() {
        app.start()
        compose.onNodeWithContentDescription("Settings").performClick()
        app.waitForText("Repeating money")
        tap("Repeating money")
        app.waitForText("Add repeating money")
    }

    @Test fun addsChangesAndDeletesARepeat() {
        openRepeats()
        app.waitForText("Nothing repeats yet.", substring = true)
        tap("Add repeating money")
        app.waitForText("New repeating money")
        app.waitForText("Day of the month")
        compose.onNodeWithText("Save").assertIsNotEnabled()
        app.field("Amount").performTextReplacement("5000000")
        compose.onNodeWithContentDescription("Day 28").performScrollTo().performClick()
        app.waitForText("Next: 28 December")
        tap("Save")
        // Without a name, it is named after its category.
        app.waitForText("+Rp5.000.000")
        assertEquals("Salary" to 28, repeats.single().let { it.description to it.day })
        assertEquals(0, app.entries.size)

        tap("Salary")
        app.waitForText("Edit repeating money")
        app.waitForText("Day of the month")
        app.field("Amount").performTextReplacement("6jt")
        tap("Save")
        app.waitForText("+Rp6.000.000")

        tap("Salary")
        app.waitForText("Edit repeating money")
        app.waitForText("Day of the month")
        tap("Delete")
        app.waitForText("“Salary” no longer repeats")
        app.waitFor { repeats.isEmpty() }
        tap("Undo")
        app.waitFor { repeats.size == 1 }
    }

    @Test fun aNewEntryCanRepeat() {
        app.start()
        compose.onNodeWithContentDescription("Fill in a form").performClick()
        app.waitForText("Amount")
        app.field("Amount").performTextReplacement("54000")
        app.field("What was it?").performTextReplacement("netflix")
        tap("Repeat every month")
        app.waitForText("Next: 25 January 2027")
        tap("Save")
        app.waitFor { app.entries.size == 1 && repeats.size == 1 }
        assertEquals("netflix" to 25, repeats.single().let { it.description to it.day })
    }

    @Test fun tellsWhatTheWidgetRecorded() {
        runBlocking {
            val salary = app.graph.repo.categories().first().first { it.name == "Salary" }.id
            app.graph.repo.saveRepeat(0, RepeatDraft(5_000_000, Direction.IN, "gaji", salary, 25), TODAY.minusDays(1))
            app.graph.recordDue()
            app.graph.recordDue()
        }
        assertEquals(1, app.entries.size)
        app.start()
        app.waitForText("Recorded “gaji” by itself")
        assertEquals(1, app.entries.size)
        assertEquals(emptyList<Any>(), runBlocking { app.graph.recordDueAndTell() })
    }

    @Test fun openingTheAppRecordsWhatIsDue() {
        runBlocking {
            val salary = app.graph.repo.categories().first().first { it.name == "Salary" }.id
            app.graph.repo.saveRepeat(0, RepeatDraft(5_000_000, Direction.IN, "gaji", salary, 25), TODAY.minusDays(1))
        }
        app.start()
        app.waitForText("Recorded “gaji” by itself")
        assertEquals(TODAY, app.entries.single().date)
        app.waitForText("+Rp5.000.000")
        compose.onNodeWithText("Undo").performClick()
        app.waitFor { app.entries.isEmpty() }
        assertEquals(TODAY.plusMonths(1), repeats.single().next)
    }
}
