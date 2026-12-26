package app.moneygoesbrr.ui.goals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.moneygoesbrr.data.Closed
import app.moneygoesbrr.model.Category
import app.moneygoesbrr.model.GoalMove
import app.moneygoesbrr.model.GoalProgress
import app.moneygoesbrr.text.formatRupiah
import app.moneygoesbrr.text.readRupiahField
import app.moneygoesbrr.ui.Route
import app.moneygoesbrr.ui.form.RupiahTransformation
import app.moneygoesbrr.ui.fullTitle
import app.moneygoesbrr.ui.parts.AppDialog
import app.moneygoesbrr.ui.parts.Card
import app.moneygoesbrr.ui.parts.Chip
import app.moneygoesbrr.ui.parts.DialogBody
import app.moneygoesbrr.ui.parts.DialogButtons
import app.moneygoesbrr.ui.parts.DialogField
import app.moneygoesbrr.ui.parts.Heading
import app.moneygoesbrr.ui.parts.LocalAmountsHidden
import app.moneygoesbrr.ui.parts.MoneyText
import app.moneygoesbrr.ui.parts.PageTitle
import app.moneygoesbrr.ui.parts.PillButton
import app.moneygoesbrr.ui.parts.TextAction
import app.moneygoesbrr.ui.theme.palette
import java.time.LocalDate

private enum class Asking { ADD, TAKE, BUY }

/** One goal. [onBought] leaves the page and offers Undo. */
@Composable
fun GoalScreen(model: GoalViewModel, open: (Route) -> Unit, back: () -> Unit, onBought: (String, Closed) -> Unit) {
    val page by model.page.collectAsStateWithLifecycle()
    var asking by rememberSaveable { mutableStateOf<Asking?>(null) }
    val behind = if (asking != null) Modifier.clearAndSetSemantics { } else Modifier
    val shown = page ?: return
    val progress = shown.progress
    Column(behind.fillMaxSize().safeDrawingPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { PageTitle(progress?.goal?.name ?: "Saving", back) }
            if (progress != null) TextAction("Edit", { open(Route.GoalForm(progress.goal.id)) }, Modifier.padding(end = 12.dp))
        }
        if (progress == null) {
            Text("This goal has ended.", Modifier.padding(24.dp), color = palette.muted)
            return@Column
        }
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
            Arrangement.spacedBy(10.dp),
        ) {
            Card { ProgressLines(progress, "Saved so far", model.today) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton("Add money", { asking = Asking.ADD }, Modifier.weight(1f), strong = true, height = 52.dp)
                PillButton("Take out", { asking = Asking.TAKE }, Modifier.weight(1f), enabled = progress.saved > 0, height = 52.dp)
            }
            PillButton("I bought it", { asking = Asking.BUY }, Modifier.fillMaxWidth(), height = 52.dp)
            History(shown.moves, model.today)
        }
    }
    if (progress == null) return
    val close = { asking = null }
    when (asking) {
        Asking.ADD -> AmountDialog("Add money", null, close) { model.move(it) }
        Asking.TAKE -> AmountDialog("Take out", progress.saved, close) { model.move(-it) }
        Asking.BUY -> BuyDialog(progress, shown.categories, close) { price, category ->
            model.buy(price, category) { onBought(progress.goal.name, it) }
        }
        null -> Unit
    }
}

@Composable
private fun History(moves: List<GoalMove>, today: LocalDate) = Card {
    Heading("History")
    if (moves.isEmpty()) Text("Nothing saved yet", Modifier.padding(vertical = 6.dp), color = palette.muted)
    moves.forEach { move ->
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), Arrangement.SpaceBetween) {
            Text(move.day.fullTitle(today), color = palette.muted)
            val saved = move.amount > 0
            MoneyText(
                (if (saved) "+" else "-") + formatRupiah(if (saved) move.amount else -move.amount),
                color = if (saved) palette.good else palette.ink, fontWeight = FontWeight.Medium,
            )
        }
    }
}

/** Asks for an amount, up to [most] if there is a limit. */
@Composable
private fun AmountDialog(title: String, most: Long?, onClose: () -> Unit, onSave: (Long) -> Unit) = AppDialog(title, onClose) {
    var typed by rememberSaveable { mutableStateOf("") }
    val amount = readRupiahField(typed)
    val fits = amount != null && (most == null || amount <= most)
    val save = { if (amount != null && fits) { onSave(amount); onClose() } }
    DialogBody {
        DialogField(typed, { typed = it }, "Amount", "Rp100.000", save, number = true, transformation = RupiahTransformation)
        MoneyText(
            if (most == null) "It leaves “Your money” and goes into this goal."
            else "It goes back to “Your money”. This goal has ${formatRupiah(most)}.",
            color = palette.muted, fontSize = 15.sp,
        )
    }
    DialogButtons(onClose, "Save", save, ready = fits)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BuyDialog(
    progress: GoalProgress, categories: List<Category>, onClose: () -> Unit, onBuy: (Long, Long) -> Unit,
) = AppDialog("I bought it", onClose) {
    // While amounts are hidden, the field must not give the saved one away.
    val hidden = LocalAmountsHidden.current
    var typed by rememberSaveable { mutableStateOf(if (hidden || progress.saved == 0L) "" else "${progress.saved}") }
    val usual = categories.find { it.builtInKey == "shopping" } ?: categories.first { it.isOther }
    var chosen by rememberSaveable { mutableLongStateOf(usual.id) }
    val price = readRupiahField(typed)
    val save = { if (price != null) { onBuy(price, chosen); onClose() } }
    DialogBody {
        Text("What did it cost?", color = palette.muted)
        DialogField(typed, { typed = it }, "Price", "Rp5.000.000", save, number = true, transformation = RupiahTransformation)
        val left = progress.saved - (price ?: progress.saved)
        MoneyText(
            when {
                left > 0 -> "Your savings pay for it, and ${formatRupiah(left)} goes back to “Your money”."
                left < 0 -> "Your savings pay first, and ${formatRupiah(-left)} comes out of “Your money”."
                else -> "Your savings pay for it."
            },
            color = palette.muted, fontSize = 15.sp,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            categories.forEach { Chip(it.name, it.id == chosen, { chosen = it.id }) }
        }
    }
    DialogButtons(onClose, "Save", save, ready = price != null)
}
