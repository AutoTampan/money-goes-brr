package app.moneygoesbrr.ui.plan

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.moneygoesbrr.model.Category
import app.moneygoesbrr.model.Entry
import app.moneygoesbrr.model.PartProgress
import app.moneygoesbrr.model.Pay
import app.moneygoesbrr.model.PlanPart
import app.moneygoesbrr.model.PlanProgress
import app.moneygoesbrr.model.PlanState
import app.moneygoesbrr.text.formatRupiah
import app.moneygoesbrr.ui.Message
import app.moneygoesbrr.ui.Route
import app.moneygoesbrr.ui.parts.Card
import app.moneygoesbrr.ui.parts.EntryRow
import app.moneygoesbrr.ui.parts.Heading
import app.moneygoesbrr.ui.parts.MoneyText
import app.moneygoesbrr.ui.parts.PillButton
import app.moneygoesbrr.ui.parts.TextAction
import app.moneygoesbrr.ui.parts.color
import app.moneygoesbrr.ui.theme.palette
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dayAndMonth = DateTimeFormatter.ofPattern("d MMMM", Locale.ENGLISH)
internal fun LocalDate.short(): String = format(dayAndMonth)

/** The grey of "Kept free". */
internal val Free = Color(0xFF8E959C)
private val Saved = Color(0xFF8CCB98)

/** Which category gives a part its colour, when it has several. */
private val leading = listOf("bills", "food", "fun", "transport", "health", "shopping")

internal fun colorOf(part: PlanPart, categories: List<Category>): Color {
    if (part.saving) return Saved
    val own = categories.filter { it.id in part.categoryIds }
    // Needs would look like Bills, and it is mostly food.
    val order = if (own.size > 2) listOf("food") + leading else leading
    return (own.minByOrNull { order.indexOf(it.builtInKey).let { at -> if (at < 0) order.size else at } })?.color ?: Free
}

internal val warning: Color @Composable get() = if (palette.dark) Color(0xFFF9B52B) else Color(0xFF8A5A00)

private fun daysToGo(days: Long) = if (days == 1L) "1 day to go" else "$days days to go"

/** The card on Home: a question when a salary came in, and how the plan is going after that. */
@Composable
fun PlanCard(page: PlanPage, open: (Route) -> Unit, onSee: () -> Unit, onNotNow: (Pay) -> Unit) {
    val now = page.state.now
    if (now != null) {
        Card(padding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 12.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Heading("Salary plan")
                TextAction("See plan", onSee)
            }
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                MoneyText(leftOrOver(now.left), Modifier.weight(1f))
                Text(daysToGo(now.daysToGo(page.today)), color = palette.muted)
            }
            page.low?.let { MoneyText(lowText(it), Modifier.padding(top = 4.dp), color = warning, fontSize = 15.sp) }
        }
        return
    }
    val pay = page.state.pay ?: return
    Card(color = palette.raised, padding = PaddingValues(16.dp)) {
        Heading("Divide your salary?")
        MoneyText(
            if (page.state.gone.total > 0) "${formatRupiah(page.state.toDivide)} of your salary is left. Plan what it’s for until ${pay.until.short()}."
            else "${formatRupiah(pay.amount)} came in${if (pay.from == page.today) " today" else ""}. " +
                "Plan what it’s for until ${pay.until.short()}.",
            Modifier.padding(top = 2.dp, bottom = 12.dp), color = palette.ink.copy(alpha = 0.8f),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton("Divide it", { open(Route.Divide) }, Modifier.weight(1f), strong = true)
            TextAction("Not now", { onNotNow(pay) }, Modifier.weight(1f))
        }
    }
}

/** Whether Home shows [PlanCard]. A salary that isn't recorded yet, or is all spent, is only on the Plan page. */
val PlanPage.onHome: Boolean get() = state.now != null || state.pay?.arrived == true && state.toDivide > 0 && !skipped

private fun leftOrOver(left: Long) = if (left < 0) "${formatRupiah(-left)} over" else "${formatRupiah(left)} left"

