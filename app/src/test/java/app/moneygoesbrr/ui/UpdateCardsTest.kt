package app.moneygoesbrr.ui

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.moneygoesbrr.TestApp
import app.moneygoesbrr.update.FakeUpdates.Companion.update
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UpdateCardsTest {
    @get:Rule val compose = createComposeRule()
    private val app = TestApp(compose)

    private fun tap(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()

    private fun openSettings() {
        compose.onNodeWithContentDescription("Settings").performClick()
        app.waitForText("App version")
    }

    @Test fun updatesFromTheMainScreen() {
        app.updates.latest = update(4)
        app.start()
        app.waitForText("Version 1.3 is out")
        compose.onNodeWithText("Saving goals.").assertExists()
        tap("Update")
        app.waitForText("Installing…", substring = true)
        assertEquals(listOf("1.3"), app.updates.installs)
    }

    @Test fun asksForPermissionOnce() {
        app.updates.latest = update(4)
        app.updates.allowed = false
        app.start()
        app.waitForText("Version 1.3 is out")
        tap("Update")
        app.waitForText("Android needs your OK once.", substring = true)
        tap("Open settings")
        assertEquals(1, app.updates.asked)
    }

    @Test fun closingLeavesItInSettings() {
        app.updates.latest = update(4)
        app.start()
        app.waitForText("Version 1.3 is out")
        compose.onNodeWithContentDescription("Close update").performClick()
        app.waitUntilGone("Version 1.3 is out")
        openSettings()
        compose.onNodeWithText("You have 1.2. Version 1.3 is out.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Update").assertExists()
    }

    @Test fun checksFromSettings() {
        app.start()
        app.waitForText("Nothing recorded yet")
        compose.onNodeWithText("is out", substring = true).assertDoesNotExist()
        openSettings()
        app.waitForText("You have 1.2. That’s the newest.")
        app.updates.online = false
        tap("Check for updates")
        app.waitForText("You have 1.2. Couldn’t check for a newer one.")
    }
}
