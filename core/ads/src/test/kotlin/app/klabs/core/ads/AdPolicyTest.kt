package app.klabs.core.ads

import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class AdPolicyTest {
    private val policy = AdPolicy()
    private val now = 100.days.inWholeMilliseconds
    private val today = 100L

    /** A settled user, well past every limit. */
    private val ready = AdHistory(
        firstSessionAt = now - 30.days.inWholeMilliseconds,
        sessions = 10,
        sessionStartedAt = now - 5.minutes.inWholeMilliseconds,
        actionsSinceInterstitial = 3,
        day = today,
    )

    private fun inter(h: AdHistory, at: Long = now, day: Long = today) = policy.interstitial(h, at, day)
    private fun open(h: AdHistory, away: kotlin.time.Duration = 2.hours) = policy.appOpen(h, now, today, away)

    @Test fun settledUserSeesAds() {
        assertEquals(AdDecision.Show, inter(ready))
        assertEquals(AdDecision.Show, open(ready))
    }

    @Test fun newUsersAreLeftAlone() {
        assertEquals(AdDecision.Grace, inter(ready.copy(sessions = 2)))
        assertEquals(AdDecision.Grace, open(ready.copy(sessions = 2)))
        val twoDays = ready.copy(firstSessionAt = now - 2.days.inWholeMilliseconds)
        assertEquals(AdDecision.Grace, inter(twoDays))
        assertEquals(AdDecision.Grace, open(twoDays))
        assertEquals(AdDecision.Grace, inter(AdHistory()))
    }

    @Test fun interstitialWaitsForWarmUpAndActions() {
        assertEquals(AdDecision.WarmUp, inter(ready.copy(sessionStartedAt = now - 59.seconds.inWholeMilliseconds)))
        assertEquals(AdDecision.TooFewActions, inter(ready.copy(actionsSinceInterstitial = 2)))
    }

    @Test fun interstitialNeverRepeatsInASessionOrPastTheDailyCap() {
        val shown = policy.shown(ready, AdFormat.Interstitial, now, today)
        assertEquals(AdDecision.SessionCap, inter(shown))

        var h = shown
        var at = now
        repeat(2) {
            at += 1.hours.inWholeMilliseconds
            h = policy.sessionStarted(h, at, today)
            repeat(3) { h = policy.actionCompleted(h) }
            at += 5.minutes.inWholeMilliseconds
            if (it == 0) {
                assertEquals(AdDecision.Show, inter(h, at))
                h = policy.shown(h, AdFormat.Interstitial, at, today)
            }
        }
        assertEquals(AdDecision.DayCap, inter(h, at))
        assertEquals(AdDecision.Show, inter(h, at, today + 1))
    }

    @Test fun fullScreenAdsKeepTheirDistance() {
        val afterReward = policy.shown(ready, AdFormat.Rewarded, now - 9.minutes.inWholeMilliseconds, today)
        assertEquals(AdDecision.TooSoon, inter(afterReward))
        assertEquals(AdDecision.TooSoon, open(afterReward))
        assertEquals(AdDecision.Show, inter(afterReward, now + 1.minutes.inWholeMilliseconds))
    }

    @Test fun appOpenNeedsARealAbsence() {
        assertEquals(AdDecision.NotAwayLongEnough, open(ready, away = 29.minutes))
    }

    @Test fun appOpenGapHoldsAcrossMidnight() {
        val late = policy.shown(ready, AdFormat.AppOpen, now - 3.hours.inWholeMilliseconds, today - 1)
        assertEquals(AdDecision.TooSoon, open(late))
        assertEquals(AdDecision.DayCap, open(late.copy(day = today)))
    }

    @Test fun clockMovedBackDoesNotBlockAdsForever() {
        val future = ready.copy(
            firstSessionAt = now + 300.days.inWholeMilliseconds,
            lastFullScreenAt = now + 300.days.inWholeMilliseconds,
        )
        val h = policy.sessionStarted(future, now, today)
        assertEquals(now, h.lastFullScreenAt)
        assertEquals(now, h.firstSessionAt)
    }

    @Test fun capsCannotBreakGooglesActionRule() {
        assertThrows(IllegalArgumentException::class.java) { AdCaps(actionsBetweenInterstitials = 1) }
    }
}
