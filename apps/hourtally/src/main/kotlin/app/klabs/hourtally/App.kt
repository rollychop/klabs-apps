package app.klabs.hourtally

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
import app.klabs.core.common.ReviewPrompt
import app.klabs.hourtally.data.HourDatabase
import app.klabs.hourtally.data.HourRepository
import app.klabs.hourtally.data.PrefsStore
import app.klabs.hourtally.reminder.Reminder

/** Every spot that may show an ad. The rules and the reasons are in docs/ads/PLACEMENT.md. */
object Ads {
    val PeriodBanner = AdPlacement("period_banner", AdFormat.Banner)
    val HistoryNative = AdPlacement("history_native", AdFormat.Native)
    val DeductionNative = AdPlacement("deduction_native", AdFormat.Native)
    val ExportDone = AdPlacement("export_interstitial", AdFormat.Interstitial)
    val W2Done = AdPlacement("w2_interstitial", AdFormat.Interstitial)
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
    val review by lazy { ReviewPrompt(this) }
    val reminder by lazy { Reminder(this) }
    val repository by lazy { HourRepository(HourDatabase.open(this).dao(), PrefsStore(this)) }

    /** Tests put a fake here before the activity starts. */
    lateinit var ads: KlabsAds
        internal set

    override fun onCreate() {
        super.onCreate()
        ads = newAds()
    }

    /** What the installed app uses: Google's ads on a device. */
    internal fun newAds() = createKlabsAds(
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
