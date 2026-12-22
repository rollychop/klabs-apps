package app.klabs.core.ads

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.google.android.libraries.ads.mobile.sdk.banner.AdSize

internal val NativeCardHeight = 208.dp

/**
 * Anchored banner for KlAppFrame's adSlot, which adds the divider and gaps. Use it only on screens
 * that show no tab bar. Its height is reserved up front, and it takes no room if no ad fills.
 */
@Composable
fun KlabsBanner(placement: AdPlacement, modifier: Modifier = Modifier) {
    require(placement.format == AdFormat.Banner)
    val ads = LocalKlabsAds.current
    val state by ads.state.collectAsState()
    if (!state.canShowAds) return
    ads.BannerContent(placement, modifier.fillMaxWidth().testTag("ad_${placement.id}"))
}

/** Native ad card for lists and result pages. Fixed height, so the list never jumps on load. */
@Composable
fun KlabsNativeCard(placement: AdPlacement, modifier: Modifier = Modifier) {
    require(placement.format == AdFormat.Native)
    val ads = LocalKlabsAds.current
    val state by ads.state.collectAsState()
    if (!state.canShowAds) return
    ads.NativeContent(placement, modifier.fillMaxWidth().testTag("ad_${placement.id}"))
}

/**
 * Wrap the app's root content. While an app open ad shows, the content under it is covered,
 * as AdMob's app open guidance requires.
 */
@Composable
fun KlabsAdsHost(content: @Composable () -> Unit) {
    val state by LocalKlabsAds.current.state.collectAsState()
    Box(Modifier.fillMaxSize()) {
        content()
        if (state.appOpenShowing) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).testTag("app_open_cover"))
        }
    }
}

@Composable
internal fun AdPlaceholder(label: String, modifier: Modifier) {
    val isBanner = label.contains("banner")
    BoxWithConstraints(modifier) {
        val height = if (isBanner) bannerSize(maxWidth.value.toInt()).height.dp else NativeCardHeight
        Box(
            Modifier.fillMaxWidth().height(height)
                .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.medium),
            contentAlignment = Alignment.Center,
        ) {
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun bannerSize(widthDp: Int): AdSize =
    AdSize.getLargeAnchoredAdaptiveBannerAdSize(LocalContext.current, widthDp)
