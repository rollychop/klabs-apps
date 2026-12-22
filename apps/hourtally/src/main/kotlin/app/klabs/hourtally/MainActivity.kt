package app.klabs.hourtally

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.content.FileProvider
import app.klabs.core.appshell.KlabsRoot
import app.klabs.core.appshell.rememberSettingsActions
import app.klabs.hourtally.ui.HourApp
import app.klabs.hourtally.ui.HourViewModel
import app.klabs.hourtally.ui.Message
import app.klabs.hourtally.ui.Outside
import java.io.File

class MainActivity : ComponentActivity() {
    private val vm: HourViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as App
        setContent {
            KlabsRoot(AppBrand, app.settings) { settings ->
                HourApp(
                    vm, app.info, settings, rememberSettingsActions(app.settings, app.links),
                    Outside(openWeb = { app.links.openWeb(it) }, shareFile = ::share),
                )
            }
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
