package app.klabs.hourtally.export

import app.klabs.hourtally.data.Job
import app.klabs.hourtally.data.Shift
import app.klabs.hourtally.engine.CsvExport
import app.klabs.hourtally.engine.CsvRow
import app.klabs.hourtally.engine.PayEngine
import java.math.BigDecimal
import java.time.LocalDate

/** What goes into an export: shifts that start in [from]..[to], for one job or all of them. */
data class Timesheet(val jobs: List<Job>, val shifts: List<Shift>, val from: LocalDate, val to: LocalDate) {
    private val byId = jobs.associateBy { it.id }
    val rows: List<Shift> = shifts.filter { it.jobId in byId && startDate(it) in from..to }.sortedBy { it.startMillis }
    val fileName = "hourtally-$from-to-$to"

    fun jobOf(shift: Shift): Job = byId.getValue(shift.jobId)

    fun csv(): String = CsvExport.write(rows.map { CsvRow(jobOf(it).name, it.work(), it.note) })

    /** Each job's workweeks that start in the range, with their overtime. */
    fun weeks() = jobs.map { job ->
        job to PayEngine.weeks(shifts.filter { it.jobId == job.id }.map { it.work() }, job.terms())
            .filter { it.end >= from && it.start <= to }.sortedBy { it.start }
    }.filter { it.second.isNotEmpty() }

    fun straightPay(shift: Shift): BigDecimal {
        val w = shift.work()
        return (w.baseRate + w.differentialRate).multiply(BigDecimal(PayEngine.workedMinutes(w)))
            .divide(BigDecimal(60), 2, java.math.RoundingMode.HALF_UP)
    }
}

fun startDate(shift: Shift): LocalDate = shift.work().let { it.start.atZone(it.zone).toLocalDate() }
