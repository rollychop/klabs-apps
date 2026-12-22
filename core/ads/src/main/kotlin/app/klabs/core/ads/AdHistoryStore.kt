package app.klabs.core.ads

import android.content.Context
import androidx.core.content.edit

/** Keeps [AdHistory] and the ads-removed flag across restarts. */
internal class AdHistoryStore(context: Context) {
    private val prefs = context.getSharedPreferences("klabs_ads", Context.MODE_PRIVATE)

    var adsRemoved: Boolean
        get() = prefs.getBoolean("removed", false)
        set(value) = prefs.edit { putBoolean("removed", value) }

    fun load() = AdHistory(
        firstSessionAt = prefs.getLong("firstSessionAt", -1).takeIf { it >= 0 },
        sessions = prefs.getInt("sessions", 0),
        sessionStartedAt = prefs.getLong("sessionStartedAt", 0),
        lastFullScreenAt = prefs.getLong("lastFullScreenAt", -1).takeIf { it >= 0 },
        lastAppOpenAt = prefs.getLong("lastAppOpenAt", -1).takeIf { it >= 0 },
        actionsSinceInterstitial = prefs.getInt("actions", 0),
        interstitialsThisSession = prefs.getInt("interSession", 0),
        day = prefs.getLong("day", 0),
        interstitialsToday = prefs.getInt("interDay", 0),
        appOpensToday = prefs.getInt("openDay", 0),
    )

    fun save(h: AdHistory) = prefs.edit {
        putLong("firstSessionAt", h.firstSessionAt ?: -1)
        putInt("sessions", h.sessions)
        putLong("sessionStartedAt", h.sessionStartedAt)
        putLong("lastFullScreenAt", h.lastFullScreenAt ?: -1)
        putLong("lastAppOpenAt", h.lastAppOpenAt ?: -1)
        putInt("actions", h.actionsSinceInterstitial)
        putInt("interSession", h.interstitialsThisSession)
        putLong("day", h.day)
        putInt("interDay", h.interstitialsToday)
        putInt("openDay", h.appOpensToday)
    }
}
