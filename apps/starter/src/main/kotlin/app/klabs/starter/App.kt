package app.klabs.starter

import android.app.Application
import app.klabs.core.common.AppInfo
import app.klabs.core.common.AppSettings
import app.klabs.core.common.Links

/** Holds the few objects the whole app shares. */
class App : Application() {
    val settings by lazy { AppSettings(this) }
    val info by lazy {
        AppInfo(
            name = getString(R.string.app_name),
            playId = BuildConfig.APPLICATION_ID.removeSuffix(".debug"),
            versionName = BuildConfig.VERSION_NAME,
            privacyUrl = getString(R.string.privacy_url),
            supportEmail = getString(R.string.support_email),
        )
    }
    val links by lazy { Links(this, info) }
}
