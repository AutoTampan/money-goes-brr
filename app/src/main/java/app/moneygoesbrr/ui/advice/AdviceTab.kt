package app.moneygoesbrr.ui.advice

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.moneygoesbrr.Consent
import app.moneygoesbrr.ui.Route
import app.moneygoesbrr.ui.fullTitle
import app.moneygoesbrr.ui.month.AddButton
import app.moneygoesbrr.ui.month.AiProblemNote
import app.moneygoesbrr.ui.parts.Card
import app.moneygoesbrr.ui.parts.Chip
import app.moneygoesbrr.ui.parts.Heading
import app.moneygoesbrr.ui.parts.Icons
import app.moneygoesbrr.ui.parts.MoneyText
import app.moneygoesbrr.ui.parts.PlainField
import app.moneygoesbrr.ui.parts.QuestionDialog
import app.moneygoesbrr.ui.parts.cardShadow
import app.moneygoesbrr.ui.theme.palette
import java.time.LocalDate

const val CHECK_UP = "How’s my month going?"
private val EXAMPLES = listOf(CHECK_UP, "What did I spend the most on?", "Where can I save?")

/** The newest message is at the bottom, right above the typing box. */
@Composable
fun AdviceChat(model: AdviceViewModel, today: LocalDate, modifier: Modifier = Modifier) {
    val messages = model.messages.collectAsStateWithLifecycle().value
    val pending = model.pending
    if (messages == null) return Box(modifier)
    if (messages.isEmpty() && pending == null) {
        return Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp)) { Start(model) }
    }
    val list = rememberLazyListState()
    LaunchedEffect(messages.size, pending) { list.animateScrollToItem(0) }
    LazyColumn(
        modifier.fillMaxWidth(), list, PaddingValues(horizontal = 16.dp, vertical = 8.dp), reverseLayout = true,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.Bottom),
    ) {
        if (pending != null) {
            item("waiting") {
                Text(
                    "Looking at your money…", Modifier.padding(start = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    color = palette.muted, fontSize = 15.sp,
                )
            }
            item("pending") { Bubble(pending, mine = true) }
        }
        itemsIndexed(messages.asReversed(), { _, message -> message.id }) { index, message ->
            Column {
                val before = messages.getOrNull(messages.lastIndex - index - 1)
                if (before?.day != message.day) {
                    Text(
                        message.day.fullTitle(today), Modifier.align(Alignment.CenterHorizontally).padding(vertical = 8.dp),
                        color = palette.muted, fontSize = 14.sp,
                    )
                }
                val newest = index == 0 && !message.mine
                Bubble(message.text, message.mine, if (newest) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Start(model: AdviceViewModel) = Card {
    Heading("Ask about your money")
    Text(
        "This is one chat that goes on. It looks at your spending, your money and your goals, and remembers what you " +
            "talked about. It can’t change your records, and it can be wrong.",
        Modifier.padding(top = 4.dp, bottom = 12.dp), color = palette.muted,
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        EXAMPLES.forEach { Chip(it, false, { model.ask(it) }) }
    }
}

@Composable
internal fun Bubble(text: String, mine: Boolean, modifier: Modifier = Modifier) = Box(
    Modifier.fillMaxWidth().padding(start = if (mine) 48.dp else 0.dp, end = if (mine) 0.dp else 24.dp),
    if (mine) Alignment.CenterEnd else Alignment.CenterStart,
) {
    val shape = RoundedCornerShape(20.dp, 20.dp, if (mine) 6.dp else 20.dp, if (mine) 20.dp else 6.dp)
    MoneyText(
        text,
        modifier.widthIn(max = 520.dp).then(if (mine) Modifier else Modifier.cardShadow(shape))
            .background(if (mine) palette.raised else palette.card, shape).padding(horizontal = 16.dp, vertical = 11.dp),
    )
}

@Composable
fun AdviceInput(model: AdviceViewModel, onVoice: () -> Unit, open: (Route) -> Unit) = Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
    AiProblemNote(model.problem, model.text.isNotBlank()) { open(Route.GeminiKey) }
    val shape = RoundedCornerShape(32.dp)
    Row(
        Modifier.fillMaxWidth().cardShadow(shape).background(palette.card, shape).padding(6.dp),
        Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
    ) {
        PlainField(
            model.text, model::type, "Ask about your money", Modifier.weight(1f).padding(start = 16.dp, end = 6.dp),
            "Ask about your money", LocalTextStyle.current.copy(fontSize = 17.sp),
            keyboard = KeyboardOptions(imeAction = ImeAction.Send), onDone = model::send,
        )
        if (model.pending == null && model.text.isBlank()) AddButton(false, true, onVoice, "Say it", Icons.Mic)
        else AddButton(model.pending != null, model.text.isNotBlank(), model::send, "Ask")
    }
}

/** Asked once for each AI, before it gets anything. */
@Composable
fun ConsentDialog(consent: Consent, onAgree: () -> Unit, onRefuse: () -> Unit) = when (consent) {
    Consent.GOOGLE -> QuestionDialog(
        "Before your first question",
        "To answer, the AI gets this chat, $CHAT_SENDS On the free plan, Google can use what it gets to improve its products.",
        "OK, ask", onAgree, onRefuse,
    )
    Consent.FREE_AI -> QuestionDialog(
        "Use the free AI?",
        "It reads lines the app can’t read by itself, and answers questions. For a line, it gets that line and the names " +
            "of your categories and goals. To answer, it gets the advice chat, $CHAT_SENDS It runs on Cloudflare, which says it " +
            "doesn’t keep this or train AI with it. There is a daily limit.",
        "OK, use it", onAgree, onRefuse,
    )
}

private const val CHAT_SENDS =
    "your total, your saving goals, and the spending and income it looks up. That can include single entries, " +
        "such as “coffee, Rp15.000”."