private fun lowText(low: PartProgress) = when {
    low.left < 0 -> "${low.part.name} is ${formatRupiah(-low.left)} over"
    low.left == 0L -> "${low.part.name} has nothing left"
    else -> "${low.part.name} has ${formatRupiah(low.left)} left"
}

@Composable
fun PlanTab(model: PlanViewModel, page: PlanPage, open: (Route) -> Unit, show: (Message) -> Unit) {
    val now = page.state.now
    if (now == null) {
        val maybe = page.state.maybeSalary
        Column(Modifier.padding(16.dp), Arrangement.spacedBy(10.dp)) {
            if (maybe.isNotEmpty()) PickSalary(maybe, page.categories) { model.useAsSalary(it, show) }
            if (maybe.isNotEmpty() && page.state.pay == null) {
                PillButton("My salary isn’t here", { open(Route.RepeatForm()) }, Modifier.fillMaxWidth())
            } else Start(page.state, open)
        }
        return
    }
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, top = 8.dp, end = 12.dp, bottom = 14.dp), verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f)) {
            Text(if (now.left < 0) "Over, until ${now.plan.until.short()}" else "Left until ${now.plan.until.short()}", color = palette.muted)
            MoneyText(formatRupiah(if (now.left < 0) -now.left else now.left), fontSize = 34.sp, maxLines = 1)
        }
        TextAction("Edit", { open(Route.Divide) })
    }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), Arrangement.spacedBy(10.dp)) {
        SpendingParts(now, page)
        val saving = now.parts.filter { it.part.saving }
        if (saving.isNotEmpty()) PartList(saving.map { progress -> { SavingRow(progress, model, open) } })
        val gone = now.gone.total
        if (gone > 0) PartList(listOf { SumRow("Before this plan", formatRupiah(gone), "Already used from this salary") })
    }
}

/** Money that came in, for when none of it is recorded as the salary. */
@Composable
private fun PickSalary(entries: List<Entry>, categories: List<Category>, onPick: (Entry) -> Unit) = Card(padding = PaddingValues(16.dp)) {
    Heading("Which one is your salary?")
    Text("Tap the money that you want to divide.", Modifier.padding(bottom = 6.dp), color = palette.muted)
    entries.forEach { entry ->
        categories.find { it.id == entry.categoryId }?.let { EntryRow(entry, it, { onPick(entry) }, note = entry.date.short()) }
    }
}

/** What to do when the salary isn't divided. */
@Composable
private fun Start(state: PlanState, open: (Route) -> Unit) = Card(color = palette.raised, padding = PaddingValues(16.dp)) {
    val pay = state.pay
    val gone = state.gone.total
    val allSpent = pay != null && state.toDivide <= 0
    Heading(if (allSpent) "This salary is all spent" else "Divide your salary")
    MoneyText(
        when {
            allSpent -> "${formatRupiah(gone)} is already used since ${pay.from.short()}, and your salary was " +
                "${formatRupiah(pay.amount)}. You can divide the next one when it comes in."
            pay != null && gone > 0 -> "${formatRupiah(pay.amount)} ${if (pay.arrived) "came in on" else "since"} ${pay.from.short()}, and " +
                "${formatRupiah(gone)} is already used. Plan what the other ${formatRupiah(state.toDivide)} is for, until ${pay.until.short()}."
            pay == null -> "Give each part of your salary a purpose, and see what is left of it during the month. First add your " +
                "salary as repeating money."
            !pay.arrived -> "Plan what your ${formatRupiah(pay.amount)} is for, until ${pay.until.short()}."
            else -> "${formatRupiah(pay.amount)} came in on ${pay.from.short()}. Plan what it’s for until ${pay.until.short()}."
        },
        Modifier.padding(top = 2.dp, bottom = if (allSpent) 0.dp else 12.dp), color = palette.ink.copy(alpha = 0.8f),
    )
    if (allSpent) return@Card
    if (pay == null) PillButton("Add your salary", { open(Route.RepeatForm()) }, Modifier.fillMaxWidth(), strong = true)
    else PillButton(if (state.last != null) "See how the last one went" else "Divide it", { open(Route.Divide) }, Modifier.fillMaxWidth(), strong = true)
}

