package app.moneygoesbrr.ui.goals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.moneygoesbrr.data.Closed
import app.moneygoesbrr.text.formatRupiah
import app.moneygoesbrr.ui.form.RupiahTransformation
import app.moneygoesbrr.ui.parts.AppDialog
import app.moneygoesbrr.ui.parts.Card
import app.moneygoesbrr.ui.parts.DialogBody
import app.moneygoesbrr.ui.parts.DialogButtons
import app.moneygoesbrr.ui.parts.Icons
import app.moneygoesbrr.ui.parts.MoneyText
import app.moneygoesbrr.ui.parts.PageTitle
import app.moneygoesbrr.ui.parts.PillButton
import app.moneygoesbrr.ui.parts.PlainField
import app.moneygoesbrr.ui.parts.RoundButton
import app.moneygoesbrr.ui.parts.TextAction
import app.moneygoesbrr.ui.theme.palette
import app.moneygoesbrr.ui.title
import java.time.YearMonth

/** Adds or changes a goal. [onDeleted] leaves the page and offers Undo. */
@Composable
fun GoalFormScreen(model: GoalFormViewModel, back: () -> Unit, onDeleted: (String, Closed) -> Unit) {
    var deleting by rememberSaveable { mutableStateOf(false) }
    val behind = if (deleting) Modifier.clearAndSetSemantics { } else Modifier
    val fields = model.fields
    Column(behind.fillMaxSize().safeDrawingPadding()) {
        PageTitle(if (model.editing) "Edit goal" else "New goal", back)
        if (fields == null) return@Column
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            Arrangement.spacedBy(8.dp),
        ) {
            val style = LocalTextStyle.current.copy(fontSize = 20.sp)
            Card {
                Text("What are you saving for?", color = palette.muted)
                PlainField(
                    fields.name, { model.change(fields.copy(name = it)) }, "What are you saving for?",
                    Modifier.fillMaxWidth().padding(vertical = 4.dp), "Laptop", style,
                    keyboard = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
                )
            }
            Card {
                Text("How much do you need?", color = palette.muted)
                PlainField(
                    fields.target, { model.change(fields.copy(target = it)) }, "How much do you need?",
                    Modifier.fillMaxWidth().padding(vertical = 4.dp), "Rp5.000.000", style,
                    keyboard = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    transformation = RupiahTransformation,
                )
            }
            MonthCard(fields.month, YearMonth.from(model.today)) { model.change(fields.copy(month = it)) }
            model.problem?.let {
                Text(it, Modifier.padding(6.dp).semantics { liveRegion = LiveRegionMode.Polite }, color = palette.accentText)
            }
        }
        Row(Modifier.padding(16.dp), Arrangement.spacedBy(8.dp)) {
            if (model.editing) PillButton("Delete", { deleting = true }, height = 58.dp)
            PillButton(
                "Save", { model.save(back) }, Modifier.weight(1f), strong = true,
                enabled = fields.name.isNotBlank() && model.target != null, height = 58.dp,
            )
        }
    }
    if (deleting && fields != null) {
        AppDialog("Delete this goal?", { deleting = false }) {
            DialogBody {
                MoneyText(
                    if (model.held > 0) "The ${formatRupiah(model.held)} in it goes back to “Your money”." else "It has no money in it.",
                )
            }
            DialogButtons({ deleting = false }, "Delete", {
                deleting = false
                model.delete { onDeleted(fields.name.trim(), it) }
            })
        }
    }
}

@Composable
private fun MonthCard(month: YearMonth?, now: YearMonth, onChange: (YearMonth?) -> Unit) = Card {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text("When do you want it?", Modifier.weight(1f), color = palette.muted)
        if (month == null) TextAction("Set a month", { onChange(now.plusMonths(3)) })
        else TextAction("Remove", { onChange(null) })
    }
    if (month == null) {
        Text("No date", fontSize = 20.sp)
        return@Card
    }
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        RoundButton(Icons.Left, "Earlier month", { onChange(month.minusMonths(1)) }, enabled = month > now)
        Text(month.title(), Modifier.weight(1f), fontSize = 20.sp, textAlign = TextAlign.Center)
        RoundButton(Icons.Right, "Later month", { onChange(month.plusMonths(1)) })
    }
}
