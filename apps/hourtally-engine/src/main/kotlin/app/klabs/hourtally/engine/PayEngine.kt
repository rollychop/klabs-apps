package app.klabs.hourtally.engine

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.time.Duration
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/** Work hours, overtime and federally qualified premium for one job. Rules: docs/hourtally/pay-rules.md. */
object PayEngine {

    private val SIXTY = BigDecimal(60)
    private val HALF = BigDecimal("0.5")
    private val MC = MathContext.DECIMAL64

    /** The part of a shift that falls on one calendar day, already net of unpaid break. */
    private class Slice(
        val date: LocalDate,
        val minutes: Int,
        val dailyFirst: Int,
        val dailySecond: Int,
        val hourlyPay: BigDecimal,
    ) {
        val dailyOvertime get() = dailyFirst + dailySecond
        val rated get() = hourlyPay.signum() > 0
        val straight: BigDecimal get() = hourlyPay * BigDecimal(minutes)
    }

    fun elapsedMinutes(shift: WorkShift): Int =
        Duration.between(shift.start, shift.end).toMinutes().toInt().coerceAtLeast(0)

    fun workedMinutes(shift: WorkShift): Int =
        (elapsedMinutes(shift) - shift.breakMinutes).coerceAtLeast(0)

    fun weekStartFor(date: LocalDate, terms: JobTerms): LocalDate =
        date.with(TemporalAdjusters.previousOrSame(terms.weekStart))

    /** Newest week first. Weeks without work are left out. */
    fun weeks(shifts: List<WorkShift>, terms: JobTerms): List<WeekSummary> =
        slices(shifts, terms.rule).groupBy { weekStartFor(it.date, terms) }
            .map { (start, parts) -> summarize(start, parts, terms) }
            .sortedByDescending { it.start }

    fun week(containing: LocalDate, shifts: List<WorkShift>, terms: JobTerms): WeekSummary {
        val start = weekStartFor(containing, terms)
        return summarize(start, slices(shifts, terms.rule).filter { weekStartFor(it.date, terms) == start }, terms)
    }

    /** Minutes worked on each of the seven days of the workweek starting at [weekStart]. */
    fun dailyMinutes(weekStart: LocalDate, shifts: List<WorkShift>, terms: JobTerms): List<Int> {
        val byDate = slices(shifts, terms.rule).groupBy { it.date }
        return (0L..6L).map { d -> byDate[weekStart.plusDays(d)].orEmpty().sumOf { it.minutes } }
    }

    /**
     * Regular and overtime minutes for each of the seven days, for drawing the time card.
     * Weekly overtime lands on the hours worked last. The seven days add up to the week's totals.
     */
    fun dayTallies(weekStart: LocalDate, shifts: List<WorkShift>, terms: JobTerms): List<DayTally> {
        val byDate = slices(shifts, terms.rule).filter { weekStartFor(it.date, terms) == weekStart }.groupBy { it.date }
        val limit = terms.rule.weekly?.afterMinutes ?: Int.MAX_VALUE
        var notDaily = 0
        return (0L..6L).map { offset ->
            var overtime = 0
            var total = 0
            for (slice in byDate[weekStart.plusDays(offset)].orEmpty()) {
                val plain = slice.minutes - slice.dailyOvertime
                overtime += slice.dailyOvertime + pastLimit(notDaily, notDaily + plain, limit)
                notDaily += plain
                total += slice.minutes
            }
            DayTally(weekStart.plusDays(offset), total - overtime, overtime)
        }
    }

    /** Newest period first. Periods without work or premium are left out. */
    fun periods(shifts: List<WorkShift>, terms: JobTerms): List<PeriodSummary> {
        val byPeriod = slices(shifts, terms.rule).groupBy { periodFor(it.date, terms) }
        val weeksByPeriod = weeks(shifts, terms).groupBy { periodFor(it.end, terms) }
        return (byPeriod.keys + weeksByPeriod.keys)
            .map { total(it, byPeriod[it].orEmpty(), weeksByPeriod[it].orEmpty()) }
            .sortedByDescending { it.period.start }
    }

