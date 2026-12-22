package app.klabs.hourtally.export

import app.klabs.hourtally.data.Job
import app.klabs.hourtally.data.Shift
import app.klabs.hourtally.engine.CsvExport
import app.klabs.hourtally.engine.CsvRow
import app.klabs.hourtally.engine.PayEngine
import app.klabs.hourtally.engine.PeriodSummary
import app.klabs.hourtally.engine.WeekSummary
import java.math.BigDecimal
import java.time.LocalDate

/** A shift on the time sheet. [minutes] are the paid minutes inside the sheet's dates. */
data class SheetRow(val shift: Shift, val minutes: Int, val pay: BigDecimal) {
    val partial: Boolean get() = minutes < PayEngine.workedMinutes(shift.work())
}

/** One job's part of the time sheet. [weeks] are the workweeks that end in the sheet's dates. */
data class SheetJob(val job: Job, val total: PeriodSummary, val weeks: List<WeekSummary>)

/** What goes into an export: the hours worked in [from]..[to], for one job or all of them. */
data class Timesheet(val jobs: List<Job>, val shifts: List<Shift>, val from: LocalDate, val to: LocalDate, val worker: String = "") {
    private val byId = jobs.associateBy { it.id }
    private val mine = shifts.filter { it.jobId in byId }.sortedBy { it.startMillis }
    val fileName = "hourtally-$from-to-$to"

    /** For the PDF. Uses the same day and week rules as the app, so the totals always agree. */
    val rows: List<SheetRow> = mine.mapNotNull { s ->
        val minutes = PayEngine.minutesBetween(s.work(), from, to)
        if (minutes == 0) null else SheetRow(s, minutes, PayEngine.straightPay(s.work(), minutes))
    }
    val perJob: List<SheetJob> = jobs.mapNotNull { job ->
        val work = mine.filter { it.jobId == job.id }.map { it.work() }
        val total = PayEngine.between(from, to, work, job.terms())
        if (total.totalMinutes == 0 && total.overtimeMinutes == 0) return@mapNotNull null
        SheetJob(job, total, PayEngine.weeks(work, job.terms()).filter { it.end in from..to }.sortedBy { it.start })
    }

    /** For the CSV: whole shifts that start in the dates, as they were logged. */
    val started: List<Shift> = mine.filter { startDate(it) in from..to }

    fun jobOf(shift: Shift): Job = byId.getValue(shift.jobId)

    fun csv(): String = CsvExport.write(started.map { CsvRow(jobOf(it).name, it.work(), it.note) })
}

fun startDate(shift: Shift): LocalDate = shift.work().let { it.start.atZone(it.zone).toLocalDate() }
fun endDate(shift: Shift): LocalDate = shift.work().let { it.end.atZone(it.zone).toLocalDate() }
