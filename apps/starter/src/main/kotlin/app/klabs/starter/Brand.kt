package app.klabs.starter

import androidx.compose.ui.graphics.Color
import app.klabs.core.designsystem.KlBrand
import app.klabs.core.designsystem.KlColors

/**
 * This app's look. Give every app its own: change the colours (and the fonts, through `KlType.of`),
 * then the two `window_bg` colours and the launcher icon to match. BrandTest checks the contrast.
 */
val AppBrand = KlBrand(
    light = KlColors(
        bg = Color(0xFFEEF3F1), surface = Color(0xFFFFFFFF), sunk = Color(0xFFDDE6E2),
        ink = Color(0xFF10201C), inkMuted = Color(0xFF4A5B56), outline = Color(0xFF73857F), hairline = Color(0xFFD2DDD9),
        accent = Color(0xFF0B5D4E), onAccent = Color(0xFFFFFFFF), accentInk = Color(0xFF0B5D4E),
        highlight = Color(0xFFF4C95D), onHighlight = Color(0xFF2B2000),
        positive = Color(0xFF17704A), error = Color(0xFFB3261E), onError = Color(0xFFFFFFFF),
        isDark = false,
    ),
    dark = KlColors(
        bg = Color(0xFF0D1513), surface = Color(0xFF17211E), sunk = Color(0xFF24312D),
        ink = Color(0xFFEAF2EF), inkMuted = Color(0xFFA3B5AF), outline = Color(0xFF758781), hairline = Color(0xFF2A3834),
        accent = Color(0xFF6FD6BC), onAccent = Color(0xFF00201A), accentInk = Color(0xFF6FD6BC),
        highlight = Color(0xFFF4C95D), onHighlight = Color(0xFF2B2000),
        positive = Color(0xFF7BD8A6), error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
        isDark = true,
    ),
)
