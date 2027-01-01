package app.moneygoesbrr.ui.month

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.moneygoesbrr.Consent
import app.moneygoesbrr.advice.percent
import app.moneygoesbrr.ai.AiProblem
import app.moneygoesbrr.model.CategoryTotal
import app.moneygoesbrr.model.MonthSummary
import app.moneygoesbrr.text.formatRupiah
import app.moneygoesbrr.text.groupThousands
import app.moneygoesbrr.text.readAmount
import app.moneygoesbrr.ui.Message
import app.moneygoesbrr.ui.Route
import app.moneygoesbrr.ui.advice.AdviceChat
import app.moneygoesbrr.ui.advice.AdviceInput
import app.moneygoesbrr.ui.advice.AdviceViewModel
import app.moneygoesbrr.ui.advice.CHECK_UP
import app.moneygoesbrr.ui.advice.ConsentDialog
import app.moneygoesbrr.ui.entries.EntriesViewModel
import app.moneygoesbrr.ui.entries.HistoryTab
import app.moneygoesbrr.ui.fullTitle
import app.moneygoesbrr.ui.goals.BottomBar
import app.moneygoesbrr.ui.goals.GoalAskCard
import app.moneygoesbrr.ui.goals.Goals
import app.moneygoesbrr.ui.goals.MovesCard
import app.moneygoesbrr.ui.goals.NoticeCard
import app.moneygoesbrr.ui.goals.SavedTotal
import app.moneygoesbrr.ui.parts.Card
import app.moneygoesbrr.ui.parts.EntryRow
import app.moneygoesbrr.ui.parts.Heading
import app.moneygoesbrr.ui.parts.Icons
import app.moneygoesbrr.ui.parts.LineIcon
import app.moneygoesbrr.ui.parts.MoneyText
import app.moneygoesbrr.ui.parts.PlainField
import app.moneygoesbrr.ui.parts.Pressable
import app.moneygoesbrr.ui.parts.RoundButton
import app.moneygoesbrr.ui.parts.TextAction
import app.moneygoesbrr.ui.parts.cardShadow
import app.moneygoesbrr.ui.parts.color
import app.moneygoesbrr.ui.parts.largeText
import app.moneygoesbrr.ui.plan.PlanCard
import app.moneygoesbrr.ui.plan.PlanTab
import app.moneygoesbrr.ui.plan.PlanViewModel
import app.moneygoesbrr.ui.plan.onHome
import app.moneygoesbrr.ui.theme.Red
import app.moneygoesbrr.ui.theme.palette
import app.moneygoesbrr.ui.title
import app.moneygoesbrr.ui.update.UpdateCard
import app.moneygoesbrr.update.UpdateState
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay

