package app.moneygoesbrr.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.graphics.createBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.moneygoesbrr.TODAY
import app.moneygoesbrr.TestApp
import app.moneygoesbrr.data.ThemeChoice
import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.model.Draft
import app.moneygoesbrr.model.MoveDraft
import app.moneygoesbrr.model.PlanPart
import app.moneygoesbrr.model.SalaryPlan
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Takes the pictures of the app for the README, with made-up money. Runs only when README_PICTURES is set to the
 * folder for them, which tools/readme_pictures.sh does.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w390dp-h844dp-xxhdpi")
class ReadmePicturesTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val app = TestApp(compose)
    private val repo get() = app.graph.repo

    private fun tap(text: String) = compose.onNode(hasText(text) and hasClickAction()).performClick()
    private fun id(name: String) = runBlocking { repo.categories().first().first { it.name == name }.id }
    private fun spend(name: String, amount: Long, category: String, day: LocalDate) =
        Draft(amount, Direction.OUT, name, id(category), day)

    private fun save(name: String) {
        compose.waitForIdle()
        val view = compose.activity.window.decorView
        val bitmap = createBitmap(view.width, view.height)
        compose.runOnUiThread { view.draw(Canvas(bitmap)) }
        File(System.getenv("README_PICTURES")!!, "$name.png").outputStream()
            .use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** Someone who earns 5 million on the 1st, three weeks later. */
    private fun fill() = runBlocking {
        val payday = LocalDate.of(2026, 12, 1)
        fun day(day: Int) = payday.withDayOfMonth(day)
        repo.addRepeating(Draft(5_000_000, Direction.IN, "salary", id("Salary"), payday), TODAY)
        repo.add(
            listOf(
                spend("rent", 1_200_000, "Bills", day(2)),
                spend("electricity", 180_000, "Bills", day(4)),
                spend("groceries", 265_000, "Food & drink", day(6)),
                spend("shoes", 320_000, "Shopping", day(12)),
                spend("gas", 90_000, "Transport", day(15)),
                spend("groceries", 210_000, "Food & drink", day(20)),
                spend("bus card", 100_000, "Transport", day(21)),
                spend("movie ticket", 50_000, "Fun", day(23)),
                spend("dinner", 85_000, "Food & drink", day(23)),
                spend("parking", 5_000, "Transport", day(24)),
                spend("fried rice", 25_000, "Food & drink", day(24)),
                spend("coffee", 15_000, "Food & drink", day(25)),
            ),
        )
        val laptop = repo.saveGoal(0, "Laptop", 7_000_000, YearMonth.of(2027, 8))
        val trip = repo.saveGoal(0, "Trip to Bali", 3_000_000, YearMonth.of(2027, 6))
        val fund = repo.saveGoal(0, "Emergency fund", 5_000_000, null)
        // All of last month's salary went into the goals.
        val before = payday.minusMonths(1)
        repo.save(
            listOf(Draft(5_000_000, Direction.IN, "salary", id("Salary"), before)),
            listOf(
                MoveDraft(laptop, 2_450_000, before), MoveDraft(trip, 1_800_000, before), MoveDraft(fund, 750_000, before),
                MoveDraft(laptop, 700_000, day(3)), MoveDraft(trip, 300_000, day(3)), MoveDraft(fund, 250_000, day(3)),
            ),
        )
        repo.savePlan(
            SalaryPlan(
                payday, payday.plusMonths(1), 5_000_000,
                listOf(
                    PlanPart("Bills", 1_400_000, setOf(id("Bills"))),
                    PlanPart("Food & drink", 1_000_000, setOf(id("Food & drink"))),
                    PlanPart("Transport", 300_000, setOf(id("Transport"))),
                    PlanPart("Fun and shopping", 600_000, setOf(id("Fun"), id("Shopping"))),
                    PlanPart("Laptop", 700_000, saving = true, goalId = laptop),
                ),
            ),
        )
        app.graph.chat.add(
            "how much was coffee and eating out this month?",
            "You spent Rp125.000 on it: dinner Rp85.000, fried rice Rp25.000 and coffee Rp15.000. " +
                "Groceries were much more, at Rp475.000.",
            TODAY,
        )
        app.graph.chat.add(
            "can i buy headphones for 300k?",
            "Yes. Fun and shopping has Rp230.000 left until 1 January, so Rp70.000 would come from the " +
                "Rp1.000.000 you kept free.",
            TODAY,
        )
    }

    private fun pictures(theme: ThemeChoice, suffix: String) {
        app.graph.theme.set(theme)
        fill()
        app.start()
        app.waitForText("Latest")
        save("home$suffix")
        val signs = mapOf(
            "Plan" to "Left until 1 January", "Saving" to "Trip to Bali", "Advice" to "can i buy headphones for 300k?",
            "History" to "bus card",
        )
        for ((page, sign) in signs) {
            tap(page)
            app.waitForText(sign)
            compose.mainClock.advanceTimeBy(1_500)
            save(page.lowercase() + suffix)
        }
    }

    @Test fun dark() {
        assumeNotNull(System.getenv("README_PICTURES"))
        pictures(ThemeChoice.DARK, "")
    }

    @Test fun light() {
        assumeNotNull(System.getenv("README_PICTURES"))
        pictures(ThemeChoice.LIGHT, "-light")
    }
}
