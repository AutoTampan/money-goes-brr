package app.moneygoesbrr.ui.entries

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.ui.Route
import app.moneygoesbrr.ui.month.MonthPicker
import app.moneygoesbrr.ui.dayTitle
import app.moneygoesbrr.ui.parts.Card
import app.moneygoesbrr.ui.parts.Chip
import app.moneygoesbrr.ui.parts.EntryRow
import app.moneygoesbrr.ui.parts.PageTitle
import app.moneygoesbrr.ui.theme.palette
import app.moneygoesbrr.ui.title
import java.time.YearMonth

@Composable
fun EntriesScreen(model: EntriesViewModel, open: (Route) -> Unit, back: () -> Unit) {
    val month by model.month.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        PageTitle(month.title(), back)
        EntriesOfMonth(model, open)
    }
}

/** The page of the bottom bar, where the month can change. */
@Composable
fun HistoryTab(model: EntriesViewModel, open: (Route) -> Unit, modifier: Modifier = Modifier) = Column(modifier) {
    val month by model.month.collectAsStateWithLifecycle()
    MonthPicker(month, YearMonth.from(model.today)) { model.show(month.plusMonths(it)) }
    EntriesOfMonth(model, open)
}

@Composable
private fun EntriesOfMonth(model: EntriesViewModel, open: (Route) -> Unit) {
    val loaded by model.state.collectAsStateWithLifecycle()
    Column {
        val state = loaded ?: return@Column
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            Arrangement.spacedBy(8.dp),
        ) {
            Chip("All", state.chosen == null, { model.choose(null) }, palette.card)
            state.chips.forEach { category ->
                val twin = state.chips.any { it.id != category.id && it.name.equals(category.name, true) }
                val name = if (twin) "${category.name} (${if (category.direction == Direction.IN) "in" else "out"})"
                    else category.name
                Chip(name, state.chosen == category.id, { model.choose(category.id) }, palette.card)
            }
        }
        AnimatedContent(
            state, Modifier.weight(1f), contentKey = { it.chosen }, label = "filter",
            transitionSpec = { fadeIn() togetherWith fadeOut() },
        ) { shown -> Days(shown, model, open) }
    }
}

@Composable
private fun Days(state: EntriesState, model: EntriesViewModel, open: (Route) -> Unit) = LazyColumn(
    Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
) {
    if (state.days.isEmpty()) item(key = "empty") {
        Text(
            "Nothing recorded yet", Modifier.fillMaxWidth().padding(48.dp),
            color = palette.muted, textAlign = TextAlign.Center,
        )
    }
    items(state.days, key = { "${it.first}" }) { (day, entries) ->
        Column(Modifier.animateItem()) {
            Text(
                day.dayTitle(model.today),
                Modifier.padding(start = 4.dp, top = 14.dp, bottom = 8.dp).semantics { heading() },
                color = palette.muted, fontSize = 15.sp,
            )
            Card(Modifier.animateContentSize(), PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
                entries.forEach { (entry, category) ->
                    EntryRow(entry, category, { open(Route.Form(entry.id)) })
                }
            }
        }
    }
}
