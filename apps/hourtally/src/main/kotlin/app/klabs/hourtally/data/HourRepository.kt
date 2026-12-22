package app.klabs.hourtally.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.time.ZoneId

/** What happened to the running clock. It only stops for [Saved] and [TooShort]. */
sealed interface ClockOut {
    data class Saved(val shift: Shift) : ClockOut
    data object TooShort : ClockOut
    /** The phone's clock is earlier than the start time. */
    data object ClockBehind : ClockOut
    data object Overlaps : ClockOut
    data object NotRunning : ClockOut
}

enum class StartChange { DONE, IN_FUTURE, OVERLAPS, BREAK_TOO_LONG }

class HourRepository(
    private val dao: HourDao,
    private val prefsStore: PrefsStore,
    private val now: () -> Long = System::currentTimeMillis,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) {
    val jobs: Flow<List<Job>> = dao.jobs()
    val shifts: Flow<List<Shift>> = dao.shifts()
    val openShift: Flow<OpenShift?> = dao.openShift()
    val prefs: Flow<AppPrefs> = prefsStore.prefs

    /** Goes up when a restore or delete replaces all records, so half-typed fields start again. */
    val replaced = MutableStateFlow(0)
    private val setup = Mutex()

    suspend fun updatePrefs(change: (AppPrefs) -> AppPrefs) = prefsStore.update(change)

    suspend fun openNow(): OpenShift? = dao.openShiftNow()
    suspend fun prefsNow(): AppPrefs = prefs.first()

    suspend fun job(id: Long) = dao.job(id)
    suspend fun shift(id: Long) = dao.shift(id)

    /** The first job. A second tap on the button changes nothing. */
    suspend fun finishSetup(job: Job) = setup.withLock {
        if (dao.allJobs().isNotEmpty()) return@withLock
        val id = saveJob(job)
        afterSaving { it.copy(onboarded = true, currentJobId = id) }
    }

    /** [select] shows the job on the home screen. [fillRates] also gives its rate to its shifts that have none. */
    suspend fun saveJob(job: Job, select: Boolean = false, fillRates: Boolean = false): Long {
        val id = if (job.id == 0L) dao.insertJob(job) else job.id.also { dao.updateJob(job) }
        if (fillRates) dao.fillMissingRates(id, job.rateMilli)
        afterSaving { if (select || it.currentJobId == 0L) it.copy(currentJobId = id) else it }
        return id
    }

    /** The job is already saved here. Failing now would make the person save it again and get two. */
    private suspend fun afterSaving(change: (AppPrefs) -> AppPrefs) {
        try {
            prefsStore.update(change)
        } catch (_: IOException) {
            // The app falls back to a job that exists.
        }
    }

    suspend fun deleteJob(job: Job) {
        dao.deleteJob(job)
        val next = dao.allJobs().firstOrNull { !it.archived }?.id ?: 0
        prefsStore.update { if (it.currentJobId == job.id) it.copy(currentJobId = next) else it }
    }

    suspend fun clockIn(jobId: Long, withDifferential: Boolean): Boolean = dao.startOpenShift(
        OpenShift(jobId = jobId, startMillis = now(), zone = zone().id, withDifferential = withDifferential),
    ) != -1L

    suspend fun toggleBreak() {
        val open = dao.openShiftNow() ?: return
        val t = now()
        dao.setOpenShift(
            if (open.breakStartMillis == null) open.copy(breakStartMillis = t)
            else open.copy(breakMillis = open.breakMillisAt(t), breakStartMillis = null),
        )
    }

    suspend fun setOpenStart(startMillis: Long): StartChange {
        val open = dao.openShiftNow() ?: return StartChange.DONE
        val start = floorMinute(startMillis)
        val t = now()
        val breakMillis = open.breakMillisAt(t)
        return when {
            start > t -> StartChange.IN_FUTURE
            dao.countOverlapping(open.jobId, start, t) > 0 -> StartChange.OVERLAPS
            breakMillis > 0 && breakMillis >= t - start -> StartChange.BREAK_TOO_LONG
            else -> StartChange.DONE.also { dao.setOpenShift(open.copy(startMillis = start)) }
        }
    }

    suspend fun setOpenDifferential(on: Boolean) {
        dao.openShiftNow()?.let { dao.setOpenShift(it.copy(withDifferential = on)) }
    }

    suspend fun clockOut(): ClockOut {
        val open = dao.openShiftNow() ?: return ClockOut.NotRunning
        val job = dao.job(open.jobId) ?: return ClockOut.NotRunning
        val t = now()
        if (t < open.startMillis) return ClockOut.ClockBehind
        if (t - open.startMillis < MINUTE) {
            dao.clearOpenShift()
            return ClockOut.TooShort
        }
        // Saved to the minute, like a punch clock prints it.
        val start = floorMinute(open.startMillis)
        val end = floorMinute(t)
        if (dao.countOverlapping(job.id, start, end) > 0) return ClockOut.Overlaps
        val elapsed = ((end - start) / MINUTE).toInt()
        val shift = Shift(
            jobId = job.id,
            startMillis = start,
            endMillis = end,
            zone = open.zone,
            breakMinutes = Math.round(open.breakMillisAt(t) / MINUTE.toDouble()).toInt().coerceIn(0, elapsed - 1),
            rateMilli = job.rateMilli,
            differentialMilli = if (open.withDifferential) job.differentialMilli else 0,
        )
        val id = dao.finish(shift) ?: return ClockOut.NotRunning
        return ClockOut.Saved(shift.copy(id = id))
    }

    suspend fun discardOpenShift() {
        dao.clearOpenShift()
    }

    suspend fun saveShift(shift: Shift): Long =
        if (shift.id == 0L) dao.insertShift(shift) else shift.id.also { dao.updateShift(shift) }

    suspend fun deleteShift(id: Long) = dao.deleteShift(id)

    /** Puts a deleted shift back, unless another one has taken its place. */
    suspend fun undoDelete(shift: Shift): Boolean {
        if (dao.countOverlapping(shift.jobId, shift.startMillis, shift.endMillis) > 0) return false
        dao.insertShift(shift.copy(id = 0))
        return true
    }

    suspend fun backup(): Backup =
        Backup(jobs = dao.allJobs(), shifts = dao.allShifts(), open = dao.openShiftNow(), prefs = prefs.first())

    suspend fun restore(backup: Backup) {
        dao.replaceAll(backup.jobs, backup.shifts, backup.open)
        val ids = backup.jobs.map { it.id }
        prefsStore.update {
            backup.prefs.copy(
                onboarded = true,
                currentJobId = backup.prefs.currentJobId.takeIf { it in ids } ?: ids.firstOrNull() ?: 0,
            )
        }
        replaced.value++
    }

    suspend fun deleteEverything() {
        dao.replaceAll(emptyList(), emptyList(), null)
        prefsStore.update { AppPrefs() }
        replaced.value++
    }

    companion object {
        const val MINUTE = 60_000L
        fun floorMinute(millis: Long): Long = millis - Math.floorMod(millis, MINUTE)
    }
}
