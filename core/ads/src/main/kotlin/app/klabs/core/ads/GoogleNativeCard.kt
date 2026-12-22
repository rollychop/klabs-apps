package app.klabs.core.ads

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.libraries.ads.mobile.sdk.common.AdValue
import com.google.android.libraries.ads.mobile.sdk.nativead.MediaView
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAd
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdView

@Composable
internal fun GoogleNativeCard(ads: GoogleAds, placement: AdPlacement, modifier: Modifier) {
    if (ads.unitFor(placement) == null) return
    val state by ads.state.collectAsState()
    val slot = remember(ads, placement) { ads.nativeSlot(placement) }
    var ad by remember(slot) { mutableStateOf(slot.peek()) }
    var noFill by remember(slot) { mutableStateOf(false) }
    LaunchedEffect(slot) {
        if (ad == null) {
            slot.prepare {
                ad = slot.peek()
                noFill = ad == null
            }
        }
    }
    if (noFill) return

    val colors = NativeColors(
        text = MaterialTheme.colorScheme.onSurface.toArgb(),
        secondary = MaterialTheme.colorScheme.onSurfaceVariant.toArgb(),
        button = MaterialTheme.colorScheme.primary.toArgb(),
        onButton = MaterialTheme.colorScheme.onPrimary.toArgb(),
    )
    Surface(
        modifier = modifier.height(NativeCardHeight),
        shape = MaterialTheme.shapes.medium,
        // An outline, unlike the app's filled data cards, so the ad never passes for content.
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(Hairline, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Box(Modifier.fillMaxWidth()) {
            ad?.let { loaded ->
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { NativeCardView(it) },
                    update = {
                        it.bind(loaded, colors)
                        loaded.adEventCallback = object : NativeAdEventCallback {
                            override fun onAdPaid(value: AdValue) = ads.reportPaid(placement, value)
                        }
                        it.visibility = if (state.appOpenShowing) View.INVISIBLE else View.VISIBLE
                    },
                )
            }
        }
    }
}

private val Hairline = androidx.compose.ui.unit.Dp(1f)

internal data class NativeColors(val text: Int, val secondary: Int, val button: Int, val onButton: Int)

/** Media left, text right, full-width button below. Only real assets are clickable. */
internal class NativeCardView(context: Context) : android.widget.FrameLayout(context) {
    private val density = resources.displayMetrics.density
    private fun dp(v: Int) = (v * density).toInt()
    // Large font settings would overflow the fixed card, so fewer lines are shown instead.
    private val fontScale = resources.configuration.fontScale

    // 120dp each way is the smallest media size that can still serve video.
    private val media = MediaView(context)
    private val badge = text(11f, 1).apply {
        setText(R.string.klabs_ad_badge)
        setPadding(dp(6), dp(1), dp(6), dp(1))
    }
    private val advertiser = text(12f, 1)
    private val headline = text(15f, if (fontScale > 1.3f) 1 else 2).apply { typeface = Typeface.DEFAULT_BOLD }
    private val body = text(13f, if (fontScale > 1.1f) 1 else 2)
    private val cta = Button(context).apply {
        isAllCaps = false
        textSize = 14f
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        stateListAnimator = null
        minHeight = dp(48)
        setPadding(dp(16), 0, dp(16), 0)
    }
    private val adView = NativeAdView(context)
    private var bound: NativeAd? = null

    init {
        val label = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(badge)
            addView(advertiser, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = dp(6) })
        }
        val texts = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            // Leaves the top-right corner free for the AdChoices icon the SDK adds.
            addView(label, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { marginEnd = dp(20) })
            addView(headline, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(4) })
            addView(body, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(2) })
        }
        val row = LinearLayout(context).apply {
            addView(media, LinearLayout.LayoutParams(dp(120), dp(120)))
            addView(texts, LinearLayout.LayoutParams(0, dp(120), 1f).apply { marginStart = dp(12) })
        }
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(12))
            addView(row, LinearLayout.LayoutParams(MATCH_PARENT, dp(120)))
            addView(cta, LinearLayout.LayoutParams(MATCH_PARENT, dp(48)).apply { topMargin = dp(12) })
        }
        adView.addView(column, LayoutParams(MATCH_PARENT, MATCH_PARENT))
        addView(adView, LayoutParams(MATCH_PARENT, MATCH_PARENT))
    }

    fun bind(ad: NativeAd, colors: NativeColors) {
        paint(colors)
        if (bound === ad) return
        bound = ad
        show(headline, ad.headline)
        show(advertiser, ad.advertiser ?: ad.store)
        show(body, ad.body)
        show(cta, ad.callToAction)
        adView.headlineView = headline
        adView.advertiserView = advertiser
        adView.bodyView = body
        adView.callToActionView = cta
        adView.registerNativeAd(ad, media)
    }

    private fun paint(c: NativeColors) {
        headline.setTextColor(c.text)
        body.setTextColor(c.secondary)
        advertiser.setTextColor(c.secondary)
        badge.setTextColor(c.secondary)
        badge.background = GradientDrawable().apply {
            cornerRadius = dp(4).toFloat()
            setStroke(dp(1), c.secondary)
        }
        cta.setTextColor(c.onButton)
        cta.background = GradientDrawable().apply { cornerRadius = dp(24).toFloat() }
        cta.backgroundTintList = ColorStateList.valueOf(c.button)
    }

    private fun show(view: TextView, value: String?) {
        view.text = value
        view.visibility = if (value.isNullOrBlank()) View.INVISIBLE else View.VISIBLE
    }

    private fun text(sp: Float, lines: Int) = TextView(context).apply {
        textSize = sp
        maxLines = lines
        ellipsize = TextUtils.TruncateAt.END
    }
}
