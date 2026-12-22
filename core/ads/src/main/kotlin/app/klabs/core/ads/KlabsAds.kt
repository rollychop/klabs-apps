package app.klabs.core.ads

import android.app.Activity
import android.app.Application
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class AdsState(
    /** Consent allows ads, the SDK is running, and the user has not removed ads. */
    val canShowAds: Boolean = false,
    /** Show a "Privacy options" row in Settings while this is true. */
    val privacyOptionsRequired: Boolean = false,
    val rewardedReady: Boolean = false,
    /** An app open ad is covering the app; content and other ads must be hidden. */
    val appOpenShowing: Boolean = false,
)

/** The only ads API that apps use. All calls and callbacks are on the main thread. */
interface KlabsAds {
    val state: StateFlow<AdsState>

    /**
     * Ask for consent if needed, then start ads. Call from the main activity's onCreate.
     *
     * Every activity must call enableEdgeToEdge() before super.onCreate(). super.onCreate() tells the
     * ads SDK about the activity, and the SDK then asks for its window on a background thread. If the
     * window isn't built by then, two threads build it at once and the launch can crash.
     */
    fun start(activity: Activity)

    /** Turn every ad off for good, for example after a purchase. */
    fun setAdsRemoved(removed: Boolean)

    /** Count a finished user action, such as saving an entry. Paces interstitials. */
    fun recordAction()

    /** Start loading full-screen ads; call on entering a screen that can lead to [placements]. */
    fun preload(vararg placements: AdPlacement)

    /**
     * Show an interstitial if one is ready and the caps allow it, then call [onDone] exactly
     * once. Never waits for a load, so navigate inside [onDone].
     */
    fun maybeShowInterstitial(activity: Activity, placement: AdPlacement, onDone: () -> Unit)

    /** Show an ad the user asked for. [onResult] receives true if they earned the reward. */
    fun showRewarded(activity: Activity, placement: AdPlacement, onResult: (Boolean) -> Unit)

    /** Call when the app is opened for a quick task (widget, notification, shortcut). */
    fun skipNextAppOpen()

    fun showPrivacyOptions(activity: Activity, onDone: () -> Unit = {})

    /** Rendering hooks for [KlabsBanner] and [KlabsNativeCard]; apps call those instead. */
    @Composable
    fun BannerContent(placement: AdPlacement, modifier: Modifier)

    @Composable
    fun NativeContent(placement: AdPlacement, modifier: Modifier)
}

/**
 * The app's single ads instance; call from Application.onCreate. Pass BuildConfig.ADS_ENABLED as
 * [enabled]: a release build without real AdMob ids then runs with no ads at all.
 */
fun createKlabsAds(app: Application, enabled: Boolean, config: AdsConfig): KlabsAds =
    when {
        !enabled -> FakeAds(showPlaceholders = false)
        // JVM tests can't run the ads SDK, so journeys show placeholders at real ad size.
        Build.FINGERPRINT == "robolectric" -> FakeAds()
        else -> GoogleAds(app, config)
    }

/** Defaults to no ads, so previews and tests need no setup. */
val LocalKlabsAds = staticCompositionLocalOf<KlabsAds> { FakeAds(showPlaceholders = false) }

/**
 * Stand-in for previews, screenshots and end-to-end tests. Never touches the network. Draws
 * placeholders at real ad size when [showPlaceholders] is true, and records full-screen requests.
 */
class FakeAds(
    showPlaceholders: Boolean = true,
    private val earnsReward: Boolean = true,
) : KlabsAds {
    private val _state = MutableStateFlow(AdsState(canShowAds = showPlaceholders, rewardedReady = showPlaceholders))
    override val state = _state.asStateFlow()

    var actions = 0
        private set
    val interstitialRequests = mutableListOf<String>()
    val rewardedRequests = mutableListOf<String>()

    override fun start(activity: Activity) = Unit
    override fun setAdsRemoved(removed: Boolean) =
        _state.update { it.copy(canShowAds = !removed, rewardedReady = !removed) }

    override fun recordAction() { actions++ }
    override fun preload(vararg placements: AdPlacement) = Unit

    override fun maybeShowInterstitial(activity: Activity, placement: AdPlacement, onDone: () -> Unit) {
        interstitialRequests += placement.id
        onDone()
    }

    override fun showRewarded(activity: Activity, placement: AdPlacement, onResult: (Boolean) -> Unit) {
        rewardedRequests += placement.id
        onResult(earnsReward)
    }

    override fun skipNextAppOpen() = Unit
    override fun showPrivacyOptions(activity: Activity, onDone: () -> Unit) = onDone()

    @Composable
    override fun BannerContent(placement: AdPlacement, modifier: Modifier) =
        AdPlaceholder("Test banner", modifier)

    @Composable
    override fun NativeContent(placement: AdPlacement, modifier: Modifier) =
        AdPlaceholder("Test native ad", modifier)
}
