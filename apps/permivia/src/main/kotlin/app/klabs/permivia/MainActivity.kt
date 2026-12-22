package app.klabs.permivia

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.klabs.core.ads.KlabsAdsHost
import app.klabs.core.ads.LocalKlabsAds
import app.klabs.core.appshell.KlabsRoot

class MainActivity : ComponentActivity() {
    private val model: StudyModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge() // Before super: see KlabsAds.start.
        super.onCreate(savedInstanceState)
        val app = application as App
        app.ads.start(this)
        setContent {
            KlabsRoot(AppBrand, app.settings) { settings ->
                val study by model.study.collectAsStateWithLifecycle()
                CompositionLocalProvider(LocalKlabsAds provides app.ads) {
                    KlabsAdsHost { study?.let { PermiviaUi(app, settings, model, it) } }
                }
            }
        }
    }
}
