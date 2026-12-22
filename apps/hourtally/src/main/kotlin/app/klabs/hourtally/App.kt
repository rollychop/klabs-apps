package app.klabs.hourtally

import android.app.Application
import app.klabs.core.common.AppInfo
import app.klabs.core.common.AppSettings
import app.klabs.core.common.Links
import app.klabs.core.common.ReviewPrompt
import app.klabs.hourtally.data.HourDatabase
import app.klabs.hourtally.data.HourRepository
import app.klabs.hourtally.data.PrefsStore
import app.klabs.hourtally.reminder.Reminder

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
    val review by lazy { ReviewPrompt(this) }
    val reminder by lazy { Reminder(this) }
    val repository by lazy { HourRepository(HourDatabase.open(this).dao(), PrefsStore(this)) }
}
