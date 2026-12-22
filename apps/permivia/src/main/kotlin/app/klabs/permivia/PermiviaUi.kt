package app.klabs.permivia

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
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

    /** Leaves a finished set. The rating card and an ad never follow each other. */
    fun leaveResult(slot: Slot) {
        val session = study.sessions[slot]
        val goodMoment = session != null && session.mode == Mode.MOCK && session.passed
        fun leave() {
            nav.popBackStack(nav.graph.startDestinationRoute.takeIf { slot == Slot.PRACTICE } ?: Routes.MOCK, inclusive = false)
        }
        if (activity == null) return leave()
        scope.launch {
            if (goodMoment && app.reviewPrompt.onGoodMoment(activity)) leave()
            else app.ads.maybeShowInterstitial(activity, Ads.SetFinished, ::leave)
        }
    }

    KlAppFrame(
        tabBar = if (route == null || route in Routes.tabs) ({ KlTabBar(tabs, route, { nav.openTab(it.route) }) }) else null,
        adSlot = if (onReview) ({ KlabsBanner(Ads.ReviewBanner) }) else null,
    ) {
        KlNavHost(nav, Routes.PRACTICE, Routes.tabs) {
            composable(Routes.PRACTICE) {
                PracticeScreen(
                    app.bank, study,
                    onContinue = { nav.openSet(Slot.PRACTICE, study) },
                    onTopic = { model.startPractice(it); nav.navigate(Routes.questions(Slot.PRACTICE)) },
                    onMissed = { model.startMissed(); nav.navigate(Routes.questions(Slot.PRACTICE)) },
                )
            }
            composable(Routes.MOCK) {
                MockScreen(
                    study.sessions[Slot.MOCK]?.takeIf { !it.isFinished }, study.mocks,
                    onContinue = { nav.openSet(Slot.MOCK, study) },
                    onRestart = { model.discard(Slot.MOCK) },
                    onStart = { model.startMock(it); nav.navigate(Routes.questions(Slot.MOCK)) },
                )
            }
            composable(Routes.SIGNS) { SignsScreen(app.bank) }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    app.info, settings, rememberSettingsActions(app.settings, app.links),
                    onAdPrivacy = { activity?.let { app.ads.showPrivacyOptions(it) }; Unit }.takeIf { ads.privacyOptionsRequired },
                ) {
                    StudySettings(model::setLanguage, { nav.navigate(Routes.SOURCES) }, model::eraseProgress)
                }
            }
            composable(Routes.SOURCES) { SourcesScreen({ nav.popBackStack() }, { app.links.openWeb(it) }) }
            Slot.entries.forEach { slot ->
                composable(Routes.questions(slot)) {
                    LaunchedEffect(slot) { app.ads.preload(Ads.SetFinished) }
                    WithSession(study, slot, nav) { session ->
                        QuestionScreen(
                            app.bank, session,
                            onClose = { nav.popBackStack() },
                            onLanguage = model::setLanguage,
                            onChoose = { model.choose(slot, it) },
                            onNext = {
                                if (model.next(slot)) {
                                    app.ads.recordAction()
                                    nav.navigate(Routes.result(slot)) { popUpTo(Routes.questions(slot)) { inclusive = true } }
                                }
                            },
                            onSource = { app.links.openWeb(it) },
                        )
                    }
                }
                composable(Routes.result(slot)) {
                    BackHandler { leaveResult(slot) }
                    WithSession(study, slot, nav) { session ->
                        ResultScreen(app.bank, session, { nav.navigate(Routes.review(slot)) }, { leaveResult(slot) })
                    }
                }
                composable(Routes.review(slot)) {
                    WithSession(study, slot, nav) { session ->
                        ReviewScreen(app.bank, session, { nav.popBackStack() }, { app.reportMistake(it) })
                    }
                }
            }
        }
    }
}

/** A page restored after an update may find its set gone; it then goes back to the start. */
@Composable
private fun WithSession(study: Study, slot: Slot, nav: NavHostController, content: @Composable (Session) -> Unit) {
    val session = study.sessions[slot]
    if (session != null) content(session) else LaunchedEffect(Unit) { nav.popBackStack(Routes.PRACTICE, inclusive = false) }
}

private fun NavHostController.openSet(slot: Slot, study: Study) =
    navigate(if (study.sessions[slot]?.isFinished == true) Routes.result(slot) else Routes.questions(slot))