    /** The same totals for any dates, so an export of a pay period always matches the app. */
    fun between(from: LocalDate, to: LocalDate, shifts: List<WorkShift>, terms: JobTerms): PeriodSummary = total(
        PayPeriod(from, to, to),
        slices(shifts, terms.rule).filter { it.date in from..to },
        weeks(shifts, terms).filter { it.end in from..to },
    )

    /** Paid minutes of one shift on the days [from]..[to]. A night shift can be partly outside them. */
    fun minutesBetween(shift: WorkShift, from: LocalDate, to: LocalDate): Int =
        slices(listOf(shift), OvertimeRule(weekly = null)).filter { it.date in from..to }.sumOf { it.minutes }

    /** Pay before overtime for [minutes] of a shift. Zero when it has no pay rate. */
    fun straightPay(shift: WorkShift, minutes: Int): BigDecimal = cents(hourlyPay(shift) * BigDecimal(minutes).divide(SIXTY, MC))

    /** Extra pay alone isn't a wage, so a shift without a base rate counts as having no rate. */
    private fun hourlyPay(shift: WorkShift): BigDecimal =
        if (shift.baseRate.signum() == 0) BigDecimal.ZERO else shift.baseRate + shift.differentialRate

    private fun total(period: PayPeriod, parts: List<Slice>, weeks: List<WeekSummary>) = PeriodSummary(
        period = period,
        totalMinutes = parts.sumOf { it.minutes },
        overtimeMinutes = weeks.sumOf { it.overtimeMinutes },
        straightPay = cents(parts.fold(BigDecimal.ZERO) { a, s -> a + s.straight }.divide(SIXTY, MC)),
        premiumPay = weeks.fold(cents(BigDecimal.ZERO)) { a, w -> a + w.premiumPay },
        qualifiedPremium = weeks.fold(cents(BigDecimal.ZERO)) { a, w -> a + w.qualifiedPremium },
        unratedMinutes = parts.filterNot { it.rated }.sumOf { it.minutes },
    )

    fun periodFor(date: LocalDate, terms: JobTerms): PayPeriod {
        val (start, end) = when (terms.payPeriod) {
            PayPeriodType.WEEKLY -> rolling(date, terms.periodAnchor, 7)
            PayPeriodType.BIWEEKLY -> rolling(date, terms.periodAnchor, 14)
            PayPeriodType.SEMI_MONTHLY ->
                if (date.dayOfMonth <= 15) date.withDayOfMonth(1) to date.withDayOfMonth(15)
                else date.withDayOfMonth(16) to date.with(TemporalAdjusters.lastDayOfMonth())
            PayPeriodType.MONTHLY -> date.withDayOfMonth(1) to date.with(TemporalAdjusters.lastDayOfMonth())
        }
        return PayPeriod(start, end, end.plusDays(terms.paydayLagDays.toLong()))
    }

    /** Qualified premium for a tax year. It counts in the year it is paid, not the year it is worked. */
    fun qualifiedForTaxYear(year: Int, shifts: List<WorkShift>, terms: JobTerms): BigDecimal =
        weeks(shifts, terms)
            .filter { periodFor(it.end, terms).payday.year == year }
            .fold(cents(BigDecimal.ZERO)) { sum, w -> sum + w.qualifiedPremium }

    private fun rolling(date: LocalDate, anchor: LocalDate, days: Long): Pair<LocalDate, LocalDate> {
        val start = date.minusDays(Math.floorMod(ChronoUnit.DAYS.between(anchor, date), days))
        return start to start.plusDays(days - 1)
    }

