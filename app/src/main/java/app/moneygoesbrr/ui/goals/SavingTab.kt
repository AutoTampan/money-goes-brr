package app.moneygoesbrr.ui.goals

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.moneygoesbrr.advice.percent
import app.moneygoesbrr.model.Goal
import app.moneygoesbrr.model.GoalMove
import app.moneygoesbrr.model.GoalProgress
import app.moneygoesbrr.model.goalNote
import app.moneygoesbrr.text.formatRupiah
import app.moneygoesbrr.ui.Route
import app.moneygoesbrr.ui.month.MonthViewModel
import app.moneygoesbrr.ui.month.Notice
import app.moneygoesbrr.ui.month.OpenAsk
import app.moneygoesbrr.ui.month.Tab
import app.moneygoesbrr.ui.month.lastOf
import app.moneygoesbrr.ui.parts.Card
import app.moneygoesbrr.ui.parts.Chip
import app.moneygoesbrr.ui.parts.Heading
import app.moneygoesbrr.ui.parts.Icons
import app.moneygoesbrr.ui.parts.LineIcon
import app.moneygoesbrr.ui.parts.MoneyText
import app.moneygoesbrr.ui.parts.PillButton
import app.moneygoesbrr.ui.parts.Pressable
import app.moneygoesbrr.ui.parts.RoundButton
import app.moneygoesbrr.ui.parts.TextAction
import app.moneygoesbrr.ui.parts.cardShadow
import app.moneygoesbrr.ui.parts.shrinking
import app.moneygoesbrr.ui.theme.Red
import app.moneygoesbrr.ui.theme.palette
import java.time.LocalDate

private val tabs = listOf(
    Triple(Tab.PLAN, "Plan", Icons.Pie), Triple(Tab.SAVING, "Saving", Icons.Target), Triple(Tab.HOME, "Home", Icons.Home),
    Triple(Tab.ADVICE, "Advice", Icons.Chat), Triple(Tab.HISTORY, "History", Icons.List),
)

/** Home is a bigger round button in the middle. */
@Composable
fun BottomBar(tab: Tab, show: (Tab) -> Unit) = Row(
    Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically,
) {
    tabs.forEach { (value, label, icon) ->
        val on = value == tab
        if (value == Tab.HOME) {
            Box(Modifier.weight(1f), Alignment.Center) {
                Pressable(
                    { show(value) }, Modifier.size(54.dp), background = if (on) Red else palette.raised, description = label, selected = on,
                ) { LineIcon(icon, tint = if (on) Color.White else palette.ink, size = 26.dp) }
            }
            return@forEach
        }
        val pill by animateColorAsState(if (on) Red else Color.Transparent, tween(200), label = "tab")
        Pressable({ show(value) }, Modifier.weight(1f), shape = RoundedCornerShape(18.dp), selected = on) {
            Column(Modifier.padding(vertical = 4.dp), Arrangement.spacedBy(2.dp), Alignment.CenterHorizontally) {
                Box(Modifier.size(56.dp, 30.dp).background(pill, CircleShape), Alignment.Center) {
                    LineIcon(icon, tint = if (on) Color.White else palette.muted)
                }
                Text(label, color = if (on) palette.ink else palette.muted, autoSize = shrinking(13.sp), fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            }
        }
    }
}

@Composable
fun SavedTotal(goals: List<GoalProgress>) = Column(Modifier.padding(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 14.dp)) {
    Text("Total saved", color = palette.muted)
    MoneyText(formatRupiah(goals.sumOf { it.saved }), Modifier.testTag("saved"), fontSize = 34.sp, maxLines = 1)
}

@Composable
fun Goals(goals: List<GoalProgress>, today: LocalDate, open: (Route) -> Unit) = Column(
    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), Arrangement.spacedBy(10.dp),
) {
    if (goals.isEmpty()) {
        Card {
            Heading("What are you saving for?")
            Text(
                "Add a goal, such as a laptop or a trip. Money you save for it leaves “Your money”, so you don’t spend it by accident.",
                Modifier.padding(top = 4.dp, bottom = 12.dp), color = palette.muted,
            )
            PillButton("New goal", { open(Route.GoalForm()) }, strong = true)
        }
        return@Column
    }
    val shape = RoundedCornerShape(20.dp)
    goals.forEach { progress ->
        key(progress.goal.id) {
            Pressable(
                { open(Route.Goal(progress.goal.id)) }, Modifier.fillMaxWidth().cardShadow(shape),
                background = palette.card, shape = shape,
            ) { ProgressLines(progress, progress.goal.name, today, Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) }
        }
    }
    PillButton("New goal", { open(Route.GoalForm()) }, Modifier.fillMaxWidth())
}

