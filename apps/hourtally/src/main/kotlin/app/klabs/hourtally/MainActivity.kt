package app.klabs.hourtally

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import app.klabs.core.ads.AdPlacement
import app.klabs.core.ads.KlabsAdsHost
import app.klabs.core.ads.LocalKlabsAds
import app.klabs.core.appshell.KlabsRoot
import app.klabs.core.appshell.rememberSettingsActions
import app.klabs.hourtally.ui.HourApp
import app.klabs.hourtally.ui.HourViewModel
import app.klabs.hourtally.ui.Message
import app.klabs.hourtally.ui.Outside
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : ComponentActivity() {
    private val vm: HourViewModel by viewModels { HourViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge() // Before super: see KlabsAds.start.
        super.onCreate(savedInstanceState)
        val app = application as App
        app.ads.start(this)
        setContent {
            KlabsRoot(AppBrand, app.settings) { settings ->
                CompositionLocalProvider(LocalKlabsAds provides app.ads) {
                    val ads by app.ads.state.collectAsStateWithLifecycle()
                    KlabsAdsHost {
                        HourApp(
                            vm, app.info, settings, rememberSettingsActions(app.settings, app.links),
                            Outside(
                                openWeb = { app.links.openWeb(it) },
                                shareFile = ::share,
                                onFinished = { placement, then -> finished(app, placement, then) },
                                onAdPrivacy = { app.ads.showPrivacyOptions(this) }.takeIf { ads.privacyOptionsRequired },
                            ),
                        )
                    }
                }
            }
        }
    }

    /** A rating request and a full-screen ad never follow each other. */
    private fun finished(app: App, placement: AdPlacement, then: () -> Unit) {
        lifecycleScope.launch {
            if (app.review.onGoodMoment(this@MainActivity)) then()
            else app.ads.maybeShowInterstitial(this@MainActivity, placement, then)
        }
    }

    private fun share(file: File, mime: String) {
        val uri = FileProvider.getUriForFile(this, "$packageName.files", file)
        val send = Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_SUBJECT, file.nameWithoutExtension)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        // The clip lets the share sheet read the file for its preview.
        send.clipData = ClipData.newRawUri(null, uri)
        try {
            startActivity(Intent.createChooser(send, null))
        } catch (_: ActivityNotFoundException) {
            vm.say(Message(R.string.msg_no_app))
        }
    }
}
