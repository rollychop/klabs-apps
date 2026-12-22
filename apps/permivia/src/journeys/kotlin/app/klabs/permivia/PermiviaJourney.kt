package app.klabs.permivia

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.klabs.core.ads.FakeAds
import app.klabs.core.testing.JourneyRule
import app.klabs.core.testing.JourneyScope
import app.klabs.core.testing.JourneyVariant
import app.klabs.permivia.engine.Language
import app.klabs.permivia.engine.Picker
import kotlin.random.Random
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Uses the app the way a learner does. Runs on the JVM and on a device. See docs/TESTING.md. */
@RunWith(AndroidJUnit4::class)
class PermiviaJourney {
    @get:Rule val journey = JourneyRule(MainActivity::class)

    private val app get() = ApplicationProvider.getApplicationContext<App>()
    private val bank get() = app.bank

    // First use: from the welcome page to a finished practice set.

    @Test fun firstUsePhone() = firstUse(JourneyVariant.Phone)
    @Test fun firstUseDark() = firstUse(JourneyVariant.Dark)
    @Test fun firstUseSmallPhone() = firstUse(JourneyVariant.SmallPhone)
    @Test fun firstUseLargeText() = firstUse(JourneyVariant.LargeText)
    @Test fun firstUseTablet() = firstUse(JourneyVariant.Tablet)

    private fun firstUse(variant: JourneyVariant) = run("First use", Study(), variant) {
        step("Open the app") { see("Not an official app") }
        step("See the language choice", changesScreen = false) { see("Español") }
        step("Start studying") { tap("Start studying"); see("of 250 questions learned"); see("Practice: Road signs") }
        step("See the topics") { see("Topics"); see("Safety and permit rules") }
        step("Open the first topic") { tap("Practice: Road signs"); see("1 of 10") }
        step("Choose the right answer") { choose(right = true); see("Correct") }
        step("Go to the next question") { tap("Next"); see("2 of 10") }
        step("Choose a wrong answer") {
            choose(right = false)
            compose.onNodeWithText("Right answer").assertIsDisplayed()
            see("Not quite")
        }
        step("Finish the set") {
            tap("Next")
            repeat(7) { choose(right = true); tap("Next") }
            choose(right = true)
        }
        step("See the result") { tap("See result"); see("Set finished"); see("The ones you missed are waiting under Fix your misses.") }
        step("Review the answers") { tap("Review answers"); see("Your answer") }
        step("Review all of them") { tap("All"); see("Report a mistake in question 1") }
        step("Go back to the result") { back(); see("Set finished") }
        step("Finish") { tap("Done"); see("Fix your misses"); see("9") }
        step("Open the misses") { tap("Fix your misses"); see("1 of 1") }
        step("Fix it") { choose(right = true); see("Correct") }
    }

    // A full mock test in each language, on both sides of the pass mark.

    @Test fun shortMockPassesAt29() = mock("Pass the short mock test", 36, right = 29, passes = true)
    @Test fun shortMockFailsAt28() = mock("Fail the short mock test", 36, right = 28, passes = false)
    @Test fun longMockPassesAt37() = mock("Pass the long mock test", 46, right = 37, passes = true)
    @Test fun longMockFailsAt36() = mock("Fail the long mock test", 46, right = 36, passes = false)

    private fun mock(name: String, size: Int, right: Int, passes: Boolean) =
        run(name, Study(Language.ENGLISH, welcomed = true)) {
            step("Open Mock test") { tap("Mock test"); see(if (size == 36) "Short test" else "Long test") }
            step("Start") { tap(if (size == 36) "Short test" else "Long test"); see("1 of $size") }
            step("Choose, with no hint") {
                compose.onNodeWithText("Next").assertIsNotEnabled()
                choose(right = true)
                dontSee("Correct")
                dontSee("Right answer")
            }
            step("Answer all but the last") {
                repeat(size - 1) { i -> choose(right = i < right); tap("Next") }
                see("$size of $size")
            }
            step("See the result") {
                choose(right = false)
                tap("See result")
                see(if (passes) "You passed" else "Not yet")
                see("You needed ${if (size == 36) 29 else 37} to pass.")
            }
            step("See the topics", changesScreen = false) { see("By topic"); see("Safety and permit rules") }
            if (!passes) {
                step("Practice the weakest topic") {
                    compose.onNodeWithText("Practice: ", substring = true).performScrollTo().performClick()
                    see("1 of 10")
                }
                step("Go back to the mock tests") { tap("Close"); tap("Mock test"); see("$right of $size"); see("Not passed") }
                return@run
            }
            step("Done") { tap("Done"); see("Your last tests"); see("$right of $size"); see("Passed") }
        }

