package app.klabs.core.ads

enum class AdFormat { Banner, Native, Interstitial, AppOpen, Rewarded }

/** One named spot in an app where an ad may appear. The [id] reaches [AdsConfig.onRevenue]. */
data class AdPlacement(val id: String, val format: AdFormat)

/** Ad unit per format, from the app's BuildConfig. A null or blank unit turns that format off. */
data class AdUnits(
    val banner: String? = null,
    val native: String? = null,
    val interstitial: String? = null,
    val appOpen: String? = null,
    val rewarded: String? = null,
) {
    fun forFormat(format: AdFormat): String? = when (format) {
        AdFormat.Banner -> banner
        AdFormat.Native -> native
        AdFormat.Interstitial -> interstitial
        AdFormat.AppOpen -> appOpen
        AdFormat.Rewarded -> rewarded
    }?.takeIf { it.isNotBlank() }

    companion object {
        /** Google's public test units. They always fill and never earn. */
        val Test = AdUnits(
            banner = "ca-app-pub-3940256099942544/9214589741",
            native = "ca-app-pub-3940256099942544/2247696110",
            interstitial = "ca-app-pub-3940256099942544/1033173712",
            appOpen = "ca-app-pub-3940256099942544/9257395921",
            rewarded = "ca-app-pub-3940256099942544/5224354917",
        )
    }
}

/** Who the app is for. Forwarded to Google with every request. Do not use for child-directed apps. */
enum class AdAudience { General, Teen }

/** What one impression earned, for the app's own analytics. */
data class AdRevenue(
    val placement: AdPlacement,
    val valueMicros: Long,
    val currency: String,
    val precise: Boolean,
)

data class AdsConfig(
    val units: AdUnits = AdUnits.Test,
    val caps: AdCaps = AdCaps(),
    val audience: AdAudience = AdAudience.General,
    /** App open ads are opt-in per app; see docs/ads/PLACEMENT.md. */
    val appOpenPlacement: AdPlacement? = null,
    val onRevenue: (AdRevenue) -> Unit = {},
) {
    init {
        require(appOpenPlacement == null || appOpenPlacement.format == AdFormat.AppOpen)
    }

    /** The unit to request, or null when the format is off for this app. */
    internal fun unitFor(placement: AdPlacement, debuggable: Boolean): String? {
        val real = units.forFormat(placement.format) ?: return null
        // Requesting real ads from a development build risks an invalid-traffic ban.
        return if (debuggable) AdUnits.Test.forFormat(placement.format) else real
    }
}
