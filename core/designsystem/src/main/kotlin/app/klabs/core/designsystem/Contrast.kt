package app.klabs.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/** WCAG contrast ratio of two opaque colours, 1 to 21. */
fun contrast(a: Color, b: Color): Float {
    val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
    return (hi + 0.05f) / (lo + 0.05f)
}

/**
 * The colour pairs in this theme that are too close to read, or an empty list. Every app tests that
 * its brand returns none (see BrandTest in the starter app).
 */
fun KlColors.readabilityProblems(): List<String> {
    fun check(name: String, fg: Color, bg: Color, min: Float) =
        contrast(fg, bg).takeIf { it < min }?.let { "$name is %.2f:1, needs %.1f:1".format(it, min) }
    return listOfNotNull(
        check("ink on bg", ink, bg, 7f),
        check("ink on surface", ink, surface, 7f),
        check("ink on sunk", ink, sunk, 7f),
        check("inkMuted on bg", inkMuted, bg, 4.5f),
        check("inkMuted on surface", inkMuted, surface, 4.5f),
        check("inkMuted on sunk", inkMuted, sunk, 4.5f),
        check("onAccent on accent", onAccent, accent, 4.5f),
        check("accentInk on bg", accentInk, bg, 4.5f),
        check("accentInk on surface", accentInk, surface, 4.5f),
        check("onHighlight on highlight", onHighlight, highlight, 4.5f),
        check("positive on surface", positive, surface, 4.5f),
        check("error on bg", error, bg, 4.5f),
        check("error on surface", error, surface, 4.5f),
        check("onError on error", onError, error, 4.5f),
        check("outline on bg", outline, bg, 3f),
        check("outline on surface", outline, surface, 3f),
    )
}
