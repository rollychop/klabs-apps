package app.klabs.hourtally.ui

import android.app.Application
import android.database.sqlite.SQLiteException
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.klabs.hourtally.App
import app.klabs.hourtally.R
import app.klabs.hourtally.data.AppPrefs
import app.klabs.hourtally.data.BackupCodec
import app.klabs.hourtally.data.BadBackupException
import app.klabs.hourtally.data.ClockOut
import app.klabs.hourtally.data.DeductionPrefs
import app.klabs.hourtally.data.Job
import app.klabs.hourtally.data.OpenShift
import app.klabs.hourtally.data.Shift
import app.klabs.hourtally.data.StartChange
import app.klabs.hourtally.data.milli
import app.klabs.hourtally.engine.PayEngine
import app.klabs.hourtally.engine.WorkShift
import app.klabs.hourtally.export.Timesheet
import app.klabs.hourtally.export.TimesheetPdf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.ZoneId

data class HourState(
    val jobs: List<Job>,
    val shifts: List<Shift>,
    val open: OpenShift?,
    val prefs: AppPrefs,
    /** Changes when a restore or delete replaced everything. */
    val replaced: Int = 0,
) {
    /** The job on the home screen. A running clock always wins, so it can't be hidden. */
    val job: Job? = jobs.firstOrNull { it.id == open?.jobId }
        ?: jobs.firstOrNull { it.id == prefs.currentJobId } ?: jobs.firstOrNull()

    fun shiftsOf(jobId: Long): List<Shift> = shifts.filter { it.jobId == jobId }
    fun workOf(jobId: Long): List<WorkShift> = shiftsOf(jobId).map { it.work() }

    /** The running shift as if it ended at [now], so the week already counts it. */
    fun running(now: Long): WorkShift? {
        val o = open ?: return null
        val j = jobs.firstOrNull { it.id == o.jobId } ?: return null
        if (now <= o.startMillis) return null
        return WorkShift(
            Instant.ofEpochMilli(o.startMillis), Instant.ofEpochMilli(now), ZoneId.of(o.zone),
            (o.breakMillisAt(now) / 60_000).toInt(), milli(j.rateMilli),
            if (o.withDifferential) milli(j.differentialMilli) else java.math.BigDecimal.ZERO,
        )
    }
}

/** A short message at the bottom of the screen. [undo] and [editShift] add one button. */
data class Message(@StringRes val text: Int, val arg: String? = null, val undo: Shift? = null, val editShift: Long? = null)

enum class ExportKind(val extension: String, val mime: String) { PDF("pdf", "application/pdf"), CSV("csv", "text/csv") }

