package app.klabs.core.ads

import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.libraries.ads.mobile.sdk.banner.AdView
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAd
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdValue
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError

/** Refresh is driven by the ad unit's setting in AdMob, so there is no timer here. */
@Composable
internal fun GoogleBanner(ads: GoogleAds, placement: AdPlacement, modifier: Modifier) {
    val unit = ads.unitFor(placement) ?: return
    val state by ads.state.collectAsState()
    var noFill by remember(unit) { mutableStateOf(false) }
    // Stays closed until the screen is opened again: a banner popping in later causes mis-taps.
    if (noFill) return
    BoxWithConstraints(modifier) {
        val size = bannerSize(maxWidth.value.toInt())
        Box(Modifier.fillMaxWidth().height(size.height.dp), contentAlignment = Alignment.Center) {
            key(unit, size.width, size.height) {
                val context = LocalContext.current
                val view = remember { AdView(context) }
                DisposableEffect(view) {
                    var active = true
                    view.loadAd(
                        BannerAdRequest.Builder(unit, size).build(),
                        object : AdLoadCallback<BannerAd> {
                            override fun onAdLoaded(ad: BannerAd) {
                                ad.adEventCallback = object : BannerAdEventCallback {
                                    override fun onAdPaid(value: AdValue) = ads.reportPaid(placement, value)
                                }
                            }

                            override fun onAdFailedToLoad(adError: LoadAdError) = ads.onMain {
                                ads.failed(placement, adError)
                                if (active) noFill = true
                            }
                        },
                    )
                    onDispose {
                        active = false
                        view.destroy()
                    }
                }
                AndroidView(
                    factory = { view },
                    update = { it.visibility = if (state.appOpenShowing) View.INVISIBLE else View.VISIBLE },
                )
            }
        }
    }
}
