package app.moneygoesbrr.ui.month

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.moneygoesbrr.ai.AiProblem
import app.moneygoesbrr.model.CategoryTotal
import app.moneygoesbrr.model.MonthSummary
import app.moneygoesbrr.text.formatRupiah
import app.moneygoesbrr.text.groupThousands
import app.moneygoesbrr.text.readAmount
import app.moneygoesbrr.ui.Route
import app.moneygoesbrr.ui.fullTitle
import app.moneygoesbrr.ui.parts.Card
import app.moneygoesbrr.ui.parts.EntryRow
import app.moneygoesbrr.ui.parts.Heading
import app.moneygoesbrr.ui.parts.Icons
import app.moneygoesbrr.ui.parts.LineIcon
import app.moneygoesbrr.ui.parts.PlainField
import app.moneygoesbrr.ui.parts.Pressable
import app.moneygoesbrr.ui.parts.RoundButton
import app.moneygoesbrr.ui.parts.TextAction
import app.moneygoesbrr.ui.parts.cardShadow
import app.moneygoesbrr.ui.parts.color
import app.moneygoesbrr.ui.theme.Red
import app.moneygoesbrr.ui.theme.palette
import app.moneygoesbrr.ui.title
import java.time.YearMonth
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

private val nothing = MonthSummary(0, 0, emptyList())

@Composable
fun MonthScreen(model: MonthViewModel, open: (Route) -> Unit) {
    val month by model.month.collectAsStateWithLifecycle()
    val totals by model.totals.collectAsStateWithLifecycle()
    val recorded by model.recorded.collectAsStateWithLifecycle()
    val scroll = rememberScrollState()
    val focus = LocalFocusManager.current
    val hasNews = recorded.entries.isNotEmpty() || model.asks.isNotEmpty() || model.unused.isNotEmpty()

    LifecycleResumeEffect(Unit) {
        model.refreshToday()
        onPauseOrDispose { }
    }
    // After Add, put the keyboard away and show what was saved.
    LaunchedEffect(recorded.entries.map { it.first.id }, model.asks) {
        // A new question takes the focus itself.
        if (hasNews && model.asks.none { it.latest }) {
            focus.clearFocus()
            scroll.animateScrollTo(0)
        }
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
        TopBar { open(Route.Settings) }
        Column(Modifier.weight(1f).verticalScroll(scroll)) {
            SpendingRing(totals?.summary ?: nothing, Modifier.align(Alignment.CenterHorizontally))
            MonthPicker(month, YearMonth.from(model.today), model::moveMonth)
            Appearing(hasNews) { News(model, recorded, open) }
            totals?.let { Categories(it, open) }
        }
        InputArea(model, open)
    }
}

/** Grows into place and shrinks away. */
@Composable
private fun Appearing(visible: Boolean, content: @Composable () -> Unit) = AnimatedVisibility(
    visible, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically(),
) { content() }

@Composable
private fun TopBar(onSettings: () -> Unit) = Row(
    Modifier.fillMaxWidth().padding(start = 20.dp, top = 6.dp, end = 12.dp),
    Arrangement.SpaceBetween, Alignment.CenterVertically,
) {
    Text(
        buildAnnotatedString {
            append("money goes ")
            withStyle(SpanStyle(palette.accentText)) { append("brr") }
        },
        Modifier.semantics { heading() }, fontSize = 20.sp, fontWeight = FontWeight.Medium,
    )
    RoundButton(Icons.Sliders, "Settings", onSettings)
}

@Composable
private fun MonthPicker(month: YearMonth, current: YearMonth, move: (Long) -> Unit) = Row(
    Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), Alignment.CenterVertically,
) {
    RoundButton(Icons.Left, "Previous month", { move(-1) })
    AnimatedContent(
        month, Modifier.width(150.dp), contentAlignment = Alignment.Center, label = "month",
        transitionSpec = {
            val way = if (targetState > initialState) 1 else -1
            (slideInHorizontally { way * it / 3 } + fadeIn()) togetherWith
                (slideOutHorizontally { -way * it / 3 } + fadeOut())
        },
    ) { Text(it.title(), Modifier.fillMaxWidth(), fontWeight = FontWeight.Medium, textAlign = TextAlign.Center) }
    RoundButton(Icons.Right, "Next month", { move(1) }, enabled = month < current)
}

