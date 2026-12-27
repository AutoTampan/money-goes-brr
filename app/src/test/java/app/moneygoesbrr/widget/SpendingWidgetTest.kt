package app.moneygoesbrr.widget

import android.app.Activity
import android.app.Application
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Bundle
import android.os.Looper
import android.util.SizeF
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.graphics.createBitmap
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.moneygoesbrr.AppGraph
import app.moneygoesbrr.FakeAi
import app.moneygoesbrr.FakeCipher
import app.moneygoesbrr.MoneyApp
import app.moneygoesbrr.R
import app.moneygoesbrr.TODAY
import app.moneygoesbrr.data.AppDatabase
import app.moneygoesbrr.data.ThemeChoice
import app.moneygoesbrr.backup.FakePlaces
import app.moneygoesbrr.update.FakeUpdates
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SpendingWidgetTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var today: LocalDate = TODAY
    private val graph = AppGraph(
        db = AppDatabase.inMemory(context),
        prefs = context.getSharedPreferences("widget-test", Context.MODE_PRIVATE),
        cipher = FakeCipher,
        gemini = { FakeAi() },
        freeAi = { FakeAi() },
        today = { today },
        updater = FakeUpdates(context.cacheDir, MainScope()).updater,
        places = FakePlaces(),
        version = "1.2",
    )
    private val small = SizeF(150f, 150f)
    private val wide = SizeF(340f, 160f)

    private fun record(vararg lines: String) = runBlocking { lines.forEach { graph.recorder.record(it) } }
    private fun state() = runBlocking { graph.widgetState().first() }

    private fun show(state: WidgetState, size: SizeF): View {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val parent = FrameLayout(activity)
        val view = WidgetViews(context, state).at(size).apply(activity, parent)
        val density = activity.resources.displayMetrics.density
        val width = (size.width * density).toInt()
        val height = (size.height * density).toInt()
        view.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY),
        )
        view.layout(0, 0, width, height)
        return view
    }

    private fun texts(view: View): List<String> = when (view) {
        is TextView -> if (view.visibility == View.VISIBLE) listOf("${view.text}") else emptyList()
        is ViewGroup -> (0 until view.childCount).flatMap { texts(view.getChildAt(it)) }
        else -> emptyList()
    }

    /** Set WIDGET_PICTURES to a folder to see the widget. */
    private fun save(view: View, name: String) {
        val folder = File(System.getenv("WIDGET_PICTURES") ?: return)
        val bitmap = createBitmap(view.width, view.height)
        view.draw(Canvas(bitmap))
        File(folder, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun showsTheSamePercentagesAsTheApp() {
        record("gaji 1jt", "coffee 300k", "bensin 100k")
        assertEquals(listOf("40%", "spent", "Your money", "Rp••••••", "Food & drink", "75%", "Transport", "25%"), texts(show(state(), wide)))
        assertEquals(listOf("40%", "spent"), texts(show(state(), small)))
    }

    @Test fun holdsNoAmountUntilAsked() {
        record("gaji 1jt", "coffee 300k")
        val view = show(state(), wide)
        assertEquals(WidgetMoney.Hidden, state().money)
        val said = texts(view) + view.contentDescription + view.findViewById<View>(R.id.money).contentDescription
        assertFalse(said.any { "300" in it || "700" in it || "000" in it })
        assertEquals("30% of your money spent in December. Food & drink 100%.", view.contentDescription)
    }

    @Test fun showsTheTotalWhenAsked() {
        record("gaji 1jt", "coffee 300k")
        graph.choices.setWidgetMoney(true)
        val large = show(state(), wide)
        assertEquals(listOf("30%", "spent", "Your money", "Rp700.000", "Food & drink", "100%"), texts(large))
        assertEquals("Your money: Rp700.000. Tap to hide", large.findViewById<View>(R.id.money).contentDescription)
        assertEquals(listOf("Rp700.000", "30% spent"), texts(show(state(), small)))
        graph.choices.setWidgetMoney(false)
        assertEquals(listOf("30%", "spent"), texts(show(state(), small)))
    }

    @Test fun theEyeSendsWhatItSays() {
        record("gaji 1jt")
        fun tap(size: SizeF, id: Int): String? {
            show(state(), size).findViewById<View>(id).performClick()
            shadowOf(Looper.getMainLooper()).idle()
            return shadowOf(context as Application).broadcastIntents.last().action
        }
        assertEquals(SpendingWidget.SHOW_MONEY, tap(wide, R.id.money))
        assertEquals(SpendingWidget.SHOW_MONEY, tap(small, R.id.eye_corner))
        graph.choices.setWidgetMoney(true)
        assertEquals(SpendingWidget.HIDE_MONEY, tap(wide, R.id.money))
        assertEquals(SpendingWidget.HIDE_MONEY, tap(small, R.id.eye_corner))
    }

    @Test fun theReceiverChangesTheChoice() {
        val choices = (context as MoneyApp).graph.choices
        fun receive(action: String, wanted: Boolean) {
            context.sendBroadcast(Intent(context, SpendingWidget::class.java).setAction(action))
            shadowOf(Looper.getMainLooper()).idle()
            runBlocking { withTimeout(5_000) { choices.widgetMoney.first { it == wanted } } }
        }
        assertFalse(choices.widgetMoney.value)
        receive(SpendingWidget.SHOW_MONEY, true)
        receive(SpendingWidget.HIDE_MONEY, false)
    }

    @Test fun everyTotalFitsItsPlace() {
        val state = state().copy(spent = 0.54)
        listOf(0L, 15_000L, 2_100_000L, 888_888_888L, 999_999_999_999L, -88_888_888L).forEach { amount ->
            val shown = state.copy(money = WidgetMoney.Shown(amount))
            listOf(small to R.id.middle, SizeF(100f, 100f) to R.id.middle, wide to R.id.amount, SizeF(205f, 110f) to R.id.amount)
                .forEach { (size, id) ->
                    val text = show(shown, size).findViewById<TextView>(id)
                    val room = if (id == R.id.amount) text.width.toFloat()
                        else (size.width - 28) * 0.8f * text.resources.displayMetrics.density
                    assertTrue("$amount at $size", text.paint.measureText("${text.text}") <= room)
                }
        }
    }

    @Test fun showsTheMonthWhenThePartIsUnknown() {
        record("coffee 15k")
        assertNull(state().spent)
        assertEquals(listOf("Dec", "spending"), texts(show(state(), small)))
    }

    @Test fun saysWhenNothingIsSpent() {
        assertEquals(listOf("Dec", "spending", "December", "Nothing spent yet", ""), texts(show(state(), wide)))
    }

    @Test fun startsAgainInANewMonth() {
        record("gaji 1jt", "coffee 300k")
        today = LocalDate.of(2027, 1, 1)
        assertEquals(YearMonth.of(2027, 1), state().month)
        assertEquals(emptyList<WidgetSlice>(), state().slices)
        assertEquals("0%", texts(show(state(), small)).first())
    }

    @Test fun followsTheThemeOfTheApp() {
        fun ink(theme: ThemeChoice) = show(state().copy(theme = theme), small)
            .findViewById<TextView>(R.id.middle).currentTextColor
        assertEquals(Color.parseColor("#F5F6F7"), ink(ThemeChoice.DARK))
        assertEquals(Color.parseColor("#1D2023"), ink(ThemeChoice.LIGHT))
        assertEquals(Color.parseColor("#1D2023"), ink(ThemeChoice.AUTO))
    }

    @Test @Config(qualifiers = "+night") fun autoFollowsADarkPhone() {
        val ink = show(state().copy(theme = ThemeChoice.AUTO), small).findViewById<TextView>(R.id.middle).currentTextColor
        assertEquals(Color.parseColor("#F5F6F7"), ink)
    }

    @Test fun refreshChangesAPlacedWidget() {
        val manager = AppWidgetManager.getInstance(context)
        // Not createWidget, because that has the receiver draw the records of the real app at the same time.
        val id = 1
        shadowOf(manager).addBoundWidget(
            id, AppWidgetProviderInfo().apply { provider = ComponentName(context, SpendingWidget::class.java) },
        )
        manager.updateAppWidgetOptions(id, Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 150)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 150)
        })
        fun shown() = texts(shadowOf(manager).getViewFor(id))
        record("gaji 1jt", "coffee 300k")
        runBlocking { SpendingWidget.refresh(context, graph) }
        assertEquals(listOf("30%", "spent"), shown())
        record("coffee 200k")
        runBlocking { SpendingWidget.refresh(context, graph) }
        assertEquals(listOf("50%", "spent"), shown())
    }

    @Test fun drawsTheRingInItsColours() {
        record("gaji 5jt", "listrik 1jt", "coffee 800k", "bensin 400k", "baju 300k", "obat 200k")
        listOf(ThemeChoice.DARK, ThemeChoice.LIGHT).forEach { theme ->
            val state = state().copy(theme = theme)
            save(show(state, wide), "wide-$theme")
            save(show(state, small), "small-$theme")
            save(show(state, SizeF(260f, 110f)), "low-$theme")
            val open = state.copy(money = WidgetMoney.Shown(2_300_000))
            save(show(open, wide), "open-wide-$theme")
            save(show(open, small), "open-small-$theme")
            save(show(open, SizeF(260f, 110f)), "open-low-$theme")
        }
        save(show(state().copy(slices = emptyList(), spent = 0.0), wide), "empty")
        val view = show(state(), small)
        val bitmap = createBitmap(view.width, view.height)
        view.draw(Canvas(bitmap))
        val colours = mutableSetOf<Int>()
        for (x in 0 until bitmap.width step 2) for (y in 0 until bitmap.height step 2) colours += bitmap.getPixel(x, y)
        assertTrue(state().slices.all { it.color in colours })
    }
}
