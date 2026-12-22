package app.klabs.core.ads

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import kotlin.time.Duration

internal val TestBanner = AdPlacement("test_banner", AdFormat.Banner)
internal val TestNative = AdPlacement("test_native", AdFormat.Native)
internal val TestInterstitial = AdPlacement("test_interstitial", AdFormat.Interstitial)

/** Shows a native card above a banner, with the waiting periods for full-screen ads switched off. */
class TestAdsActivity : ComponentActivity() {
    internal val ads by lazy {
        GoogleAds(
            application,
            AdsConfig(
                caps = AdCaps(
                    graceSessions = 0,
                    gracePeriod = Duration.ZERO,
                    sessionWarmUp = Duration.ZERO,
                    actionsBetweenInterstitials = 2,
                    minGap = Duration.ZERO,
                ),
            ),
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge() // Before super: see KlabsAds.start.
        super.onCreate(savedInstanceState)
        ads.start(this)
        setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalKlabsAds provides ads) {
                    Column(Modifier.safeDrawingPadding()) {
                        Text("Test ads")
                        KlabsNativeCard(TestNative)
                        Spacer(Modifier.weight(1f))
                        KlabsBanner(TestBanner)
                    }
                }
            }
        }
    }
}
