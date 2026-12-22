package app.klabs.starter

import android.app.Application
import app.klabs.core.ads.AdFormat
import app.klabs.core.ads.AdPlacement
import app.klabs.core.ads.AdUnits
import app.klabs.core.ads.AdsConfig
import app.klabs.core.ads.KlabsAds
import app.klabs.core.ads.createKlabsAds
import app.klabs.core.common.AppInfo
import app.klabs.core.common.AppSettings
import app.klabs.core.common.Links

/** Every spot that may show an ad. Read docs/ads/PLACEMENT.md before adding one. */
object Ads {
    val DetailBanner = AdPlacement("detail_banner", AdFormat.Banner)
    val HomeNative = AdPlacement("home_native", AdFormat.Native)
}

/** Holds the few objects the whole app shares. */
class App : Application() {
    val settings by lazy { AppSettings(this) }
    val info by lazy {
        AppInfo(
            name = getString(R.string.app_name),
            playId = BuildConfig.APPLICATION_ID.removeSuffix(".debug"),
            versionName = BuildConfig.VERSION_NAME,
            privacyUrl = getString(R.string.privacy_url),
            supportEmail = getString(R.string.support_email),
        )
    }
    val links by lazy { Links(this, info) }
    lateinit var ads: KlabsAds
        private set

    override fun onCreate() {
        super.onCreate()
        ads = createKlabsAds(
            this,
            enabled = BuildConfig.ADS_ENABLED,
            config = AdsConfig(
                units = AdUnits(
                    banner = BuildConfig.ADMOB_BANNER_ID,
                    native = BuildConfig.ADMOB_NATIVE_ID,
                    interstitial = BuildConfig.ADMOB_INTERSTITIAL_ID,
                ),
            ),
        )
    }
}
