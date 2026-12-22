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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private fun rule() = JourneyRule(MainActivity::class, failOn = Issue.entries.toSet())

private fun JourneyScope.tab(name: String) {
    compose.waitForIdle()
    compose.onNode(hasText(name) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)).performClick()
}

/** A new user sets up a job, then clocks in and out. */
@RunWith(AndroidJUnit4::class)
class FirstDayJourney {
    @get:Rule val journey = rule()

    @Test fun phone() = run(Phone)
    @Test fun dark() = run(Dark)
    @Test fun smallPhone() = run(SmallPhone)
    @Test fun largeText() = run(LargeText)

    private fun run(variant: JourneyVariant) = journey("First day", variant, Seed::nothing) {
        step("Open the app") { see("Set up your job"); see("Skip setup") }
        step("Name the job") { type("Job name", "Warehouse") }
        step("Mistype the rate") { type("Hourly rate", "2o"); see("Enter an amount like 21.50") }
        step("Fix the rate") { type("Hourly rate", "22.50"); dontSee("Enter an amount like 21.50") }
        step("Workweek and overtime") { tap("Next"); see("Step 2 of 3") }
        step("Rotate keeps the step", changesScreen = false) { recreate(); see("Step 2 of 3") }
        step("Choose daily overtime") { tap("After 8 hours a day and 40 a week") }
        step("Go back to the job") { back(); see("Step 1 of 3") }
        step("Coverage") { tap("Next"); tap("Next"); see("Step 3 of 3"); tap("Yes") }
        step("Start tracking") { tap("Start tracking"); see("Clock in"); see("Off the clock") }
        step("Clock in") { tap("Clock in"); see("On the clock") }
        step("Start a break") { tap("Start break"); see("On break") }
        step("End the break") { tap("End break"); see("On the clock") }
        step("Clock out at once") { tap("Clock out"); see("Off the clock"); see("Less than a minute, so nothing was saved") }
        step("Empty history") { tab("History"); see("No hours yet") }
        step("Empty deduction") { tab("Deduction"); see("Estimated 2026 deduction") }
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

    private fun run(variant: JourneyVariant) = journey("Payday", variant, { Seed.worker(it) }) {
        step("This week") { see("Off the clock"); see("Estimated gross pay") }
        step("History") { tab("History"); see("Current") }
        step("The ad after three periods") { see("Test native ad") }
        step("Open the last period") {
            compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Paid", substring = true))
            compose.onAllNodes(hasText("Paid", substring = true)).onFirst().performClick()
            see("Pay for all hours")
        }
        step("Its shifts") { see("Export this pay period") }
        step("Open a shift") {
            compose.onAllNodes(hasText("Truck late", substring = true)).onFirst().performScrollTo().performClick()
            see("Edit shift")
        }
        step("Longer break") { tap("60 min") }
        step("Back asks first") { back(); see("Leave without saving?") }
        step("Keep editing") { tap("Keep editing"); see("Edit shift") }
        step("Save the shift") { tap("Save shift"); see("Shift saved: 10:00 hours") }
        step("Export this period") { tap("Export this pay period"); see("Save file") }
        step("Choose CSV") { tap("CSV spreadsheet") }
        step("Back to the period") { back(); see("Pay for all hours") }
        step("Back to history") { back(); see("Current") }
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

    private fun run(variant: JourneyVariant) = journey("Tax time", variant, { Seed.worker(it) }) {
        step("Deduction") { tab("Deduction"); see("Overtime deduction") }
        step("Your tax return") { see("22%") }
        step("Change the bracket") { tap("22%"); see("Income tax saved at 22%") }
        step("Married, separately") { tap("Married, filing separately"); see("Married couples have to file a joint return to take this deduction.") }
        step("Married, together") { tap("Married, filing together"); see("Your spouse's qualified overtime (optional)") }
        step("Open the W-2 check") { tap("Compare it with your log"); see("In your log") }
        step("W-2 is short") { type("Box 12, code TT", "100") ; see("On your W-2") }
        step("Finish the check") { tap("Done"); see("Overtime deduction") }
        step("Official sources") { tap("How this works and official sources"); see("Not a government app") }
        step("The links") { see("Department of Labor overtime rules") }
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

    private fun run(variant: JourneyVariant) = journey("Running shift and settings", variant, { Seed.worker(it, running = true) }) {
        step("The clock is running") { see("On the clock"); see("12 min unpaid break") }
        step("Discard asks first") { tap("Discard"); see("Discard this shift?") }
        step("Keep it") { tap("Keep it"); see("On the clock") }
        step("Clock out") { tap("Clock out"); see("Off the clock") }
        step("Settings") { tab("Settings"); see("Jobs") }
        step("Your data") { see("Delete all data") }
        step("Open a job") { tap("Cafe"); see("Edit job") }
        step("Its overtime rule") { see("No overtime pay") }
        step("Delete the job asks first") { tap("Delete this job"); see("Delete Cafe?") }
        step("Delete it") { tap("Delete"); see("Jobs"); dontSee("Cafe") }
        step("Delete everything asks first") { tap("Delete all data"); see("Delete all data?") }
        step("Delete everything") { tap("Delete"); see("Set up your job") }
    }
}
