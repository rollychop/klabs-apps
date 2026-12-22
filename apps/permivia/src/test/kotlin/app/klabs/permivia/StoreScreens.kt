package app.klabs.permivia

import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import app.klabs.permivia.engine.Item
import app.klabs.permivia.engine.Language
import app.klabs.permivia.engine.Mode
import app.klabs.permivia.engine.Picker
import app.klabs.permivia.engine.Progress
import app.klabs.permivia.engine.Session
import app.klabs.permivia.engine.Topic
import com.github.takahirom.roborazzi.captureRoboImage
import kotlin.random.Random
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Saves the app screens used in the Play listing to build/store/<language>. See store/permivia/graphics. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w430dp-h775dp-400dpi")
class StoreScreens {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun english() = screens(Language.ENGLISH, "Mock test", "Signs", "Continue: question 4 of 10")
    @Test fun spanish() = screens(Language.SPANISH, "Simulacro", "Señales", "Continuar: pregunta 4 de 10")

    private fun screens(language: Language, mockTab: String, signsTab: String, continueSet: String) {
        val app = ApplicationProvider.getApplicationContext<App>()
        app.ads.setAdsRemoved(true)
        val bank = app.bank
        // Three answered, then a sign question answered right.
        val signs = listOf("stop", "yield", "do_not_enter", "slippery", "merge", "deer", "curve", "bike", "hill", "ped")
            .map { sign -> bank.of(Topic.SIGNS).first { it.sign == sign } }
        val set = Session(Mode.PRACTICE, Topic.SIGNS, signs.map { Item(it.id, listOf(1, 0, 2)) })
            .let { s -> (0 until 3).fold(s) { acc, _ -> acc.choose(0).next() } }.choose(0)
        val mock = Picker(bank, Random(3)).mock(Picker.SHORT_MOCK)
            .let { s -> (0 until 36).fold(s) { acc, i -> acc.choose(if (i % 9 == 4) 1 else 0).next() } }
        val progress = bank.questions.filterIndexed { i, q -> (i * 7 + q.topic.ordinal * 5) % 10 < 9 - q.topic.ordinal }
            .fold(Progress()) { p, q -> p.answered(q.id, true) }
        val study = Study(language, true, progress, mapOf(Slot.PRACTICE to set, Slot.MOCK to mock), listOf(MockResult(32, 36), MockResult(27, 36)))
        runBlocking { app.study.save(study) }

        fun shot(name: String) = compose.onRoot().captureRoboImage("build/store/${language.code}/$name.png")
        fun tap(label: String) {
            val node = compose.onNode(hasText(label) or hasContentDescription(label))
            runCatching { node.performScrollTo() }
            node.performClick()
            compose.waitForIdle()
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            // What was saved is read in the background before the first page shows.
            compose.waitUntil(10_000) { compose.onAllNodes(hasText(continueSet)).fetchSemanticsNodes().isNotEmpty() }
            shot("practice")
            tap(signsTab)
            shot("signs")
            tap(mockTab)
            shot("mock")
            tap(if (language == Language.ENGLISH) "Practice" else "Práctica")
            tap(continueSet)
            shot("question")
        }
    }
}
