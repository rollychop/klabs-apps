package app.klabs.core.common

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri

/** Ways out of the app. Each returns false when the phone has nothing that can open it. */
class Links(private val context: Context, private val app: AppInfo) {
    fun openPlayPage(playId: String = app.playId): Boolean =
        open(Intent(Intent.ACTION_VIEW, "market://details?id=$playId".toUri())) || openWeb(playUrl(playId))

    fun shareApp(message: String): Boolean {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "$message ${playUrl(app.playId)}")
        return open(Intent.createChooser(send, null))
    }

    /** Opens an email with the version filled in. Nothing about the person is added. */
    fun emailSupport(): Boolean {
        val subject = Uri.encode("${app.name} ${app.versionName}")
        return open(Intent(Intent.ACTION_SENDTO, "mailto:${app.supportEmail}?subject=$subject".toUri()))
    }

    fun openPrivacyPolicy(): Boolean = openWeb(app.privacyUrl)

    fun openWeb(url: String): Boolean = open(Intent(Intent.ACTION_VIEW, url.toUri()))

    private fun playUrl(playId: String) = "https://play.google.com/store/apps/details?id=$playId"

    private fun open(intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}
