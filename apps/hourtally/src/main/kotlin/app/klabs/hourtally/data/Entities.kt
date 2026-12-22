package app.klabs.hourtally.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import app.klabs.hourtally.engine.Eligibility
import app.klabs.hourtally.engine.JobTerms
import app.klabs.hourtally.engine.OvertimeRule
import app.klabs.hourtally.engine.OvertimeTier
import app.klabs.hourtally.engine.PayPeriodType
import app.klabs.hourtally.engine.WorkShift
import kotlinx.serialization.Serializable
import java.math.BigDecimal
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Money rates are stored in thousandths of a dollar, so $20.125 an hour is exact. */
@Serializable
@Entity(tableName = "jobs")
data class Job(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val rateMilli: Long,
    val differentialMilli: Long = 0,
    val eligibility: Eligibility = Eligibility.NOT_SURE,
    val weekStart: Int = DayOfWeek.SUNDAY.value,
    val payPeriod: PayPeriodType = PayPeriodType.BIWEEKLY,
    val periodAnchorDay: Long,
    val paydayLagDays: Int = 5,
    /** Zero means the employer pays no extra for that tier. Multipliers are in hundredths. */
    val weeklyAfterMinutes: Int = 2400,
    val weeklyMultiplier: Int = 150,
    val dailyAfterMinutes: Int = 0,
    val dailyMultiplier: Int = 150,
    val dailySecondAfterMinutes: Int = 0,
    val dailySecondMultiplier: Int = 200,
    val archived: Boolean = false,
) {
    fun terms() = JobTerms(
        rule = OvertimeRule(
            weekly = tier(weeklyAfterMinutes, weeklyMultiplier),
            dailyFirst = tier(dailyAfterMinutes, dailyMultiplier),
            dailySecond = tier(dailySecondAfterMinutes, dailySecondMultiplier),
        ),
        eligibility = eligibility,
        weekStart = DayOfWeek.of(weekStart),
        payPeriod = payPeriod,
        periodAnchor = LocalDate.ofEpochDay(periodAnchorDay),
        paydayLagDays = paydayLagDays,
    )

    private fun tier(after: Int, multiplier: Int) =
        if (after <= 0) null else OvertimeTier(after, BigDecimal(multiplier).movePointLeft(2))
}

/** The rates are copied from the job when the shift is saved, so a raise never changes past pay. */
@Serializable
@Entity(
    tableName = "shifts",
    foreignKeys = [ForeignKey(Job::class, ["id"], ["jobId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("jobId"), Index("startMillis")],
)
data class Shift(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val jobId: Long,
    val startMillis: Long,
    val endMillis: Long,
    val zone: String,
    val breakMinutes: Int = 0,
    val rateMilli: Long,
    val differentialMilli: Long = 0,
    val note: String = "",
) {
    fun work() = WorkShift(
        start = Instant.ofEpochMilli(startMillis),
        end = Instant.ofEpochMilli(endMillis),
        zone = ZoneId.of(zone),
        breakMinutes = breakMinutes,
        baseRate = milli(rateMilli),
        differentialRate = milli(differentialMilli),
    )
}

/** The running clock. One row at most. Only start times are stored, so it survives a restart. */
@Serializable
@Entity(
    tableName = "open_shift",
    foreignKeys = [ForeignKey(Job::class, ["id"], ["jobId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("jobId")],
)
data class OpenShift(
    @PrimaryKey val id: Int = 1,
    val jobId: Long,
    val startMillis: Long,
    val zone: String,
    val breakMillis: Long = 0,
    val breakStartMillis: Long? = null,
    val withDifferential: Boolean = false,
) {
    fun breakMillisAt(now: Long): Long =
        breakMillis + (breakStartMillis?.let { (now - it).coerceAtLeast(0) } ?: 0)
}

fun milli(value: Long): BigDecimal = BigDecimal(value).movePointLeft(3)