@Composable
private fun Categories(totals: MonthTotals, open: (Route) -> Unit) = Column(
    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).animateContentSize(),
    Arrangement.spacedBy(8.dp),
) {
    val summary = totals.summary
    if (summary.spent == 0L && summary.received == 0L) {
        Text(
            "Nothing recorded yet", Modifier.fillMaxWidth().padding(24.dp),
            color = palette.muted, textAlign = TextAlign.Center,
        )
        return@Column
    }
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Heading("Spending categories", Modifier.padding(start = 4.dp))
        TextAction("See all", { open(Route.Entries("${totals.month}")) })
    }
    summary.spending.chunked(2).forEach { pair ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            pair.forEach { total ->
                key(total.category.id) {
                    CategoryTile(total, summary.spent, Modifier.weight(1f)) {
                        open(Route.Entries("${totals.month}", total.category.id))
                    }
                }
            }
            if (pair.size == 1) Box(Modifier.weight(1f))
        }
    }
}

@Composable
private fun CategoryTile(total: CategoryTotal, spent: Long, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Pressable(onClick, modifier.cardShadow(shape), background = palette.card, shape = shape) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 11.dp), Arrangement.spacedBy(5.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Text(formatRupiah(total.total), Modifier.weight(1f, fill = false), fontWeight = FontWeight.Medium, maxLines = 1)
                Text(percent(total.total, spent), color = palette.muted)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(11.dp).background(total.category.color, CircleShape))
                Text(
                    total.category.name, color = palette.muted, fontSize = 15.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun percent(part: Long, whole: Long): String {
    val percent = (part * 100.0 / whole).roundToInt()
    return if (percent == 0) "<1%" else "$percent%"
}

/** What the last Add saved, and what it still needs to know. */
@Composable
private fun News(model: MonthViewModel, recorded: Recorded, open: (Route) -> Unit) = Column(
    Modifier.padding(horizontal = 16.dp, vertical = 4.dp).animateContentSize(), Arrangement.spacedBy(8.dp),
) {
    if (recorded.entries.isNotEmpty()) {
        Card(padding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 6.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                val count = recorded.entries.size
                Heading(
                    if (count == 1) "Saved 1 entry" else "Saved $count entries",
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                TextAction("Undo", { model.undo() })
            }
            recorded.entries.forEach { (entry, category) ->
                val note = if (entry.date == model.today) category.name
                    else "${category.name}, ${entry.date.fullTitle(model.today)}"
                EntryRow(entry, category, { open(Route.Form(entry.id)) }, note = note, showEdit = true)
            }
        }
    }
    val first = model.asks.find { it.latest }
    model.asks.forEach { open ->
        key(open.id) {
            AskCard(open.ask.text, model.busy, open == first, { model.skip(open) }) { model.answer(open, it) }
        }
    }
    if (model.unused.isNotEmpty()) {
        Text(
            "Not recorded: " + model.unused.joinToString { groupThousands(it) },
            Modifier.padding(horizontal = 4.dp), color = palette.muted, fontSize = 15.sp,
        )
    }
}

@Composable
private fun AskCard(
    ask: String, busy: Boolean, takeFocus: Boolean, onSkip: () -> Unit, onAnswer: (String) -> Unit,
) {
    var typed by rememberSaveable { mutableStateOf("") }
    val field = remember { FocusRequester() }
    val card = remember { BringIntoViewRequester() }
    LaunchedEffect(takeFocus) {
        if (!takeFocus) return@LaunchedEffect
        field.requestFocus()
        delay(400) // Until the card has grown into place.
        card.bringIntoView()
    }
    Card(Modifier.bringIntoViewRequester(card), padding = PaddingValues(start = 4.dp, top = 10.dp, end = 10.dp, bottom = 10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundButton(Icons.Close, "Skip $ask", onSkip, tint = palette.muted)
            Text("How much was “$ask”?", Modifier.weight(1f), fontWeight = FontWeight.Medium)
            Box(
                Modifier.width(96.dp).height(48.dp).background(palette.raised, CircleShape)
                    .padding(horizontal = 16.dp),
                Alignment.CenterStart,
            ) {
                PlainField(
                    typed, { typed = it }, "Amount for $ask", Modifier.fillMaxWidth().focusRequester(field), "10k",
                    keyboard = KeyboardOptions(imeAction = ImeAction.Done), onDone = { onAnswer(typed) },
                )
            }
            RoundButton(
                Icons.Up, "Save amount", { onAnswer(typed) }, enabled = !busy && readAmount(typed) != null,
                background = Red, tint = Color.White,
            )
        }
    }
}

@Composable
private fun InputArea(model: MonthViewModel, open: (Route) -> Unit) = Column(
    Modifier.padding(start = 16.dp, top = 10.dp, end = 16.dp, bottom = 16.dp),
) {
    // Keeps the last problem while the note slides away.
    var shown by remember { mutableStateOf(AiProblem.UNREACHABLE) }
    LaunchedEffect(model.problem) { model.problem?.let { shown = it } }
    Appearing(model.problem != null) { AiNote(model.problem ?: shown) { open(Route.Settings) } }

    // Lines read on the phone finish at once, so only a slower one gets this.
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(model.busy) {
        if (model.busy) delay(200)
        slow = model.busy
    }
    Appearing(slow) {
        Text("Reading it…", Modifier.padding(start = 18.dp, bottom = 8.dp), color = palette.muted, fontSize = 15.sp)
    }

    val shape = RoundedCornerShape(32.dp)
    Row(
        Modifier.fillMaxWidth().cardShadow(shape).background(palette.card, shape).padding(6.dp),
        Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
    ) {
        RoundButton(
            Icons.Plus, "Fill in a form", { open(Route.Form()) }, size = 50.dp, background = palette.raised,
        )
        PlainField(
            model.text, model::type, "What did you spend or get?", Modifier.weight(1f).padding(horizontal = 6.dp),
            "coffee 15k", LocalTextStyle.current.copy(fontSize = 17.sp), readOnly = model.busy,
            keyboard = KeyboardOptions(imeAction = ImeAction.Send), onDone = model::add,
        )
        AddButton(model.busy, model.text.isNotBlank(), model::add)
    }
}

@Composable
private fun AddButton(busy: Boolean, ready: Boolean, onClick: () -> Unit) {
    val scale by animateFloatAsState(if (ready || busy) 1f else 0.9f, label = "add")
    Pressable(
        onClick, Modifier.size(50.dp * scale), enabled = !busy, background = Red, description = "Add",
    ) {
        Crossfade(busy, label = "add icon") { waiting ->
            Box(Modifier.fillMaxSize(), Alignment.Center) {
                if (waiting) CircularProgressIndicator(Modifier.size(22.dp), Color.White, 2.dp)
                else LineIcon(Icons.Up, tint = Color.White)
            }
        }
    }
}

@Composable
private fun AiNote(problem: AiProblem, onSettings: () -> Unit) {
    val (reason, action) = when (problem) {
        AiProblem.NO_KEY -> "No Gemini key yet." to "Add key"
        AiProblem.BAD_KEY -> "Gemini key not accepted." to "Check key"
        AiProblem.NO_MODEL -> "Gemini model not found." to "Check model"
        AiProblem.LIMIT -> "Free limit reached. Try again later." to null
        AiProblem.UNREACHABLE -> "Check your internet." to null
    }
    Row(
        Modifier.padding(bottom = 8.dp).fillMaxWidth().background(palette.raised, RoundedCornerShape(20.dp))
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }) {
            Text("AI can’t be reached", fontWeight = FontWeight.Medium)
            Text("$reason Your text is still here.", color = palette.ink.copy(alpha = 0.8f), fontSize = 15.sp)
        }
        action?.let { TextAction(it, onSettings) }
    }
}
