package app.klabs.starter

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.klabs.core.ads.KlabsAdsHost
import app.klabs.core.ads.KlabsBanner
import app.klabs.core.ads.LocalKlabsAds
import app.klabs.core.appshell.KlabsRoot
import app.klabs.core.appshell.rememberSettingsActions

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge() // Before super: see KlabsAds.start.
        super.onCreate(savedInstanceState)
        val app = application as App
        app.ads.start(this)
        setContent {
            KlabsRoot(AppBrand, app.settings) { settings ->
                CompositionLocalProvider(LocalKlabsAds provides app.ads) {
                    val ads by app.ads.state.collectAsState()
                    KlabsAdsHost {
                        StarterUi(
                            app.info, settings, rememberSettingsActions(app.settings, app.links),
                            adSlot = { KlabsBanner(Ads.DetailBanner) },
                            onAdPrivacy = { app.ads.showPrivacyOptions(this) }.takeIf { ads.privacyOptionsRequired },
                        )
                    }
                }
            }
        }
    }
}
