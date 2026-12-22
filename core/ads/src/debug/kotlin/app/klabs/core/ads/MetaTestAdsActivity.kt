package app.klabs.core.ads

import android.os.Bundle
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.facebook.ads.Ad
import com.facebook.ads.AdError
import com.facebook.ads.AdListener
import com.facebook.ads.AdSettings
import com.facebook.ads.AdSize
import com.facebook.ads.AdView
import com.facebook.ads.AudienceNetworkAds
import com.facebook.ads.InterstitialAd
import com.facebook.ads.InterstitialAdListener
import com.facebook.ads.NativeAd
import com.facebook.ads.NativeAdListener
import com.facebook.ads.NativeAdView

/**
 * Meta's own test ads, asked for directly. Debug builds only.
 *
 * The app's normal ad spots can't show them: those use Google's test ad units, and Meta only joins ad units
 * in our own AdMob account.
 */
class MetaTestAdsActivity : ComponentActivity() {
    /** What happened to each format: "loading", "loaded", "shown", or Meta's error. */
    internal val results = linkedMapOf("banner" to "loading", "native" to "loading", "interstitial" to "loading")

    private lateinit var status: TextView
    private lateinit var open: Button
    private lateinit var banner: AdView
    private lateinit var native: NativeAd
    private lateinit var interstitial: InterstitialAd

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val nativeSlot = FrameLayout(this)
        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        status = TextView(this)
        open = Button(this).apply {
            text = "Open full-screen ad"
            isEnabled = false
            setOnClickListener { isEnabled = false; interstitial.show() }
        }
        setContentView(ScrollView(this).apply { addView(column) })
        ViewCompat.setOnApplyWindowInsetsListener(column) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        AdSettings.setTestMode(true)
        banner = AdView(this, PLACEMENT, AdSize.BANNER_HEIGHT_50)
        native = NativeAd(this, PLACEMENT)
        interstitial = InterstitialAd(this, PLACEMENT)
        listOf(status, banner, open, nativeSlot).forEach(column::addView)
        report()

        AudienceNetworkAds.buildInitSettings(this).withInitListener { runOnUiThread { load(nativeSlot) } }.initialize()
    }

    private fun load(nativeSlot: FrameLayout) {
        if (isDestroyed) return
        banner.loadAd(
            banner.buildLoadAdConfig().withAdListener(object : AdListener {
                override fun onAdLoaded(ad: Ad) = report("banner", "loaded")
                override fun onError(ad: Ad, error: AdError) = report("banner", error)
                override fun onAdClicked(ad: Ad) = Unit
                override fun onLoggingImpression(ad: Ad) = report("banner", "shown")
            }).build(),
        )
        native.loadAd(
            native.buildLoadAdConfig().withAdListener(object : NativeAdListener {
                override fun onAdLoaded(ad: Ad) {
                    if (isDestroyed) return
                    val height = (300 * resources.displayMetrics.density).toInt()
                    nativeSlot.addView(NativeAdView.render(this@MetaTestAdsActivity, native), -1, height)
                    report("native", "loaded")
                }
                override fun onError(ad: Ad, error: AdError) = report("native", error)
                override fun onAdClicked(ad: Ad) = Unit
                override fun onLoggingImpression(ad: Ad) = report("native", "shown")
                override fun onMediaDownloaded(ad: Ad) = Unit
            }).build(),
        )
        interstitial.loadAd(
            interstitial.buildLoadAdConfig().withAdListener(object : InterstitialAdListener {
                override fun onAdLoaded(ad: Ad) {
                    open.isEnabled = true
                    report("interstitial", "loaded")
                }
                override fun onError(ad: Ad, error: AdError) = report("interstitial", error)
                override fun onInterstitialDisplayed(ad: Ad) = report("interstitial", "shown")
                override fun onInterstitialDismissed(ad: Ad) = Unit
                override fun onAdClicked(ad: Ad) = Unit
                override fun onLoggingImpression(ad: Ad) = Unit
            }).build(),
        )
    }

    private fun report(format: String, error: AdError) = report(format, "error ${error.errorCode}: ${error.errorMessage}")

    private fun report(format: String, result: String) {
        results[format] = result
        report()
    }

    private fun report() {
        status.text = results.entries.joinToString("\n", prefix = "Meta test ads\n") { (format, result) -> "$format: $result" }
    }

    override fun onDestroy() {
        banner.destroy()
        native.destroy()
        interstitial.destroy()
        super.onDestroy()
    }

    private companion object {
        /** Meta's sample placement: the part before # picks the kind of test ad. */
        const val PLACEMENT = "IMG_16_9_APP_INSTALL#YOUR_PLACEMENT_ID"
    }
}