private val nothing = MonthSummary(0, 0, emptyList())

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MonthScreen(
    model: MonthViewModel, advice: AdviceViewModel, plan: PlanViewModel, history: EntriesViewModel, open: (Route) -> Unit,
    show: (Message) -> Unit,
) {
    val month by model.month.collectAsStateWithLifecycle()
    val totals by model.totals.collectAsStateWithLifecycle()
    val recorded by model.recorded.collectAsStateWithLifecycle()
    val scroll = rememberScrollState()
    val focus = LocalFocusManager.current
    val alert by model.alert.collectAsStateWithLifecycle()
    val hidden by model.hidden.collectAsStateWithLifecycle()
    val update by model.updater.state.collectAsStateWithLifecycle()
    var settingMoney by rememberSaveable { mutableStateOf(false) }
    val goals by model.goals.collectAsStateWithLifecycle()
    val hasTotal by model.hasTotal.collectAsStateWithLifecycle()
    val tab by model.tab.collectAsStateWithLifecycle()
    val recap by model.recap.collectAsStateWithLifecycle()
    val autoBackup by model.autoBackup.collectAsStateWithLifecycle()
    val damaged by model.damaged.collectAsStateWithLifecycle()
    val planPage by plan.page.collectAsStateWithLifecycle()
    val categories by model.categories.collectAsStateWithLifecycle()
    val voice = rememberVoice(model.choices, show) { if (tab == Tab.ADVICE) advice.type(it) else model.type(it) }
    val hasNews = !recorded.isEmpty || model.asks.isNotEmpty() || model.unused.isNotEmpty()

    LifecycleResumeEffect(Unit) {
        model.refreshToday()
        plan.refreshToday()
        history.refreshToday()
        onPauseOrDispose { }
    }
    // After Add, put the keyboard away and show what was saved.
    LaunchedEffect(recorded.entries.map { it.first.id }, recorded.moves.map { it.first.id }, model.asks) {
        // A new question takes the focus itself.
        if (hasNews && model.asks.none { it.latest && it.needsAmount }) {
            focus.clearFocus()
            scroll.animateScrollTo(0)
        }
    }

    LaunchedEffect(model.question) {
        model.question?.let {
            focus.clearFocus()
            advice.ask(it)
            model.questionTaken()
        }
    }

    LaunchedEffect(model.unsure) {
        if (model.unsure != null) {
            focus.clearFocus()
            scroll.animateScrollTo(0)
        }
    }

    LaunchedEffect(tab) {
        history.refreshToday()
        scroll.scrollTo(0)
    }
    BackHandler(tab != Tab.HOME) { model.show(Tab.HOME) }

    // Screen readers shouldn't reach the page behind a dialog.
    val dialog = voice.asking || model.picking || model.scanConsent != null || settingMoney || model.needsConsent || advice.needsConsent != null
    val behind = if (dialog) Modifier.clearAndSetSemantics { } else Modifier
    Column(behind.fillMaxSize().safeDrawingPadding().imePadding()) {
        TopBar(tab, hidden, model::toggleHidden) { open(Route.Settings) }
        if (tab == Tab.ADVICE) AdviceChat(advice, model.today, Modifier.weight(1f))
        else if (tab == Tab.HISTORY) HistoryTab(history, open, Modifier.weight(1f))
        else if (tab == Tab.PLAN) Column(Modifier.weight(1f).verticalScroll(scroll)) { planPage?.let { PlanTab(plan, it, open, show) } }
        else Column(Modifier.weight(1f).verticalScroll(scroll)) {
            if (tab == Tab.HOME) {
                val canSet = totals?.isCurrent == true
                SpendingRing(
                    totals?.summary ?: nothing, totals?.money, if (canSet) ({ settingMoney = true }) else null,
                    Modifier.align(Alignment.CenterHorizontally),
                )
                MonthPicker(month, YearMonth.from(model.today), model::moveMonth)
                val ready = (update as? UpdateState.Ready)?.takeIf { !it.closed }
                Appearing(ready != null) { lastOf(ready)?.let { UpdateCard(it, model.updater) } }
            } else {
                goals?.let { SavedTotal(it) }
            }
            Appearing(model.unsure != null) { UnsureCard(model) }
            if (tab == Tab.HOME) Appearing(model.found.isNotEmpty()) {
                lastOf(model.found.ifEmpty { null })?.let {
                    FoundCard(it, categories, model.today, model.busy, model::toggleFound, model::saveFound, model::dropFound)
                }
            }
            Appearing(hasNews) { News(model, recorded, totals?.money, open) }
            if (tab == Tab.HOME) {
                Appearing(damaged) { DamagedCard({ open(Route.Records) }, model::startOver) }
                Appearing(autoBackup.stopped) { BackupStoppedCard { open(Route.Records) } }
                Appearing(recap != null) {
                    lastOf(recap)?.let {
                        // The recap of an earlier month is part of that month's page.
                        val ownPage = it.month == month
                        RecapCard(
                            it, if (ownPage) null else ({ model.moveMonth(-1) }), if (ownPage) null else ({ model.closeRecap(it) }),
                        )
                    }
                }
                val card = planPage?.takeIf { it.onHome && totals?.isCurrent == true }
                Appearing(card != null) {
                    lastOf(card)?.let { Box(Modifier.padding(outside)) { PlanCard(it, open, { model.show(Tab.PLAN) }, plan::notNow) } }
                }
                Appearing(alert != null) { AlertCard(alert, model::closeAlert) }
                totals?.let {
                    if (it.latest.isNotEmpty()) Latest(it, open) {
                        history.show(it.month)
                        model.show(Tab.HISTORY)
                    }
                    Categories(it, open) { model.ask(CHECK_UP) }
                }
            } else {
                goals?.let { Goals(it, model.today, open) }
            }
        }
        if (tab == Tab.ADVICE) AdviceInput(advice, voice.listen, open)
        else if (tab == Tab.HOME || tab == Tab.SAVING) InputArea(model, tab, goals?.firstOrNull()?.goal?.name, voice.listen, open)
        // The keyboard needs the room.
        if (!WindowInsets.isImeVisible) BottomBar(tab, model::show)
    }
    if (settingMoney) {
        MoneyDialog(
            totals?.money.takeIf { !hidden }, goals.orEmpty().sumOf { it.saved }, model::setTotal,
            if (hasTotal) model::clearTotal else null,
        ) { settingMoney = false }
    }
    if (voice.asking) VoiceDialog(voice)
    PictureDialogs(model, show)
    if (model.needsConsent) ConsentDialog(Consent.FREE_AI, model::agree, model::refuse)
    advice.needsConsent?.let { ConsentDialog(it, advice::agree, advice::refuse) }
}

