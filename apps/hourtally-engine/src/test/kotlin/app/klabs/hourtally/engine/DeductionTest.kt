package app.klabs.hourtally.engine

import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal

class DeductionTest {
    private fun run(q: Int, filing: Filing, income: Int, tt: Int? = null, year: Int = 2026) = Deduction.estimate(
        DeductionInput(year, BigDecimal(q), filing, tt?.let(::BigDecimal), BigDecimal(income)),
    )

    private fun amount(expected: String, r: DeductionResult) = assertEquals(BigDecimal(expected), r.deduction)

    @Test fun d1() = run(3120, Filing.SINGLE, 60_000).let {
        amount("3120.00", it)
        assertEquals(BigDecimal("374.40"), it.estimatedSaving(12))
    }
    @Test fun d2_cap() = amount("12500.00", run(15_000, Filing.SINGLE, 100_000))
    @Test fun d3_floor() = amount("3800.00", run(5_000, Filing.SINGLE, 162_900))
    @Test fun d4() = amount("5000.00", run(5_000, Filing.SINGLE, 150_999))
    @Test fun d5_joint() = amount("24000.00", run(30_000, Filing.JOINT, 310_000))
    @Test fun d6() = amount("0.00", run(12_500, Filing.SINGLE, 275_000))
    @Test fun d7() = run(4_000, Filing.MARRIED_SEPARATE, 60_000).let {
        amount("0.00", it)
        assertEquals(DeductionNote.MUST_FILE_JOINTLY, it.note)
    }
    @Test fun d8_w2Lower() = run(4_600, Filing.SINGLE, 60_000, tt = 4_000).let {
        amount("4000.00", it)
        assertEquals(DeductionNote.W2_LOWER_THAN_LOG, it.note)
        assertEquals(BigDecimal("600.00"), it.difference)
    }
    @Test fun d9_w2Higher() = run(4_600, Filing.SINGLE, 60_000, tt = 5_000).let {
        amount("4600.00", it)
        assertEquals(DeductionNote.W2_HIGHER_THAN_LOG, it.note)
    }
    @Test fun d10_afterLaw() = run(4_000, Filing.SINGLE, 60_000, year = 2029).let {
        amount("0.00", it)
        assertEquals(DeductionNote.YEAR_NOT_COVERED, it.note)
    }
    @Test fun spouseCountsOnlyWhenJoint() {
        val input = DeductionInput(2026, BigDecimal(1_000), Filing.JOINT, spousePremium = BigDecimal(500))
        amount("1500.00", Deduction.estimate(input))
        amount("1000.00", Deduction.estimate(input.copy(filing = Filing.SINGLE)))
    }
}
