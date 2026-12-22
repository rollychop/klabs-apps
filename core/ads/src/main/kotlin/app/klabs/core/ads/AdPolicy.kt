package app.klabs.core.ads

import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** Limits on full-screen ads. The defaults are explained in docs/ads/PLACEMENT.md. */
data class AdCaps(
    /** Sessions with no full-screen ads after install. */
    val graceSessions: Int = 2,
    /** Time after first launch with no full-screen ads. Both grace limits must pass. */
    val gracePeriod: Duration = 3.days,
    /** Time into a session before an interstitial may show. */
    val sessionWarmUp: Duration = 60.seconds,
    /** Completed user actions between interstitials. AdMob policy sets the floor at 2. */
    val actionsBetweenInterstitials: Int = 3,
    /** Gap after any full-screen ad, including a rewarded one. */
    val minGap: Duration = 10.minutes,
    val interstitialsPerSession: Int = 1,
    val interstitialsPerDay: Int = 2,
    /** How long the app must have been in the background before an app open ad. */
    val appOpenMinAway: Duration = 30.minutes,
    val appOpenMinGap: Duration = 4.hours,
    val appOpensPerDay: Int = 1,
) {
    init {
        require(actionsBetweenInterstitials >= 2) {
            "AdMob allows at most one interstitial per two user actions"
        }
    }
}

/** Everything the policy needs to know. Times are epoch milliseconds. */
data class AdHistory(
    val firstSessionAt: Long? = null,
    val sessions: Int = 0,
    val sessionStartedAt: Long = 0,
    val lastFullScreenAt: Long? = null,
    val lastAppOpenAt: Long? = null,
    val actionsSinceInterstitial: Int = 0,
    val interstitialsThisSession: Int = 0,
    /** Local calendar day the two counters below belong to. */
    val day: Long = 0,
    val interstitialsToday: Int = 0,
    val appOpensToday: Int = 0,
)

enum class AdDecision {
    Show, Grace, WarmUp, TooFewActions, TooSoon, SessionCap, DayCap, NotAwayLongEnough
}

/** Pure rules and state changes for full-screen ads. No Android or SDK types. */
class AdPolicy(private val caps: AdCaps = AdCaps()) {

    fun interstitial(history: AdHistory, now: Long, today: Long): AdDecision {
        val h = history.on(today)
        return when {
            inGrace(h, now) -> AdDecision.Grace
            now - h.sessionStartedAt < caps.sessionWarmUp.inWholeMilliseconds -> AdDecision.WarmUp
            h.interstitialsThisSession >= caps.interstitialsPerSession -> AdDecision.SessionCap
            h.interstitialsToday >= caps.interstitialsPerDay -> AdDecision.DayCap
            h.actionsSinceInterstitial < caps.actionsBetweenInterstitials -> AdDecision.TooFewActions
            within(h.lastFullScreenAt, now, caps.minGap) -> AdDecision.TooSoon
            else -> AdDecision.Show
        }
    }

    fun appOpen(history: AdHistory, now: Long, today: Long, away: Duration): AdDecision {
        val h = history.on(today)
        return when {
            inGrace(h, now) -> AdDecision.Grace
            away < caps.appOpenMinAway -> AdDecision.NotAwayLongEnough
            h.appOpensToday >= caps.appOpensPerDay -> AdDecision.DayCap
            within(h.lastAppOpenAt, now, caps.appOpenMinGap) -> AdDecision.TooSoon
            within(h.lastFullScreenAt, now, caps.minGap) -> AdDecision.TooSoon
            else -> AdDecision.Show
        }
    }

    fun sessionStarted(h: AdHistory, now: Long, today: Long) = h.on(today).copy(
        firstSessionAt = (h.firstSessionAt ?: now).coerceAtMost(now),
        sessions = h.sessions + 1,
        sessionStartedAt = now,
        interstitialsThisSession = 0,
        // A clock moved backwards would otherwise block ads until it caught up.
        lastFullScreenAt = h.lastFullScreenAt?.coerceAtMost(now),
        lastAppOpenAt = h.lastAppOpenAt?.coerceAtMost(now),
    )

    fun actionCompleted(h: AdHistory) =
        h.copy(actionsSinceInterstitial = h.actionsSinceInterstitial + 1)

    fun shown(history: AdHistory, format: AdFormat, now: Long, today: Long): AdHistory {
        val h = history.on(today).copy(lastFullScreenAt = now)
        return when (format) {
            AdFormat.Interstitial -> h.copy(
                actionsSinceInterstitial = 0,
                interstitialsThisSession = h.interstitialsThisSession + 1,
                interstitialsToday = h.interstitialsToday + 1,
            )
            AdFormat.AppOpen -> h.copy(lastAppOpenAt = now, appOpensToday = h.appOpensToday + 1)
            else -> h
        }
    }

    private fun AdHistory.on(today: Long) =
        if (day == today) this else copy(day = today, interstitialsToday = 0, appOpensToday = 0)

    private fun inGrace(h: AdHistory, now: Long) =
        h.sessions <= caps.graceSessions || h.firstSessionAt == null || within(h.firstSessionAt, now, caps.gracePeriod)

    private fun within(at: Long?, now: Long, gap: Duration) =
        at != null && now - at < gap.inWholeMilliseconds
}
