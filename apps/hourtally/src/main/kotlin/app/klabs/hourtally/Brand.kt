package app.klabs.hourtally

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.klabs.core.designsystem.Kl
import app.klabs.core.designsystem.KlBrand
import app.klabs.core.designsystem.KlColors
import app.klabs.core.designsystem.KlShapes
import app.klabs.core.designsystem.KlType

/**
 * Old punch clocks printed regular time in blue ink and overtime in red on a manila card.
 * So ink is always regular time and the highlight, vermilion, is always overtime. It marks nothing
 * else, which is why the main buttons are ink and errors are a different red.
 */
val AppBrand = KlBrand(
    light = KlColors(
        bg = Color(0xFFFBF7EC), surface = Color(0xFFF4ECD6), sunk = Color(0xFFE9DEC0),
        ink = Color(0xFF1B2559), inkMuted = Color(0xFF4A5075), outline = Color(0xFF7D7A78), hairline = Color(0xFFDDD2B6),
        accent = Color(0xFF1B2559), onAccent = Color(0xFFFBF7EC), accentInk = Color(0xFF1B2559),
        highlight = Color(0xFFFF5B35), onHighlight = Color(0xFF0E1433),
        positive = Color(0xFF1C6A48), error = Color(0xFF9C1140), onError = Color(0xFFFFFFFF),
        isDark = false,
    ),
    dark = KlColors(
        bg = Color(0xFF0E1433), surface = Color(0xFF182048), sunk = Color(0xFF2A3567),
        ink = Color(0xFFF4DDA0), inkMuted = Color(0xFFC3B998), outline = Color(0xFF8088B5), hairline = Color(0xFF2E3869),
        accent = Color(0xFFF4DDA0), onAccent = Color(0xFF0E1433), accentInk = Color(0xFFF4DDA0),
        highlight = Color(0xFFFF5B35), onHighlight = Color(0xFF0E1433),
        positive = Color(0xFF8ADDB0), error = Color(0xFFFFA3BC), onError = Color(0xFF4A001C),
        isDark = true,
    ),
    type = KlType.of(display = ::barlowCondensed, text = ::barlow),
    shapes = KlShapes(control = 10.dp, card = 10.dp, sheet = 18.dp, button = 10.dp),
)

/** The two colours only the time card needs. */
@Immutable
data class CardColors(val card: Color, val line: Color, val overtimeText: Color)

private val LightCard = CardColors(Color(0xFFF4DDA0), Color(0xFFDDC27E), Color(0xFFB32A0A))
private val DarkCard = CardColors(Color(0xFF232E63), Color(0xFF3B4781), Color(0xFFFF8F73))

val cardColors: CardColors @Composable @ReadOnlyComposable get() = if (Kl.colors.isDark) DarkCard else LightCard

private fun barlowCondensed(weight: Int) =
    FontFamily(Font(R.font.barlow_condensed_semibold, FontWeight(weight)))

private fun barlow(weight: Int) = FontFamily(
    Font(
        when {
            weight >= 580 -> R.font.barlow_semibold
            weight >= 500 -> R.font.barlow_medium
            else -> R.font.barlow_regular
        },
        FontWeight(weight),
    ),
)
