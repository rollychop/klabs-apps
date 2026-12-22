package app.klabs.hourtally

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import app.klabs.core.testing.JourneyRule
import app.klabs.core.testing.JourneyScope
import app.klabs.core.testing.JourneyVariant
import app.klabs.hourtally.data.OpenShift
import app.klabs.hourtally.data.Shift
import app.klabs.hourtally.data.Backup
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.ZoneId
import java.time.ZonedDateTime

/** Adding, correcting, exporting, backing up and restoring records. JVM only: the test plays Android's file picker. */
@RunWith(AndroidJUnit4::class)
class RecordsJourney {
    @get:Rule val journey = JourneyRule(MainActivity::class)
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private val repo get() = (context.applicationContext as App).repository
    private val zone = ZoneId.systemDefault().id
    private fun shifts() = runBlocking { repo.shifts.first() }

    /** Answers the file picker the app just opened with [uri]. */
    private fun JourneyScope.pick(uri: Uri) {
        eventually {
            compose.runOnIdle {
                val activity = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED).single()
                val request = checkNotNull(shadowOf(activity).nextStartedActivityForResult) { "no file picker opened" }
                shadowOf(activity).receiveResult(request.intent, Activity.RESULT_OK, Intent().setData(uri))
            }
        }
    }

    private fun JourneyScope.pickNew(name: String): ByteArrayOutputStream {
        val uri = Uri.parse("content://files/$name")
        val out = ByteArrayOutputStream()
        shadowOf(context.contentResolver).registerOutputStream(uri, out)
        pick(uri)
        return out
    }

    private fun JourneyScope.twice(label: String) {
        val node = compose.onNode(hasText(label))
        node.performSemanticsAction(SemanticsActions.OnClick)
        runCatching { node.performSemanticsAction(SemanticsActions.OnClick) }
    }

    @Test fun records() = journey("Records", JourneyVariant.SmallPhone, { Seed.with(it) }) {
        step("Add a past shift") { await("Add a past shift"); tap("Add a past shift"); await("Paid hours") }
        step("Half an hour's break") { tap("30 min"); await("7:30") }
        step("Save it twice") { twice("Save shift"); await("Shift saved: 7:30 hours") }
        assertEquals(1, shifts().size)
        step("Clock in") { messageGone(); tap("Clock in"); await("On the clock") }
        // One minute either way still has to be in the past, whatever the time is now.
        runBlocking { val o = repo.openNow()!!; repo.setOpenStart(o.startMillis - 3 * 60_000) }
        val before = runBlocking { repo.openNow()!!.startMillis }
        step("Change the start") { tap("Change start"); await("Cancel") }
        step("One minute earlier") {
            val minute = ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(before), ZoneId.of(zone)).minute
            compose.onAllNodes(hasSetTextAction()).onLast().performTextReplacement("%02d".format(if (minute == 0) 1 else minute - 1))
            tap("Done")
            gone("Cancel")
        }
        eventually { assertTrue(runBlocking { repo.openNow()!!.startMillis } != before) }
        step("Clock out") { tap("Clock out"); await("Off the clock") }
        step("Export") { messageGone(); tab("History"); await("Export hours"); tap("Export hours"); await("2 shifts in these dates") }
        step("Name on the sheet") { type("Your name on the time sheet (optional)", "Sam Rivera") }
        // The JVM has no PDF writer. TimesheetPdfTest and the device test cover the PDF.
        step("Choose CSV") { tap("CSV spreadsheet"); await("2 shifts in these dates") }
        lateinit var csv: ByteArrayOutputStream
        step("Save the CSV") { tap("Save file"); csv = pickNew("sheet.csv"); await("File saved") }
        assertEquals(3, csv.toString("UTF-8").trim().lines().size)
        assertTrue(csv.toString("UTF-8").startsWith("\uFEFFJob,Date"))
        step("Back up") { messageGone(); tab("Settings"); await("Your data"); tap("Back up to a file"); await("Back up to a file") }
        val file = pickNew("backup.json")
        step("Backup saved", changesScreen = false) { await("Backup saved") }
        val saved = shifts()
        step("Delete everything") { messageGone(); tap("Delete all data"); await("Delete all data?"); tap("Delete"); await("Set up your job") }
        step("Skip setup twice") { twice("Skip setup"); await("Clock in") }
        assertEquals(1, runBlocking { repo.jobs.first().size })
        step("Restore asks first") { tab("Settings"); await("Your data"); tap("Restore from a file"); await("Restore a backup?") }
        step("Restored") {
            tap("Choose file")
            val uri = Uri.parse("content://files/back.json")
            shadowOf(context.contentResolver).registerInputStream(uri, ByteArrayInputStream(file.toByteArray()))
            pick(uri)
            await("Restored 2 shifts")
        }
        assertEquals(saved, shifts())
    }

    /** A trigger that refuses new rows stands in for a phone without free storage. */
    private fun fullPhone(table: String, full: Boolean) = context.openOrCreateDatabase("hourtally.db", Context.MODE_PRIVATE, null).use {
        it.execSQL(if (full) "CREATE TRIGGER full_phone BEFORE INSERT ON $table BEGIN SELECT RAISE(FAIL, 'full'); END" else "DROP TRIGGER full_phone")
    }

    @Test fun aFullPhoneLosesNothing() = journey("Full phone", beforeLaunch = { Seed.with(it) }) {
        step("Fill in a shift") { await("Add a past shift"); tap("Add a past shift"); await("Paid hours") }
        fullPhone("shifts", true)
        step("It can't be saved") { tap("Save shift"); await("That couldn't be saved. This phone may be out of storage."); await("Add shift") }
        fullPhone("shifts", false)
        assertEquals(0, shifts().size)
        step("Try again") { messageGone(); tap("Save shift"); await("Shift saved: 8:00 hours") }
        assertEquals(1, shifts().size)
    }

    @Test fun aFullPhoneAtSetup() = journey("Full phone at setup", beforeLaunch = { Seed.nothing(it) }) {
        step("Set up") { await("Skip setup") }
        fullPhone("jobs", true)
        step("It can't be saved") { tap("Skip setup"); await("That couldn't be saved. This phone may be out of storage.") }
        fullPhone("jobs", false)
        step("Try again") { messageGone(); tap("Skip setup"); await("Clock in") }
    }

    @Test fun rateAddedLater() {
        val now = System.currentTimeMillis()
        val old = Shift(1, 1, now - 30_000_000, now - 1_200_000, zone, rateMilli = 0)
        journey("Rate added later", beforeLaunch = { Seed.with(it, listOf(old), jobs = listOf(Seed.warehouse.copy(rateMilli = 0))) }) {
            step("No rate yet") { await("Add your hourly rate to see pay") }
            step("Type the rate") { tap("Add your hourly rate to see pay"); await("Edit job"); type("Hourly rate", "20") }
            step("Earlier shifts") { tap("Save job"); await("Use this rate for earlier shifts?") }
            step("Use it") { tap("Use it"); await("Off the clock"); await("Estimated gross pay") }
            assertEquals(20_000L, shifts().single().rateMilli)
        }
    }

    @Test fun oneJobSavedOnce() = journey("New job", beforeLaunch = { Seed.with(it) }) {
        step("New job") { await("Off the clock"); tab("Settings"); await("Jobs"); tap("Add a job"); await("New job"); type("Job name", "Bar") }
        step("Save twice") { twice("Save job"); await("Your data") }
        assertEquals(1, runBlocking { repo.jobs.first().count { it.name == "Bar" } })
    }

    @Test fun incomeFollowsARestore() = journey("Income after a restore", beforeLaunch = { Seed.with(it) }) {
        step("Type an income") { await("Off the clock"); tab("Deduction"); await("Overtime deduction"); type("Yearly income (optional)", "200000") }
        eventually { assertEquals(20_000_000L, runBlocking { repo.prefsNow().deduction.incomeCents }) }
        step("Restore on another tab") {
            tab("Settings"); await("Your data")
            runBlocking { repo.restore(Backup(jobs = listOf(Seed.warehouse), shifts = emptyList())) }
        }
        step("The box is empty") {
            tab("Deduction"); await("Overtime deduction")
            eventually {
                val typed = compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().mapNotNull { it.config.getOrNull(SemanticsProperties.EditableText)?.text }
                assertTrue(typed.toString(), typed.none { "200" in it })
            }
        }
        assertEquals(0, compose.onAllNodes(hasText("Test native ad")).fetchSemanticsNodes().size)
    }

    @Test fun otherJobWhileClockedIn() = journey(
        "Other job while clocked in",
        beforeLaunch = { Seed.with(it, open = OpenShift(jobId = 1, startMillis = System.currentTimeMillis() - 3_600_000, zone = zone), jobs = listOf(Seed.warehouse, Seed.cafe)) },
    ) {
        step("History") { await("On the clock"); tab("History"); await("History: Warehouse") }
        step("Pick the other job") { tap("Change job"); tap("Cafe"); await("History: Cafe") }
        step("Still on the clock") { tab("Clock"); await("On the clock"); await("Warehouse") }
    }

    /** 1:30 AM happens twice when clocks go back. Editing only the note keeps the second one. */
    @Test fun noteDoesNotMoveARepeatedHour() {
        val ny = ZoneId.of("America/New_York")
        val start = ZonedDateTime.of(2026, 11, 1, 1, 30, 0, 0, ny).withLaterOffsetAtOverlap().toInstant().toEpochMilli()
        val shift = Shift(1, 1, start, start + 6 * 3_600_000, ny.id, rateMilli = 20_000)
        journey("Repeated hour", beforeLaunch = { Seed.with(it, listOf(shift)) }) {
            step("The period") { await("Off the clock"); tab("History"); await("6:00"); compose.onAllNodes(hasText("6:00")).onFirst().performClick(); await("Shifts") }
            step("Edit the note") { compose.onAllNodes(hasText("Sun, Nov 1", substring = true)).onLast().performScrollTo().performClick(); await("Edit shift"); type("Note", "x") }
            step("Save") { tap("Save shift"); await("Shift saved: 6:00 hours") }
            assertEquals(shift.copy(note = "x"), shifts().single())
        }
    }
}
