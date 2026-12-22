package app.klabs.hourtally.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class PayEngineTest {
    private val ny = ZoneId.of("America/New_York")
    private val sunday = LocalDate.of(2026, 6, 7)
    private val weeklyOnly = JobTerms()
    private fun weekly(mult: String) = JobTerms(OvertimeRule(OvertimeTier(2400, BigDecimal(mult))))
    private val daily8 = JobTerms(OvertimeRule(dailyFirst = OvertimeTier(480, BigDecimal("1.5"))))
    private val daily812 = JobTerms(OvertimeRule.OVER_8_AND_12)

    private fun shift(start: String, end: String, brk: Int = 0, rate: String = "20", diff: String = "0") = WorkShift(
        LocalDateTime.parse(start).atZone(ny).toInstant(), LocalDateTime.parse(end).atZone(ny).toInstant(),
        ny, brk, BigDecimal(rate), BigDecimal(diff),
    )

    private fun days(vararg hours: Int, rate: String = "20", diffDays: Int = 0) = hours.mapIndexed { i, h ->
        val start = sunday.plusDays(i.toLong()).atTime(6, 0)
        shift(start.toString(), start.plusHours(h.toLong()).toString(), rate = rate, diff = if (i < diffDays) "2" else "0")
    }

    private fun check(shifts: List<WorkShift>, terms: JobTerms, s: String, p: String, gross: String, q: String) {
        val w = PayEngine.weeks(shifts, terms).single()
        assertEquals("straight", BigDecimal(s), w.straightPay)
        assertEquals("premium", BigDecimal(p), w.premiumPay)
        assertEquals("gross", BigDecimal(gross), w.gross)
        assertEquals("qualified", BigDecimal(q), w.qualifiedPremium)
    }

    private val fifty = days(10, 10, 10, 10, 10)

    @Test fun w1() = check(fifty, weeklyOnly, "1000.00", "100.00", "1100.00", "100.00")
    @Test fun w2_irsDoubleTime() = check(fifty, weekly("2.0"), "1000.00", "200.00", "1200.00", "100.00")
    @Test fun w3_dailyOnlyIsNotQualified() = check(days(10, 10, 10, 10), daily8, "800.00", "80.00", "880.00", "0.00")
    @Test fun w4() = check(fifty, daily8, "1000.00", "100.00", "1100.00", "100.00")
    @Test fun w5() = check(days(13, 8, 8, 8, 8), daily812, "900.00", "60.00", "960.00", "50.00")
    @Test fun w6() = check(days(13, 8, 8, 8, 8, 8), daily812, "1060.00", "140.00", "1200.00", "130.00")
    @Test fun w7_differential() = check(days(10, 10, 10, 10, 10, diffDays = 2), weeklyOnly, "1040.00", "104.00", "1144.00", "104.00")
    @Test fun w8_twoEmployers() {
        val each = days(10, 10, 10)
        repeat(2) { check(each, weeklyOnly, "600.00", "0.00", "600.00", "0.00") }
    }
    @Test fun w9_notEligible() = check(fifty, weeklyOnly.copy(eligibility = Eligibility.NO), "1000.00", "100.00", "1100.00", "0.00")
    @Test fun w9b_hospital() = check(fifty, weeklyOnly.copy(eligibility = Eligibility.HOSPITAL_8_80), "1000.00", "100.00", "1100.00", "0.00")
    @Test fun w10_noPremium() = check(fifty, weekly("1.0"), "1000.00", "0.00", "1000.00", "0.00")
    @Test fun w11_exactly40() = check(days(8, 8, 8, 8, 8), weeklyOnly, "800.00", "0.00", "800.00", "0.00")

    @Test fun t1_weekBoundary() {
        val w = PayEngine.weeks(listOf(shift("2026-06-13T22:00", "2026-06-14T06:00")), weeklyOnly)
        assertEquals(listOf(360, 120), w.map { it.totalMinutes })
    }
    @Test fun t2_springForward() =
        assertEquals(420, PayEngine.workedMinutes(shift("2027-03-13T22:00", "2027-03-14T06:00")))
    @Test fun t2b_fallBack() =
        assertEquals(540, PayEngine.workedMinutes(shift("2026-10-31T22:00", "2026-11-01T06:00")))
    @Test fun t3_break() = assertEquals(480, PayEngine.workedMinutes(shift("2026-06-08T22:00", "2026-06-09T06:30", 30)))
    @Test fun t4_paydayDecidesTaxYear() {
        // Workweek Sun 20 Dec to Sat 26 Dec 2026, paid Friday 1 Jan 2027.
        val s = (20..24).map { shift("2026-12-${it}T06:00", "2026-12-${it}T16:00") }
        val terms = JobTerms(paydayLagDays = 6)
        assertEquals(LocalDate.of(2027, 1, 1), PayEngine.periods(s, terms).single().period.payday)
        assertEquals(BigDecimal("0.00"), PayEngine.qualifiedForTaxYear(2026, s, terms))
        assertEquals(BigDecimal("100.00"), PayEngine.qualifiedForTaxYear(2027, s, terms))
    }

    @Test fun raiseKeepsOldPayAndBlendsRegularRate() {
        // 20 h at 20 and 30 h at 22: regular rate 21.20, premium 0.5 x 21.20 x 10.
        val s = days(10, 10) + days(0, 0, 10, 10, 10, rate = "22")
        check(s, weeklyOnly, "1060.00", "106.00", "1166.00", "106.00")
    }

    @Test fun dailyOvertimeFollowsAShiftPastMidnight() {
        val w = PayEngine.weeks(listOf(shift("2026-06-08T18:00", "2026-06-09T04:00")), daily8).single()
        assertEquals(120, w.overtimeMinutes)
    }

    @Test fun splitShiftsOnOneDayAddUp() {
        val w = PayEngine.weeks(listOf(shift("2026-06-08T06:00", "2026-06-08T11:00"), shift("2026-06-08T13:00", "2026-06-08T18:00")), daily8).single()
        assertEquals(120, w.overtimeMinutes)
    }

    @Test fun minutesAreNeverLostWhenABreakIsSpread() {
        for (brk in 0..90 step 7) {
            val s = shift("2026-06-13T21:13", "2026-06-14T05:47", brk)
            assertEquals(PayEngine.workedMinutes(s), PayEngine.weeks(listOf(s), weeklyOnly).sumOf { it.totalMinutes })
        }
    }

    @Test fun hoursToOvertime() {
        assertEquals(600, PayEngine.week(sunday, days(10, 10, 10), weeklyOnly).minutesToWeeklyOvertime)
        assertEquals(2400, PayEngine.week(sunday, emptyList(), weeklyOnly).minutesToWeeklyOvertime)
        assertEquals(0, PayEngine.week(sunday, fifty, weeklyOnly).minutesToWeeklyOvertime)
    }

    @Test fun dailyMinutesSplitAtMidnight() {
        val d = PayEngine.dailyMinutes(sunday, listOf(shift("2026-06-08T22:00", "2026-06-09T06:00")), weeklyOnly)
        assertEquals(listOf(0, 120, 360, 0, 0, 0, 0), d)
    }

    @Test fun biweeklyPeriods() {
        val terms = JobTerms(payPeriod = PayPeriodType.BIWEEKLY, periodAnchor = LocalDate.of(2026, 1, 4), paydayLagDays = 6)
        val p = PayEngine.periodFor(LocalDate.of(2026, 1, 17), terms)
        assertEquals(PayPeriod(LocalDate.of(2026, 1, 4), LocalDate.of(2026, 1, 17), LocalDate.of(2026, 1, 23)), p)
        // Dates before the anchor work too.
        assertEquals(LocalDate.of(2025, 12, 21), PayEngine.periodFor(LocalDate.of(2026, 1, 3), terms).start)
    }

    @Test fun semiMonthlyPutsPremiumWhereTheWeekEnds() {
        // Workweek 14-20 June crosses the 15th.
        val s = (14..18).map { shift("2026-06-${it}T06:00", "2026-06-${it}T16:00") }
        val periods = PayEngine.periods(s, JobTerms(payPeriod = PayPeriodType.SEMI_MONTHLY))
        assertEquals(listOf(BigDecimal("100.00"), BigDecimal("0.00")), periods.map { it.premiumPay })
        assertEquals(listOf(BigDecimal("600.00"), BigDecimal("400.00")), periods.map { it.straightPay })
        assertEquals(LocalDate.of(2026, 2, 28), PayEngine.periodFor(LocalDate.of(2026, 2, 20), JobTerms(payPeriod = PayPeriodType.SEMI_MONTHLY)).end)
    }

    @Test fun problems() {
        val s = shift("2026-06-08T06:00", "2026-06-08T14:00")
        assertTrue(ShiftCheck.problems(s, emptyList()).isEmpty())
        assertEquals(listOf(ShiftProblem.OVERLAPS_ANOTHER), ShiftCheck.problems(s, listOf(s.start to s.end)))
        assertTrue(ShiftCheck.problems(s, listOf(s.end to s.end.plusSeconds(3600))).isEmpty())
        assertEquals(listOf(ShiftProblem.END_NOT_AFTER_START), ShiftCheck.problems(s.copy(end = s.start), emptyList()))
        assertEquals(listOf(ShiftProblem.BREAK_TOO_LONG), ShiftCheck.problems(s.copy(breakMinutes = 480), emptyList()))
        assertEquals(listOf(ShiftProblem.LONGER_THAN_24H), ShiftCheck.problems(s.copy(end = s.start.plusSeconds(90_000)), emptyList()))
    }

    @Test fun csv() {
        val out = CsvExport.write(listOf(CsvRow("Dock, \"A\"", shift("2026-06-08T22:00", "2026-06-09T06:30", 30), "=1+1")))
        assertEquals("\"Dock, \"\"A\"\"\",2026-06-08,22:00,2026-06-09,06:30,30,8.00,20,0,160.00,'=1+1", out.lines()[1].trimEnd())
    }

    @Test fun hoursWithoutARateStayOutOfPay() {
        val s = days(10, 10, 10, 10, 10).mapIndexed { i, w -> if (i < 2) w.copy(baseRate = BigDecimal.ZERO) else w }
        val w = PayEngine.weeks(s, weeklyOnly).single()
        assertEquals(1200, w.unratedMinutes)
        assertEquals(BigDecimal("600.00"), w.straightPay)
        assertEquals(BigDecimal("100.00"), w.premiumPay)
        assertEquals(1200, PayEngine.periods(s, weeklyOnly).sumOf { it.unratedMinutes })
    }

    @Test fun anyDatesMatchThePayPeriod() {
        val terms = JobTerms(payPeriod = PayPeriodType.SEMI_MONTHLY)
        val s = (0L until 40).map { d ->
            val start = LocalDate.of(2026, 11, 1).plusDays(d).atTime(22, 0)
            shift(start.toString(), start.plusHours(9).toString(), 30, "20.125")
        }
        for (p in PayEngine.periods(s, terms)) {
            val b = PayEngine.between(p.period.start, p.period.end, s, terms)
            assertEquals(p.copy(period = b.period), b)
            assertEquals(p.totalMinutes, s.sumOf { PayEngine.minutesBetween(it, p.period.start, p.period.end) })
        }
    }

    @Test fun dayTalliesPutWeeklyOvertimeLast() {
        val d = PayEngine.dayTallies(sunday, fifty, weeklyOnly)
        assertEquals(listOf(0, 0, 0, 0, 600, 0, 0), d.map { it.overtimeMinutes })
        assertEquals(listOf(600, 600, 600, 600, 0, 0, 0), d.map { it.regularMinutes })
    }

    @Test fun dayTalliesMatchTheWeek() {
        for (terms in listOf(weeklyOnly, daily8, daily812)) {
            val s = days(13, 9, 8, 8, 11, 8)
            val w = PayEngine.week(sunday, s, terms)
            val d = PayEngine.dayTallies(sunday, s, terms)
            assertEquals(w.overtimeMinutes, d.sumOf { it.overtimeMinutes })
            assertEquals(w.totalMinutes, d.sumOf { it.totalMinutes })
        }
    }
}
