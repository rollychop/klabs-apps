package app.klabs.core.testing

import androidx.compose.runtime.Composable
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class JourneyRuleTest {
    @get:Rule val journey = JourneyRule(SampleActivity::class)

    @After fun restoreApp() {
        SampleActivity.content = { HealthyApp() }
    }

    @Test fun phone() = addEntry(JourneyVariant.Phone)
    @Test fun dark() = addEntry(JourneyVariant.Dark)
    @Test fun smallPhone() = addEntry(JourneyVariant.SmallPhone)
    @Test fun largeText() = addEntry(JourneyVariant.LargeText)

    private fun addEntry(variant: JourneyVariant) {
        journey("Healthy app", variant) {
            step("Open the app") { see("No entries yet") }
            step("Open the form") { tap("Add entry") }
            step("Enter a name") { type("Name", "Asha") }
            step("Rotate", changesScreen = false) { recreate(); see("Asha") }
            step("Ask to save") { tap("Save"); see("Save this entry?") }
            step("Confirm") { tap("Confirm"); see("Saved Asha"); dontSee("Save this entry?") }
            step("Tap a row far down the list") { tap("Row 55"); see("Saved row 55") }
            step("Leave the form with Back") { tap("Add entry"); back(); see("Saved row 55") }
            step("Tap a button that does nothing") { tap("Dead button") }
        }
        val report = report("healthy-app", variant)
        assertTrue(report.getBoolean("passed"))
        // The dead button is the only fault in this app, so anything else is a false alarm.
        assertEquals(listOf("NO_VISIBLE_CHANGE"), report.issues())
        assertEquals(9, screenshots("healthy-app", variant))
    }

    @Test fun faultsAreReportedAndAMissingLabelFails() {
        val error = failingJourney("Faulty screen", { FaultyScreen() }) { step("Open") { see("Neighbour") } }
        assertTrue(error.message, error.message!!.contains("unlabelled"))
        assertEquals(
            setOf("MISSING_LABEL", "CROWDED_TARGET", "CUT_OFF_TEXT", "FAINT_TEXT"),
            report("faulty-screen").issues().toSet(),
        )
    }

    @Test fun blankScreenFails() {
        failingJourney("Blank screen", {}) { step("Open") {} }
        assertEquals(listOf("BLANK_SCREEN"), report("blank-screen").issues())
    }

    @Test fun failedStepIsStillPhotographed() {
        failingJourney("Failed step", { HealthyApp() }) { step("Look for missing text") { see("Not there") } }
        assertEquals(false, report("failed-step").getBoolean("passed"))
        assertEquals(1, screenshots("failed-step"))
    }

    @Test fun journeyWithoutStepsFails() {
        assertThrows(IllegalStateException::class.java) { journey("Empty") {} }
    }

    private fun failingJourney(name: String, content: @Composable () -> Unit, steps: JourneyScope.() -> Unit): Throwable {
        SampleActivity.content = content
        return assertThrows(AssertionError::class.java) { journey(name, steps = steps) }
    }

    private fun folder(journey: String, variant: JourneyVariant) = File("build/e2e/$journey/${variant.name.slug()}")

    private fun report(journey: String, variant: JourneyVariant = JourneyVariant.Phone) =
        JSONObject(File(folder(journey, variant), "journey.json").readText())

    private fun screenshots(journey: String, variant: JourneyVariant = JourneyVariant.Phone) =
        folder(journey, variant).listFiles { file -> file.extension == "png" }!!.size

    private fun JSONObject.issues(): List<String> {
        val steps = getJSONArray("steps")
        return (0 until steps.length()).flatMap { index ->
            val findings = steps.getJSONObject(index).getJSONArray("findings")
            (0 until findings.length()).map { findings.getJSONObject(it).getString("issue") }
        }
    }
}
