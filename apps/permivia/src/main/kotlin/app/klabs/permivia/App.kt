package app.klabs.permivia

import android.app.Application
import app.klabs.core.ads.AdAudience
import app.klabs.core.ads.AdCaps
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
import app.klabs.permivia.engine.QuestionBank
import kotlin.time.Duration

/** Every spot that may show an ad. None is on a question. See docs/ads/PLACEMENT.md. */
object Ads {
    val TopicsNative = AdPlacement("topics_native", AdFormat.Native)
    val ResultNative = AdPlacement("result_native", AdFormat.Native)
    val ReviewBanner = AdPlacement("review_banner", AdFormat.Banner)
    val SetFinished = AdPlacement("set_finished_interstitial", AdFormat.Interstitial)
}

/** Holds the few objects the whole app shares. */
class App : Application() {
    val settings by lazy { AppSettings(this) }
    val study by lazy { StudyStore(this) }
    val bank by lazy { QuestionBank.load() }
    val reviewPrompt by lazy { ReviewPrompt(this) }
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
                // People study for a few days and leave, so the usual three-day wait would mean no ads at all.
                caps = AdCaps(graceSessions = 1, gracePeriod = Duration.ZERO),
                // Learners start at 15. Everyone gets the teen treatment, so nobody is asked their age.
                audience = AdAudience.Teen,
            ),
        )
    }
}
