package app.moneygoesbrr.ui.plan

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.moneygoesbrr.model.PlanPart
import app.moneygoesbrr.model.PlanProgress
import app.moneygoesbrr.model.total
import app.moneygoesbrr.text.formatRupiah
import app.moneygoesbrr.text.readRupiahField
import app.moneygoesbrr.ui.Message
import app.moneygoesbrr.ui.Route
import app.moneygoesbrr.ui.advice.Bubble
import app.moneygoesbrr.ui.form.RupiahTransformation
import app.moneygoesbrr.ui.month.AddButton
import app.moneygoesbrr.ui.month.AiProblemNote
import app.moneygoesbrr.ui.parts.AppDialog
import app.moneygoesbrr.ui.parts.Card
import app.moneygoesbrr.ui.parts.Chip
import app.moneygoesbrr.ui.parts.DialogBody
import app.moneygoesbrr.ui.parts.DialogButtons
import app.moneygoesbrr.ui.parts.DialogField
import app.moneygoesbrr.ui.parts.Heading
import app.moneygoesbrr.ui.parts.MoneyText
import app.moneygoesbrr.ui.parts.PageTitle
import app.moneygoesbrr.ui.parts.PillButton
import app.moneygoesbrr.ui.parts.PlainField
import app.moneygoesbrr.ui.parts.Pressable
import app.moneygoesbrr.ui.parts.QuestionDialog
import app.moneygoesbrr.ui.parts.Segments
import app.moneygoesbrr.ui.parts.TextAction
import app.moneygoesbrr.ui.parts.cardShadow
import app.moneygoesbrr.ui.theme.palette

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DivideScreen(model: DivideViewModel, open: (Route) -> Unit, back: () -> Unit, show: (Message) -> Unit) {
    val facts = model.facts
    val draft = model.draft
    // Null while no part is open. A part without a name is a new one.
    var changing by remember { mutableStateOf<PlanPart?>(null) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    val scroll = rememberScrollState()
    val focus = LocalFocusManager.current
    LaunchedEffect(draft?.said) {
        if (!draft?.said.isNullOrEmpty()) {
            focus.clearFocus()
            scroll.animateScrollTo(scroll.maxValue)
        }
    }
    LifecycleResumeEffect(Unit) {
        model.refresh()
        onPauseOrDispose { }
    }
    val behind = if (changing != null || deleting || model.needsConsent) Modifier.clearAndSetSemantics { } else Modifier
    Column(behind.fillMaxSize().safeDrawingPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { PageTitle(if (facts?.editing == true) "Edit plan" else "Divide salary", back) }
            if (draft?.before != null) TextAction("Undo", model::undo, Modifier.padding(end = 12.dp))
        }
        if (facts == null || draft == null) return@Column
        val last = facts.last
        if (draft.reviewing && last != null) {
            Column(Modifier.weight(1f).verticalScroll(scroll).padding(horizontal = 16.dp), Arrangement.spacedBy(10.dp)) {
                Review(last, facts)
                if (model.busy) Working("Learning from your last plan…")
                else if (draft.message.isNotEmpty()) Bubble(draft.message, mine = false)
            }
            Column(Modifier.padding(16.dp), Arrangement.spacedBy(10.dp)) {
                AiProblemNote(model.problem, hasText = false) { open(Route.GeminiKey) }
                val new = draft.way == Way.AI
                if (new) PillButton("See the new plan", model::seeParts, Modifier.fillMaxWidth(), strong = true, height = 54.dp)
                PillButton("Same as last time", { model.sameAgain(back) }, Modifier.fillMaxWidth(), strong = !new, height = 54.dp)
                if (!new) PillButton("Change it", model::seeParts, Modifier.fillMaxWidth(), enabled = !model.busy, height = 54.dp)
            }
            return@Column
        }
        Column(Modifier.weight(1f).verticalScroll(scroll).padding(horizontal = 16.dp), Arrangement.spacedBy(10.dp)) {
            if (facts.gone.total > 0) SalaryCard(facts)
            else Column(Modifier.padding(horizontal = 4.dp)) {
                Text("Salary", color = palette.muted)
                MoneyText(formatRupiah(facts.pay.amount), fontSize = 34.sp, maxLines = 1)
            }
            if (!facts.editing) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val ways = listOfNotNull((Way.AI to "AI plan").takeIf { facts.hasKey }, Way.SIMPLE to "50/30/20", Way.HAND to "By hand")
                ways.forEach { (way, label) -> Chip(label, draft.way == way, { model.choose(way) }) }
            }
            if (model.busy && draft.way != Way.AI && model.text.isBlank()) Working("Making your plan…")
            SplitBar(draft.parts, model.free, facts)
            PartList(partRows(draft, model, facts) { if (!model.busy) changing = it })
            PillButton("Add a part", { changing = NEW }, Modifier.fillMaxWidth(), enabled = !model.busy)
            if (!facts.hasKey) KeyCard { open(Route.GeminiKey) }
            if (draft.said.isNotEmpty()) {
                Bubble(draft.said, mine = true)
                Bubble(draft.message, mine = false)
            } else if (draft.message.isNotEmpty()) Bubble(draft.message, mine = false)
            if (model.busy && model.text.isNotBlank()) Working("Changing your plan…")
        }
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 16.dp), Arrangement.spacedBy(10.dp)) {
            AiProblemNote(model.problem, model.text.isNotBlank()) { open(Route.GeminiKey) }
            if (facts.hasKey) ChangeBox(model)
            // The keyboard needs the room.
            if (!WindowInsets.isImeVisible) {
                MoneyText(
                    when {
                        model.free < 0 -> "${formatRupiah(-model.free)} too much. Make a part smaller."
                        model.free == 0L -> "Tap a part to change it. All of it is divided."
                        else -> "Tap a part to change it. ${formatRupiah(model.free)} is kept free."
                    },
                    Modifier.fillMaxWidth().padding(horizontal = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    color = if (model.free < 0) warning else palette.muted, fontSize = 15.sp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (facts.editing) PillButton("Delete plan", { deleting = true }, height = 54.dp)
                    PillButton(
                        if (facts.editing) "Save" else "Use this plan", { model.use(back) }, Modifier.weight(1f), strong = true,
                        enabled = !model.busy && draft.parts.isNotEmpty() && model.free >= 0, height = 54.dp,
                    )
                }
            }
        }
    }
    changing?.let { part ->
        PartDialog(part.takeIf { it != NEW }, facts ?: return@let, model) { changing = null }
    }
    if (deleting) QuestionDialog(
        "Delete this plan?",
        "Your salary, your spending and the money in your goals stay. Home won’t ask to divide your salary anymore. You can " +
            "make a new plan on the Plan page at any time.",
        "Delete",
        {
            deleting = false
            model.delete { plan ->
                show(Message("Deleted your salary plan", "Undo", model.undoDelete(plan)))
                back()
            }
        },
        { deleting = false },
    )
    if (model.needsConsent) QuestionDialog(
        "Let Gemini plan your salary?",
        "To make a plan, Google’s Gemini gets your salary, what you already spent from it, your repeating bills, what you usually spend in each category, your " +
            "saving goals, how your last plan went, and what you type here. On the free plan, Google can use what it gets to " +
            "improve its products.",
        "OK, plan it", model::agree, model::refuse,
    )
}

