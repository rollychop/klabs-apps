package app.klabs.core.ads

import android.app.Activity
import android.app.Application
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.facebook.ads.AdSettings
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import com.google.android.libraries.ads.mobile.sdk.appopen.AppOpenAd
import com.google.android.libraries.ads.mobile.sdk.appopen.AppOpenAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AdValue
import com.google.android.libraries.ads.mobile.sdk.common.AgeRestrictedTreatment
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.common.PrecisionType
import com.google.android.libraries.ads.mobile.sdk.common.RequestConfiguration
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAd
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAd
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdLoader
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdLoaderCallback
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdRequest
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAd
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAdEventCallback
import com.google.android.ump.ConsentInformation.PrivacyOptionsRequirementStatus
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import java.time.LocalDate
import kotlin.concurrent.thread
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** AdMob implementation. */
internal class GoogleAds(private val app: Application, internal val config: AdsConfig) : KlabsAds {
    internal val debuggable = app.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
    private val main = Handler(Looper.getMainLooper())
    private val store = AdHistoryStore(app)
    private val policy = AdPolicy(config.caps)
    private val consent = UserMessagingPlatform.getConsentInformation(app)
    private var history = store.load()
    private var initStarted = false
    private var sdkReady = false
    private var fullScreenBusy = false
    private var skipAppOpen = false
    private var backgroundedAt: Long? = null
    private var resumed: Activity? = null

    private val _state = MutableStateFlow(AdsState())
    override val state = _state.asStateFlow()

    private val interstitials = mutableMapOf<String, ReadyAd<InterstitialAd>>()
    private val rewardeds = mutableMapOf<String, ReadyAd<RewardedAd>>()
    private val natives = mutableMapOf<String, ReadyAd<NativeAd>>()
    private val appOpen = config.appOpenPlacement?.let { p ->
        ReadyAd<AppOpenAd>(4.hours, ::uptime) { ok, fail -> loadAppOpen(p, ok, fail) }
    }

