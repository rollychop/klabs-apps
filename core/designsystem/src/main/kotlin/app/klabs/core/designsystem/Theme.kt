package app.klabs.core.designsystem

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** Spacing on a 4dp grid. */
object KlSpace {
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
    val margin = 20.dp

    /** Content never gets wider than this, so tablets don't stretch it. */
    val maxContent = 640.dp
}

/** Easings and springs. Screens use the `Kl.*Spec()` helpers, which respect reduced motion. */
object KlMotion {
    val enter = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val exit = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
    val standard = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    fun <T> reduced(): FiniteAnimationSpec<T> = tween(120, easing = standard)
}

val LocalReduceMotion = staticCompositionLocalOf { false }
private val LocalKlColors = staticCompositionLocalOf<KlColors> { error("Wrap the content in KlTheme") }
private val LocalKlBrand = staticCompositionLocalOf<KlBrand> { error("Wrap the content in KlTheme") }

/** Theme tokens for the current app: `Kl.colors.ink`, `Kl.type.title`. */
object Kl {
    val colors: KlColors @Composable @ReadOnlyComposable get() = LocalKlColors.current
    val type: KlType @Composable @ReadOnlyComposable get() = LocalKlBrand.current.type
    val shapes: KlShapes @Composable @ReadOnlyComposable get() = LocalKlBrand.current.shapes
    val reduceMotion: Boolean @Composable @ReadOnlyComposable get() = LocalReduceMotion.current

    /** Things that move or resize: quick, with a slight settle. */
    @Composable @ReadOnlyComposable
    fun <T> moveSpec(): FiniteAnimationSpec<T> =
        if (LocalReduceMotion.current) KlMotion.reduced() else spring(dampingRatio = 0.82f, stiffness = 420f)

    /** Press and release feedback. */
    @Composable @ReadOnlyComposable
    fun <T> pressSpec(): FiniteAnimationSpec<T> =
        if (LocalReduceMotion.current) KlMotion.reduced() else spring(dampingRatio = 0.6f, stiffness = 700f)

    /** Numbers, bars and charts: never overshoots the true value. */
    @Composable @ReadOnlyComposable
    fun <T> dataSpec(): FiniteAnimationSpec<T> =
        if (LocalReduceMotion.current) KlMotion.reduced() else spring(dampingRatio = 1f, stiffness = 220f)
}

/** The user's reduce-motion choice in the app's own settings. */
enum class ReduceMotion { SYSTEM, ON, OFF }

@Composable
fun KlTheme(
    brand: KlBrand,
    dark: Boolean,
    reduceMotion: ReduceMotion = ReduceMotion.SYSTEM,
    content: @Composable () -> Unit,
) {
    val colors = if (dark) brand.dark else brand.light
    val system = systemReducesMotion()
    val reduce = when (reduceMotion) {
        ReduceMotion.SYSTEM -> system
        ReduceMotion.ON -> true
        ReduceMotion.OFF -> false
    }
    CompositionLocalProvider(
        LocalKlBrand provides brand,
        LocalKlColors provides colors,
        LocalReduceMotion provides reduce,
    ) {
        // Material sits underneath for ripples, sheets, dialogs and text selection, with the same tokens.
        MaterialTheme(materialColors(colors), materialShapes(brand.shapes), materialType(brand.type)) {
            CompositionLocalProvider(
                LocalTextSelectionColors provides TextSelectionColors(colors.accentInk, colors.accent.copy(alpha = 0.3f)),
                content = content,
            )
        }
    }
}

/** True while the system has animations turned off. Follows the setting live. */
@Composable
private fun systemReducesMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    fun read() = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    var off by remember(resolver) { mutableStateOf(read()) }
    DisposableEffect(resolver) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                off = read()
            }
        }
        resolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, observer)
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    return off
}

private fun materialColors(c: KlColors): ColorScheme = (if (c.isDark) darkColorScheme() else lightColorScheme()).copy(
    primary = c.accent, onPrimary = c.onAccent, primaryContainer = c.sunk, onPrimaryContainer = c.ink,
    secondary = c.inkMuted, onSecondary = c.surface, secondaryContainer = c.sunk, onSecondaryContainer = c.ink,
    tertiary = c.highlight, onTertiary = c.onHighlight, tertiaryContainer = c.sunk, onTertiaryContainer = c.ink,
    background = c.bg, onBackground = c.ink, surface = c.surface, onSurface = c.ink,
    surfaceVariant = c.sunk, onSurfaceVariant = c.inkMuted, surfaceTint = c.surface,
    inverseSurface = c.ink, inverseOnSurface = c.bg, inversePrimary = c.accentInk,
    error = c.error, onError = c.onError, errorContainer = c.sunk, onErrorContainer = c.error,
    outline = c.outline, outlineVariant = c.hairline, scrim = Color.Black,
    surfaceBright = c.surface, surfaceDim = c.bg, surfaceContainerLowest = c.surface, surfaceContainerLow = c.surface,
    surfaceContainer = c.surface, surfaceContainerHigh = c.surface, surfaceContainerHighest = c.sunk,
)

private fun materialShapes(s: KlShapes) = Shapes(
    extraSmall = RoundedCornerShape(s.control / 2), small = RoundedCornerShape(s.control),
    medium = RoundedCornerShape(s.control), large = RoundedCornerShape(s.card), extraLarge = RoundedCornerShape(s.sheet),
)

private fun materialType(t: KlType) = Typography(
    displayLarge = t.numeralL, displayMedium = t.display, displaySmall = t.numeralM,
    headlineLarge = t.headline, headlineMedium = t.headline, headlineSmall = t.title,
    titleLarge = t.title, titleMedium = t.titleS, titleSmall = t.label,
    bodyLarge = t.body, bodyMedium = t.bodyS, bodySmall = t.bodyS,
    labelLarge = t.label, labelMedium = t.caption, labelSmall = t.caption,
)