private val NEW = PlanPart("", 0)
private val PERCENT = Regex(""",\s*\d+%\s*$""")

@Composable
private fun Working(text: String) = Text(
    text, Modifier.padding(start = 4.dp).semantics { liveRegion = LiveRegionMode.Polite }, color = palette.muted, fontSize = 15.sp,
)

@Composable
private fun KeyCard(onAdd: () -> Unit) = Card(padding = PaddingValues(start = 16.dp, top = 6.dp, end = 8.dp, bottom = 12.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Want a plan made for you?", Modifier.weight(1f), fontWeight = FontWeight.Medium)
        TextAction("Add key", onAdd)
    }
    Text("With your own Gemini key, the AI plans from your bills, spending and goals.", color = palette.muted, fontSize = 15.sp)
}

/** The salary, without what is already gone from it. */
@Composable
private fun SalaryCard(facts: DivideFacts) {
    val (pay, gone) = facts.pay to facts.gone
    val spent = gone.spent.entries.sortedByDescending { it.value }.mapNotNull { (id, amount) ->
        facts.categories.find { it.id == id }?.let { "${it.name} ${formatRupiah(amount)}" }
    }
    val saved = listOfNotNull("Goals ${formatRupiah(gone.saved)}".takeIf { gone.saved > 0 })
    PartList(listOf(
        { SumRow("Salary", formatRupiah(pay.amount), if (pay.arrived) "Came in on ${pay.from.short()}" else "Your usual amount") },
        { SumRow(if (gone.saved > 0) "Already used" else "Already spent", "-${formatRupiah(gone.total)}", (spent + saved).joinToString()) },
        { SumRow("Left to divide", formatRupiah(facts.toDivide.coerceAtLeast(0)), "Until ${pay.until.short()}", palette.good) },
    ))
}

