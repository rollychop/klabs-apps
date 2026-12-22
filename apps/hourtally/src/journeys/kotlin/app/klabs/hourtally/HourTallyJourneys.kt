package app.klabs.hourtally

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.semantics.Role
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.klabs.core.testing.Issue
import app.klabs.core.testing.JourneyRule
import app.klabs.core.testing.JourneyScope
import app.klabs.core.testing.JourneyVariant
import app.klabs.core.testing.JourneyVariant.Dark
import app.klabs.core.testing.JourneyVariant.LargeText
import app.klabs.core.testing.JourneyVariant.Phone
import app.klabs.core.testing.JourneyVariant.SmallPhone
import app.klabs.core.testing.JourneyVariant.Tablet
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Faint text and crowded targets are only listed: the check also reports text under a message bar
 * and rows cut by the edge of a scrolling list. Read the report for real ones.
 */
private fun rule() = JourneyRule(MainActivity::class, failOn = Issue.entries.toSet() - Issue.FAINT_TEXT - Issue.CROWDED_TARGET)

/** Lets a message at the bottom time out, so it isn't in the way of the next tap. */
internal fun JourneyScope.messageGone() {
    compose.mainClock.advanceTimeBy(12_000)
    compose.waitForIdle()
}

internal fun JourneyScope.tab(name: String) {
    val tab = compose.onNode(hasText(name) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
    eventually { tab.assertExists() }
    tab.performClick()
}

/** Records load and save in the background, so what a step expects may take a moment to appear. */
internal fun JourneyScope.await(label: String) = eventually { see(label) }
internal fun JourneyScope.gone(label: String) = eventually { dontSee(label) }

internal fun JourneyScope.eventually(check: () -> Unit) {
    val end = System.currentTimeMillis() + 8_000
    while (true) {
        val result = runCatching(check)
        if (result.isSuccess) return
        if (System.currentTimeMillis() > end) result.getOrThrow()
        Thread.sleep(50)
        // Lets results from background threads reach the screen.
        compose.waitForIdle()
    }
}

/** A new user sets up a job, then clocks in and out. */
@RunWith(AndroidJUnit4::class)
class FirstDayJourney {
    @get:Rule val journey = rule()

    @Test fun phone() = run(Phone)
    @Test fun dark() = run(Dark)
    @Test fun smallPhone() = run(SmallPhone)
    @Test fun largeText() = run(LargeText)
    @Test fun tablet() = run(Tablet)

    private fun run(variant: JourneyVariant) = journey("First day", variant, { Seed.nothing(it) }) {
        step("Open the app") { await("Set up your job"); await("Skip setup") }
        step("Name the job") { type("Job name", "Warehouse") }
        step("Mistype the rate") { type("Hourly rate", "2o"); await("Enter an amount like 21.50") }
        step("Fix the rate") { type("Hourly rate", "22.50"); gone("Enter an amount like 21.50") }
        step("Workweek and overtime") { tap("Next"); await("Step 2 of 3") }
        step("Rotate keeps the step", changesScreen = false) { recreate(); await("Step 2 of 3") }
        step("Choose daily overtime") { tap("After 8 hours a day and 40 a week") }
        step("Go back to the job") { back(); await("Step 1 of 3") }
        step("Coverage") { tap("Next"); tap("Next"); await("Step 3 of 3"); tap("Yes") }
        step("Start tracking") { tap("Start tracking"); await("Clock in"); await("Off the clock") }
        step("Clock in") { tap("Clock in"); await("On the clock") }
        step("Turn down the reminder") { await("Remind me"); tap("No thanks"); gone("Remind me") }
        step("Start a break") { tap("Start break"); await("On break") }
        step("End the break") { tap("End break"); await("On the clock") }
        step("Clock out at once") { tap("Clock out"); await("Off the clock"); await("Less than a minute, so nothing was saved") }
        step("Empty history") { tab("History"); await("No hours yet") }
        step("Empty deduction") { tab("Deduction"); await("Estimated 2026 deduction") }
    }
}

/** Someone with two months of records reads them back, fixes a shift and hands in hours. */
@RunWith(AndroidJUnit4::class)
class PaydayJourney {
    @get:Rule val journey = rule()

    @Test fun phone() = run(Phone)
    @Test fun dark() = run(Dark)
    @Test fun smallPhone() = run(SmallPhone)
    @Test fun largeText() = run(LargeText)
    @Test fun tablet() = run(Tablet)

    private fun run(variant: JourneyVariant) = journey("Payday", variant, { Seed.worker(it) }) {
        step("This week") { await("Off the clock"); await("Estimated gross pay") }
        step("History") { tab("History"); await("Current") }
        step("The ad after three periods", changesScreen = false) { await("Test native ad") }
        step("Open the last period") {
            compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Paid", substring = true))
            compose.onAllNodes(hasText("Paid", substring = true)).onFirst().performClick()
            await("Pay for all hours")
        }
        step("Its shifts", changesScreen = false) { await("Shifts") }
        step("Open a shift") {
            compose.onAllNodes(hasText("Truck late", substring = true)).onFirst().performScrollTo().performClick()
            await("Edit shift")
        }
        step("Longer break") { tap("60 min") }
        step("Back asks first") { back(); await("Leave without saving?") }
        step("Keep editing") { tap("Keep editing"); await("Edit shift") }
        step("Save the shift") { tap("Save shift"); await("Shift saved: 10:00 hours") }
        step("Export this period") { messageGone(); tap("Export this pay period"); await("10 shifts in these dates") }
        step("Choose CSV") { tap("CSV spreadsheet") }
        step("Back to the period") { back(); await("Pay for all hours") }
        step("Back to history") { back(); await("Current") }
    }
}

/** The deduction, the W-2 check and the official sources. */
@RunWith(AndroidJUnit4::class)
class TaxTimeJourney {
    @get:Rule val journey = rule()

    @Test fun phone() = run(Phone)
    @Test fun dark() = run(Dark)
    @Test fun smallPhone() = run(SmallPhone)
    @Test fun largeText() = run(LargeText)
    @Test fun tablet() = run(Tablet)

    private fun run(variant: JourneyVariant) = journey("Tax time", variant, { Seed.worker(it) }) {
        step("Deduction") { tab("Deduction"); await("Overtime deduction") }
        step("Your tax return", changesScreen = false) { await("22%") }
        step("Change the bracket") { tap("22%"); await("Income tax saved at 22%") }
        step("Married, separately") { tap("Married, filing separately"); await("Married couples have to file a joint return to take this deduction.") }
        step("Married, together") { tap("Married, filing together"); await("Your spouse's qualified overtime (optional)") }
        step("Open the W-2 check") { tap("Compare it with your log"); await("In your log") }
        step("W-2 is short") { type("Box 12, code TT", "100") ; await("On your W-2") }
        step("Finish the check") { tap("Done"); await("Overtime deduction") }
        step("Official sources") { tap("How this works and sources"); await("Not a government app") }
        step("The links", changesScreen = false) { await("Department of Labor overtime rules") }
    }
}

/** Settings, a second job and the running clock. */
@RunWith(AndroidJUnit4::class)
class SettingsJourney {
    @get:Rule val journey = rule()

    @Test fun phone() = run(Phone)
    @Test fun dark() = run(Dark)
    @Test fun smallPhone() = run(SmallPhone)
    @Test fun largeText() = run(LargeText)
    @Test fun tablet() = run(Tablet)

    private fun run(variant: JourneyVariant) = journey("Running shift and settings", variant, { Seed.worker(it, running = true) }) {
        step("The clock is running") { await("On the clock"); await("12 min unpaid break") }
        step("Discard asks first") { tap("Discard"); await("Discard this shift?") }
        step("Keep it") { tap("Keep it"); await("On the clock") }
        step("Clock out") { tap("Clock out"); await("Off the clock") }
        step("Settings") { messageGone(); tab("Settings"); await("Jobs") }
        step("Your data", changesScreen = false) { await("Delete all data") }
        step("Open a job") { tap("Cafe"); await("Edit job") }
        step("Its overtime rule", changesScreen = false) { await("No overtime pay") }
        step("Delete the job asks first") { tap("Delete this job"); await("Delete Cafe?") }
        step("Delete it") { tap("Delete"); await("Jobs"); gone("Cafe") }
        step("Delete everything asks first") { tap("Delete all data"); await("Delete all data?") }
        step("Delete everything") { tap("Delete"); await("Set up your job") }
    }
}
