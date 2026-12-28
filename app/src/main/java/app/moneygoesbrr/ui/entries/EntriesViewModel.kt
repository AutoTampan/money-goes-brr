package app.moneygoesbrr.ui.entries

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.moneygoesbrr.AppGraph
import app.moneygoesbrr.model.Category
import app.moneygoesbrr.model.Entry
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted.Companion.WhileSubscribed
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

/** [chips] are the categories used this month. A null [chosen] means all of them. */
data class EntriesState(
    val chips: List<Category>,
    val chosen: Long?,
    val days: List<Pair<LocalDate, List<Pair<Entry, Category>>>>,
)

@OptIn(ExperimentalCoroutinesApi::class)
class EntriesViewModel(private val graph: AppGraph, first: YearMonth, categoryId: Long = 0) : ViewModel() {
    val today: LocalDate get() = graph.today()
    private val monthNow = MutableStateFlow(first)
    val month: StateFlow<YearMonth> = monthNow.asStateFlow()
    private var current = YearMonth.from(today)
    private val chosen = MutableStateFlow(categoryId.takeIf { it != 0L })

    val state = combine(month.flatMapLatest { graph.repo.entries(it, null) }, graph.repo.categories(), chosen) { entries, categories, wanted ->
        val byId = categories.associateBy { it.id }
        // The category may have been deleted while this page was open.
        val id = wanted?.takeIf { it in byId }
        val shown = entries.filter { id == null || it.categoryId == id }
            .mapNotNull { entry -> byId[entry.categoryId]?.let { entry to it } }
        EntriesState(
            categories.filter { category -> category.id == id || entries.any { it.categoryId == category.id } },
            id, shown.groupBy { it.first.date }.toList(),
        )
    }.stateIn(viewModelScope, WhileSubscribed(5_000), null)

    fun choose(categoryId: Long?) { chosen.value = categoryId }

    /** The app can stay open past the end of a month. An older month that the person chose stays. */
    fun refreshToday() {
        val now = YearMonth.from(today)
        if (monthNow.value == current) show(now)
        current = now
    }

    /** Shows everything of another month. Later ones than now have none. */
    fun show(month: YearMonth) {
        if (month > YearMonth.from(today)) return
        monthNow.value = month
        choose(null)
    }
}
