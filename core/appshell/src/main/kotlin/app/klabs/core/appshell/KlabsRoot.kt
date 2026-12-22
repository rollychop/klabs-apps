package app.klabs.core.appshell

import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.klabs.core.common.AppSettings
import app.klabs.core.common.CommonSettings
import app.klabs.core.common.MotionChoice
import app.klabs.core.common.ThemeChoice
import app.klabs.core.designsystem.KlBrand
import app.klabs.core.designsystem.KlTheme
import app.klabs.core.designsystem.LocalHapticsOn
import app.klabs.core.designsystem.ReduceMotion

/**
 * The top of every app: reads the saved settings, then applies the theme, motion, vibration and
 * system bar icons. Nothing is drawn until the settings are read (the window background shows
 * for that moment), so a dark-theme app never flashes light.
 */
@Composable
fun KlabsRoot(brand: KlBrand, settings: AppSettings, content: @Composable (CommonSettings) -> Unit) {
    val current by settings.values.collectAsStateWithLifecycle(null)
    current?.let { KlabsRoot(brand, it) { content(it) } }
}

/** The same with fixed settings, for previews and screenshots. */
@Composable
fun KlabsRoot(brand: KlBrand, settings: CommonSettings, content: @Composable () -> Unit) {
    val dark = when (settings.theme) {
        ThemeChoice.SYSTEM -> isSystemInDarkTheme()
        ThemeChoice.LIGHT -> false
        ThemeChoice.DARK -> true
    }
    val activity = LocalActivity.current as? ComponentActivity
    LaunchedEffect(activity, dark) {
        val clear = android.graphics.Color.TRANSPARENT
        val style = if (dark) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear)
        activity?.enableEdgeToEdge(style, style)
    }
    val motion = when (settings.reduceMotion) {
        MotionChoice.SYSTEM -> ReduceMotion.SYSTEM
        MotionChoice.ON -> ReduceMotion.ON
        MotionChoice.OFF -> ReduceMotion.OFF
    }
    CompositionLocalProvider(LocalHapticsOn provides settings.haptics) {
        KlTheme(brand, dark, motion, content)
    }
}
