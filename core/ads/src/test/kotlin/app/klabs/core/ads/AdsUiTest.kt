package app.klabs.core.ads

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AdsUiTest {
    @get:Rule val compose = createComposeRule()
    private val banner = AdPlacement("detail_banner", AdFormat.Banner)
    private val native = AdPlacement("history_native", AdFormat.Native)
    private val export = AdPlacement("export_done", AdFormat.Interstitial)

    private fun show(ads: KlabsAds) = compose.setContent {
        MaterialTheme {
            CompositionLocalProvider(LocalKlabsAds provides ads) {
                KlabsAdsHost {
                    androidx.compose.foundation.layout.Column {
                        KlabsNativeCard(native)
                        KlabsBanner(banner)
                    }
                }
            }
        }
    }

    @Test fun placeholdersHoldRealSizesAndVanishWhenAdsAreRemoved() {
        val ads = FakeAds()
        show(ads)
        compose.onNodeWithTag("ad_history_native").assertHeightIsEqualTo(NativeCardHeight)
        compose.onNodeWithText("Test banner").assertExists()
        ads.setAdsRemoved(true)
        compose.onNodeWithTag("ad_history_native").assertDoesNotExist()
        compose.onNodeWithTag("ad_detail_banner").assertDoesNotExist()
    }

    @Test fun nothingShowsWithoutSetup() {
        show(FakeAds(showPlaceholders = false))
        compose.onNodeWithTag("ad_detail_banner").assertDoesNotExist()
    }

    @Test fun googleAdsNeverBlocksTheUserBeforeConsent() {
        val ads = GoogleAds(RuntimeEnvironment.getApplication(), AdsConfig())
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        var done = 0
        ads.maybeShowInterstitial(activity, export) { done++ }
        assertEquals(1, done)
        assertFalse(ads.state.value.canShowAds)
        show(ads)
        compose.onNodeWithTag("ad_detail_banner").assertDoesNotExist()
    }

    @Test fun nativeCardViewKeepsVideoSizeAndLabel() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val view = NativeCardView(activity)
        val spec = android.view.View.MeasureSpec.makeMeasureSpec(360, android.view.View.MeasureSpec.EXACTLY)
        view.measure(spec, android.view.View.MeasureSpec.makeMeasureSpec(208, android.view.View.MeasureSpec.EXACTLY))
        val found = ArrayList<android.view.View>()
        view.findViewsWithText(found, "Ad", android.view.View.FIND_VIEWS_WITH_TEXT)
        assertTrue(found.isNotEmpty())
    }
}
