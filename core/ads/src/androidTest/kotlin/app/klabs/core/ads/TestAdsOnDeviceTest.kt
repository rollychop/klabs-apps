package app.klabs.core.ads

import android.accessibilityservice.AccessibilityService
import android.app.Activity
import android.graphics.Bitmap
import android.os.ParcelFileDescriptor
import android.os.Process
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import com.google.android.libraries.ads.mobile.sdk.banner.AdView
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.common.RequestConfiguration
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAd
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdLoader
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdLoaderCallback
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdRequest
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Loads Google's real test ads. Needs a device with Play services and a network. */
@RunWith(AndroidJUnit4::class)
class TestAdsOnDeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Before fun hideSystemDialogs() {
        // First-use tips and "isn't responding" dialogs from a slow emulator cover the app and take Back.
        shell("settings put secure immersive_mode_confirmations confirmed")
        shell("settings put global hide_error_dialogs 1")
    }

    // TEMPORARY: which request gets a native test ad.
    @Test fun zNativeFillDiagnosis() = withAds { _ ->
        val results = java.util.concurrent.ConcurrentLinkedQueue<String>()
        val ratings = listOf(
            RequestConfiguration.MaxAdContentRating.MAX_AD_CONTENT_RATING_PG,
            RequestConfiguration.MaxAdContentRating.MAX_AD_CONTENT_RATING_T,
            RequestConfiguration.MaxAdContentRating.MAX_AD_CONTENT_RATING_UNSPECIFIED,
        )
        for (rating in ratings) for (unit in listOf("2247696110", "1044960115")) {
            MobileAds.setRequestConfiguration(RequestConfiguration.Builder().setMaxAdContentRating(rating).build())
            val latch = java.util.concurrent.CountDownLatch(1)
            NativeAdLoader.load(
                NativeAdRequest.Builder("ca-app-pub-3940256099942544/$unit", listOf(NativeAd.NativeAdType.NATIVE)).build(),
                object : NativeAdLoaderCallback {
                    override fun onNativeAdLoaded(nativeAd: NativeAd) { results += "$rating $unit OK ${nativeAd.headline}"; latch.countDown() }
                    override fun onAdFailedToLoad(adError: LoadAdError) { results += "$rating $unit ${adError.code}"; latch.countDown() }
                },
            )
            latch.await(20, java.util.concurrent.TimeUnit.SECONDS)
        }
        throw AssertionError("DIAGNOSIS " + results.joinToString(" | "))
    }

    @Test fun nativeCardShows() = withAds { scenario ->
        waitFor("native card") {
            scenario.read { a -> a.views().filterIsInstance<NativeCardView>().any { card -> card.headline().isNotBlank() } }
        }
        SystemClock.sleep(2_000) // The creative draws a moment after it loads.
        screenshot("native")
    }

    @Test fun bannerShows() = withAds { scenario ->
        waitFor("banner") {
            scenario.read { a -> a.views().filterIsInstance<AdView>().any { it.getBannerAd() != null } }
        }
        SystemClock.sleep(2_000)
        screenshot("banner")
    }

    @Test fun interstitialShowsAndTheUserGetsBack() = withAds { scenario ->
        scenario.onActivity { it.ads.preload(TestInterstitial) }
        // Each request before the preload finishes returns at once, so ask until one really shows.
        val closed = AtomicInteger()
        var asked = 0
        waitFor("interstitial to open") {
            val before = closed.get()
            scenario.onActivity {
                repeat(2) { _ -> it.ads.recordAction() }
                it.ads.maybeShowInterstitial(it, TestInterstitial) { closed.incrementAndGet() }
            }
            asked++
            closed.get() == before
        }
        SystemClock.sleep(3_000)
        screenshot("interstitial")
        waitFor("return from the interstitial") {
            // People close it with the ad's own button; Back is the fallback.
            val close = nodes().firstOrNull {
                it.isClickable && "${it.contentDescription} ${it.text}".contains("close", ignoreCase = true)
            }
            if (close?.performAction(AccessibilityNodeInfo.ACTION_CLICK) != true) {
                instrumentation.uiAutomation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
            }
            SystemClock.sleep(1_000)
            closed.get() == asked
        }
        SystemClock.sleep(1_000)
        assertEquals("onDone runs exactly once per request", asked, closed.get())
    }

    private fun withAds(test: (ActivityScenario<TestAdsActivity>) -> Unit) =
        ActivityScenario.launch(TestAdsActivity::class.java).use { scenario ->
            waitFor("consent and SDK start") { scenario.read { it.ads.state.value.canShowAds } }
            test(scenario)
        }

    private fun waitFor(what: String, seconds: Int = 60, ready: () -> Boolean) {
        val end = SystemClock.elapsedRealtime() + seconds * 1_000
        while (!ready()) {
            if (SystemClock.elapsedRealtime() > end) {
                screenshot("timed-out")
                throw AssertionError("No $what after $seconds s. On screen: ${screenLabels()} Log: ${adsLog()}")
            }
            SystemClock.sleep(500)
        }
    }

    /** Why an ad didn't come is only in the log, and CI keeps just the failure message. */
    private fun adsLog(): String {
        return shell("logcat -d --pid=${Process.myPid()} -v brief").lines()
            .filter { "Ads" in it.substringBefore("(") && "Network" !in it.substringBefore("(") }
            .takeLast(40).joinToString(" | ") { it.take(300) } // One line, because CI prints only the first.
    }

    private fun shell(command: String): String =
        ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command))
            .bufferedReader().use { it.readText() }

    private fun screenLabels(): List<String> = nodes().mapNotNull { node ->
        (node.contentDescription ?: node.text)?.let { "$it${if (node.isClickable) " (tappable)" else ""}" }
    }.take(40).toList()

    private fun nodes(): Sequence<AccessibilityNodeInfo> {
        fun AccessibilityNodeInfo.tree(): Sequence<AccessibilityNodeInfo> = sequence {
            yield(this@tree)
            for (i in 0 until childCount) getChild(i)?.let { yieldAll(it.tree()) }
        }
        return instrumentation.uiAutomation.rootInActiveWindow?.tree().orEmpty()
    }

    private fun <T : Any> ActivityScenario<TestAdsActivity>.read(block: (TestAdsActivity) -> T): T {
        lateinit var value: T
        onActivity { value = block(it) }
        return value
    }

    private fun Activity.views(): Sequence<View> = window.decorView.tree()

    private fun View.tree(): Sequence<View> = sequence {
        yield(this@tree)
        if (this@tree is ViewGroup) for (i in 0 until childCount) yieldAll(getChildAt(i).tree())
    }

    private fun NativeCardView.headline(): String =
        tree().filterIsInstance<TextView>().filter { it.textSize > 14 * resources.displayMetrics.density }
            .joinToString("") { it.text }

    private fun screenshot(name: String) {
        val directory = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")?.let(::File)
            ?: instrumentation.targetContext.cacheDir
        directory.mkdirs()
        instrumentation.uiAutomation.takeScreenshot()?.let { bitmap ->
            File(directory, "ads-$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
