package app.klabs.core.appshell

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import app.klabs.core.common.AppInfo
import app.klabs.core.common.AppSettings
import app.klabs.core.common.CommonSettings
import app.klabs.core.common.Links
import app.klabs.core.common.MotionChoice
import app.klabs.core.common.ThemeChoice
import app.klabs.core.designsystem.Kl
import app.klabs.core.designsystem.KlPage
import app.klabs.core.designsystem.KlRow
import app.klabs.core.designsystem.KlSegmented
import app.klabs.core.designsystem.KlSpace
import app.klabs.core.designsystem.KlSwitchRow
import app.klabs.core.designsystem.SectionTitle
import kotlinx.coroutines.launch

/** What the settings screen can do. The app passes real ones; tests pass fakes. */
class SettingsActions(
    val setTheme: (ThemeChoice) -> Unit = {},
    val setReduceMotion: (MotionChoice) -> Unit = {},
    val setHaptics: (Boolean) -> Unit = {},
    val rate: () -> Unit = {},
    val share: () -> Unit = {},
    val email: () -> Unit = {},
    val privacyPolicy: () -> Unit = {},
)

@Composable
fun rememberSettingsActions(settings: AppSettings, links: Links): SettingsActions {
    val scope = rememberCoroutineScope()
    val shareText = stringResource(R.string.kl_share_message)
    return SettingsActions(
        setTheme = { scope.launch { settings.setTheme(it) } },
        setReduceMotion = { scope.launch { settings.setReduceMotion(it) } },
        setHaptics = { scope.launch { settings.setHaptics(it) } },
        rate = { links.openPlayPage() },
        share = { links.shareApp(shareText) },
        email = { links.emailSupport() },
        privacyPolicy = { links.openPrivacyPolicy() },
    )
}

/**
 * The settings screen every app shares. [appSettings] is the app's own section, shown first.
 * [onAdPrivacy] is non-null only where the law requires an ad choices entry (Google's consent SDK says when).
 */
@Composable
fun SettingsScreen(
    app: AppInfo,
    settings: CommonSettings,
    actions: SettingsActions,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    onAdPrivacy: (() -> Unit)? = null,
    appSettings: (@Composable ColumnScope.() -> Unit)? = null,
) {
    KlPage(stringResource(R.string.kl_settings), modifier, onBack) {
        appSettings?.invoke(this)

        Group(stringResource(R.string.kl_look)) {
            Choice(stringResource(R.string.kl_theme), ThemeChoice.entries, settings.theme, actions.setTheme) {
                when (it) {
                    ThemeChoice.SYSTEM -> stringResource(R.string.kl_system)
                    ThemeChoice.LIGHT -> stringResource(R.string.kl_light)
                    ThemeChoice.DARK -> stringResource(R.string.kl_dark)
                }
            }
            Choice(stringResource(R.string.kl_reduce_motion), MotionChoice.entries, settings.reduceMotion, actions.setReduceMotion) {
                when (it) {
                    MotionChoice.SYSTEM -> stringResource(R.string.kl_system)
                    MotionChoice.ON -> stringResource(R.string.kl_on)
                    MotionChoice.OFF -> stringResource(R.string.kl_off)
                }
            }
            KlSwitchRow(stringResource(R.string.kl_vibration), settings.haptics, actions.setHaptics)
        }

        Group(stringResource(R.string.kl_about)) {
            KlRow(stringResource(R.string.kl_rate, app.name), actions.rate)
            KlRow(stringResource(R.string.kl_share, app.name), actions.share)
            KlRow(stringResource(R.string.kl_email), actions.email, detail = app.supportEmail)
            KlRow(stringResource(R.string.kl_privacy), actions.privacyPolicy)
            if (onAdPrivacy != null) KlRow(stringResource(R.string.kl_ad_privacy), onAdPrivacy)
        }
        Text(
            stringResource(R.string.kl_version, app.name, app.versionName),
            Modifier.padding(horizontal = KlSpace.xl, vertical = KlSpace.s),
            style = Kl.type.bodyS, color = Kl.colors.inkMuted,
        )
    }
}

/** A titled card of rows. Use it for an app's own settings too, so they match. */
@Composable
fun Group(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth()) {
        SectionTitle(title, Modifier.padding(top = KlSpace.m, bottom = KlSpace.s))
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(Kl.shapes.card)).background(Kl.colors.surface)
                .padding(vertical = KlSpace.s),
            content = content,
        )
    }
}

@Composable
private fun <T> Choice(title: String, options: List<T>, selected: T, onSelect: (T) -> Unit, label: @Composable (T) -> String) {
    Column(Modifier.padding(horizontal = KlSpace.xl, vertical = KlSpace.m)) {
        Text(title, Modifier.padding(bottom = KlSpace.s), style = Kl.type.titleS, color = Kl.colors.ink)
        KlSegmented(options, selected, onSelect, label)
    }
}