@Composable
private fun SpendingParts(now: PlanProgress, page: PlanPage) = PartList(buildList {
    now.parts.filterNot { it.part.saving }.forEach { progress ->
        add {
            val (part, used) = progress
            val low = progress == page.low
            val spent = "${formatRupiah(used)} of ${formatRupiah(part.amount)} spent"
            SpendingRow(
                part.name, colorOf(part, page.categories), used, part.amount,
                if (low) "$spent, ${daysToGo(now.daysToGo(page.today))}" else spent, low || progress.left < 0,
            )
        }
    }
    if (now.free != 0L || now.freeUsed > 0) add {
        SpendingRow(
            "Kept free", Free, now.freeUsed, now.free,
            if (now.freeUsed > 0) "${formatRupiah(now.freeUsed)} of ${formatRupiah(now.free.coerceAtLeast(0))} spent" else "For spending that fits no other part",
            now.freeLeft < 0,
        )
    }
})

@Composable
private fun SpendingRow(name: String, color: Color, used: Long, amount: Long, note: String, warn: Boolean) =
    PartRow(name, color, leftOrOver(amount - used), note, if (warn) warning else palette.muted) {
        val share = if (amount > 0) (used.toFloat() / amount).coerceIn(0f, 1f) else 1f
        Box(Modifier.padding(vertical = 6.dp).fillMaxWidth().height(8.dp).background(palette.track, CircleShape)) {
            Box(Modifier.fillMaxWidth(share).fillMaxHeight().background(color, CircleShape))
        }
    }

@Composable
private fun SavingRow(progress: PartProgress, model: PlanViewModel, open: (Route) -> Unit) {
    val (part, saved, ended) = progress
    val left = progress.left
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            PartRow(
                part.name, Saved, "",
                when {
                    ended -> "This goal has ended"
                    part.goalId == null -> "${formatRupiah(part.amount)} to put aside, without a goal"
                    left <= 0 -> "${formatRupiah(saved)} is in your goal"
                    saved > 0 -> "${formatRupiah(left)} of ${formatRupiah(part.amount)} is still waiting to go to your goal"
                    else -> "${formatRupiah(left)} is waiting to go to your goal"
                },
            )
        }
        if (!ended && part.goalId == null) TextAction("Pick a goal", { open(Route.Divide) })
        else if (!ended && left > 0) TextAction("Put it in", { model.putIn(part) })
    }
}

internal val app.moneygoesbrr.ui.theme.Palette.track: Color get() = if (dark) Color(0xFF43494F) else raised

/** An amount without a part of its own. */
@Composable
internal fun SumRow(name: String, amount: String, note: String, color: Color = palette.ink) = Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
        Text(name, Modifier.weight(1f), fontWeight = FontWeight.Medium)
        MoneyText(amount, color = color, fontWeight = FontWeight.Medium, maxLines = 1)
    }
    MoneyText(note, color = palette.muted, fontSize = 14.sp)
}

/** Rows in one card, with a thin line between them. */
@Composable
internal fun PartList(rows: List<@Composable () -> Unit>) = Card(padding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
    rows.forEachIndexed { index, row ->
        key(index) {
            if (index > 0) HorizontalDivider(color = palette.track)
            row()
        }
    }
}

@Composable
internal fun PartRow(
    name: String, color: Color, amount: String, note: String, noteColor: Color = palette.muted,
    amountColor: Color = palette.ink, modifier: Modifier = Modifier, middle: @Composable () -> Unit = {},
) = Row(modifier.fillMaxWidth().padding(vertical = 10.dp), Arrangement.spacedBy(12.dp)) {
    Box(Modifier.padding(top = 6.dp).size(11.dp).background(color, CircleShape))
    Column(Modifier.weight(1f)) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
            Text(name, Modifier.weight(1f), fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (amount.isNotEmpty()) MoneyText(amount, color = amountColor, fontWeight = FontWeight.Medium, maxLines = 1)
        }
        middle()
        if (note.isNotEmpty()) MoneyText(note, color = noteColor, fontSize = 14.sp)
    }
}
