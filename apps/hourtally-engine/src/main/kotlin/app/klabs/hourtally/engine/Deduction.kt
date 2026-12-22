package app.klabs.hourtally.engine

import java.math.BigDecimal
import java.math.RoundingMode

enum class Filing { SINGLE, JOINT, MARRIED_SEPARATE }

/** Limits for one tax year. Kept in one table so a changed final IRS form is a one-line edit. */
data class DeductionLimits(
    val cap: BigDecimal,
    val capJoint: BigDecimal,
    val phaseOutFrom: BigDecimal,
    val phaseOutFromJoint: BigDecimal,
)

enum class DeductionNote { NONE, YEAR_NOT_COVERED, MUST_FILE_JOINTLY, W2_LOWER_THAN_LOG, W2_HIGHER_THAN_LOG }

data class DeductionInput(
    val taxYear: Int,
    val loggedPremium: BigDecimal,
    val filing: Filing,
    /** W-2 box 12, code TT. Null until the worker has a W-2. */
    val w2CodeTT: BigDecimal? = null,
    /** Modified adjusted gross income. Null means below the phase-out. */
    val income: BigDecimal? = null,
    val spousePremium: BigDecimal = BigDecimal.ZERO,
)

data class DeductionResult(
    val deduction: BigDecimal,
    val basis: BigDecimal,
    val cap: BigDecimal,
    val reduction: BigDecimal,
    val note: DeductionNote,
    /** Absolute gap between the W-2 and the log, when both exist. */
    val difference: BigDecimal,
) {
    fun estimatedSaving(bracketPercent: Int): BigDecimal =
        PayEngine.cents(deduction * BigDecimal(bracketPercent).movePointLeft(2))
}

object Deduction {
    private val STEP = BigDecimal(1000)
    private val PER_STEP = BigDecimal(100)

    // 26 USC 225 and the draft 2026 Schedule 1-A. Recheck against the final form.
    private val LAW = DeductionLimits(
        cap = BigDecimal(12_500), capJoint = BigDecimal(25_000),
        phaseOutFrom = BigDecimal(150_000), phaseOutFromJoint = BigDecimal(300_000),
    )
    val LIMITS: Map<Int, DeductionLimits> = mapOf(2026 to LAW, 2027 to LAW, 2028 to LAW)

    fun estimate(input: DeductionInput): DeductionResult {
        val zero = PayEngine.cents(BigDecimal.ZERO)
        val limits = LIMITS[input.taxYear]
            ?: return DeductionResult(zero, zero, zero, zero, DeductionNote.YEAR_NOT_COVERED, zero)
        val joint = input.filing == Filing.JOINT
        val cap = if (joint) limits.capJoint else limits.cap
        val logged = input.loggedPremium
        val w2 = input.w2CodeTT
        val difference = if (w2 == null) zero else PayEngine.cents((logged - w2).abs())
        if (input.filing == Filing.MARRIED_SEPARATE) {
            return DeductionResult(zero, zero, cap, zero, DeductionNote.MUST_FILE_JOINTLY, difference)
        }
        // The W-2 is a ceiling, and so is what was really paid.
        val own = if (w2 == null) logged else logged.min(w2)
        val basis = own + if (joint) input.spousePremium else BigDecimal.ZERO
        val over = ((input.income ?: BigDecimal.ZERO) -
            (if (joint) limits.phaseOutFromJoint else limits.phaseOutFrom)).max(BigDecimal.ZERO)
        val reduction = over.divide(STEP, 0, RoundingMode.DOWN) * PER_STEP
        val note = when {
            w2 == null || w2.compareTo(logged) == 0 -> DeductionNote.NONE
            w2 < logged -> DeductionNote.W2_LOWER_THAN_LOG
            else -> DeductionNote.W2_HIGHER_THAN_LOG
        }
        return DeductionResult(
            deduction = PayEngine.cents((basis.min(cap) - reduction).max(BigDecimal.ZERO)),
            basis = PayEngine.cents(basis),
            cap = cap,
            reduction = PayEngine.cents(reduction),
            note = note,
            difference = difference,
        )
    }
}
