package app.klabs.core.ads

import android.content.Context

/** Meta's id in Google's list of ad partners: https://storage.googleapis.com/tcfac/additional-consent-providers.csv */
private const val META_PARTNER_ID = "89"

/**
 * Whether Meta's software may start. Where European consent law applies, Google's form can allow ads and still
 * refuse Meta, and nothing in Meta's SDK or adapter reads that answer, so it is checked here.
 */
internal fun metaAllowed(gdprApplies: Boolean, additionalConsent: String?): Boolean {
    if (!gdprApplies) return true
    // "2~1.89~dv.7" means partners 1 and 89 are agreed to, and 7 was only named on the form.
    val agreed = additionalConsent?.split("~")?.getOrNull(1) ?: return false
    return META_PARTNER_ID in agreed.split(".")
}

/** Reads the answer that Google's consent form saved, in the place the IAB standard sets. */
internal fun metaAllowed(context: Context): Boolean {
    val saved = context.getSharedPreferences("${context.packageName}_preferences", Context.MODE_PRIVATE)
    return metaAllowed(
        gdprApplies = saved.getInt("IABTCF_gdprApplies", 0) == 1,
        additionalConsent = saved.getString("IABTCF_AddtlConsent", null),
    )
}