@OptIn(ExperimentalCoroutinesApi::class)
class HourViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as App
    private val repository = app.repository

    val state: StateFlow<HourState?> =
        combine(repository.jobs, repository.shifts, repository.openShift, repository.prefs, repository.replaced, ::HourState)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Every second while the clock runs, else twice a minute so "today" stays right. */
    val now: StateFlow<Long> = repository.openShift.map { it != null }.distinctUntilChanged()
        .flatMapLatest { running ->
            flow {
                while (true) {
                    emit(System.currentTimeMillis())
                    delay(if (running) 1_000 - System.currentTimeMillis() % 1_000 else 30_000)
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), System.currentTimeMillis())

    private val outbox = Channel<Message>(Channel.BUFFERED)
    val messages = outbox.receiveAsFlow()

    fun say(message: Message) {
        outbox.trySend(message)
    }

    fun clockIn(jobId: Long, withDifferential: Boolean) = launch {
        if (repository.clockIn(jobId, withDifferential)) refreshReminder()
    }

    fun clockOut() = launch {
        when (val result = repository.clockOut()) {
            is ClockOut.Saved -> {
                app.ads.recordAction()
                app.reminder.cancel()
                say(Message(R.string.msg_shift_saved, clockHours(PayEngine.workedMinutes(result.shift.work())), editShift = result.shift.id))
            }
            ClockOut.TooShort -> {
                app.reminder.cancel()
                say(Message(R.string.msg_too_short))
            }
            ClockOut.ClockBehind -> say(Message(R.string.msg_clock_behind))
            ClockOut.Overlaps -> say(Message(R.string.msg_clock_overlap))
            ClockOut.NotRunning -> Unit
        }
    }

    fun toggleBreak() = launch { repository.toggleBreak() }
    fun setOpenDifferential(on: Boolean) = launch { repository.setOpenDifferential(on) }

    fun setOpenStart(millis: Long) = launch {
        when (repository.setOpenStart(millis)) {
            StartChange.DONE -> refreshReminder()
            StartChange.IN_FUTURE -> say(Message(R.string.msg_start_future))
            StartChange.OVERLAPS -> say(Message(R.string.msg_start_overlap))
            StartChange.BREAK_TOO_LONG -> say(Message(R.string.msg_start_break))
        }
    }

    fun discardOpen() = launch {
        repository.discardOpenShift()
        app.reminder.cancel()
    }

    fun selectJob(id: Long) = launch { repository.updatePrefs { it.copy(currentJobId = id) } }

    fun saveShift(shift: Shift, failed: () -> Unit, then: () -> Unit) = launch(failed) {
        repository.saveShift(shift)
        app.ads.recordAction()
        say(Message(R.string.msg_shift_saved, clockHours(PayEngine.workedMinutes(shift.work()))))
        then()
    }

    fun deleteShift(shift: Shift) = launch {
        repository.deleteShift(shift.id)
        say(Message(R.string.msg_shift_deleted, undo = shift))
    }

    fun undoDelete(shift: Shift) = launch {
        if (!repository.undoDelete(shift)) say(Message(R.string.problem_overlap))
    }

    fun saveJob(job: Job, select: Boolean = false, fillRates: Boolean = false, failed: () -> Unit, then: () -> Unit) = launch(failed) {
        val id = repository.saveJob(job, fillRates)
        if (select) repository.updatePrefs { it.copy(currentJobId = id) }
        then()
    }

    fun deleteJob(job: Job, then: () -> Unit) = launch {
        repository.deleteJob(job)
        if (state.value?.open?.jobId == job.id) app.reminder.cancel()
        then()
    }

    fun finishOnboarding(job: Job) = launch { repository.finishSetup(job) }

    fun setWorkerName(name: String) = launch { repository.updatePrefs { it.copy(workerName = name) } }

    fun finishW2(then: () -> Unit) {
        app.ads.recordAction()
        then()
    }

    fun setDeduction(change: (DeductionPrefs) -> DeductionPrefs) = launch {
        repository.updatePrefs { it.copy(deduction = change(it.deduction)) }
    }

    fun setReminder(hours: Int) = launch {
        repository.updatePrefs { it.copy(reminderHours = hours, reminderAsked = true) }
        refreshReminder(hours)
    }

    fun declineReminder() = launch { repository.updatePrefs { it.copy(reminderAsked = true) } }

    fun deleteEverything() = launch {
        repository.deleteEverything()
        app.reminder.cancel()
        withContext(Dispatchers.IO) { exports().deleteRecursively() }
    }

    fun saveExport(sheet: Timesheet, kind: ExportKind, target: Uri, done: () -> Unit) = launch {
        val ok = writeTo(target) { render(sheet, kind, it) }
        say(Message(if (ok) R.string.msg_export_saved else R.string.msg_write_failed))
        if (ok) {
            app.ads.recordAction()
            done()
        }
    }

    /** Writes the file to the app's cache for the share sheet. Older ones are removed first. */
    fun shareExport(sheet: Timesheet, kind: ExportKind, ready: (File) -> Unit) = launch {
        val file = withContext(Dispatchers.IO) {
            try {
                val dir = exports().apply { deleteRecursively(); mkdirs() }
                File(dir, "${sheet.fileName}.${kind.extension}").also { f -> f.outputStream().use { render(sheet, kind, it) } }
            } catch (_: IOException) {
                null
            }
        }
        if (file == null) say(Message(R.string.msg_write_failed)) else ready(file)
    }

    fun saveBackup(target: Uri) = launch {
        val text = BackupCodec.encode(repository.backup())
        val ok = writeTo(target) { it.write(text.toByteArray()) }
        say(Message(if (ok) R.string.msg_backup_saved else R.string.msg_write_failed))
    }

    fun restore(source: Uri) = launch {
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val text = app.contentResolver.openInputStream(source)?.use { input ->
                    val bytes = input.readNBytesCompat(MAX_BACKUP)
                    bytes.decodeToString()
                } ?: throw BadBackupException("unreadable")
                BackupCodec.decode(text)
            }
        }
        val backup = result.getOrNull() ?: run {
            say(Message(R.string.msg_restore_failed))
            return@launch
        }
        repository.restore(backup)
        refreshReminder()
        say(Message(R.string.msg_restored, backup.shifts.size.toString()))
    }

    private suspend fun writeTo(target: Uri, write: (java.io.OutputStream) -> Unit): Boolean = withContext(Dispatchers.IO) {
        try {
            app.contentResolver.openOutputStream(target, "wt")?.use(write) != null
        } catch (_: IOException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    private fun render(sheet: Timesheet, kind: ExportKind, out: java.io.OutputStream) = when (kind) {
        ExportKind.CSV -> out.write((BYTE_ORDER_MARK + sheet.csv()).toByteArray())
        ExportKind.PDF -> TimesheetPdf(app, TimeText(android.text.format.DateFormat.is24HourFormat(app))).write(sheet, out)
    }

    private fun exports() = File(app.cacheDir, "exports")

    private suspend fun refreshReminder(hours: Int? = null) {
        val open = repository.openNow()
        if (open == null) app.reminder.cancel() else app.reminder.schedule(open.startMillis, hours ?: repository.prefsNow().reminderHours)
    }

    /** A full phone makes any write fail. The records stay as they were, the person is told, and [failed] lets them try again. */
    private fun launch(failed: () -> Unit = {}, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (_: IOException) {
                say(Message(R.string.msg_not_saved))
                failed()
            } catch (_: SQLiteException) {
                say(Message(R.string.msg_not_saved))
                failed()
            }
        }
    }

    companion object {
        val Factory = viewModelFactory { initializer { HourViewModel(this[APPLICATION_KEY]!!) } }
        /** Older Excel versions read accents wrong without it. */
        private const val BYTE_ORDER_MARK = "\uFEFF"
        private const val MAX_BACKUP = 20 * 1024 * 1024
    }
}

/** Reads at most [limit] bytes; a larger file is refused, since no real backup is that big. */
private fun java.io.InputStream.readNBytesCompat(limit: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(16 * 1024)
    while (true) {
        val n = read(buffer)
        if (n < 0) return out.toByteArray()
        out.write(buffer, 0, n)
        if (out.size() > limit) throw BadBackupException("too large")
    }
}
