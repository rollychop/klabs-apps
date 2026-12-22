package app.klabs.core.common

/** What the shared settings screen and links need to know about an app. */
data class AppInfo(
    val name: String,
    /** The Play package id, without any `.debug` suffix. */
    val playId: String,
    val versionName: String,
    val privacyUrl: String,
    val supportEmail: String,
)
