package app.moneygoesbrr.ui.month

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.moneygoesbrr.advice.Alert
import app.moneygoesbrr.advice.AlertKind
import app.moneygoesbrr.advice.percent
import app.moneygoesbrr.text.formatRupiah
import app.moneygoesbrr.text.readTotal
import app.moneygoesbrr.ui.form.RupiahTransformation
import app.moneygoesbrr.ui.parts.AppDialog
import app.moneygoesbrr.ui.parts.Card
import app.moneygoesbrr.ui.parts.DialogBody
import app.moneygoesbrr.ui.parts.DialogButtons
import app.moneygoesbrr.ui.parts.DialogField
import app.moneygoesbrr.ui.parts.Heading
import app.moneygoesbrr.ui.parts.Icons
import app.moneygoesbrr.ui.parts.MoneyText
import app.moneygoesbrr.ui.parts.PillButton
import app.moneygoesbrr.ui.parts.RoundButton
import app.moneygoesbrr.ui.parts.TextAction
import app.moneygoesbrr.ui.theme.palette

internal val outside = PaddingValues(horizontal = 16.dp, vertical = 4.dp)

/** Keeps showing the last value while its card shrinks away. */
@Composable
internal fun <T : Any> lastOf(value: T?): T? {
    var last by remember { mutableStateOf(value) }
    if (value != null && value != last) last = value
    return value ?: last
}

@Composable
fun AlertCard(current: Alert?, onClose: (AlertKind) -> Unit) {
    val alert = lastOf(current) ?: return
    val share = percent(alert.share)
    val (title, text) = when (alert.kind) {
        AlertKind.BELOW_ZERO -> "Your money is below zero" to "An entry may be missing or wrong. Tap your money to correct it."
        AlertKind.OVER_80 -> "Almost all is spent" to "You’ve used $share of your money this month."
        AlertKind.OVER_HALF -> "More than half is spent" to "You’ve used $share of your money this month."
        AlertKind.ONE_CATEGORY -> alert.category?.category?.name.orEmpty().let {
            "Most of it went to $it" to "$it is $share of your spending this month."
        }
    }
    Row(
        Modifier.padding(outside).fillMaxWidth().background(palette.raised, RoundedCornerShape(20.dp))
            .padding(start = 16.dp, top = 8.dp, end = 4.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(text, color = palette.ink.copy(alpha = 0.8f), fontSize = 15.sp)
        }
        RoundButton(Icons.Close, "Close alert", { onClose(alert.kind) }, tint = palette.muted)
    }
}

/** Automatic backup hasn't worked for days, so the records are at risk without the person knowing. */
@Composable
fun BackupStoppedCard(onFix: () -> Unit) = Card(Modifier.padding(outside), PaddingValues(16.dp), palette.raised) {
    Heading("Automatic backup stopped")
    Text(
        "The app can’t save to the file you chose. Choose a new place to keep your records safe.",
        Modifier.padding(top = 2.dp, bottom = 12.dp), color = palette.ink.copy(alpha = 0.8f), fontSize = 15.sp,
    )
    PillButton("Fix it", onFix, strong = true)
}

/** The records were damaged, so the app is empty. This stays until the person decides, because new records can hide it. */
@Composable
fun DamagedCard(onRestore: () -> Unit, onStartOver: () -> Unit) = Card(Modifier.padding(outside), PaddingValues(16.dp), palette.raised) {
    Heading("Your records were damaged")
    Text(
        "This phone couldn’t read them any more, so the app is empty. If you have a backup, restore it to get them back. " +
            "Automatic backup waits, so it can’t replace your last copy.",
        Modifier.padding(top = 2.dp, bottom = 12.dp), color = palette.ink.copy(alpha = 0.8f), fontSize = 15.sp,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PillButton("Restore a backup", onRestore, strong = true)
        PillButton("Start over", onStartOver)
    }
}

@Composable
fun UnsureCard(model: MonthViewModel) {
    val line = lastOf(model.unsure) ?: return
    Card(Modifier.padding(outside), PaddingValues(start = 16.dp, top = 4.dp, end = 4.dp, bottom = 14.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Heading("Did you spend this, or are you asking?", Modifier.weight(1f))
            RoundButton(Icons.Close, "Close question", model::forgetUnsure, tint = palette.muted)
        }
        MoneyText("“$line”", Modifier.padding(end = 12.dp, bottom = 12.dp), color = palette.muted)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton("I spent it", model::itWasSpent, enabled = !model.busy)
            PillButton("I’m asking", model::itWasAQuestion, enabled = !model.busy)
        }
    }
}

/**
 * Sets or corrects the total. [now] fills the field, unless amounts are hidden. [onCount] forgets a typed
 * total, and is null when there is none.
 */
@Composable
fun MoneyDialog(
    now: Long?, inGoals: Long, onSave: (Long) -> Unit, onCount: (() -> Unit)?, onClose: () -> Unit,
) = AppDialog("Your money", onClose) {
    var typed by rememberSaveable { mutableStateOf(now?.coerceAtLeast(0)?.toString().orEmpty()) }
    val amount = readTotal(typed)
    val save = { if (amount != null) { onSave(amount); onClose() } }
    DialogBody {
        DialogField(
            typed, { typed = it }, "Your money", "Rp2.000.000", save, number = true, transformation = RupiahTransformation,
        )
        Text(
            "This adds up by itself from the money you put in and spend. To correct it, type everything you have " +
                "right now: cash, bank and e-wallets together.",
            color = palette.muted, fontSize = 15.sp,
        )
        if (inGoals > 0) {
            MoneyText("Leave out the ${formatRupiah(inGoals)} in your goals.", color = palette.muted, fontSize = 15.sp)
        }
        onCount?.let { TextAction("Count from my entries", { it(); onClose() }) }
    }
    DialogButtons(onClose, "Save", save, ready = amount != null)
}
