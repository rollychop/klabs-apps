package app.klabs.permivia

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.klabs.core.ads.KlabsBanner
import app.klabs.core.appshell.R as ShellR
import app.klabs.core.appshell.SettingsScreen
import app.klabs.core.appshell.rememberSettingsActions
import app.klabs.core.common.CommonSettings
import app.klabs.core.designsystem.KlAppFrame
import app.klabs.core.designsystem.KlNavHost
import app.klabs.core.designsystem.KlTab
import app.klabs.core.designsystem.KlTabBar
import app.klabs.core.designsystem.openTab
import app.klabs.permivia.engine.Mode
import app.klabs.permivia.engine.Picker
import app.klabs.permivia.engine.Session
import kotlinx.coroutines.launch

object Routes {
    const val PRACTICE = "practice"
    const val MOCK = "mock"
    const val SIGNS = "signs"
    const val SETTINGS = "settings"
    const val SOURCES = "sources"
    val tabs = setOf(PRACTICE, MOCK, SIGNS, SETTINGS)

    fun questions(slot: Slot) = "questions/${slot.name}"
    fun result(slot: Slot) = "result/${slot.name}"
    fun review(slot: Slot) = "review/${slot.name}"
}

/** The whole app below the theme. */
@Composable
fun PermiviaUi(app: App, settings: CommonSettings, model: StudyModel, study: Study) {
    val phone = phoneLanguage()
    val language = study.language ?: phone
    Localized(language) {
        if (!study.welcomed) {
            WelcomeScreen(language, model::setLanguage) { model.welcome(language) }
        } else {
            Pages(app, settings, model, study)
        }
    }
}

