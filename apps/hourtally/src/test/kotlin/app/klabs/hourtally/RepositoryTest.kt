package app.klabs.hourtally

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.klabs.hourtally.data.Backup
import app.klabs.hourtally.data.BackupCodec
import app.klabs.hourtally.data.BadBackupException
import app.klabs.hourtally.data.HourDatabase
import app.klabs.hourtally.data.HourRepository
import app.klabs.hourtally.data.Job
import app.klabs.hourtally.data.PrefsStore
import app.klabs.hourtally.data.Shift
import app.klabs.hourtally.engine.PayEngine
import kotlinx.coroutines.flow.first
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

    private fun minutes(n: Int) { now += n * 60_000L }

    @Test fun `a few seconds across a minute mark are not saved as a shift`() = runBlocking {
        val id = repo.saveJob(job)
        now += 35_000
        repo.clockIn(id, withDifferential = false)
        now += 10_000
        assertNull(repo.clockOut())
        assertNull(repo.openNow())
    }

    @Test fun `a shift with breaks is saved with the job's rates`() = runBlocking {
        val id = repo.saveJob(job)
        repo.clockIn(id, withDifferential = true)
        minutes(120); repo.toggleBreak(); minutes(30); repo.toggleBreak(); minutes(330)
        val s = repo.clockOut()!!
        assertEquals(30, s.breakMinutes)
        assertEquals(450, PayEngine.workedMinutes(s.work()))
        assertEquals(20_000L to 1_500L, s.rateMilli to s.differentialMilli)
        assertNull(repo.openNow())
        assertEquals(s, repo.shifts.first().single())
    }

    @Test fun `clocking out during a break counts the break`() = runBlocking {
        repo.clockIn(repo.saveJob(job), false)
        minutes(60); repo.toggleBreak(); minutes(15)
        assertEquals(15, repo.clockOut()!!.breakMinutes)
    }

    @Test fun `a double tap neither restarts the clock nor saves twice`() = runBlocking {
        val id = repo.saveJob(job)
        assertTrue(repo.clockIn(id, false))
        val start = repo.openNow()!!.startMillis
        minutes(5)
        assertFalse(repo.clockIn(id, false))
        assertEquals(start, repo.openNow()!!.startMillis)
        repo.clockOut()
        assertNull(repo.clockOut())
        assertEquals(1, repo.shifts.first().size)
    }

    @Test fun `less than a minute saves nothing`() = runBlocking {
        repo.clockIn(repo.saveJob(job), false)
        assertNull(repo.clockOut())
        assertTrue(repo.shifts.first().isEmpty())
    }

    @Test fun `a raise leaves saved shifts alone`() = runBlocking {
        val id = repo.saveJob(job)
        repo.clockIn(id, false); minutes(60); repo.clockOut()
        repo.saveJob(repo.job(id)!!.copy(rateMilli = 25_000))
        assertEquals(20_000L, repo.shifts.first().single().rateMilli)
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
        BackupCodec.decode(BackupCodec.encode(good))
        for (bad in listOf(
            "", "{}", "[1]", "not json",
            BackupCodec.encode(good.copy(app = "other")),
            BackupCodec.encode(good.copy(version = 99)),
            BackupCodec.encode(good.copy(shifts = listOf(shift.copy(jobId = 5)))),
            BackupCodec.encode(good.copy(shifts = listOf(shift.copy(zone = "Mars/Base")))),
            BackupCodec.encode(good.copy(shifts = listOf(shift.copy(endMillis = 0)))),
            BackupCodec.encode(good.copy(jobs = listOf(job.copy(id = 9, weekStart = 0)))),
        )) assertThrows(bad.take(40), BadBackupException::class.java) { BackupCodec.decode(bad) }
    }
}