@Composable
private fun Latest(totals: MonthTotals, open: (Route) -> Unit, onSeeAll: () -> Unit) = Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
    Card(Modifier.animateContentSize(), PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 6.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Heading("Latest")
            TextAction("See all", onSeeAll)
        }
        totals.latest.forEach { (entry, category) -> EntryRow(entry, category, { open(Route.Form(entry.id)) }) }
    }
}

/** Grows into place and shrinks away. */
@Composable
internal fun Appearing(visible: Boolean, content: @Composable () -> Unit) = AnimatedVisibility(
    visible, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically(),
) { content() }

@Composable
private fun TopBar(tab: Tab, hidden: Boolean, onHide: () -> Unit, onSettings: () -> Unit) = Row(
    Modifier.fillMaxWidth().padding(start = 20.dp, top = 6.dp, end = 12.dp),
    Arrangement.SpaceBetween, Alignment.CenterVertically,
) {
    Text(
        buildAnnotatedString {
            when (tab) {
                Tab.HOME -> {
                    append("money goes ")
                    withStyle(SpanStyle(palette.accentText)) { append("brr") }
                }
                Tab.SAVING -> append("Saving")
                Tab.ADVICE -> append("Advice")
                Tab.PLAN -> append("Plan")
                Tab.HISTORY -> append("History")
            }
        },
        Modifier.semantics { heading() }, fontSize = 20.sp, fontWeight = FontWeight.Medium,
    )
    Row {
        RoundButton(if (hidden) Icons.EyeOff else Icons.Eye, if (hidden) "Show amounts" else "Hide amounts", onHide)
        RoundButton(Icons.Sliders, "Settings", onSettings)
    }
}

@Composable
internal fun MonthPicker(month: YearMonth, current: YearMonth, move: (Long) -> Unit) = Row(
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
private fun Categories(totals: MonthTotals, open: (Route) -> Unit, onAdvice: () -> Unit) = Column(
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
        Heading("Spending categories", Modifier.weight(1f).padding(start = 4.dp))
        if (totals.isCurrent) TextAction("Get advice", onAdvice)
    }
    val columns = if (largeText()) 1 else 2
    summary.spending.chunked(columns).forEach { pair ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            pair.forEach { total ->
                key(total.category.id) {
                    CategoryTile(total, summary.spent, Modifier.weight(1f)) {
                        open(Route.Entries("${totals.month}", total.category.id))
                    }
                }
            }
            if (pair.size < columns) Box(Modifier.weight(1f))
        }
    }
}