/** A goal's name or [title], its bar, its amounts, and what it needs each month. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProgressLines(progress: GoalProgress, title: String, today: LocalDate, modifier: Modifier = Modifier) =
    Column(modifier.fillMaxWidth(), Arrangement.spacedBy(7.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), fontSize = 17.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(percent(progress.share))
        }
        val part by animateFloatAsState(progress.share.coerceIn(0.0, 1.0).toFloat(), tween(500), label = "progress")
        Box(Modifier.fillMaxWidth().height(10.dp).background(palette.raised, CircleShape)) {
            Box(Modifier.fillMaxWidth(part).height(10.dp).background(palette.good, CircleShape))
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            MoneyText(formatRupiah(progress.saved))
            MoneyText("of ${formatRupiah(progress.goal.target)}", color = palette.muted)
        }
        MoneyText(goalNote(progress, today), color = palette.muted, fontSize = 14.sp)
    }

private fun title(move: GoalMove, goal: Goal) =
    if (move.amount > 0) "Saved ${formatRupiah(move.amount)} for ${goal.name}"
    else "Took ${formatRupiah(-move.amount)} from ${goal.name}"

/** What the last line put into goals or took out. */
@Composable
fun MovesCard(moves: List<Pair<GoalMove, Goal>>, money: Long?, onUndo: () -> Unit) = Card(
    padding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 12.dp), color = palette.raised,
) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(top = 8.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
            moves.forEach { (move, goal) -> MoneyText(title(move, goal), fontWeight = FontWeight.Medium) }
        }
        TextAction("Undo", onUndo)
    }
    if (money != null) {
        MoneyText("You have ${formatRupiah(money)} left to spend", color = palette.ink.copy(alpha = 0.8f), fontSize = 15.sp)
    }
}

/** "Which goal?", when a line only said "saving" or named something that isn't a goal. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GoalAskCard(model: MonthViewModel, open: OpenAsk) {
    val goals by model.goals.collectAsStateWithLifecycle()
    val saving = open.ask.saving ?: return
    val amount = formatRupiah(saving.amount ?: return)
    Card(padding = PaddingValues(start = 4.dp, top = 4.dp, end = 14.dp, bottom = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundButton(Icons.Close, "Skip ${open.ask.text}", { model.skip(open) }, tint = palette.muted)
            MoneyText(if (saving.out) "Take $amount from which goal?" else "Save $amount for which goal?", fontWeight = FontWeight.Medium)
        }
        FlowRow(
            Modifier.padding(start = 12.dp, top = 4.dp), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp),
        ) { goals.orEmpty().forEach { Chip(it.goal.name, false, { model.choose(open, it.goal.id) }) } }
    }
}

@Composable
fun NoticeCard(current: Notice?, onNewGoal: () -> Unit) {
    val notice = lastOf(current) ?: return
    val (title, text) = when (notice) {
        Notice.NoGoal -> "You don’t have a goal yet" to "Add one, then send this again. Your text is still here."
        is Notice.NotEnough -> "That’s more than you saved" to "${notice.goal} has ${formatRupiah(notice.has)}. Nothing was changed."
        Notice.NothingFound -> "No money found in that picture" to "Try a clearer one, or type it instead."
        Notice.BadPicture -> "That picture can’t be opened" to "Try another one, or type it instead."
        is Notice.CannotUndo -> "This can’t be undone" to "That money has already left ${notice.goal}."
    }
    Row(
        Modifier.padding(bottom = 8.dp).fillMaxWidth().background(palette.raised, RoundedCornerShape(20.dp))
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }) {
            Text(title, fontWeight = FontWeight.Medium)
            MoneyText(text, color = palette.ink.copy(alpha = 0.8f), fontSize = 15.sp)
        }
        if (notice == Notice.NoGoal) TextAction("New goal", onNewGoal)
    }
}
