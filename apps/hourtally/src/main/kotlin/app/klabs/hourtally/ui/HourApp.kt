package app.klabs.hourtally.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.klabs.core.ads.AdPlacement
import app.klabs.core.ads.KlabsBanner
import app.klabs.core.ads.LocalKlabsAds
import app.klabs.core.appshell.SettingsActions
import app.klabs.core.appshell.SettingsScreen
import app.klabs.core.common.AppInfo
import app.klabs.core.common.CommonSettings
import app.klabs.core.designsystem.Kl
import app.klabs.core.designsystem.KlAppFrame
import app.klabs.core.designsystem.KlNavHost
import app.klabs.core.designsystem.KlSpace
import app.klabs.core.designsystem.KlTab
import app.klabs.core.designsystem.KlTabBar
import app.klabs.core.designsystem.openTab
import app.klabs.hourtally.Ads
import app.klabs.hourtally.R
import app.klabs.hourtally.engine.PayEngine
import app.klabs.hourtally.export.startDate
import app.klabs.hourtally.ui.kit.icon
import app.klabs.hourtally.ui.screens.DeductionScreen
import app.klabs.hourtally.ui.screens.ExportScreen
import app.klabs.hourtally.ui.screens.HistoryScreen
import app.klabs.hourtally.ui.screens.HomeScreen
import app.klabs.hourtally.ui.screens.HourSettings
import app.klabs.hourtally.ui.screens.JobEditor
import app.klabs.hourtally.ui.screens.Onboarding
import app.klabs.hourtally.ui.screens.PeriodScreen
import app.klabs.hourtally.ui.screens.ShiftEditor
import app.klabs.hourtally.ui.screens.SourcesScreen
import app.klabs.hourtally.ui.screens.W2Screen
import java.io.File
import java.time.LocalDate

object Routes {
    const val HOME = "home"
    const val HISTORY = "history"
    const val DEDUCTION = "deduction"
    const val SETTINGS = "settings"
    const val PERIOD = "period"
    const val SHIFT = "shift"
    const val JOB = "job"
    const val EXPORT = "export"
    const val SOURCES = "sources"
    const val W2 = "w2"
    val tabs = setOf(HOME, HISTORY, DEDUCTION, SETTINGS)
}

/** Things only the activity can do. Tests pass their own. */
class Outside(
    val openWeb: (String) -> Unit = {},
    val shareFile: (File, String) -> Unit = { _, _ -> },
    /** A task just finished well. Runs the second argument when it is time to go back. */
    val onFinished: (AdPlacement, () -> Unit) -> Unit = { _, then -> then() },
    val onAdPrivacy: (() -> Unit)? = null,
)

