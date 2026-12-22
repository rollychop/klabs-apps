@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package app.klabs.core.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * Everything that makes one app look different from the next. Each app defines one of these and
 * passes it to [KlTheme]; the shared controls read it and hold no colours of their own.
 */
@Immutable
data class KlBrand(
    val light: KlColors,
    val dark: KlColors,
    val type: KlType = KlType.of(),
    val shapes: KlShapes = KlShapes(),
)

/** One theme's colours. [readabilityProblems] checks the pairs that carry text. */
@Immutable
data class KlColors(
    /** Behind everything. Keep the app's `window_bg` colour resource equal to it. */
    val bg: Color,
    /** Cards and sheets. */
    val surface: Color,
    /** Wells: inputs, tracks, unselected chips. */
    val sunk: Color,
    val ink: Color,
    val inkMuted: Color,
    /** Edges of controls (at least 3:1 on [bg]). */
    val outline: Color,
    /** Decorative dividers only. */
    val hairline: Color,
    /** The main action, once per screen. */
    val accent: Color,
    val onAccent: Color,
    /** Accent-coloured text and icons on [bg] or [surface]. */
    val accentInk: Color,
    /** A second colour for the one number or moment that should stand out. */
    val highlight: Color,
    val onHighlight: Color,
    val positive: Color,
    val error: Color,
    val onError: Color,
    val isDark: Boolean,
)

@Immutable
data class KlShapes(
    val control: Dp = 14.dp,
    val card: Dp = 22.dp,
    val sheet: Dp = 28.dp,
    /** Main buttons. Large enough to be a pill by default. */
    val button: Dp = 28.dp,
)

@Immutable
data class KlType(
    /** The one big number on a screen. */
    val numeralL: TextStyle,
    /** Stat tiles. */
    val numeralM: TextStyle,
    val display: TextStyle,
    val headline: TextStyle,
    val title: TextStyle,
    val titleS: TextStyle,
    val body: TextStyle,
    val bodyS: TextStyle,
    val label: TextStyle,
    /** Small captions. Never for whole sentences. */
    val caption: TextStyle,
) {
    companion object {
        /** The scale, set in an app's own fonts. [display] is for numbers and headings, [text] for reading. */
        fun of(display: (Int) -> FontFamily = ::bricolage, text: (Int) -> FontFamily = ::instrument): KlType {
            fun d(weight: Int, size: Int, line: Int) = TextStyle(
                fontFamily = display(weight), fontWeight = FontWeight(weight), fontSize = size.sp, lineHeight = line.sp,
                lineBreak = LineBreak.Heading, hyphens = Hyphens.None,
            )
            fun t(weight: Int, size: Int, line: Int) = TextStyle(
                fontFamily = text(weight), fontWeight = FontWeight(weight), fontSize = size.sp, lineHeight = line.sp,
            )
            return KlType(
                // Tabular figures, so a changing number doesn't shift sideways.
                numeralL = d(680, 68, 72).copy(fontFeatureSettings = "tnum", letterSpacing = (-0.02).em),
                numeralM = d(650, 32, 38).copy(fontFeatureSettings = "tnum", letterSpacing = (-0.01).em),
                display = d(700, 38, 42).copy(letterSpacing = (-0.01).em),
                headline = d(650, 28, 34),
                title = d(600, 20, 26),
                titleS = t(600, 16, 22),
                body = t(400, 16, 24),
                bodyS = t(400, 14, 20),
                label = t(600, 15, 20),
                caption = t(550, 13, 18).copy(fontFeatureSettings = "tnum"),
            )
        }
    }
}

fun bricolage(weight: Int): FontFamily = FontFamily(
    Font(
        R.font.bricolage_grotesque,
        weight = FontWeight(weight),
        variationSettings = FontVariation.Settings(FontVariation.weight(weight), FontVariation.width(92f)),
    ),
)

fun instrument(weight: Int): FontFamily = FontFamily(
    Font(
        R.font.instrument_sans,
        weight = FontWeight(weight),
        variationSettings = FontVariation.Settings(FontVariation.weight(weight), FontVariation.width(100f)),
    ),
)
