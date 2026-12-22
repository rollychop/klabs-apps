@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package app.klabs.permivia

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.klabs.core.designsystem.KlBrand
import app.klabs.core.designsystem.KlColors
import app.klabs.core.designsystem.KlShapes
import app.klabs.core.designsystem.KlType

/** Overpass is drawn from the lettering on US road signs, so headings and the signs match. */
fun overpass(weight: Int) = FontFamily(
    Font(
        R.font.overpass,
        weight = FontWeight(weight),
        variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
    ),
)

/** Asphalt, painted lines and warning-sign yellow. Green and red are kept for right and wrong. */
val AppBrand = KlBrand(
    light = KlColors(
        bg = Color(0xFFEBEDEF), surface = Color(0xFFFFFFFF), sunk = Color(0xFFDADEE2),
        ink = Color(0xFF1A1E22), inkMuted = Color(0xFF4A5159), outline = Color(0xFF727A83), hairline = Color(0xFFCDD2D7),
        accent = Color(0xFF1A1E22), onAccent = Color(0xFFFFFFFF), accentInk = Color(0xFF1A1E22),
        highlight = Color(0xFFFFCB05), onHighlight = Color(0xFF1A1E22),
        positive = Color(0xFF0A6B4B), error = Color(0xFFB3202A), onError = Color(0xFFFFFFFF),
        isDark = false,
    ),
    dark = KlColors(
        bg = Color(0xFF14171A), surface = Color(0xFF1F2428), sunk = Color(0xFF2E353B),
        ink = Color(0xFFF1F3F5), inkMuted = Color(0xFFB0B8C0), outline = Color(0xFF838C95), hairline = Color(0xFF333A41),
        accent = Color(0xFFFFCB05), onAccent = Color(0xFF1A1E22), accentInk = Color(0xFFFFCB05),
        highlight = Color(0xFFFFCB05), onHighlight = Color(0xFF1A1E22),
        positive = Color(0xFF66D3A4), error = Color(0xFFFFA9A6), onError = Color(0xFF5C0A10),
        isDark = true,
    ),
    type = KlType.of(display = ::overpass),
    shapes = KlShapes(control = 10.dp, card = 16.dp, sheet = 20.dp, button = 12.dp),
)
