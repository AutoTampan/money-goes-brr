package app.moneygoesbrr.ui

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import app.moneygoesbrr.AppGraph
import app.moneygoesbrr.NOT_SAVED
import app.moneygoesbrr.data.Closed
import app.moneygoesbrr.data.ThemeChoice
import app.moneygoesbrr.ui.advice.AdviceViewModel
import app.moneygoesbrr.ui.entries.EntriesScreen
import app.moneygoesbrr.ui.entries.EntriesViewModel
import app.moneygoesbrr.ui.form.FormScreen
import app.moneygoesbrr.ui.form.FormViewModel
import app.moneygoesbrr.ui.goals.GoalFormScreen
import app.moneygoesbrr.ui.goals.GoalFormViewModel
import app.moneygoesbrr.ui.goals.GoalScreen
import app.moneygoesbrr.ui.goals.GoalViewModel
import app.moneygoesbrr.ui.intro.Intro
import app.moneygoesbrr.ui.month.MonthScreen
import app.moneygoesbrr.ui.month.MonthViewModel
import app.moneygoesbrr.ui.parts.LocalAmountsHidden
import app.moneygoesbrr.ui.plan.DivideScreen
import app.moneygoesbrr.ui.plan.DivideViewModel
import app.moneygoesbrr.ui.plan.PlanViewModel
import app.moneygoesbrr.ui.repeats.RepeatFormScreen
import app.moneygoesbrr.ui.repeats.RepeatFormViewModel
import app.moneygoesbrr.ui.repeats.RepeatsScreen
import app.moneygoesbrr.ui.repeats.RepeatsViewModel
import app.moneygoesbrr.ui.settings.CategoriesScreen
import app.moneygoesbrr.ui.settings.ExportScreen
import app.moneygoesbrr.ui.settings.GeminiKeyScreen
import app.moneygoesbrr.ui.settings.RecordsScreen
import app.moneygoesbrr.ui.settings.SettingsScreen
import app.moneygoesbrr.ui.settings.SettingsViewModel
import app.moneygoesbrr.ui.theme.AppTheme
import app.moneygoesbrr.ui.theme.palette
import java.time.YearMonth
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

/** The pages. An id of 0 means none. */
sealed interface Route {
    @Serializable data object Month : Route
    @Serializable data class Entries(val month: String, val categoryId: Long = 0) : Route
    @Serializable data class Form(val entryId: Long = 0) : Route
    @Serializable data class Goal(val id: Long) : Route
    @Serializable data class GoalForm(val id: Long = 0) : Route
    @Serializable data object Settings : Route
    @Serializable data object Categories : Route
    @Serializable data object GeminiKey : Route
    @Serializable data object Records : Route
    @Serializable data object Export : Route
    @Serializable data object Repeats : Route
    @Serializable data class RepeatForm(val id: Long = 0) : Route
    @Serializable data object Divide : Route
}

/** A short message at the bottom, with an optional action such as Undo. */
class Message(val text: String, val action: String? = null, val onAction: suspend () -> Unit = {})

/** The intro plays again after this long in the background, but not after a quick switch. */
private const val AWAY_MS = 30_000L

@Composable
fun isDark(choice: ThemeChoice): Boolean = when (choice) {
    ThemeChoice.AUTO -> isSystemInDarkTheme()
    ThemeChoice.LIGHT -> false
    ThemeChoice.DARK -> true
}

@Composable
fun AppRoot(graph: AppGraph, playIntro: Boolean = true) {
    val choice by graph.theme.choice.collectAsStateWithLifecycle()
    val hidden by graph.choices.hidden.collectAsStateWithLifecycle()
    var intro by rememberSaveable { mutableStateOf(playIntro) }
    var leftAt by rememberSaveable { mutableLongStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        leftAt = SystemClock.elapsedRealtime()
        graph.autoBackup.update()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        val away = SystemClock.elapsedRealtime() - leftAt
        // A negative time means the phone restarted in between.
        if (playIntro && leftAt != 0L && away !in 0..AWAY_MS) intro = true
        leftAt = 0
        graph.updater.onOpen()
        graph.autoBackup.update()
    }
    AppTheme(isDark(choice)) {
        CompositionLocalProvider(LocalAmountsHidden provides hidden) {
        Box(Modifier.fillMaxSize().pageBackground()) {
            val snackbar = remember { SnackbarHostState() }
            val scope = rememberCoroutineScope()
            fun show(message: Message) {
                scope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    val duration = if (message.action == null) SnackbarDuration.Short else SnackbarDuration.Long
                    val result = snackbar.showSnackbar(message.text, message.action, duration = duration)
                    if (result == SnackbarResult.ActionPerformed) graph.trySaving(message.onAction)
                }
            }
            LifecycleEventEffect(Lifecycle.Event.ON_START) {
                scope.launch { graph.trySaving { recordedMessage(graph)?.let(::show) } }
            }
            LaunchedEffect(Unit) { graph.notSaved.collect { show(Message(NOT_SAVED)) } }
            Pages(graph, ::show)
            AnimatedVisibility(
                intro, enter = EnterTransition.None, exit = fadeOut(tween(350)) + scaleOut(tween(350), 1.08f),
            ) { Intro { intro = false } }
            // Above the intro, so "Backup saved" is seen after a long visit to the file picker.
            SnackbarHost(
                snackbar,
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().imePadding().padding(bottom = 144.dp),
            ) {
                Snackbar(
                    it, shape = RoundedCornerShape(20.dp), containerColor = palette.raised,
                    contentColor = palette.ink, actionColor = palette.accentText,
                )
            }
        }
        }
    }
}

