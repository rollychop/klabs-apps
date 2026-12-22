package app.klabs.hourtally

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.klabs.hourtally.data.AppPrefs
import app.klabs.hourtally.data.Backup
import app.klabs.hourtally.data.BackupCodec
import app.klabs.hourtally.data.BadBackupException
import app.klabs.hourtally.data.ClockOut
import app.klabs.hourtally.data.HourDatabase
import app.klabs.hourtally.data.HourRepository
import app.klabs.hourtally.data.Job
import app.klabs.hourtally.data.OpenShift
import app.klabs.hourtally.data.PrefsStore
import app.klabs.hourtally.data.Shift
import app.klabs.hourtally.data.StartChange
import app.klabs.hourtally.engine.PayEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RepositoryTest {
    @get:Rule val folder = TemporaryFolder()
    private lateinit var db: HourDatabase
    private lateinit var repo: HourRepository
    private var now = 1_780_000_020_000L
    private val job = Job(name = "Dock", rateMilli = 20_000, differentialMilli = 1_500, periodAnchorDay = 20_000)

    @Before fun open() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), HourDatabase::class.java).allowMainThreadQueries().build()
        val store = PreferenceDataStoreFactory.create { folder.newFile("t.preferences_pb").also { it.delete() } }
        repo = HourRepository(db.dao(), PrefsStore(store), { now }, { ZoneId.of("America/New_York") })
    }

    @After fun close() = db.close()

    private suspend fun stop(): Shift = (repo.clockOut() as ClockOut.Saved).shift
    private fun minutes(n: Int) { now += n * 60_000L }

    @Test fun `a few seconds across a minute mark are not saved as a shift`() = runBlocking {
        val id = repo.saveJob(job)
        now += 35_000
        repo.clockIn(id, withDifferential = false)
        now += 10_000
        assertEquals(ClockOut.TooShort, repo.clockOut())
        assertNull(repo.openNow())
    }

    @Test fun `a shift with breaks is saved with the job's rates`() = runBlocking {
        val id = repo.saveJob(job)
        repo.clockIn(id, withDifferential = true)
        minutes(120); repo.toggleBreak(); minutes(30); repo.toggleBreak(); minutes(330)
        val s = stop()
        assertEquals(30, s.breakMinutes)
        assertEquals(450, PayEngine.workedMinutes(s.work()))
        assertEquals(20_000L to 1_500L, s.rateMilli to s.differentialMilli)
        assertNull(repo.openNow())
        assertEquals(s, repo.shifts.first().single())
    }

    @Test fun `clocking out during a break counts the break`() = runBlocking {
        repo.clockIn(repo.saveJob(job), false)
        minutes(60); repo.toggleBreak(); minutes(15)
        assertEquals(15, stop().breakMinutes)
    }

    @Test fun `a double tap neither restarts the clock nor saves twice`() = runBlocking {
        val id = repo.saveJob(job)
        assertTrue(repo.clockIn(id, false))
        val start = repo.openNow()!!.startMillis
        minutes(5)
        assertFalse(repo.clockIn(id, false))
        assertEquals(start, repo.openNow()!!.startMillis)
        stop()
        assertEquals(ClockOut.NotRunning, repo.clockOut())
        assertEquals(1, repo.shifts.first().size)
    }

    @Test fun `less than a minute saves nothing`() = runBlocking {
        repo.clockIn(repo.saveJob(job), false)
        assertEquals(ClockOut.TooShort, repo.clockOut())
        assertTrue(repo.shifts.first().isEmpty())
    }

    @Test fun `a raise leaves saved shifts alone`() = runBlocking {
        val id = repo.saveJob(job)
        repo.clockIn(id, false); minutes(60); repo.clockOut()
        repo.saveJob(repo.job(id)!!.copy(rateMilli = 25_000))
        assertEquals(20_000L, repo.shifts.first().single().rateMilli)
    }

    @Test fun `a first rate can be given to earlier shifts that have none`() = runBlocking {
        val id = repo.saveJob(job.copy(rateMilli = 0))
        repo.clockIn(id, false); minutes(60); stop()
        repo.saveJob(repo.job(id)!!.copy(rateMilli = 20_000))
        assertEquals(0L, repo.shifts.first().single().rateMilli)
        repo.saveJob(repo.job(id)!!, fillRates = true)
        repo.clockIn(id, false); minutes(60); stop()
        repo.saveJob(repo.job(id)!!.copy(rateMilli = 30_000), fillRates = true)
        assertEquals(listOf(20_000L, 20_000L), repo.shifts.first().map { it.rateMilli })
    }

    @Test fun `the start can't move into another shift, the future or inside the break`() = runBlocking {
        val id = repo.saveJob(job)
        val first = now
        repo.clockIn(id, false); minutes(420); stop(); minutes(30)
        repo.clockIn(id, false); minutes(60); repo.toggleBreak(); minutes(30); repo.toggleBreak(); minutes(30)
        val start = repo.openNow()!!.startMillis
        assertEquals(StartChange.OVERLAPS, repo.setOpenStart(first + 60 * 60_000L))
        assertEquals(StartChange.IN_FUTURE, repo.setOpenStart(now + 60_000L))
        assertEquals(StartChange.BREAK_TOO_LONG, repo.setOpenStart(now - 20 * 60_000L))
        assertEquals(start, repo.openNow()!!.startMillis)
        assertEquals(StartChange.DONE, repo.setOpenStart(start - 10 * 60_000L))
        assertEquals(100, PayEngine.workedMinutes(stop().work()))
    }

    @Test fun `the clock keeps running when the phone's clock is behind or the shift would overlap`() = runBlocking {
        val id = repo.saveJob(job)
        repo.clockIn(id, false)
        minutes(-10)
        assertEquals(ClockOut.ClockBehind, repo.clockOut())
        assertTrue(repo.openNow() != null)
        repo.saveShift(Shift(jobId = id, startMillis = now, endMillis = now + 30 * 60_000L, zone = "UTC", rateMilli = 0))
        minutes(60)
        assertEquals(ClockOut.Overlaps, repo.clockOut())
        assertTrue(repo.openNow() != null)
        assertEquals(1, repo.shifts.first().size)
    }

    @Test fun `a job is saved once even when the settings can't be`() = runBlocking {
        val broken = object : DataStore<Preferences> {
            override val data = flowOf(emptyPreferences())
            override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences = throw IOException("full")
        }
        val full = HourRepository(db.dao(), PrefsStore(broken))
        full.finishSetup(job)
        full.saveJob(job.copy(name = "Second"), select = true)
        assertEquals(listOf("Dock", "Second"), full.jobs.first().map { it.name })
    }

    @Test fun `finishing setup twice makes one job`() = runBlocking {
        repo.finishSetup(job); repo.finishSetup(job)
        assertEquals(1, repo.jobs.first().size)
    }

    @Test fun `undo doesn't put a shift on top of a newer one`() = runBlocking {
        val id = repo.saveJob(job)
        repo.clockIn(id, false); minutes(60); val s = stop()
        repo.deleteShift(s.id)
        assertTrue(repo.undoDelete(s))
        assertFalse(repo.undoDelete(s))
    }

    @Test fun `deleting a job removes its shifts, its clock and picks another job`() = runBlocking {
        val a = repo.saveJob(job)
        val b = repo.saveJob(job.copy(name = "Cafe"))
        repo.clockIn(a, false); minutes(60); repo.clockOut(); repo.clockIn(a, false)
        repo.deleteJob(repo.job(a)!!)
        assertTrue(repo.shifts.first().isEmpty())
        assertNull(repo.openNow())
        assertEquals(b, repo.prefsNow().currentJobId)
    }

    @Test fun `a backup restores everything`() = runBlocking {
        val id = repo.saveJob(job)
        repo.clockIn(id, false); minutes(90); repo.clockOut(); repo.clockIn(id, true)
        repo.updatePrefs { it.copy(onboarded = true, reminderHours = 9, deduction = it.deduction.copy(w2Cents = mapOf(2026 to 123_45L), incomeCents = 5_000_000)) }
        val text = BackupCodec.encode(repo.backup())
        val before = repo.backup()
        repo.deleteEverything()
        assertTrue(repo.jobs.first().isEmpty())
        assertFalse(repo.prefsNow().onboarded)
        repo.restore(BackupCodec.decode(text))
        assertEquals(before, repo.backup())
    }

    @Test fun `bad backups are refused`() {
        val shift = Shift(id = 1, jobId = 9, startMillis = 0, endMillis = 60_000, zone = "America/New_York", rateMilli = 0)
        val good = Backup(jobs = listOf(job.copy(id = 9)), shifts = listOf(shift))
        val open = OpenShift(jobId = 9, startMillis = 120_000, zone = "America/New_York")
        BackupCodec.decode(BackupCodec.encode(good))
        BackupCodec.decode("\uFEFF" + BackupCodec.encode(good.copy(open = open)))
        for (bad in listOf(
            "", "{}", "[1]", "not json",
            BackupCodec.encode(good.copy(app = "other")),
            BackupCodec.encode(good.copy(version = 99)),
            BackupCodec.encode(good.copy(shifts = listOf(shift.copy(jobId = 5)))),
            BackupCodec.encode(good.copy(shifts = listOf(shift.copy(zone = "Mars/Base")))),
            BackupCodec.encode(good.copy(shifts = listOf(shift.copy(endMillis = 0)))),
            BackupCodec.encode(good.copy(jobs = listOf(job.copy(id = 9, weekStart = 0)))),
            "{\"jobs\":[],\"shifts\":[]}",
            BackupCodec.encode(good).replace("\"app\": \"hourtally\",", ""),
            BackupCodec.encode(good.copy(jobs = emptyList(), shifts = emptyList())),
            BackupCodec.encode(good.copy(jobs = listOf(job.copy(id = 9, periodAnchorDay = Long.MAX_VALUE)))),
            BackupCodec.encode(good.copy(jobs = listOf(job.copy(id = 9, paydayLagDays = -5000)))),
            BackupCodec.encode(good.copy(jobs = listOf(job.copy(id = 9, weeklyMultiplier = -100)))),
            BackupCodec.encode(good.copy(shifts = listOf(shift.copy(endMillis = Long.MAX_VALUE)))),
            BackupCodec.encode(good.copy(shifts = listOf(shift.copy(endMillis = 7_000_000_000_000)))),
            BackupCodec.encode(good.copy(shifts = listOf(shift.copy(differentialMilli = -50_000)))),
            BackupCodec.encode(good.copy(shifts = listOf(shift.copy(breakMinutes = 1)))),
            BackupCodec.encode(good.copy(shifts = listOf(shift, shift.copy(id = 2)))),
            BackupCodec.encode(good.copy(open = open.copy(id = 7))),
            BackupCodec.encode(good.copy(open = open.copy(breakMillis = -9_000_000))),
            BackupCodec.encode(good.copy(open = open.copy(startMillis = Long.MAX_VALUE))),
            BackupCodec.encode(good.copy(prefs = AppPrefs(reminderHours = -3))),
        )) assertThrows(bad.take(40), BadBackupException::class.java) { BackupCodec.decode(bad) }
    }
}
