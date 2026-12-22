package app.klabs.starter

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.klabs.core.appshell.KlabsRoot
import app.klabs.core.appshell.rememberSettingsActions

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as App
        setContent {
            KlabsRoot(AppBrand, app.settings) { settings ->
                StarterUi(app.info, settings, rememberSettingsActions(app.settings, app.links))
            }
        }
    }
}
