package app.moneygoesbrr.ui

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.moneygoesbrr.AppGraph
import app.moneygoesbrr.FakeAi
import app.moneygoesbrr.FakeCipher
import app.moneygoesbrr.data.AppDatabase
import app.moneygoesbrr.ui.month.MonthViewModel
import app.moneygoesbrr.backup.FakePlaces
import app.moneygoesbrr.update.FakeUpdates
import java.time.LocalDate
import kotlinx.coroutines.MainScope
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MonthViewModelTest {
    private var today = LocalDate.of(2026, 12, 31)
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val graph = AppGraph(
        AppDatabase.inMemory(context), context.getSharedPreferences("month", Context.MODE_PRIVATE),
        FakeCipher, { FakeAi() }, { FakeAi() }, { today }, FakeUpdates(context.cacheDir, MainScope()).updater, FakePlaces(), "1.2",
    )

    @Test fun followsTheCalendarIntoANewMonth() {
        val saved = SavedStateHandle()
        val model = MonthViewModel(graph, saved)
        today = LocalDate.of(2027, 1, 1)
        model.refreshToday()
        assertEquals("2027-01", saved["month"])
        assertEquals(today, model.today)
    }

    @Test fun staysOnAnOlderMonthThePersonChose() {
        val saved = SavedStateHandle(mapOf("month" to "2026-10"))
        val model = MonthViewModel(graph, saved)
        today = LocalDate.of(2027, 1, 1)
        model.refreshToday()
        assertEquals("2026-10", saved["month"])
    }
}
