package app.klabs.hourtally

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.klabs.core.testing.JourneyRule
import app.klabs.core.testing.JourneyScope
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Lets the touch ripple of the last tap fade. */
private fun JourneyScope.pressDone() = compose.mainClock.advanceTimeBy(1_000)

/** Full-size screens without ads, for the store listing: build/e2e/store-screens/phone. */
@RunWith(AndroidJUnit4::class)
class StoreScreens {
    @get:Rule val journey = JourneyRule(MainActivity::class)

    @Test fun phone() = journey("Store screens", beforeLaunch = { Seed.worker(it, running = true, ads = false) }) {
        step("Clock") { await("On the clock"); await("12 min unpaid break") }
        step("History") { tab("History"); await("Current"); pressDone() }
        step("Pay period") {
            compose.onAllNodes(hasText("Paid", substring = true)).onFirst().performClick()
            await("Pay for all hours"); pressDone()
        }
        step("Week cards") { compose.onNode(hasText("Shifts")).performScrollTo() }
        step("Export") { tap("Export this pay period"); await("Save file"); pressDone() }
        step("Deduction") { back(); await("Pay for all hours"); back(); await("Current"); tab("Deduction"); await("Overtime deduction"); pressDone() }
    }
}
