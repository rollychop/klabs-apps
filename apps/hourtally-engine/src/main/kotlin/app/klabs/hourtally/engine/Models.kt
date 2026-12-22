package app.klabs.hourtally.engine

import java.math.BigDecimal
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Whether the federal weekly 40-hour overtime rule applies to the worker at this job. */
enum class Eligibility { YES, NOT_SURE, NO, HOSPITAL_8_80 }

enum class PayPeriodType { WEEKLY, BIWEEKLY, SEMI_MONTHLY, MONTHLY }

/** Extra pay after [afterMinutes], at [multiplier] times the regular rate. */
data class OvertimeTier(val afterMinutes: Int, val multiplier: BigDecimal)

/** Tiers the employer pays. [dailySecond] only counts when [dailyFirst] is set and starts earlier. */
data class OvertimeRule(
    val weekly: OvertimeTier? = OvertimeTier(40 * 60, BigDecimal("1.5")),
    val dailyFirst: OvertimeTier? = null,
    val dailySecond: OvertimeTier? = null,
) {
    companion object {
        /** Omits California's seventh-day rule; the UI says so. */
        val OVER_8_AND_12 = OvertimeRule(
            dailyFirst = OvertimeTier(8 * 60, BigDecimal("1.5")),
            dailySecond = OvertimeTier(12 * 60, BigDecimal("2")),
        )
    }
}

/** One job is one employer: the 40-hour test never mixes jobs. */
data class JobTerms(
    val rule: OvertimeRule = OvertimeRule(),
    val eligibility: Eligibility = Eligibility.YES,
    val weekStart: DayOfWeek = DayOfWeek.SUNDAY,
    val payPeriod: PayPeriodType = PayPeriodType.WEEKLY,
    /** First day of any one pay period. Used by weekly and biweekly periods only. */
    val periodAnchor: LocalDate = LocalDate.of(2026, 1, 4),
    val paydayLagDays: Int = 5,
)

/**
 * A finished shift. The rates are stored on the shift, so a later raise never rewrites past pay.
 * [differentialRate] is the extra dollars per hour paid for the whole shift (zero if none).
 */
data class WorkShift(
    val start: Instant,
    val end: Instant,
    val zone: ZoneId,
    val breakMinutes: Int,
    val baseRate: BigDecimal,
    val differentialRate: BigDecimal = BigDecimal.ZERO,
)

data class WeekSummary(
    val start: LocalDate,
    val totalMinutes: Int,
    val overtimeMinutes: Int,
    val straightPay: BigDecimal,
    val premiumPay: BigDecimal,
    /** The part of the premium that federal law requires, in dollars. */
    val qualifiedPremium: BigDecimal,
    /** Minutes left before weekly overtime starts, or null when the job has no weekly tier. */
    val minutesToWeeklyOvertime: Int?,
    /** Hours logged without a pay rate. They are left out of all pay figures. */
    val unratedMinutes: Int = 0,
) {
    val end: LocalDate get() = start.plusDays(6)
    val regularMinutes: Int get() = totalMinutes - overtimeMinutes
    val gross: BigDecimal get() = straightPay + premiumPay
}

data class PayPeriod(val start: LocalDate, val end: LocalDate, val payday: LocalDate)

/** Straight pay follows the days in the period. Premium follows the workweeks that end in it. */
data class PeriodSummary(
    val period: PayPeriod,
    val totalMinutes: Int,
    val overtimeMinutes: Int,
    val straightPay: BigDecimal,
    val premiumPay: BigDecimal,
    val qualifiedPremium: BigDecimal,
    val unratedMinutes: Int = 0,
) {
    val gross: BigDecimal get() = straightPay + premiumPay
}

data class DayTally(val date: LocalDate, val regularMinutes: Int, val overtimeMinutes: Int) {
    val totalMinutes: Int get() = regularMinutes + overtimeMinutes
}