@Composable
private fun SplitBar(parts: List<PlanPart>, free: Long, facts: DivideFacts) = Row(
    Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp).height(12.dp), Arrangement.spacedBy(4.dp),
) {
    val shares = parts.map { colorOf(it, facts.categories) to it.amount } + listOf(Free to free)
    shares.filter { it.second > 0 }.forEach { (color, amount) ->
        Box(Modifier.weight(amount.toFloat()).height(12.dp).background(color, CircleShape))
    }
}

private fun partRows(
    draft: DivideDraft, model: DivideViewModel, facts: DivideFacts, onTap: (PlanPart) -> Unit,
): List<@Composable () -> Unit> = buildList {
    draft.parts.forEach { part ->
        add {
            val was = draft.before?.let { old -> old.find { it.name == part.name }?.amount ?: 0 }
            val changed = was != null && was != part.amount
            Pressable({ onTap(part) }, Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), clickLabel = "Change") {
                PartRow(
                    part.name, colorOf(part, facts.categories), formatRupiah(part.amount),
                    if (changed) (if (was == 0L) "New" else "Was ${formatRupiah(was)}") else part.why.ifEmpty { about(part, facts) },
                    amountColor = if (changed) palette.good else palette.ink,
                )
            }
        }
    }
    val free = model.free
    val before = draft.before?.let { facts.toDivide - it.total }
    if (free > 0 || draft.parts.isEmpty()) add {
        val changed = before != null && before != free
        PartRow(
            "Kept free", Free, formatRupiah(free), if (changed) "Was ${formatRupiah(before)}" else "For surprises",
            amountColor = if (changed) palette.good else palette.ink,
        )
    }
}

/** What a part is for, when there is no reason to show. */
private fun about(part: PlanPart, facts: DivideFacts): String =
    if (part.saving) facts.goals.find { it.goal.id == part.goalId }?.goal?.name ?: "No goal yet"
    else facts.categories.filter { it.id in part.categoryIds }.joinToString { it.name }