    init {
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) = onForeground()
            override fun onStop(owner: LifecycleOwner) {
                backgroundedAt = uptime()
                skipAppOpen = false
            }
        })
        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            // Started comes before the process-level onStart, which needs this activity.
            override fun onActivityStarted(activity: Activity) { resumed = activity }
            override fun onActivityResumed(activity: Activity) { resumed = activity }
            override fun onActivityStopped(activity: Activity) { if (resumed === activity) resumed = null }
            override fun onActivityCreated(activity: Activity, state: Bundle?) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, state: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
    }

    override fun start(activity: Activity) {
        val params = ConsentRequestParameters.Builder().build()
        consent.requestConsentInfoUpdate(
            activity,
            params,
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { error ->
                    error?.let { Log.w(TAG, "Consent form: ${it.message}") }
                    onConsentKnown()
                }
            },
            { error ->
                Log.w(TAG, "Consent update: ${error.message}")
                onConsentKnown()
            },
        )
        // Consent from an earlier launch is enough to start without waiting for the network.
        onConsentKnown()
    }

    private fun onConsentKnown() {
        if (consent.canRequestAds() && !store.adsRemoved && !initStarted) {
            initStarted = true
            // Starting the SDK is heavy, so let the first screen appear before it.
            Looper.getMainLooper().queue.addIdleHandler {
                initialize()
                false
            }
        }
        refreshState()
    }

    private fun initialize() {
        thread(name = "ads-init") {
            val sdk = InitializationConfig.Builder(admobAppId())
                .setRequestConfiguration(requestConfiguration())
            if (app.resources.getBoolean(R.bool.klabs_meta_ads) && metaAllowed(app)) {
                // Must come before the SDK starts, so that Meta's part of every ad request carries it.
                limitMetaDataUse()
            } else {
                // Meta is the only partner. Agreeing or refusing later counts from the next launch.
                // With meta=false in ads.properties its classes aren't in the app, so nothing here may touch them.
                sdk.disableMediationAdapterInitialization()
            }
            // An ad request sent before Meta's adapter is ready goes out without Meta's bid.
            MobileAds.initialize(app, sdk.build()) { onMain(::onSdkReady) }
            main.postDelayed(::onSdkReady, PARTNER_WAIT.inWholeMilliseconds)
        }
    }

    /** Runs when every ad partner is ready, or after [PARTNER_WAIT] if one is slow. */
    private fun onSdkReady() {
        if (sdkReady) return
        sdkReady = true
        refreshState()
        appOpen?.prepare()
    }

    /**
     * Meta's Limited Data Use. The zeros let Meta work out the location, and it applies the limits only in
     * US states with a privacy law. Meta doesn't document reading the choice saved by Google's consent form,
     * so this is on for everyone rather than only after an opt-out.
     */
    private fun limitMetaDataUse() = AdSettings.setDataProcessingOptions(arrayOf("LDU"), 0, 0)

    private fun refreshState() {
        val can = sdkReady && consent.canRequestAds() && !store.adsRemoved
        if (!can) (listOfNotNull(appOpen) + interstitials.values + rewardeds.values + natives.values).forEach { it.clear() }
        _state.update {
            it.copy(
                canShowAds = can,
                privacyOptionsRequired =
                    consent.privacyOptionsRequirementStatus == PrivacyOptionsRequirementStatus.REQUIRED,
                rewardedReady = can && rewardeds.values.any { r -> r.isReady },
            )
        }
    }

    override fun setAdsRemoved(removed: Boolean) {
        store.adsRemoved = removed
        onConsentKnown()
    }

    override fun recordAction() {
        updateHistory(policy.actionCompleted(history))
    }

    override fun preload(vararg placements: AdPlacement) {
        if (!_state.value.canShowAds) return
        placements.forEach {
            when (it.format) {
                AdFormat.Interstitial -> interstitial(it).prepare()
                AdFormat.Rewarded -> rewarded(it).prepare(::refreshState)
                else -> Unit
            }
        }
    }

    override fun maybeShowInterstitial(activity: Activity, placement: AdPlacement, onDone: () -> Unit) {
        require(placement.format == AdFormat.Interstitial)
        val slot = interstitial(placement)
        val decision = policy.interstitial(history, now(), today())
        val ad = if (decision == AdDecision.Show && canStartFullScreen(activity)) slot.take() else null
        Log.d(TAG, "Interstitial ${placement.id}: $decision, ready=${ad != null}")
        if (ad == null) {
            if (_state.value.canShowAds) slot.prepare()
            onDone()
            return
        }
        fullScreenBusy = true
        val finish = once { fullScreenBusy = false; onDone() }
        ad.adEventCallback = object : InterstitialAdEventCallback {
            override fun onAdShowedFullScreenContent() = onMain { markShown(AdFormat.Interstitial) }
            override fun onAdDismissedFullScreenContent() = onMain(finish)
            override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) = onMain(finish)
            override fun onAdPaid(value: AdValue) = reportPaid(placement, value)
        }
        ad.show(activity)
    }

    override fun showRewarded(activity: Activity, placement: AdPlacement, onResult: (Boolean) -> Unit) {
        require(placement.format == AdFormat.Rewarded)
        val slot = rewarded(placement)
        val ad = if (canStartFullScreen(activity)) slot.take() else null
        if (ad == null) {
            if (_state.value.canShowAds) slot.prepare(::refreshState)
            onResult(false)
            return
        }
        fullScreenBusy = true
        var earned = false
        val finish = once {
            fullScreenBusy = false
            onResult(earned)
            if (_state.value.canShowAds) slot.prepare(::refreshState)
            refreshState()
        }
        ad.adEventCallback = object : RewardedAdEventCallback {
            override fun onAdShowedFullScreenContent() = onMain { markShown(AdFormat.Rewarded) }
            override fun onAdDismissedFullScreenContent() = onMain(finish)
            override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) = onMain(finish)
            override fun onAdPaid(value: AdValue) = reportPaid(placement, value)
        }
        ad.show(activity) { onMain { earned = true } }
    }

    override fun skipNextAppOpen() { skipAppOpen = true }

    override fun showPrivacyOptions(activity: Activity, onDone: () -> Unit) =
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { error ->
            error?.let { Log.w(TAG, "Privacy options: ${it.message}") }
            onConsentKnown()
            onDone()
        }

    private fun onForeground() {
        val away = backgroundedAt?.let { (uptime() - it).milliseconds }
        backgroundedAt = null
        // Closing a full-screen ad or a short app switch is not a new session.
        if (away == null || away >= SESSION_GAP) {
            updateHistory(policy.sessionStarted(history, now(), today()))
        }
        val activity = resumed
        val placement = config.appOpenPlacement
        if (away == null || activity == null || placement == null || appOpen == null) return
        val decision = policy.appOpen(history, now(), today(), away)
        if (decision != AdDecision.Show) {
            if (_state.value.canShowAds) appOpen.prepare()
            return
        }
        // The new intent that calls skipNextAppOpen() is delivered after onStart, so the choice
        // waits for the next frame. The cover hides content meanwhile.
        if (!canStartFullScreen(activity) || !appOpen.isReady) {
            if (_state.value.canShowAds) appOpen.prepare()
            return
        }
        _state.update { it.copy(appOpenShowing = true) }
        main.post { showAppOpen(activity, placement, appOpen) }
    }

    private fun showAppOpen(activity: Activity, placement: AdPlacement, slot: ReadyAd<AppOpenAd>) {
        val skip = skipAppOpen
        skipAppOpen = false
        val ad = if (!skip && canStartFullScreen(activity)) slot.take() else null
        if (ad == null) {
            _state.update { it.copy(appOpenShowing = false) }
            return
        }
        fullScreenBusy = true
        val finish = once {
            fullScreenBusy = false
            _state.update { it.copy(appOpenShowing = false) }
            if (_state.value.canShowAds) slot.prepare()
        }
        ad.adEventCallback = object : AppOpenAdEventCallback {
            override fun onAdShowedFullScreenContent() = onMain { markShown(AdFormat.AppOpen) }
            override fun onAdDismissedFullScreenContent() = onMain(finish)
            override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) = onMain(finish)
            override fun onAdPaid(value: AdValue) = reportPaid(placement, value)
        }
        ad.show(activity)
    }

    private fun canStartFullScreen(activity: Activity) =
        _state.value.canShowAds && !fullScreenBusy && !activity.isFinishing && !activity.isDestroyed

    private fun markShown(format: AdFormat) = updateHistory(policy.shown(history, format, now(), today()))

    private fun updateHistory(new: AdHistory) {
        history = new
        store.save(new)
    }

    private fun interstitial(p: AdPlacement) = interstitials.getOrPut(p.id) {
        ReadyAd(55.minutes, ::uptime) { ok, fail ->
            val unit = unitFor(p) ?: return@ReadyAd fail()
            InterstitialAd.load(AdRequest.Builder(unit).build(), loadCallback(p, ok, fail))
        }
    }

    private fun rewarded(p: AdPlacement) = rewardeds.getOrPut(p.id) {
        ReadyAd(55.minutes, ::uptime) { ok, fail ->
            val unit = unitFor(p) ?: return@ReadyAd fail()
            RewardedAd.load(AdRequest.Builder(unit).build(), loadCallback(p, ok, fail))
        }
    }

    private fun loadAppOpen(p: AdPlacement, ok: (AppOpenAd) -> Unit, fail: () -> Unit) {
        val unit = unitFor(p) ?: return fail()
        AppOpenAd.load(AdRequest.Builder(unit).build(), loadCallback(p, ok, fail))
    }

    /** Kept per placement so scrolling a list does not request a new ad each time. */
    internal fun nativeSlot(p: AdPlacement) = natives.getOrPut(p.id) {
        ReadyAd(55.minutes, ::uptime, NativeAd::destroy) { ok, fail ->
            val unit = unitFor(p) ?: return@ReadyAd fail()
            val request = NativeAdRequest.Builder(unit, listOf(NativeAd.NativeAdType.NATIVE)).build()
            NativeAdLoader.load(request, object : NativeAdLoaderCallback {
                override fun onNativeAdLoaded(nativeAd: NativeAd) = onMain { ok(nativeAd) }
                override fun onAdFailedToLoad(adError: LoadAdError) = onMain { failed(p, adError); fail() }
            })
        }
    }

    internal fun unitFor(p: AdPlacement) = config.unitFor(p, debuggable)

    private fun <T> loadCallback(p: AdPlacement, ok: (T) -> Unit, fail: () -> Unit) =
        object : AdLoadCallback<T> {
            override fun onAdLoaded(ad: T) = onMain { ok(ad) }
            override fun onAdFailedToLoad(adError: LoadAdError) = onMain { failed(p, adError); fail() }
        }

    internal fun failed(p: AdPlacement, error: LoadAdError) {
        Log.d(TAG, "No ad for ${p.id}: ${error.code} ${error.message}")
    }

    internal fun reportPaid(p: AdPlacement, value: AdValue) = onMain {
        config.onRevenue(
            AdRevenue(p, value.valueMicros, value.currencyCode, value.precisionType == PrecisionType.PRECISE),
        )
    }

    /** The SDK may call back on a background thread. */
    internal fun onMain(block: () -> Unit) { main.post(block) }

    private fun requestConfiguration() = RequestConfiguration.Builder()
        .setAgeRestrictedTreatment(
            when (config.audience) {
                AdAudience.General -> AgeRestrictedTreatment.UNSPECIFIED
                AdAudience.Teen -> AgeRestrictedTreatment.TEEN
            },
        )
        .setMaxAdContentRating(
            when (config.audience) {
                AdAudience.General -> RequestConfiguration.MaxAdContentRating.MAX_AD_CONTENT_RATING_PG
                AdAudience.Teen -> RequestConfiguration.MaxAdContentRating.MAX_AD_CONTENT_RATING_G
            },
        )
        .build()

    private fun admobAppId(): String {
        val info = app.packageManager.getApplicationInfo(app.packageName, PackageManager.GET_META_DATA)
        return requireNotNull(info.metaData?.getString("com.google.android.gms.ads.APPLICATION_ID"))
    }

    private fun now() = System.currentTimeMillis()
    private fun uptime() = SystemClock.elapsedRealtime()
    private fun today() = LocalDate.now().toEpochDay()

    @Composable
    override fun BannerContent(placement: AdPlacement, modifier: Modifier) =
        GoogleBanner(this, placement, modifier)

    @Composable
    override fun NativeContent(placement: AdPlacement, modifier: Modifier) =
        GoogleNativeCard(this, placement, modifier)

    private companion object {
        const val TAG = "KlabsAds"
        val SESSION_GAP = 30.minutes
        val PARTNER_WAIT = 10.seconds
    }
}

private fun once(block: () -> Unit): () -> Unit {
    var done = false
    return { if (!done) { done = true; block() } }
}