    private fun summarize(start: LocalDate, parts: List<Slice>, terms: JobTerms): WeekSummary {
        val rule = terms.rule
        val total = parts.sumOf { it.minutes }
        val first = parts.sumOf { it.dailyFirst }
        val second = parts.sumOf { it.dailySecond }
        // Hours already paid as daily overtime are never counted again toward the weekly tier.
        val notDaily = total - first - second
        val weekly = rule.weekly?.let { (notDaily - it.afterMinutes).coerceAtLeast(0) } ?: 0

        val straightTimes60 = parts.fold(BigDecimal.ZERO) { a, s -> a + s.straight }
        // Hours without a rate would pull the average down, so only rated hours set it.
        val rated = parts.filter { it.rated }.sumOf { it.minutes }
        val regularRate = if (rated == 0) BigDecimal.ZERO else straightTimes60.divide(BigDecimal(rated), MC)
        fun premium(tier: OvertimeTier?, minutes: Int): BigDecimal =
            if (tier == null || minutes == 0) BigDecimal.ZERO
            else (tier.multiplier - BigDecimal.ONE).coerceAtLeast(BigDecimal.ZERO) *
                regularRate * BigDecimal(minutes).divide(SIXTY, MC)

        val premium = premium(rule.weekly, weekly) + premium(rule.dailyFirst, first) + premium(rule.dailySecond, second)
        // Federal overtime looks at all hours past 40, whatever tiers the employer uses.
        val federalMinutes = (total - 40 * 60).coerceAtLeast(0)
        val counts = terms.eligibility == Eligibility.YES || terms.eligibility == Eligibility.NOT_SURE
        val qualified = if (!counts) BigDecimal.ZERO
        else premium.min(HALF * regularRate * BigDecimal(federalMinutes).divide(SIXTY, MC))

        return WeekSummary(
            start = start,
            totalMinutes = total,
            overtimeMinutes = weekly + first + second,
            straightPay = cents(straightTimes60.divide(SIXTY, MC)),
            premiumPay = cents(premium),
            qualifiedPremium = cents(qualified),
            minutesToWeeklyOvertime = rule.weekly?.let { (it.afterMinutes - notDaily).coerceAtLeast(0) },
            unratedMinutes = total - rated,
        )
    }

    /**
     * Cuts shifts at local midnight. Daily overtime uses every hour of the shifts that start on a date,
     * in time order, even the hours after midnight. An unpaid break is spread evenly over the shift.
     */
    private fun slices(shifts: List<WorkShift>, rule: OvertimeRule): List<Slice> {
        val out = ArrayList<Slice>()
        val workedByStartDate = HashMap<LocalDate, Int>()
        val firstAfter = rule.dailyFirst?.afterMinutes ?: Int.MAX_VALUE
        val secondAfter = if (rule.dailyFirst == null) Int.MAX_VALUE
        else (rule.dailySecond?.afterMinutes ?: Int.MAX_VALUE).coerceAtLeast(firstAfter)

        for (shift in shifts.sortedBy { it.start }) {
            val elapsed = elapsedMinutes(shift)
            val worked = workedMinutes(shift)
            if (worked == 0) continue
            val startDate = shift.start.atZone(shift.zone).toLocalDate()
            var date = startDate
            var elapsedDone = 0
            var workedDone = 0
            while (elapsedDone < elapsed) {
                val midnight = date.plusDays(1).atStartOfDay(shift.zone).toInstant()
                val upTo = if (midnight < shift.end) Duration.between(shift.start, midnight).toMinutes().toInt() else elapsed
                val workedUpTo = Math.round(upTo.toDouble() * worked / elapsed).toInt()
                val minutes = workedUpTo - workedDone
                if (minutes > 0) {
                    val before = workedByStartDate[startDate] ?: 0
                    val after = before + minutes
                    val pastSecond = pastLimit(before, after, secondAfter)
                    val pastFirst = pastLimit(before, after, firstAfter) - pastSecond
                    out += Slice(date, minutes, pastFirst, pastSecond, hourlyPay(shift))
                    workedByStartDate[startDate] = after
                }
                elapsedDone = upTo
                workedDone = workedUpTo
                date = date.plusDays(1)
            }
        }
        return out
    }

    private fun pastLimit(before: Int, after: Int, limit: Int): Int =
        (after - maxOf(before, limit)).coerceAtLeast(0)

    internal fun cents(value: BigDecimal): BigDecimal = value.setScale(2, RoundingMode.HALF_UP)
}
