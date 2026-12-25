package app.moneygoesbrr.ui.entries

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.moneygoesbrr.AppGraph
import app.moneygoesbrr.model.Category
import app.moneygoesbrr.model.Entry
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted.Companion.WhileSubscribed
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** [chips] are the categories used this month. A null [chosen] means all of them. */
data class EntriesState(
    val chips: List<Category>,
    val chosen: Long?,
    val days: List<Pair<LocalDate, List<Pair<Entry, Category>>>>,
)

class EntriesViewModel(private val graph: AppGraph, val month: YearMonth, categoryId: Long) : ViewModel() {
    val today: LocalDate get() = graph.today()
    private val chosen = MutableStateFlow(categoryId.takeIf { it != 0L })

    val state = combine(graph.repo.entries(month, null), graph.repo.categories(), chosen) { entries, categories, id ->
        val byId = categories.associateBy { it.id }
        val shown = entries.filter { id == null || it.categoryId == id }
            .mapNotNull { entry -> byId[entry.categoryId]?.let { entry to it } }
        EntriesState(
            categories.filter { category -> category.id == id || entries.any { it.categoryId == category.id } },
            id, shown.groupBy { it.first.date }.toList(),
        )
    }.stateIn(viewModelScope, WhileSubscribed(5_000), null)

    fun choose(categoryId: Long?) { chosen.value = categoryId }
}