@Composable
private fun Pages(app: App, settings: CommonSettings, model: StudyModel, study: Study) {
    val nav = rememberNavController()
    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    val ads by app.ads.state.collectAsState()
    val activity = LocalActivity.current
    val scope = rememberCoroutineScope()
    val tabs = listOf(
        KlTab(Routes.PRACTICE, stringResource(R.string.tab_practice), ImageVector.vectorResource(R.drawable.ic_tab_practice)),
        KlTab(Routes.MOCK, stringResource(R.string.tab_mock), ImageVector.vectorResource(R.drawable.ic_tab_mock)),
        KlTab(Routes.SIGNS, stringResource(R.string.tab_signs), ImageVector.vectorResource(R.drawable.ic_tab_signs)),
        KlTab(Routes.SETTINGS, stringResource(ShellR.string.kl_settings), Icons.Default.Settings),
    )
    val onReview = Slot.entries.any { Routes.review(it) == route }

    val context = LocalContext.current
    val cannotOpen = stringResource(R.string.cannot_open)
    fun openWeb(url: String) {
        if (!app.links.openWeb(url)) Toast.makeText(context, cannotOpen.format(url), Toast.LENGTH_LONG).show()
    }
    fun report(questionId: String) {
        if (!app.reportMistake(questionId)) Toast.makeText(context, cannotOpen.format(app.info.supportEmail), Toast.LENGTH_LONG).show()
    }

    fun home(slot: Slot) = if (slot == Slot.PRACTICE) Routes.PRACTICE else Routes.MOCK
    fun leave(slot: Slot) {
        nav.popBackStack(home(slot), inclusive = false)
    }
    fun ask(slot: Slot) = nav.navigate(Routes.questions(slot)) { launchSingleTop = true }

    /** "Done" on a result. The rating card and an ad never follow each other, and Back shows neither. */
    fun finish(slot: Slot) {
        val session = study.sessions[slot]
        val goodMoment = session != null && session.mode == Mode.MOCK && session.passed
        if (activity == null || session == null || !session.isFullSet) return leave(slot)
        scope.launch {
            if (goodMoment && app.reviewPrompt.onGoodMoment(activity)) leave(slot)
            else app.ads.maybeShowInterstitial(activity, Ads.SetFinished) { leave(slot) }
        }
    }

    KlAppFrame(
        tabBar = if (route == null || route in Routes.tabs) ({ KlTabBar(tabs, route, { nav.openTab(it.route) }) }) else null,
        adSlot = if (onReview) ({ KlabsBanner(Ads.ReviewBanner) }) else null,
    ) {
        KlNavHost(nav, Routes.PRACTICE, Routes.tabs) {
            composable(Routes.PRACTICE) { page ->
                PracticeScreen(
                    app.bank, study,
                    onContinue = page.once { ask(Slot.PRACTICE) },
                    onTopic = { page.ifSettled { model.startPractice(it); ask(Slot.PRACTICE) } },
                    onMissed = page.once { model.startMissed(); ask(Slot.PRACTICE) },
                )
            }
            composable(Routes.MOCK) { page ->
                MockScreen(
                    study.sessions[Slot.MOCK]?.takeIf { !it.isFinished }, study.mocks,
                    onContinue = page.once { ask(Slot.MOCK) },
                    onRestart = { model.discard(Slot.MOCK) },
                    onStart = { page.ifSettled { model.startMock(it); ask(Slot.MOCK) } },
                )
            }
            composable(Routes.SIGNS) { SignsScreen(app.bank) }
            composable(Routes.SETTINGS) { page ->
                SettingsScreen(
                    app.info, settings, rememberSettingsActions(app.settings, app.links),
                    onAdPrivacy = { activity?.let { app.ads.showPrivacyOptions(it) }; Unit }.takeIf { ads.privacyOptionsRequired },
                ) {
                    StudySettings(model::setLanguage, page.once { nav.navigate(Routes.SOURCES) }, model::eraseProgress)
                }
            }
            composable(Routes.SOURCES) { SourcesScreen({ nav.popBackStack(Routes.SETTINGS, inclusive = false) }, ::openWeb) }
            Slot.entries.forEach { slot ->
                composable(Routes.questions(slot)) { page ->
                    LaunchedEffect(slot) { app.ads.preload(Ads.SetFinished) }
                    WithSession(study, slot, nav) { session ->
                        QuestionScreen(
                            app.bank, session,
                            onClose = { leave(slot) },
                            onLanguage = model::setLanguage,
                            onChoose = { question, answer -> page.ifSettled { model.choose(slot, question, answer) } },
                            onNext = page.once {
                                if (model.next(slot)) {
                                    if (session.isFullSet) app.ads.recordAction()
                                    nav.navigate(Routes.result(slot)) { popUpTo(Routes.questions(slot)) { inclusive = true } }
                                }
                            },
                            onSource = ::openWeb,
                            onReport = ::report,
                        )
                    }
                }
                composable(Routes.result(slot)) { page ->
                    var leaving by remember { mutableStateOf(false) }
                    BackHandler { leave(slot) }
                    WithSession(study, slot, nav) { session ->
                        ResultScreen(
                            app.bank, session,
                            onReview = page.once { nav.navigate(Routes.review(slot)) },
                            onPractice = {
                                page.ifSettled {
                                    model.startPractice(it)
                                    nav.navigate(Routes.questions(Slot.PRACTICE)) { popUpTo(Routes.PRACTICE) }
                                }
                            },
                            onDone = { if (!leaving) { leaving = true; finish(slot) } },
                        )
                    }
                }
                composable(Routes.review(slot)) {
                    WithSession(study, slot, nav) { session ->
                        ReviewScreen(app.bank, session, { nav.popBackStack(Routes.result(slot), inclusive = false) }, ::openWeb, ::report)
                    }
                }
            }
        }
    }
}

/** Only sets this long count toward ads, so fixing one or two misses never leads to one. */
private val Session.isFullSet get() = items.size >= Picker.SET_SIZE

/** Runs [action] only while this page is fully in place, so a second quick tap can't act on a page that is leaving or arriving. */
private fun NavBackStackEntry.ifSettled(action: () -> Unit): Boolean {
    val settled = lifecycle.currentState == Lifecycle.State.RESUMED
    if (settled) action()
    return settled
}

private fun NavBackStackEntry.once(action: () -> Unit): () -> Unit = { ifSettled(action); Unit }

/** A page restored after an update may find its set gone; it then goes back to the start. */
@Composable
private fun WithSession(study: Study, slot: Slot, nav: NavHostController, content: @Composable (Session) -> Unit) {
    val session = study.sessions[slot]
    if (session != null) content(session) else LaunchedEffect(Unit) { nav.popBackStack(Routes.PRACTICE, inclusive = false) }
}