/** Records the repeating money that is due, and says so. */
private suspend fun recordedMessage(graph: AppGraph): Message? {
    val entries = graph.recordDueAndTell()
    if (entries.isEmpty()) return null
    val what = entries.singleOrNull()?.let { "“${it.description}”" } ?: "${entries.size} repeating entries"
    return Message("Recorded $what by itself", "Undo") { graph.repo.delete(entries.map { it.id }) }
}

@Composable
fun Modifier.pageBackground(): Modifier =
    background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.background)))

private const val PAGE_MS = 320
private fun <T> move() = tween<T>(PAGE_MS, easing = FastOutSlowInEasing)
private fun appear() = fadeIn(tween(220, delayMillis = 80))
private fun vanish() = fadeOut(tween(120))

@Composable
private fun Pages(graph: AppGraph, show: (Message) -> Unit) {
    val nav = rememberNavController()
    NavHost(
        nav, Route.Month, Modifier.fillMaxSize(),
        enterTransition = { slideInHorizontally(move()) { it / 5 } + appear() },
        exitTransition = { slideOutHorizontally(move()) { -it / 5 } + vanish() },
        popEnterTransition = { slideInHorizontally(move()) { -it / 5 } + appear() },
        popExitTransition = { slideOutHorizontally(move()) { it / 5 } + vanish() },
    ) {
        composable<Route.Month> {
            MonthScreen(
                viewModel { MonthViewModel(graph, createSavedStateHandle()) },
                viewModel { AdviceViewModel(graph, createSavedStateHandle()) }, viewModel { PlanViewModel(graph) },
                viewModel { EntriesViewModel(graph, YearMonth.from(graph.today())) }, nav::open, show,
            )
        }
        composable<Route.Entries> { entry ->
            val route = entry.toRoute<Route.Entries>()
            EntriesScreen(
                viewModel { EntriesViewModel(graph, YearMonth.parse(route.month), route.categoryId) },
                nav::open, nav::back,
            )
        }
        composable<Route.Form> { entry ->
            val id = entry.toRoute<Route.Form>().entryId
            FormScreen(viewModel { FormViewModel(graph, createSavedStateHandle(), id) }, nav::back, show)
        }
        // Ends on the Saving page, because a goal that was bought or deleted has no page anymore.
        fun ended(text: String, closed: Closed) {
            show(Message(text, "Undo") { graph.repo.reopen(closed) })
            nav.popBackStack(Route.Month, inclusive = false)
        }
        composable<Route.Goal> { entry ->
            val id = entry.toRoute<Route.Goal>().id
            GoalScreen(viewModel { GoalViewModel(graph, id) }, nav::open, nav::back) { name, closed -> ended("Bought “$name”", closed) }
        }
        composable<Route.GoalForm> { entry ->
            val id = entry.toRoute<Route.GoalForm>().id
            GoalFormScreen(viewModel { GoalFormViewModel(graph, createSavedStateHandle(), id) }, nav::back) { name, closed ->
                ended("Deleted “$name”", closed)
            }
        }
        composable<Route.Settings> {
            SettingsScreen(viewModel { SettingsViewModel(graph) }, nav::open, nav::back, show)
        }
        composable<Route.Categories> { CategoriesScreen(viewModel { SettingsViewModel(graph) }, nav::back, show) }
        composable<Route.GeminiKey> { GeminiKeyScreen(viewModel { SettingsViewModel(graph) }, nav::back, show) }
        composable<Route.Records> { RecordsScreen(viewModel { SettingsViewModel(graph) }, nav::back, show) }
        composable<Route.Export> { ExportScreen(viewModel { SettingsViewModel(graph) }, nav::back, show) }
        composable<Route.Divide> { DivideScreen(viewModel { DivideViewModel(graph, createSavedStateHandle()) }, nav::open, nav::back, show) }
        composable<Route.Repeats> { RepeatsScreen(viewModel { RepeatsViewModel(graph) }, nav::open, nav::back) }
        composable<Route.RepeatForm> { entry ->
            val id = entry.toRoute<Route.RepeatForm>().id
            RepeatFormScreen(viewModel { RepeatFormViewModel(graph, createSavedStateHandle(), id) }, nav::back, show)
        }
    }
}

/** Ignores taps on a page that is already leaving, so a double tap opens one page. */
private fun NavHostController.settled() =
    currentBackStackEntry?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.RESUMED) == true

private fun NavHostController.open(route: Route) { if (settled()) navigate(route) }
private fun NavHostController.back() { if (settled() && previousBackStackEntry != null) popBackStack() }
