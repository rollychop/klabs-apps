package app.klabs.core.common

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewPolicyTest {
    private val day = 24 * 60 * 60 * 1000L
    private val now = 1000 * day
    private val policy = ReviewPolicy(minGoodMoments = 5, minDaysInstalled = 3, daysBetweenAsks = 90)

    @Test fun `asks after enough good moments and days`() = assertTrue(policy.shouldAsk(5, now - 3 * day, null, now))

    @Test fun `waits for enough good moments`() = assertFalse(policy.shouldAsk(4, now - 30 * day, null, now))

    @Test fun `waits a few days after install`() = assertFalse(policy.shouldAsk(50, now - 3 * day + 1, null, now))

    @Test fun `asks again only after the gap`() {
        assertFalse(policy.shouldAsk(9, 0, now - 90 * day + 1, now))
        assertTrue(policy.shouldAsk(9, 0, now - 90 * day, now))
    }

    @Test fun `a clock set back never triggers an early ask`() = assertFalse(policy.shouldAsk(9, 0, now + day, now))
}
