package app.klabs.starter

import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.klabs.core.testing.JourneyRule
import app.klabs.core.testing.JourneyScope
import app.klabs.core.testing.JourneyVariant
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Walks through every screen. Runs on the JVM and on a device. See docs/TESTING.md. */
@RunWith(AndroidJUnit4::class)
class StarterJourney {
    @get:Rule val journey = JourneyRule(MainActivity::class)

    @Test fun phone() = everyScreen(JourneyVariant.Phone)
    @Test fun dark() = everyScreen(JourneyVariant.Dark)
    @Test fun smallPhone() = everyScreen(JourneyVariant.SmallPhone)
    @Test fun largeText() = everyScreen(JourneyVariant.LargeText)
    @Test fun tablet() = everyScreen(JourneyVariant.Tablet)

    private fun everyScreen(variant: JourneyVariant) = journey("Every screen", variant) {
        step("Open the app") { see("4 to go") }
        step("Add one") { tap("Add one"); see("3 to go") }
        step("Rotate", changesScreen = false) { recreate(); see("3 to go") }
        step("Open Controls") { tap("Controls"); see("Delete entry") }
        step("Enter an amount") { type("Amount", "18.50"); dontSee("Enter a number, like 18.50") }
        step("Open Settings") { tap("Settings"); see("Look and feel") }
        step("Scroll to the end of Settings", changesScreen = false) { see("Starter ${BuildConfig.VERSION_NAME}") }
        step("Go back Home") { tap("Home"); see("3 to go") }
    }

    @Test fun themeChoiceIsApplied() = journey("Choose a theme") {
        step("Open Settings") { tap("Settings"); seeSelected("Light", after = { tap("Light") }) }
        step("Choose Dark") { seeSelected("Dark", after = { tap("Dark") }) }
        step("Rotate keeps Dark", changesScreen = false) { recreate(); seeSelected("Dark") }
        step("Go back to Light") { seeSelected("Light", after = { tap("Light") }) }
    }

    private fun JourneyScope.seeSelected(label: String, after: JourneyScope.() -> Unit = {}) {
        after()
        // The choice is saved to disk before the screen shows it.
        compose.waitUntil(5_000) { runCatching { compose.onNodeWithText(label).assertIsSelected() }.isSuccess }
    }
}
