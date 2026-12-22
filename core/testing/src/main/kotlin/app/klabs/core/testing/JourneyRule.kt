package app.klabs.core.testing

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso
import org.junit.Assume.assumeTrue
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement
import org.robolectric.RuntimeEnvironment
import java.io.File
import kotlin.reflect.KClass

/**
 * Runs an app the way a person uses it and saves a screenshot after every step.
 *
 * ```
 * @get:Rule val journey = JourneyRule(MainActivity::class)
 *
 * @Test fun addsAnEntry() = journey("Add an entry") {
 *     step("Open the app") { see("No entries yet") }
 *     step("Tap add") { tap("Add") }
 * }
 * ```
 *
 * @param failOn findings that fail the step. All other findings are only listed in the report.
 */
class JourneyRule<A : Activity>(
    private val activity: KClass<A>,
    private val failOn: Set<Issue> = setOf(Issue.BLANK_SCREEN, Issue.MISSING_LABEL),
) : TestRule {
    private val compose = createEmptyComposeRule()

    override fun apply(base: Statement, description: Description): Statement = compose.apply(base, description)

    /** [beforeLaunch] can seed data or preferences before the app's first screen opens. */
    operator fun invoke(
        name: String,
        variant: JourneyVariant = JourneyVariant.Phone,
        beforeLaunch: (Context) -> Unit = {},
        steps: JourneyScope.() -> Unit,
    ) {
        if (isRobolectric) JvmDevice.configure(variant) else assumeTrue(variant == JourneyVariant.Phone)
        val context = ApplicationProvider.getApplicationContext<Context>()
        beforeLaunch(context)
        val report = JourneyReport(name, variant)
        ActivityScenario.launch<A>(Intent(context, activity.java)).use { scenario ->
            val scope = JourneyScope(compose, scenario, report.directory, failOn)
            try {
                scope.steps()
            } finally {
                report.write(scope.results)
            }
            check(scope.results.isNotEmpty()) { "Journey \"$name\" has no steps" }
        }
    }
}

/** Kept in its own object so that Robolectric classes are never loaded on a device. */
private object JvmDevice {
    fun configure(variant: JourneyVariant) {
        RuntimeEnvironment.setQualifiers(variant.qualifiers)
        RuntimeEnvironment.setFontScale(variant.fontScale)
    }
}

class JourneyScope internal constructor(
    /** For anything the helpers below don't cover. */
    val compose: ComposeTestRule,
    private val scenario: ActivityScenario<*>,
    private val directory: File,
    private val failOn: Set<Issue>,
) {
    internal val results = mutableListOf<StepResult>()
    private var previousScreenshot: ByteArray? = null

    /**
     * Performs [actions], waits for the app to settle, saves a screenshot and checks the screen.
     * A failing step is captured too, so the report shows what the app looked like when it broke.
     *
     * @param changesScreen set to false for a step that is meant to leave the screen as it was.
     */
    fun step(name: String, changesScreen: Boolean = true, actions: JourneyScope.() -> Unit) {
        val file = File(directory, "%02d-%s.png".format(results.size + 1, name.slug()))
        val failure = runCatching {
            actions()
            compose.waitForIdle()
        }.exceptionOrNull()
        if (failure != null) {
            // The app may be too broken to draw. The original failure is the one worth reporting.
            val captured = runCatching { takeScreenshot(file) }.isSuccess
            results += StepResult(name, file.name.takeIf { captured }, emptyList(), failure.toString())
            throw AssertionError("Step \"$name\" failed: ${failure.message}", failure)
        }

        takeScreenshot(file)
        if (changesScreen && !isRobolectric) awaitNewFrame(file)
        val findings = auditScreen(compose, file) + auditImage(file, changesScreen)
        val blocking = findings.filter { it.issue in failOn }
        val error = blocking.takeIf { it.isNotEmpty() }?.joinToString("; ") { "${it.issue.title}: ${it.detail}" }
        results += StepResult(name, file.name, findings, error)
        if (error != null) throw AssertionError("Step \"$name\" failed. $error")
    }

    /**
     * A device can show a new frame a moment after Compose is idle, so an unchanged picture is taken again.
     * A screen that really didn't change is still reported once the time is up.
     */
    private fun awaitNewFrame(file: File) {
        val end = SystemClock.uptimeMillis() + 2_000
        while (previousScreenshot?.contentEquals(file.readBytes()) == true && SystemClock.uptimeMillis() < end) {
            SystemClock.sleep(100)
            takeScreenshot(file)
        }
    }

    private fun auditImage(file: File, changesScreen: Boolean): List<Finding> = buildList {
        val bytes = file.readBytes()
        if (file.isSingleColour()) add(Finding(Issue.BLANK_SCREEN, file.name))
        if (changesScreen && previousScreenshot?.contentEquals(bytes) == true) {
            add(Finding(Issue.NO_VISIBLE_CHANGE, file.name))
        }
        previousScreenshot = bytes
    }

    /** Taps the element with this exact text or content description, scrolling to it if needed. */
    fun tap(label: String) {
        find(label).performClick()
    }

    /** Replaces the text in the field with this label. */
    fun type(label: String, text: String) {
        val field = compose.onNode(hasSetTextAction() and hasLabel(label))
        runCatching { field.performScrollTo() }
        field.performTextReplacement(text)
    }

    /** Fails unless this exact text or content description is visible, scrolling to it if needed. */
    fun see(label: String) {
        find(label).assertIsDisplayed()
    }

    fun dontSee(label: String) {
        compose.waitForIdle()
        compose.onNode(hasLabel(label)).assertDoesNotExist()
    }

    /** Presses the system Back button. */
    fun back() {
        // A screen's own Back handling is only registered once the screen has settled.
        compose.waitForIdle()
        Espresso.pressBack()
    }

    /** Rebuilds the screen from saved state, as Android does on rotation or when it reclaims memory. */
    fun recreate() {
        scenario.recreate()
    }

    private fun find(label: String): SemanticsNodeInteraction {
        compose.waitForIdle()
        val matcher = hasLabel(label)
        val matches = compose.onAllNodes(matcher)
        if (matches.fetchSemanticsNodes().isEmpty()) {
            // Lazy lists only compose what is near the viewport, so ask each one to look for the item.
            val lists = compose.onAllNodes(hasScrollToNodeAction())
            repeat(lists.fetchSemanticsNodes().size) { index ->
                if (matches.fetchSemanticsNodes().isEmpty()) {
                    runCatching { lists[index].performScrollToNode(matcher) }
                }
            }
        }
        val node = compose.onNode(matcher)
        // Throws when no parent scrolls, which only means the element is already in place.
        if (matches.fetchSemanticsNodes().size == 1) runCatching { node.performScrollTo() }
        return node
    }

    private fun hasLabel(label: String) = hasText(label) or hasContentDescription(label)
}
