package app.moneygoesbrr.ui.entries

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.moneygoesbrr.model.Category
import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.model.Entry
import app.moneygoesbrr.text.formatRupiah
import app.moneygoesbrr.ui.Route
import app.moneygoesbrr.ui.dayTitle
import app.moneygoesbrr.ui.fullTitle
import app.moneygoesbrr.ui.month.MonthPicker
import app.moneygoesbrr.ui.parts.Card
import app.moneygoesbrr.ui.parts.Chip
import app.moneygoesbrr.ui.parts.EntryRow
import app.moneygoesbrr.ui.parts.Icons
import app.moneygoesbrr.ui.parts.LineIcon
import app.moneygoesbrr.ui.parts.MoneyText
import app.moneygoesbrr.ui.parts.PageTitle
import app.moneygoesbrr.ui.parts.PlainField
import app.moneygoesbrr.ui.parts.RoundButton
import app.moneygoesbrr.ui.parts.cardShadow
import app.moneygoesbrr.ui.theme.palette
import app.moneygoesbrr.ui.title
import java.time.LocalDate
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
    val found by model.found.collectAsStateWithLifecycle()
    SearchField(model)
    if (model.query.isBlank()) {
        MonthPicker(month, YearMonth.from(model.today)) { model.show(month.plusMonths(it)) }
        EntriesOfMonth(model, open)
    } else found?.let { Found(it, model, open) }
}

@Composable
private fun SearchField(model: EntriesViewModel) {
    val shape = RoundedCornerShape(26.dp)
    val focus = LocalFocusManager.current
    BackHandler(model.query.isNotEmpty()) { model.search("") }
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth().heightIn(min = 52.dp).cardShadow(shape)
            .background(palette.card, shape).padding(start = 18.dp, end = 4.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        LineIcon(Icons.Search, tint = palette.muted, size = 20.dp)
        PlainField(
            model.query, model::search, "Search all your entries", Modifier.weight(1f), "Search all months",
            keyboard = KeyboardOptions(imeAction = ImeAction.Search), onDone = { focus.clearFocus() },
        )
        if (model.query.isNotEmpty()) RoundButton(Icons.Close, "Clear search", { model.search("") }, size = 44.dp, tint = palette.muted)
    }
}

@Composable
private fun Found(state: SearchState, model: EntriesViewModel, open: (Route) -> Unit) {
    val totals = listOfNotNull(
        if (state.count == 1) "1 entry" else "${state.count} entries",
        "${formatRupiah(state.spent)} spent".takeIf { state.spent > 0 },
        "${formatRupiah(state.received)} received".takeIf { state.received > 0 },
    ).joinToString(", ")
    if (state.count > 0) MoneyText(
        totals, Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
        fontWeight = FontWeight.Medium,
    )
    Days(
        state.days, { it.fullTitle(model.today) }, open, "Nothing found for “${state.query}”. Try one word, or an amount such as 15k.",
        if (state.notShown > 0) "${state.notShown} older entries aren’t shown. Type more to find them." else null,
    )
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
        ) { shown -> Days(shown.days, { it.dayTitle(model.today) }, open, "Nothing recorded yet") }
    }
}

@Composable
private fun Days(
    days: List<Pair<LocalDate, List<Pair<Entry, Category>>>>, title: (LocalDate) -> String, open: (Route) -> Unit,
    empty: String, more: String? = null,
) = LazyColumn(
    Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
) {
    if (days.isEmpty()) item(key = "empty") {
        Text(
            empty, Modifier.fillMaxWidth().padding(48.dp),
            color = palette.muted, textAlign = TextAlign.Center,
        )
    }
    items(days, key = { "${it.first}" }) { (day, entries) ->
        Column(Modifier.animateItem()) {
            Text(
                title(day),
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
    if (more != null) item(key = "more") {
        Text(more, Modifier.fillMaxWidth().padding(24.dp), color = palette.muted, textAlign = TextAlign.Center)
    }
}
