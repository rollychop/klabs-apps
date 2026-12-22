package app.klabs.hourtally.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.time.ZoneId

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

    suspend fun updatePrefs(change: (AppPrefs) -> AppPrefs) = prefsStore.update(change)

    suspend fun openNow(): OpenShift? = dao.openShiftNow()
    suspend fun prefsNow(): AppPrefs = prefs.first()

    suspend fun job(id: Long) = dao.job(id)
    suspend fun shift(id: Long) = dao.shift(id)

    suspend fun saveJob(job: Job): Long {
        val id = if (job.id == 0L) dao.insertJob(job) else job.id.also { dao.updateJob(job) }
        prefsStore.update { if (it.currentJobId == 0L) it.copy(currentJobId = id) else it }
        return id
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

    suspend fun setOpenStart(startMillis: Long) {
        dao.openShiftNow()?.let { dao.setOpenShift(it.copy(startMillis = floorMinute(startMillis))) }
    }

    suspend fun setOpenDifferential(on: Boolean) {
        dao.openShiftNow()?.let { dao.setOpenShift(it.copy(withDifferential = on)) }
    }

    /** Returns the saved shift, or null when nothing was running or less than a minute was worked. */
    suspend fun clockOut(): Shift? {
        val open = dao.openShiftNow() ?: return null
        val job = dao.job(open.jobId) ?: return null
        val t = now()
        if (t - open.startMillis < MINUTE) {
            dao.clearOpenShift()
            return null
        }
        // Saved to the minute, like a punch clock prints it.
        val start = floorMinute(open.startMillis)
        val end = floorMinute(t)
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
        val id = dao.finish(shift) ?: return null
        return shift.copy(id = id)
    }

    suspend fun discardOpenShift() {
        dao.clearOpenShift()
    }

    suspend fun saveShift(shift: Shift): Long =
        if (shift.id == 0L) dao.insertShift(shift) else shift.id.also { dao.updateShift(shift) }

    suspend fun deleteShift(id: Long) = dao.deleteShift(id)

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
    }

    suspend fun deleteEverything() {
        dao.replaceAll(emptyList(), emptyList(), null)
        prefsStore.update { AppPrefs() }
    }

    companion object {
        const val MINUTE = 60_000L
        fun floorMinute(millis: Long): Long = millis - Math.floorMod(millis, MINUTE)
    }
}