    // Nothing is lost when the app is closed, rotated or switched to the other language.

    @Test fun resumesInTheMiddleOfAMock() {
        val started = Picker(bank, Random(7)).mock(36)
        val half = (0 until 22).fold(started) { s, _ -> s.choose(0).next() }.choose(1)
        assertEquals(22, half.index)
        val before = half.items[22]
        run("Resume a mock test", Study(Language.ENGLISH, true, sessions = mapOf(Slot.MOCK to half))) {
            step("Open Mock test") { tap("Mock test"); see("Test in progress") }
            step("Continue") { tap("Continue: question 23 of 36"); seeChosen(before.questionId, 1, Language.ENGLISH) }
            step("Rotate", changesScreen = false) { recreate(); see("23 of 36"); seeChosen(before.questionId, 1, Language.ENGLISH) }
            step("Switch to Spanish") { tap("Cambiar a español"); see("23 de 36"); seeChosen(before.questionId, 1, Language.SPANISH) }
            step("Leave") { tap("Cerrar"); see("Examen en curso") }
            step("Continue again") { tap("Continuar: pregunta 23 de 36"); seeChosen(before.questionId, 1, Language.SPANISH) }
            step("Go on") { tap("Siguiente"); see("24 de 36") }
            step("Rotate on the next question", changesScreen = false) { recreate(); see("24 de 36") }
            step("Everything is saved", changesScreen = false) {
                compose.waitUntil(5_000) { saved().sessions[Slot.MOCK]?.index == 23 }
                val after = saved()
                assertEquals(before, after.sessions.getValue(Slot.MOCK).items[22])
                assertEquals(half.items.map { it.order }, after.sessions.getValue(Slot.MOCK).items.map { it.order })
                assertEquals(Language.SPANISH, after.language)
            }
            step("Ask before starting over") { back(); tap("Empezar de nuevo"); see("¿Empezar otro examen?") }
            step("Keep the test") { tap("Cancelar"); see("Examen en curso") }
        }
    }

    @Test fun spanishPhone() = spanish(JourneyVariant.Phone)
    @Test fun spanishLargeText() = spanish(JourneyVariant.LargeText)

    private fun spanish(variant: JourneyVariant) = run("Study in Spanish", Study(), variant) {
        step("Open the app") { see("Study in") }
        step("Choose Spanish") { tap("Español"); see("No es una app oficial") }
        step("Start") { tap("Empezar a estudiar"); see("de 250 preguntas aprendidas") }
        step("Open right-of-way") { tap("Derecho de paso"); see("1 de 10") }
        step("Miss a question") { choose(right = false); see("No es esa") }
        step("Leave") { back(); see("Corrija sus errores") }
        step("Open Mock test") { tap("Simulacro"); see("Examen largo") }
        step("Open Signs") { tap("Señales"); see("Alto") }
        step("Show road work signs") { tap("Obras"); dontSee("Alto") }
        step("Open Settings") { tap("Ajustes"); see("Idioma") }
        step("Open sources") { tap("Fuentes y aviso"); see("Páginas oficiales") }
        step("Go back") { tap("Atrás"); see("Idioma") }
        step("Ask before erasing") { tap("Borrar mi progreso"); see("¿Borrar su progreso?") }
        step("Erase") { tap("Borrar"); dontSee("¿Borrar su progreso?") }
        step("Nothing is left to fix") { tap("Práctica"); dontSee("Corrija sus errores"); see("0") }
    }

    @Test fun signsPhone() = signs(JourneyVariant.Phone)
    @Test fun signsDark() = signs(JourneyVariant.Dark)
    @Test fun signsLargeText() = signs(JourneyVariant.LargeText)

    private fun signs(variant: JourneyVariant) = run("Look up signs", Study(Language.ENGLISH, welcomed = true), variant) {
        step("Open Signs") { tap("Signs"); see("Stop") }
        step("Show warnings") { tap("Warnings") }
        step("Show road work") { tap("Road work"); dontSee("Stop") }
        step("Show guide signs") { tap("Guide") }
        step("Open Mock test") { tap("Mock test"); see("Short test") }
        step("Open Settings") { tap("Settings"); see("Study") }
        step("Open sources") { tap("Sources and disclaimer"); see("Official pages") }
    }

