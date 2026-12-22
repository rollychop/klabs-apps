package app.klabs.hourtally

import app.klabs.hourtally.data.Job
import app.klabs.hourtally.data.Shift
import app.klabs.hourtally.engine.PayEngine
import app.klabs.hourtally.engine.PayPeriodType
import app.klabs.hourtally.export.Timesheet
import app.klabs.hourtally.ui.screens.likelyTaxYear
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class TimesheetTest {
    private val ny = ZoneId.of("America/New_York")
    private val job = Job(id = 1, name = "Dock", rateMilli = 20_125, payPeriod = PayPeriodType.SEMI_MONTHLY, periodAnchorDay = 20_000)
    private val nights = (0L until 40).map { d ->
        val start = LocalDate.of(2026, 11, 2).plusDays(d).atTime(22, 0).atZone(ny)
        Shift(d + 1, 1, start.toInstant().toEpochMilli(), start.plusHours(9).toInstant().toEpochMilli(), ny.id, 30, 20_125)
    }

    @Test fun `the sheet's rows and totals match the app's pay period`() {
        val from = LocalDate.of(2026, 11, 16)
        val to = LocalDate.of(2026, 11, 30)
        val sheet = Timesheet(listOf(job), nights, from, to)
        val app = PayEngine.periods(nights.map { it.work() }, job.terms()).first { it.period.start == from }
        val total = sheet.perJob.single().total
        assertEquals(app.gross, total.gross)
        assertEquals(app.totalMinutes, sheet.rows.sumOf { it.minutes })
        assertEquals(app.overtimeMinutes, sheet.perJob.single().weeks.sumOf { it.overtimeMinutes })
        // The nights of Nov 15 and Nov 30 are cut by the dates.
        assertEquals(2, sheet.rows.count { it.partial })
        assertEquals(15, sheet.started.size)
    }

    @Test fun `a job without hours in the dates is left out`() {
        val sheet = Timesheet(listOf(job, job.copy(id = 2, name = "Cafe")), nights, LocalDate.of(2026, 11, 16), LocalDate.of(2026, 11, 30))
        assertEquals(listOf("Dock"), sheet.perJob.map { it.job.name })
        assertTrue(Timesheet(listOf(job), nights, LocalDate.of(2027, 5, 1), LocalDate.of(2027, 5, 9)).rows.isEmpty())
    }

    @Test fun `last year's return comes first until the April deadline`() {
        val years = listOf(2026, 2027)
        assertEquals(2026, likelyTaxYear(LocalDate.of(2027, 4, 15), years))
        assertEquals(2027, likelyTaxYear(LocalDate.of(2027, 4, 16), years))
        assertEquals(2026, likelyTaxYear(LocalDate.of(2026, 2, 1), listOf(2026)))
    }
}