@Composable
private fun CategoryTile(total: CategoryTotal, spent: Long, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Pressable(onClick, modifier.cardShadow(shape), background = palette.card, shape = shape) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 11.dp), Arrangement.spacedBy(5.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                MoneyText(formatRupiah(total.total), Modifier.weight(1f, fill = false), fontWeight = FontWeight.Medium, maxLines = 1)
                Text(percent(total.total.toDouble() / spent), color = palette.muted)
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

/** What the last Add saved, and what it still needs to know. */
@Composable
private fun News(model: MonthViewModel, recorded: Recorded, money: Long?, open: (Route) -> Unit) = Column(
    Modifier.padding(horizontal = 16.dp, vertical = 4.dp).animateContentSize(), Arrangement.spacedBy(8.dp),
) {
    if (recorded.entries.isNotEmpty()) {
        val saving = recorded.moves.isNotEmpty()
        Card(padding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 6.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                val count = recorded.entries.size
                Heading(
                    if (count == 1) "Saved 1 entry" else "Saved $count entries",
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                // With saving moves too, their card has the one Undo for all of it.
                if (!saving) TextAction("Undo", { model.undo() })
            }
            recorded.entries.forEach { (entry, category) ->
                val note = if (entry.date == model.today) category.name
                    else "${category.name}, ${entry.date.fullTitle(model.today)}"
                EntryRow(entry, category, { open(Route.Form(entry.id)) }, note = note, showEdit = true)
            }
            if (money != null && !saving) {
                MoneyText("You have ${formatRupiah(money)} left", Modifier.padding(top = 4.dp, bottom = 6.dp), palette.muted, 15.sp)
            }
        }
    }
    if (recorded.moves.isNotEmpty()) MovesCard(recorded.moves, money, model::undo)
    val first = model.asks.find { it.latest && it.needsAmount }
    model.asks.forEach { open ->
        key(open.id) {
            if (!open.needsAmount) GoalAskCard(model, open)
            else AskCard(open.ask.text, model.busy, open == first, { model.skip(open) }) { model.answer(open, it) }
        }
    }
    if (model.unused.isNotEmpty()) {
        MoneyText(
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
        // On a small phone or with large text, the question needs a line of its own.
        val above = largeText() || LocalConfiguration.current.screenWidthDp < 340
        val question = @Composable { modifier: Modifier ->
            MoneyText("How much was “$ask”?", modifier, fontWeight = FontWeight.Medium)
        }
        if (above) question(Modifier.padding(start = 14.dp, bottom = 6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundButton(Icons.Close, "Skip $ask", onSkip, tint = palette.muted)
            if (!above) question(Modifier.weight(1f))
            Box(
                (if (above) Modifier.weight(1f) else Modifier.width(96.dp)).height(48.dp).background(palette.raised, CircleShape)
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
private fun InputArea(model: MonthViewModel, tab: Tab, goal: String?, onVoice: () -> Unit, open: (Route) -> Unit) = Column(
    Modifier.padding(start = 16.dp, top = 10.dp, end = 16.dp, bottom = 10.dp),
) {
    AiProblemNote(model.problem, model.text.isNotBlank(), if (model.canRetry) model::retryScan else null) { open(Route.GeminiKey) }

    Appearing(model.notice != null) { NoticeCard(model.notice) { open(Route.GoalForm()) } }

    // Lines read on the phone finish at once, so only a slower one gets this.
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(model.busy) {
        if (model.busy) delay(200)
        slow = model.busy
    }
    Appearing(slow) {
        Text(if (model.readsPicture) "Reading your picture…" else "Reading it…", Modifier.padding(start = 18.dp, bottom = 8.dp), color = palette.muted, fontSize = 15.sp)
    }

    val shape = RoundedCornerShape(32.dp)
    Row(
        Modifier.fillMaxWidth().cardShadow(shape).background(palette.card, shape).padding(6.dp),
        Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
    ) {
        if (tab == Tab.HOME) {
            RoundButton(Icons.Plus, "Fill in a form", { open(Route.Form()) }, size = 50.dp, background = palette.raised)
        } else {
            RoundButton(Icons.Plus, "Add a goal", { open(Route.GoalForm()) }, size = 50.dp, background = palette.raised)
        }
        PlainField(
            model.text, model::type, "What did you spend or get?", Modifier.weight(1f).padding(horizontal = 6.dp),
            if (tab == Tab.HOME) "coffee 15k" else "add 100k to ${goal?.lowercase() ?: "saving"}", LocalTextStyle.current.copy(fontSize = 17.sp), readOnly = model.busy,
            keyboard = KeyboardOptions(imeAction = ImeAction.Send), onDone = model::add,
        )
        // Typing needs the room, and then these are no use anyway.
        val empty = model.text.isBlank() && !model.busy
        if (empty && tab == Tab.HOME) RoundButton(Icons.Camera, "Scan a receipt", model::startScan, tint = palette.muted)
        if (empty) AddButton(false, true, onVoice, "Say it", Icons.Mic)
        else AddButton(model.busy, model.text.isNotBlank(), model::add)
    }
}

@Composable
internal fun AddButton(busy: Boolean, ready: Boolean, onClick: () -> Unit, description: String = "Add", icon: ImageVector = Icons.Up) {
    val scale by animateFloatAsState(if (ready || busy) 1f else 0.9f, label = "add")
    Pressable(
        onClick, Modifier.size(50.dp * scale), enabled = !busy, background = Red, description = description,
    ) {
        Crossfade(busy, label = "add icon") { waiting ->
            Box(Modifier.fillMaxSize(), Alignment.Center) {
                if (waiting) CircularProgressIndicator(Modifier.size(22.dp), Color.White, 2.dp)
                else LineIcon(icon, tint = Color.White)
            }
        }
    }
}

/** The free AI counts by the day in UTC. */
private fun freeAgainAt(): String = LocalDate.now(ZoneOffset.UTC).plusDays(1).atStartOfDay(ZoneOffset.UTC)
    .withZoneSameInstant(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm"))

/** Says why the AI gave nothing, while there is a [problem]. */
@Composable
internal fun AiProblemNote(problem: AiProblem?, hasText: Boolean, onRetry: (() -> Unit)? = null, onSettings: () -> Unit) =
    Appearing(problem != null) { lastOf(problem)?.let { AiNote(it, hasText, onRetry, onSettings) } }

@Composable
private fun AiNote(problem: AiProblem, hasText: Boolean, onRetry: (() -> Unit)?, onSettings: () -> Unit) {
    val (reason, action) = when (problem) {
        AiProblem.NO_KEY -> "No Gemini key yet." to "Add key"
        AiProblem.BAD_KEY -> "Gemini key not accepted." to "Check key"
        AiProblem.NO_MODEL -> "Gemini model not found." to "Check model"
        AiProblem.LIMIT -> "Free limit reached. Try again later." to null
        AiProblem.UNREACHABLE -> "Check your internet." to null
        AiProblem.NO_ANSWER -> "It gave no clear answer. Try again." to null
        AiProblem.ASK_FIRST -> "Add it again to choose if the free AI may read it." to null
        AiProblem.FREE_LIMIT -> "You’ve used your free questions for today. You get new ones at ${freeAgainAt()}." to "Use a key"
        AiProblem.FREE_USED_UP -> "The free AI is used up for today. It’s back at ${freeAgainAt()}." to "Use a key"
        AiProblem.FREE_BUSY -> "The free AI is busy. Try again in a moment." to null
        AiProblem.FREE_OFF -> "The free AI is turned off for now." to "Use a key"
        AiProblem.TOO_LONG -> "That’s too long for the free AI." to null
    }
    Row(
        Modifier.padding(bottom = 8.dp).fillMaxWidth().background(palette.raised, RoundedCornerShape(20.dp))
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }) {
            Text("AI can’t be reached", fontWeight = FontWeight.Medium)
            Text(if (hasText) "$reason Your text is still here." else reason, color = palette.ink.copy(alpha = 0.8f), fontSize = 15.sp)
        }
        if (action != null) TextAction(action, onSettings)
        else if (onRetry != null) TextAction("Try again", onRetry)
    }
}
