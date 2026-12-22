package app.klabs.starter

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.klabs.core.testing.JourneyRule
import app.klabs.core.testing.JourneyVariant
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Runs on the JVM and on a device. See docs/TESTING.md. */
@RunWith(AndroidJUnit4::class)
class OpenAppJourney {
    @get:Rule val journey = JourneyRule(MainActivity::class)

    @Test fun phone() = openApp(JourneyVariant.Phone)
    @Test fun dark() = openApp(JourneyVariant.Dark)
    @Test fun smallPhone() = openApp(JourneyVariant.SmallPhone)
    @Test fun largeText() = openApp(JourneyVariant.LargeText)

    private fun openApp(variant: JourneyVariant) = journey("Open the app", variant) {
        step("Open the app") {}
        step("Rotate", changesScreen = false) { recreate() }
    }
}
