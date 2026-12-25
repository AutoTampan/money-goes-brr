package app.moneygoesbrr.ui

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.lifecycle.SavedStateHandle
import app.moneygoesbrr.TestApp
import app.moneygoesbrr.ui.form.FormViewModel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EntriesAndFormTest {
    @get:Rule val compose = createComposeRule()
    private val app = TestApp(compose)

    private fun openEntries() {
        app.start()
        app.waitForText("See all")
        compose.onNodeWithText("See all").performClick()
        app.waitForText("Today, Friday 25")
    }

    private fun setAmount(text: String) {
        app.waitForText("Amount")
        app.field("Amount").performTextReplacement(text)
    }

    @Test fun categoryOpensAFilteredList() {
        app.record("coffee 15k, parking 5k")
        app.start()
        app.waitForText("Spending categories")
        // The first one is the latest entry's category, and the tile is below it.
        compose.onAllNodesWithText("Transport").onLast().performScrollTo().performClick()
        app.waitForText("parking")
        compose.onNodeWithText("coffee").assertDoesNotExist()
        compose.onNodeWithText("All").performClick()
        app.waitForText("coffee")
    }

    @Test fun formSavesPlainRupiah() {
        app.start()
        compose.onNodeWithContentDescription("Fill in a form").performClick()
        app.waitForText("Save")
        for (bad in listOf("", "0")) {
            setAmount(bad)
            compose.onNodeWithText("Save").assertIsNotEnabled()
        }
        setAmount("500")
        compose.onNodeWithText("Fun").performClick()
        compose.onNodeWithText("Save").assertIsEnabled().performClick()
        app.waitFor { app.entries.size == 1 }
        // An entry without a description is named after its category.
        assertEquals("Fun" to 500L, app.entries.single().let { it.description to it.amount })
    }

    @Test fun savingTwiceSavesOnce() {
        app.start()
        val form = FormViewModel(app.graph, SavedStateHandle(), 0)
        app.waitFor { form.fields != null }
        form.change(form.fields!!.copy(amount = "15000"))
        var closed = 0
        form.save { closed++ }
        app.waitFor { closed == 1 }
        compose.waitForIdle()
        form.save { closed++ }
        compose.waitForIdle()
        Thread.sleep(200)
        assertEquals(1 to 1, closed to app.entries.size)
    }

    @Test fun moneyInUsesItsOwnCategories() {
        app.start()
        compose.onNodeWithContentDescription("Fill in a form").performClick()
        app.waitForText("Transport")
        compose.onNodeWithText("Money in").performClick()
        app.waitForText("Salary")
        app.waitUntilGone("Transport")
        setAmount("6000000")
        compose.onNodeWithText("Save").performClick()
        app.waitFor { app.entries.size == 1 }
        assertEquals("Other" to 9L, app.entries.single().let { it.description to it.categoryId })
    }

    @Test fun editingChangesTheMonth() {
        app.record("coffee 15k")
        openEntries()
        compose.onNodeWithText("coffee").performClick()
        app.waitForText("Edit entry")
        setAmount("20k")
        compose.onNodeWithText("Save").performClick()
        // With the minus, it's the list. Without, it's the form's own preview.
        app.waitForText("-Rp20.000")
        assertEquals(20_000, app.entries.single().amount)
    }

    @Test fun deleteThenUndo() {
        app.record("coffee 15k")
        val before = app.entries
        openEntries()
        compose.onNodeWithText("coffee").performClick()
        app.waitForText("Delete")
        compose.onNodeWithText("Delete").performClick()
        app.waitForText("Deleted “coffee”")
        app.waitFor { app.entries.isEmpty() }
        compose.onNodeWithText("Undo").performClick()
        app.waitFor { app.entries == before }
    }
}
