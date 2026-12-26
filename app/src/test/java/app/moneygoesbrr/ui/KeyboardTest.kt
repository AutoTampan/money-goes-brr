package app.moneygoesbrr.ui

import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.moneygoesbrr.TODAY
import app.moneygoesbrr.TestApp
import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.model.Draft
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** With the keyboard open, a pop-up must show the field being typed in and its buttons. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE) // For the real size of the text.
@Config(qualifiers = "w384dp-h853dp-xhdpi")
class KeyboardTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val app = TestApp(compose)
    private val repo get() = app.graph.repo

    private fun tap(text: String) = compose.onNode(hasText(text) and hasClickAction()).performClick()
    private fun tapFar(text: String) = compose.onNode(hasText(text) and hasClickAction()).performScrollTo().performClick()

    private fun setKeyboard(height: Dp) {
        val pixels = with(compose.density) { height.roundToPx() }
        val status = with(compose.density) { 30.dp.roundToPx() }
        val insets = WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, status, 0, 0))
            .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, pixels))
            .setVisible(WindowInsetsCompat.Type.ime(), pixels > 0).build()
        compose.runOnUiThread {
            val page: View = compose.activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0)
            ViewCompat.dispatchApplyWindowInsets(page, insets)
        }
        compose.waitForIdle()
    }

    private fun SemanticsNodeInteraction.assertFullyAbove(keyboard: Dp, least: Dp, what: String) {
        val whole = getUnclippedBoundsInRoot()
        val seen = getBoundsInRoot()
        val top = compose.onAllNodes(isRoot()).onFirst().getUnclippedBoundsInRoot().height - keyboard
        assertTrue("$what $whole ends below $top", whole.bottom <= top)
        assertTrue("$what $whole is cut off to $seen", seen.height >= least && whole.height - seen.height < 1.dp)
    }

    private fun check(title: String, fields: List<String>, main: String = "Save", keyboard: Dp = 340.dp) {
        app.waitForText(title)
        fields.forEach { label ->
            setKeyboard(0.dp)
            app.field(label).performClick()
            setKeyboard(keyboard)
            app.field(label).assertFullyAbove(keyboard, 16.dp, "$title: $label")
            listOf("Cancel", main).forEach {
                compose.onNode(hasText(it) and hasClickAction()).assertFullyAbove(keyboard, 40.dp, "$title: $it")
            }
        }
    }

    private fun yourMoney() {
        runBlocking { repo.setTotal(2_000_000, TODAY) }
        app.start()
        app.waitForText("Rp2.000.000")
        compose.onNodeWithTag("money", useUnmergedTree = true).performClick()
    }

    private fun goal() {
        runBlocking { repo.saveGoal(0, "Laptop", 5_000_000, null) }
        app.record("add 100k to laptop")
        app.start()
        app.waitForText("Saving")
        tap("Saving")
        app.waitForText("Total saved")
        tapFar("Laptop")
        app.waitForText("I bought it")
    }

    private fun part() {
        runBlocking {
            val salary = repo.categories().first().first { it.name == "Salary" }.id
            repo.addRepeating(Draft(5_000_000, Direction.IN, "gaji", salary, TODAY), TODAY)
        }
        app.start()
        app.waitForText("Divide it")
        tapFar("Divide it")
        app.waitForText("Add a part")
        tapFar("Add a part")
    }

    @Test fun yourMoneyFits() { yourMoney(); check("Your money", listOf("Your money")) }

    @Test fun addMoneyFits() { goal(); tap("Add money"); check("Add money", listOf("Amount")) }

    @Test fun boughtItFits() { goal(); tap("I bought it"); check("I bought it", listOf("Price")) }

    @Test fun partFits() { part(); check("New part", listOf("Amount", "Name"), "Add") }

    private fun openSettings(page: String, button: String) {
        app.start()
        compose.onNodeWithContentDescription("Settings").performClick()
        app.waitForText("Theme")
        tapFar(page)
        app.waitForText(button)
        tapFar(button)
    }

    @Test fun categoryFits() { openSettings("Categories", "Add category"); check("New category", listOf("Name")) }

    @Test fun keyFits() { openSettings("AI", "Add key"); check("Gemini key", listOf("Gemini key")) }

    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi", fontScale = 1.3f) fun boughtItFitsASmallPhone() {
        goal(); tapFar("I bought it"); check("I bought it", listOf("Price"), keyboard = 300.dp)
    }

    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi", fontScale = 1.3f) fun partFitsASmallPhone() {
        part(); check("New part", listOf("Amount", "Name"), "Add", 300.dp)
    }
}
