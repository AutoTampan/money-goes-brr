package app.moneygoesbrr.ui.repeats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.model.Entry
import app.moneygoesbrr.model.Repeat
import app.moneygoesbrr.ui.Message
import app.moneygoesbrr.ui.Route
import app.moneygoesbrr.ui.form.AmountCard
import app.moneygoesbrr.ui.form.CategoryCard
import app.moneygoesbrr.ui.form.DescriptionCard
import app.moneygoesbrr.ui.fullTitle
import app.moneygoesbrr.ui.parts.Card
import app.moneygoesbrr.ui.parts.EntryRow
import app.moneygoesbrr.ui.parts.Heading
import app.moneygoesbrr.ui.parts.PageTitle
import app.moneygoesbrr.ui.parts.PillButton
import app.moneygoesbrr.ui.parts.Pressable
import app.moneygoesbrr.ui.parts.Segments
import app.moneygoesbrr.ui.theme.Red
import app.moneygoesbrr.ui.theme.palette

/** Everything that is recorded by itself each month. */
@Composable
fun RepeatsScreen(model: RepeatsViewModel, open: (Route) -> Unit, back: () -> Unit) {
    val loaded by model.repeats.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        PageTitle("Repeating money", back)
        val repeats = loaded ?: return@Column
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "The app records these by itself every month, when you open it.",
                Modifier.padding(horizontal = 4.dp, vertical = 2.dp), color = palette.muted, fontSize = 15.sp,
            )
            if (repeats.isEmpty()) Card { Text("Nothing repeats yet. Add your salary, rent or a subscription.") }
            listOf(Direction.IN to "Money in", Direction.OUT to "Money out").forEach { (direction, title) ->
                val some = repeats.filter { it.first.direction == direction }
                if (some.isEmpty()) return@forEach
                Card(padding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)) {
                    Heading(title)
                    some.forEach { (repeat, category) ->
                        EntryRow(
                            repeat.asEntry(), category, { open(Route.RepeatForm(repeat.id)) },
                            note = "Next: ${repeat.next.fullTitle(model.today)}",
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        PillButton(
            "Add repeating money", { open(Route.RepeatForm()) }, Modifier.fillMaxWidth().padding(16.dp),
            strong = true, height = 58.dp,
        )
    }
}

private fun Repeat.asEntry() = Entry(id, amount, direction, description, categoryId, next, 0)

@Composable
fun RepeatFormScreen(model: RepeatFormViewModel, back: () -> Unit, show: (Message) -> Unit) =
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        PageTitle(if (model.editing) "Edit repeating money" else "New repeating money", back)
        val fields = model.fields ?: return@Column
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            Arrangement.spacedBy(8.dp),
        ) {
            Segments(
                listOf(Direction.OUT to "Money out", Direction.IN to "Money in"),
                fields.direction, { model.change(fields.copy(direction = it)) }, background = palette.card,
            )
            AmountCard(fields.amount, model.amount) { model.change(fields.copy(amount = it)) }
            DescriptionCard("What is it?", fields.description) { model.change(fields.copy(description = it)) }
            CategoryCard(model.categories, fields.direction, fields.categoryId) {
                model.change(fields.copy(categoryId = it))
            }
            DayCard(fields.day, model.next?.fullTitle(model.today).orEmpty()) { model.change(fields.copy(day = it)) }
        }
        Row(Modifier.padding(16.dp), Arrangement.spacedBy(8.dp)) {
            if (model.editing) {
                PillButton("Delete", {
                    model.delete { repeat ->
                        show(Message("“${repeat.description}” no longer repeats", "Undo", model.undoDelete(repeat)))
                        back()
                    }
                }, height = 58.dp)
            }
            PillButton(
                "Save", { model.save(back) }, Modifier.weight(1f), strong = true,
                enabled = model.amount != null, height = 58.dp,
            )
        }
    }

@Composable
private fun DayCard(day: Int, next: String, onChange: (Int) -> Unit) = Card(padding = PaddingValues(16.dp)) {
    Text("Day of the month", Modifier.padding(start = 2.dp, bottom = 6.dp), color = palette.muted)
    (1..31).chunked(7).forEach { week ->
        Row(Modifier.fillMaxWidth()) {
            week.forEach { number ->
                Pressable(
                    { onChange(number) }, Modifier.weight(1f).height(44.dp),
                    background = if (number == day) Red else Color.Transparent,
                    description = "Day $number", selected = number == day,
                ) { Text("$number", color = if (number == day) Color.White else palette.ink) }
            }
            if (week.size < 7) Spacer(Modifier.weight(7f - week.size))
        }
    }
    Text("Next: $next", Modifier.padding(start = 2.dp, top = 8.dp))
    if (day > 28) Text(
        "Shorter months use their last day.", Modifier.padding(start = 2.dp), color = palette.muted, fontSize = 15.sp,
    )
}