@Composable
private fun Review(last: PlanProgress, facts: DivideFacts) = Card(padding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
    Heading("How the last one went")
    last.parts.forEach { progress ->
        val (part, used, ended) = progress
        val left = progress.left
        val (note, color) = when {
            part.saving && ended -> "This goal has ended" to palette.muted
            part.saving && part.goalId == null -> "${formatRupiah(part.amount)} to put aside" to palette.muted
            part.saving && left <= 0 -> "Saved" to palette.good
            part.saving -> "${formatRupiah(left)} didn’t go in" to warning
            left < 0 -> "${formatRupiah(-left)} over" to warning
            left == 0L -> "As planned" to palette.muted
            else -> "${formatRupiah(left)} under" to palette.muted
        }
        PartRow(part.name, colorOf(part, facts.categories), if (part.saving && part.goalId == null) "" else formatRupiah(used), note, color)
    }
    if (last.freeUsed > 0) {
        PartRow(
            "Kept free", Free, formatRupiah(last.freeUsed),
            if (last.freeLeft < 0) "${formatRupiah(-last.freeLeft)} over" else "${formatRupiah(last.freeLeft)} not used",
            if (last.freeLeft < 0) warning else palette.muted,
        )
    }
}

@Composable
private fun ChangeBox(model: DivideViewModel) {
    val shape = RoundedCornerShape(32.dp)
    Row(
        Modifier.fillMaxWidth().cardShadow(shape).background(palette.card, shape).padding(6.dp),
        Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
    ) {
        PlainField(
            model.text, model::type, "Change the plan", Modifier.weight(1f).padding(start = 16.dp, end = 6.dp), "make fun 300k",
            LocalTextStyle.current.copy(fontSize = 17.sp), readOnly = model.busy,
            keyboard = KeyboardOptions(imeAction = ImeAction.Send), onDone = model::change,
        )
        AddButton(model.busy, model.text.isNotBlank(), model::change, "Change")
    }
}

/** Adds a part when [old] is null. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PartDialog(old: PlanPart?, facts: DivideFacts, model: DivideViewModel, onClose: () -> Unit) =
    AppDialog(if (old == null) "New part" else "Change part", onClose) {
        var saving by remember { mutableStateOf(old?.saving ?: false) }
        var name by remember { mutableStateOf(old?.name.orEmpty()) }
        var amount by remember { mutableStateOf(old?.amount?.toString().orEmpty()) }
        var chosen by remember { mutableStateOf(old?.categoryIds.orEmpty()) }
        var goal by remember { mutableStateOf(old?.goalId) }
        val value = readRupiahField(amount)
        val ready = value != null && (saving || chosen.isNotEmpty())
        // Without a name of its own, it is called after what is in it.
        val usual = if (saving) facts.goals.find { it.goal.id == goal }?.goal?.name ?: "Saving"
            else facts.categories.filter { it.id in chosen }.joinToString { it.name }.ifEmpty { "Name" }
        fun save() {
            if (!ready) return
            // "Wants, 30%" is only true for the old amount, and so is the reason.
            val typed = if (value == old?.amount) name else name.replace(PERCENT, "")
            model.setPart(old, PlanPart(
                typed.trim().ifEmpty { usual }, value, if (saving) emptySet() else chosen, saving, goal.takeIf { saving },
                old?.why?.takeIf { old.amount == value && old.categoryIds == chosen && old.goalId == goal }.orEmpty(),
            ))
            onClose()
        }
        DialogBody {
            Segments(listOf(false to "Spending", true to "Saving"), saving, { saving = it })
            DialogField(amount, { amount = it }, "Amount", "Rp500.000", ::save, number = true, transformation = RupiahTransformation)
            DialogField(name, { name = it }, "Name", usual, ::save)
            Text(if (saving) "Which goal?" else "What counts toward it?", color = palette.muted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (saving) {
                    facts.goals.forEach { Chip(it.goal.name, goal == it.goal.id, { goal = it.goal.id }) }
                    Chip("No goal yet", goal == null, { goal = null })
                } else facts.categories.forEach { category ->
                    val on = category.id in chosen
                    Chip(category.name, on, { chosen = if (on) chosen - category.id else chosen + category.id })
                }
            }
        }
        DialogButtons(onClose, if (old == null) "Add" else "Save", ::save, ready) {
            if (old != null) TextAction("Delete", { model.remove(old); onClose() })
        }
    }
