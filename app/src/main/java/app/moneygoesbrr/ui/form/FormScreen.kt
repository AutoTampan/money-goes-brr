package app.moneygoesbrr.ui.form

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.moneygoesbrr.model.Category
import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.model.nextTime
import app.moneygoesbrr.text.formatRupiah
import app.moneygoesbrr.ui.Message
import app.moneygoesbrr.ui.fullTitle
import app.moneygoesbrr.ui.parts.Card
import app.moneygoesbrr.ui.parts.Chip
import app.moneygoesbrr.ui.parts.Icons
import app.moneygoesbrr.ui.parts.LineIcon
import app.moneygoesbrr.ui.parts.PageTitle
import app.moneygoesbrr.ui.parts.PillButton
import app.moneygoesbrr.ui.parts.PlainField
import app.moneygoesbrr.ui.parts.Pressable
import app.moneygoesbrr.ui.parts.Segments
import app.moneygoesbrr.ui.parts.TextAction
import app.moneygoesbrr.ui.parts.cardShadow
import app.moneygoesbrr.ui.theme.Red
import app.moneygoesbrr.ui.theme.palette
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun FormScreen(model: FormViewModel, back: () -> Unit, show: (Message) -> Unit) {
    LaunchedEffect(model.missing) { if (model.missing) back() }
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        PageTitle(if (model.editing) "Edit entry" else "New entry", back)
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
            DescriptionCard("What was it?", fields.description) { model.change(fields.copy(description = it)) }
            CategoryCard(model.categories, fields.direction, fields.categoryId) {
                model.change(fields.copy(categoryId = it))
            }
            DateCard(fields.date, model.today) { model.change(fields.copy(date = it)) }
            if (!model.editing) {
                RepeatSwitch(fields.repeats, nextTime(fields.date.dayOfMonth, model.today).fullTitle(model.today)) {
                    model.change(fields.copy(repeats = it))
                }
            }
        }
        Row(Modifier.padding(16.dp), Arrangement.spacedBy(8.dp)) {
            if (model.editing) {
                PillButton("Delete", {
                    model.delete { entry ->
                        show(Message("Deleted “${entry.description}”", "Undo", model.undoDelete(entry)))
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
}

@Composable
internal fun DescriptionCard(question: String, text: String, placeholder: String = "", onChange: (String) -> Unit) = Card {
    Text(question, color = palette.muted)
    PlainField(
        text, onChange, question, Modifier.fillMaxWidth().padding(vertical = 4.dp), placeholder,
        LocalTextStyle.current.copy(fontSize = 20.sp),
        keyboard = KeyboardOptions(KeyboardCapitalization.None, imeAction = ImeAction.Done),
    )
}

@Composable
private fun RepeatSwitch(on: Boolean, next: String, onChange: (Boolean) -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier.fillMaxWidth().cardShadow(shape).background(palette.card, shape).clip(shape)
            .toggleable(on, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = 60.dp).padding(horizontal = 18.dp, vertical = 8.dp),
        Arrangement.SpaceBetween, Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).animateContentSize()) {
            Text("Repeat every month")
            if (on) Text("Next: $next", color = palette.muted, fontSize = 15.sp)
        }
        Switch(
            on, null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White, checkedTrackColor = Red, uncheckedThumbColor = palette.muted,
                uncheckedTrackColor = palette.raised, uncheckedBorderColor = palette.muted,
            ),
        )
    }
}

private val AMOUNT_SIZES = listOf(48.sp, 38.sp, 28.sp, 22.sp, 16.sp)

@Composable
internal fun AmountCard(text: String, amount: Long?, onChange: (String) -> Unit) = Card {
    Text("Amount", color = palette.muted)
    val measurer = rememberTextMeasurer()
    val style = LocalTextStyle.current.copy(lineHeight = 58.sp)
    BoxWithConstraints {
        // The largest size at which all of it fits, with a little room for the cursor.
        val room = constraints.maxWidth - with(LocalDensity.current) { 4.dp.roundToPx() }
        val shown = RupiahTransformation.filter(AnnotatedString(text)).text
        val size = AMOUNT_SIZES.firstOrNull {
            measurer.measure(shown, style.copy(fontSize = it), softWrap = false, maxLines = 1).size.width <= room
        } ?: AMOUNT_SIZES.last()
        PlainField(
            text, onChange, "Amount", Modifier.fillMaxWidth(), "Rp0", style.copy(fontSize = size),
            keyboard = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
            transformation = RupiahTransformation,
        )
    }
    // "15k" is allowed too, so show what it was read as.
    AnimatedVisibility(amount != null && !text.trim().all(Char::isDigit)) {
        Text(formatRupiah(amount ?: 0), color = palette.muted)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CategoryCard(
    categories: List<Category>, chosenDirection: Direction, chosen: Long, onChoose: (Long) -> Unit,
) = Card(padding = PaddingValues(16.dp)) {
    Text("Category", Modifier.padding(start = 2.dp, bottom = 10.dp), color = palette.muted)
    AnimatedContent(
        chosenDirection, label = "categories", transitionSpec = { fadeIn() togetherWith fadeOut() },
    ) { direction ->
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            categories.filter { it.direction == direction }.forEach { category ->
                Chip(category.name, category.id == chosen, { onChoose(category.id) })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateCard(date: LocalDate, today: LocalDate, onChange: (LocalDate) -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    val shape = RoundedCornerShape(20.dp)
    Pressable({ picking = true }, Modifier.cardShadow(shape), background = palette.card, shape = shape) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 18.dp),
            Arrangement.SpaceBetween, Alignment.CenterVertically,
        ) {
            Text(date.fullTitle(today))
            LineIcon(Icons.Calendar)
        }
    }
    if (!picking) return

    // The picker counts in UTC days.
    fun LocalDate.millis() = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val state = rememberDatePickerState(
        date.millis(), yearRange = 2000..today.year,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= today.millis()
            override fun isSelectableYear(year: Int) = year <= today.year
        },
    )
    val colors = DatePickerDefaults.colors(containerColor = palette.card)
    DatePickerDialog(
        { picking = false },
        confirmButton = {
            TextAction("OK", {
                state.selectedDateMillis?.let {
                    onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                }
                picking = false
            })
        },
        dismissButton = { TextAction("Cancel", { picking = false }) },
        colors = colors,
    ) { DatePicker(state, colors = colors) }
}
