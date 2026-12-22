package app.klabs.hourtally.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.klabs.hourtally.R

/**
 * Old punch clocks printed regular time in blue ink and overtime in red on a manila card.
 * Here ink is always regular time and vermilion is always overtime. Vermilion marks nothing else.
 */
@Immutable
data class HourColors(
    val background: Color,
    val card: Color,
    val well: Color,
    val line: Color,
    val cardLine: Color,
    val ink: Color,
    val muted: Color,
    val action: Color,
    val onAction: Color,
    val overtime: Color,
    val overtimeText: Color,
    val error: Color,
)

private val Light = HourColors(
    background = Color(0xFFFBF7EC), card = Color(0xFFF4DDA0), well = Color(0xFFF2EAD5),
    line = Color(0xFFDDD3BA), cardLine = Color(0xFFD9BE7A), ink = Color(0xFF1B2559), muted = Color(0xFF4F5679),
    action = Color(0xFF1B2559), onAction = Color(0xFFFBF7EC),
    overtime = Color(0xFFFF5B35), overtimeText = Color(0xFFB32A0A), error = Color(0xFF9C1140),
)
private val Dark = HourColors(
    background = Color(0xFF0E1433), card = Color(0xFF1B2559), well = Color(0xFF172049),
    line = Color(0xFF2D3869), cardLine = Color(0xFF35427E), ink = Color(0xFFF4DDA0), muted = Color(0xFFBDB59F),
    action = Color(0xFFF4DDA0), onAction = Color(0xFF0E1433),
    overtime = Color(0xFFFF5B35), overtimeText = Color(0xFFFF8466), error = Color(0xFFFFA3BC),
)

val LocalHourColors = staticCompositionLocalOf { Light }

object Hour {
    val colors: HourColors @Composable get() = LocalHourColors.current
}

private val Barlow = FontFamily(
    Font(R.font.barlow_regular, FontWeight.Normal),
    Font(R.font.barlow_medium, FontWeight.Medium),
    Font(R.font.barlow_semibold, FontWeight.SemiBold),
)
private val BarlowCondensed = FontFamily(Font(R.font.barlow_condensed_semibold, FontWeight.SemiBold))

private fun figures(size: Int, line: Int) = TextStyle(
    fontFamily = BarlowCondensed, fontWeight = FontWeight.SemiBold,
    fontSize = size.sp, lineHeight = line.sp, fontFeatureSettings = "tnum",
)
private fun text(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) = TextStyle(
    fontFamily = Barlow, fontWeight = weight,
    fontSize = size.sp, lineHeight = line.sp, fontFeatureSettings = "tnum",
)

private val HourType = Typography(
    displayLarge = figures(76, 76),
    displayMedium = figures(48, 50),
    displaySmall = figures(34, 38),
    headlineLarge = figures(34, 38),
    headlineMedium = figures(28, 32),
    headlineSmall = figures(24, 28),
    titleLarge = text(20, 26, FontWeight.SemiBold),
    titleMedium = text(17, 24, FontWeight.SemiBold),
    titleSmall = text(15, 20, FontWeight.SemiBold),
    bodyLarge = text(17, 24),
    bodyMedium = text(15, 21),
    bodySmall = text(14, 19),
    labelLarge = text(17, 22, FontWeight.SemiBold),
    labelMedium = text(14, 18, FontWeight.Medium),
    labelSmall = text(13, 16, FontWeight.Medium),
)

@Composable
fun HourTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val c = if (dark) Dark else Light
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val scheme = base.copy(
        primary = c.action, onPrimary = c.onAction, primaryContainer = c.card, onPrimaryContainer = c.ink,
        secondary = c.ink, onSecondary = c.background, secondaryContainer = c.card, onSecondaryContainer = c.ink,
        tertiary = c.ink, onTertiary = c.background, tertiaryContainer = c.card, onTertiaryContainer = c.ink,
        background = c.background, onBackground = c.ink, surface = c.background, onSurface = c.ink,
        surfaceVariant = c.well, onSurfaceVariant = c.muted, surfaceTint = Color.Transparent,
        surfaceContainerLowest = c.background, surfaceContainerLow = c.background, surfaceContainer = c.well,
        surfaceContainerHigh = c.well, surfaceContainerHighest = c.well,
        outline = c.muted, outlineVariant = c.line, error = c.error, onError = c.background,
        inverseSurface = c.ink, inverseOnSurface = c.background, inversePrimary = c.card,
    )
    CompositionLocalProvider(LocalHourColors provides c) {
        MaterialTheme(
            colorScheme = scheme,
            typography = HourType,
            shapes = Shapes(
                small = RoundedCornerShape(6.dp), medium = RoundedCornerShape(10.dp),
                large = RoundedCornerShape(14.dp), extraLarge = RoundedCornerShape(20.dp),
            ),
            content = content,
        )
    }
}