    /** Ads: never on a question, asked for only after Done, and never on Back. */
    @Test fun adsStayAwayFromQuestions() = run("Ads keep their place", Study(Language.ENGLISH, welcomed = true)) {
        val ads = app.ads as? FakeAds
        step("Practice shows one after three topics") { see("Turns, lanes and passing"); if (ads != null) compose.onNodeWithText("Test native ad").assertExists() }
        step("Open a question") { tap("Parking and curbs"); dontSee("Test native ad"); dontSee("Test banner") }
        step("Answer it") { choose(right = true); dontSee("Test native ad"); dontSee("Test banner") }
        step("Finish the set") {
            tap("Next")
            repeat(8) { choose(right = true); tap("Next") }
            choose(right = true)
            tap("See result")
            see("Every answer was right.")
            if (ads != null) { assertEquals(1, ads.actions); assertEquals(0, ads.interstitialRequests.size) }
        }
        step("Back shows no full-screen ad") { back(); see("Topics"); if (ads != null) assertEquals(0, ads.interstitialRequests.size) }
        step("Finish another set") {
            tap("Alcohol and penalties")
            repeat(9) { choose(right = true); tap("Next") }
            choose(right = true)
            tap("See result")
        }
        step("Done may show one") { tap("Done"); see("Topics"); if (ads != null) assertEquals(1, ads.interstitialRequests.size) }
    }

    /** Quick double taps while pages are moving: nothing is answered unseen and no page is lost. */
    @Test fun quickTaps() = run("Quick taps", Study(Language.ENGLISH, welcomed = true)) {
        fun twice(label: String, gap: Long) {
            val node = compose.onNode(hasText(label) or hasContentDescription(label))
            runCatching { node.performScrollTo() }
            val at = node.fetchSemanticsNode().boundsInRoot.center
            compose.waitForIdle()
            compose.mainClock.autoAdvance = false
            compose.onAllNodes(isRoot())[0].performTouchInput { click(at) }
            compose.mainClock.advanceTimeBy(gap)
            compose.onAllNodes(isRoot())[0].performTouchInput { click(at) }
            compose.mainClock.autoAdvance = true
            compose.waitForIdle()
        }
        for (gap in listOf(0L, 16L, 48L, 96L)) {
            step("Tap a topic twice, $gap ms apart", changesScreen = false) {
                twice("Speed and conditions", gap)
                see("1 of 10")
                assertEquals(null, saved().sessions[Slot.PRACTICE]?.current?.chosen)
            }
            step("Close twice, $gap ms apart", changesScreen = false) { twice("Close", gap); see("Topics"); see("Continue: question 1 of 10") }
        }
        step("Start a mock test") { tap("Mock test"); tap("Short test"); see("1 of 36") }
        step("Tap Next twice") { choose(right = true); twice("Next", 64); see("2 of 36") }
    }

    // Helpers

    private fun run(name: String, study: Study, variant: JourneyVariant = JourneyVariant.Phone, steps: JourneyScope.() -> Unit) =
        journey(name, variant, { runBlocking { app.study.save(study) } }) {
            // What was saved is read in the background before the first page shows.
            compose.waitUntil(10_000) { compose.onAllNodesWithText("Permivia").fetchSemanticsNodes().isNotEmpty() }
            steps()
        }

    private fun saved() = runBlocking { app.study.load(bank) }

    /** Answers the question on screen. The answers are in random order, so the question bank says which one is right. */
    private fun JourneyScope.choose(right: Boolean) {
        compose.waitForIdle()
        val shown = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text)).fetchSemanticsNodes()
            .flatMap { it.config[SemanticsProperties.Text] }.map { it.text }.toSet()
        val words = bank.questions.flatMap { q -> Language.entries.map(q::wording) }
            .single { it.prompt in shown && shown.containsAll(it.answers) }
        tap(words.answers[if (right) 0 else 1])
    }

    private fun JourneyScope.seeChosen(questionId: String, answer: Int, language: Language) {
        val words = checkNotNull(bank[questionId]).wording(language)
        see(words.prompt)
        compose.onNodeWithText(words.answers[answer]).assertIsSelected()
    }
}