/** The whole app below the theme. */
@Composable
fun HourApp(vm: HourViewModel, app: AppInfo, settings: CommonSettings, actions: SettingsActions, outside: Outside) {
    val state = vm.state.collectAsStateWithLifecycle().value ?: return
    val snackbar = remember { SnackbarHostState() }
    // Having a job is what counts, so setup can't come back when only the "done" mark failed to save.
    if (state.jobs.isEmpty()) {
        Messages(vm, snackbar) {}
        KlAppFrame {
            Box(Modifier.fillMaxSize()) {
                Onboarding(vm)
                MessageBar(snackbar, Modifier.align(Alignment.BottomCenter))
            }
        }
        return
    }
    val nav = rememberNavController()
    val route = nav.currentBackStackEntryAsState().value?.destination?.route?.substringBefore('?') ?: Routes.HOME
    Messages(vm, snackbar) { nav.go("${Routes.SHIFT}?id=$it") }

    val tabs = listOf(
        KlTab(Routes.HOME, stringResource(R.string.tab_home), icon(R.drawable.ic_clock)),
        KlTab(Routes.HISTORY, stringResource(R.string.history), icon(R.drawable.ic_card)),
        KlTab(Routes.DEDUCTION, stringResource(R.string.tab_deduction), icon(R.drawable.ic_percent)),
        KlTab(Routes.SETTINGS, stringResource(R.string.tab_settings), icon(R.drawable.ic_settings)),
    )
    KlAppFrame(
        tabBar = if (route in Routes.tabs) ({ KlTabBar(tabs, route, { nav.openTab(it.route) }) }) else null,
        adSlot = if (route == Routes.PERIOD) ({ KlabsBanner(Ads.PeriodBanner) }) else null,
    ) {
        Box(Modifier.fillMaxSize()) {
            KlNavHost(nav, Routes.HOME, Routes.tabs) {
                composable(Routes.HOME) {
                    val now by vm.now.collectAsStateWithLifecycle()
                    HomeScreen(state, now, vm, { nav.go("${Routes.SHIFT}?date=${it?.toEpochDay() ?: 0}") }, { nav.go("${Routes.JOB}?id=$it") })
                }
                composable(Routes.HISTORY) {
                    HistoryScreen(
                        state, vm, { job, start -> nav.go("${Routes.PERIOD}?job=$job&start=${start.toEpochDay()}") },
                        { nav.go("${Routes.SHIFT}?job=$it") }, { nav.openExport(state, it) },
                    )
                }
                composable(Routes.DEDUCTION) { DeductionScreen(state, vm, { nav.go(Routes.SOURCES) }, { nav.go("${Routes.W2}?year=$it") }) }
                composable(Routes.SETTINGS) {
                    SettingsScreen(app, settings, actions, onAdPrivacy = outside.onAdPrivacy) {
                        HourSettings(state, vm, { nav.go("${Routes.JOB}?id=$it") }, { nav.openExport(state) }, { nav.go(Routes.SOURCES) })
                    }
                }
                composable("${Routes.PERIOD}?job={job}&start={start}", listOf(long("job"), long("start"))) { entry ->
                    PeriodScreen(
                        state, entry.arguments!!.getLong("job"), LocalDate.ofEpochDay(entry.arguments!!.getLong("start")), nav::back,
                        { nav.go("${Routes.SHIFT}?id=$it") }, { from, to -> nav.go("${Routes.EXPORT}?from=${from.toEpochDay()}&to=${to.toEpochDay()}&job=${entry.arguments!!.getLong("job")}") },
                    )
                }
                composable("${Routes.SHIFT}?id={id}&date={date}&job={job}", listOf(long("id"), long("date"), long("job"))) { entry ->
                    val id = entry.arguments!!.getLong("id")
                    val date = entry.arguments!!.getLong("date")
                    // Held, so the form doesn't blink out while a deleted shift's page slides away.
                    val shift = remember(id) { state.shifts.firstOrNull { it.id == id } }
                    ShiftEditor(state, shift, if (date > 0) LocalDate.ofEpochDay(date) else null, entry.arguments!!.getLong("job"), vm, nav::back)
                }
                composable("${Routes.JOB}?id={id}", listOf(long("id"))) { entry ->
                    val id = entry.arguments!!.getLong("id")
                    JobEditor(remember(id) { state.jobs.firstOrNull { it.id == id } }, state.jobs.size > 1, state.shiftsOf(id).count { it.rateMilli == 0L }, vm, nav::back)
                }
                composable("${Routes.EXPORT}?from={from}&to={to}&job={job}", listOf(long("from"), long("to"), long("job"))) { entry ->
                    Preload(Ads.ExportDone)
                    ExportScreen(
                        state, vm, LocalDate.ofEpochDay(entry.arguments!!.getLong("from")), LocalDate.ofEpochDay(entry.arguments!!.getLong("to")), entry.arguments!!.getLong("job"),
                        nav::back, outside.shareFile, { outside.onFinished(Ads.ExportDone, nav::back) },
                    )
                }
                composable("${Routes.W2}?year={year}", listOf(long("year"))) { entry ->
                    Preload(Ads.W2Done)
                    W2Screen(state, vm, entry.arguments!!.getLong("year").toInt(), nav::back) { outside.onFinished(Ads.W2Done, nav::back) }
                }
                composable(Routes.SOURCES) { SourcesScreen(nav::back, outside.openWeb) }
            }
            MessageBar(snackbar, Modifier.align(Alignment.BottomCenter))
        }
    }
}

@Composable
private fun MessageBar(host: SnackbarHostState, modifier: Modifier) {
    SnackbarHost(host, modifier.padding(KlSpace.s)) {
        Snackbar(it, containerColor = Kl.colors.ink, contentColor = Kl.colors.bg, actionColor = Kl.colors.bg)
    }
}

@Composable
private fun Preload(placement: AdPlacement) {
    val ads = LocalKlabsAds.current
    LaunchedEffect(placement) { ads.preload(placement) }
}

@Composable
private fun Messages(vm: HourViewModel, host: SnackbarHostState, onEdit: (Long) -> Unit) {
    val resources = LocalResources.current
    LaunchedEffect(vm, resources) {
        vm.messages.collect { m ->
            val text = if (m.arg == null) resources.getString(m.text) else resources.getString(m.text, m.arg)
            val action = when {
                m.undo != null -> resources.getString(R.string.undo)
                m.editShift != null -> resources.getString(R.string.edit)
                else -> null
            }
            host.currentSnackbarData?.dismiss()
            if (host.showSnackbar(text, action, duration = if (action == null) SnackbarDuration.Short else SnackbarDuration.Long) == SnackbarResult.ActionPerformed) {
                m.undo?.let(vm::undoDelete)
                m.editShift?.let(onEdit)
            }
        }
    }
}

private fun long(name: String) = navArgument(name) { type = NavType.LongType; defaultValue = 0L }

private fun NavHostController.go(route: String) = navigate(route) { launchSingleTop = true }

/** Goes back once: a second quick tap on the arrow must not leave the tab underneath. */
private fun NavHostController.back() {
    if (currentBackStackEntry?.destination?.route?.substringBefore('?') !in Routes.tabs) popBackStack()
}

/** Exports open on the pay period people usually hand in: the latest one with shifts. */
private fun NavHostController.openExport(state: HourState, jobId: Long = 0) {
    val job = state.jobs.firstOrNull { it.id == jobId } ?: state.job
    val latest = state.shifts.filter { jobId == 0L || it.jobId == jobId }.maxByOrNull { it.startMillis }?.let(::startDate) ?: LocalDate.now()
    val period = job?.let { PayEngine.periodFor(latest, it.terms()) }
    val from = period?.start ?: latest
    go("${Routes.EXPORT}?from=${from.toEpochDay()}&to=${(period?.end ?: latest).toEpochDay()}&job=$jobId")
}
