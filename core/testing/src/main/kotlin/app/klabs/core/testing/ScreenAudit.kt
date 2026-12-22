package app.klabs.core.testing

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.core.graphics.ColorUtils
import java.io.File
import java.util.Locale

enum class Issue(val title: String) {
    BLANK_SCREEN("Screen is a single flat colour"),
    MISSING_LABEL("Tappable element has no text or content description"),
    CUT_OFF_TEXT("Text is cut off"),
    FAINT_TEXT("Text barely stands out from its background"),
    CROWDED_TARGET("Small tappable elements are too close together"),
    NO_VISIBLE_CHANGE("Screenshot is identical to the previous step"),
}

data class Finding(val issue: Issue, val detail: String)

/** Accessibility and layout checks run on every screen a journey reaches. */
internal fun auditScreen(compose: ComposeTestRule, screenshot: File): List<Finding> = buildList {
    val tappable = compose.onAllNodes(hasClickAction()).fetchSemanticsNodes(atLeastOneRootRequired = false)
    tappable.filter { it.label().isEmpty() }.forEach { add(Finding(Issue.MISSING_LABEL, it.describe())) }
    tappable.filter { it.isSmall() }.forEach { small ->
        tappable.firstOrNull { it.crowds(small) }?.let {
            add(Finding(Issue.CROWDED_TARGET, "${small.describe()} and ${it.describe()}"))
        }
    }
    val texts = compose.onAllNodes(hasTextLayout, useUnmergedTree = true)
        .fetchSemanticsNodes(atLeastOneRootRequired = false)
    texts.filter { it.isCutOff() }.forEach { add(Finding(Issue.CUT_OFF_TEXT, it.describe())) }

    // A dialog dims the screen behind it, so contrast is only judged when nothing is on top.
    if (compose.onAllNodes(isRoot()).fetchSemanticsNodes(atLeastOneRootRequired = false).size == 1) {
        val bitmap = BitmapFactory.decodeFile(screenshot.path) ?: return@buildList
        texts.filter { it.isFullyVisible() && !it.isDisabled() }.forEach { node ->
            val contrast = bitmap.contrastIn(node.boundsInWindow) ?: return@forEach
            if (contrast < MINIMUM_CONTRAST) {
                add(Finding(Issue.FAINT_TEXT, "${node.describe()} has contrast ${"%.1f".format(Locale.ROOT, contrast)}:1"))
            }
        }
        bitmap.recycle()
    }
}

/** WCAG's minimum for large text. Smaller text needs 4.5, but its thin strokes render lighter than their colour. */
private const val MINIMUM_CONTRAST = 3.0

/** Contrast between the lightest and darkest pixel in [bounds], or null when it is too small to judge. */
private fun Bitmap.contrastIn(bounds: Rect): Double? {
    val left = bounds.left.toInt().coerceIn(0, width)
    val top = bounds.top.toInt().coerceIn(0, height)
    val columns = bounds.right.toInt().coerceIn(0, width) - left
    val rows = bounds.bottom.toInt().coerceIn(0, height) - top
    if (columns < 8 || rows < 8) return null
    val pixels = IntArray(columns * rows)
    getPixels(pixels, 0, columns, left, top, columns, rows)
    val luminances = pixels.distinct().map { ColorUtils.calculateLuminance(it or 0xFF000000.toInt()) }
    return (luminances.max() + 0.05) / (luminances.min() + 0.05)
}

/** False for a row that the edge of a scrolling list cuts through. */
private fun SemanticsNode.isFullyVisible(): Boolean =
    boundsInWindow.width >= size.width - 1 && boundsInWindow.height >= size.height - 1

private fun SemanticsNode.isDisabled(): Boolean =
    generateSequence(this) { it.parent }.any { SemanticsProperties.Disabled in it.config }

private fun SemanticsNode.isSmall(): Boolean {
    val minimum = 48 * layoutInfo.density.density - 1
    return size.width < minimum || size.height < minimum
}

/**
 * Compose stretches the touch area of a small element to 48dp, so small elements only cause
 * wrong taps where that area runs into a neighbour's.
 */
private fun SemanticsNode.crowds(other: SemanticsNode): Boolean {
    if (id == other.id || root != other.root) return false
    val shared = boundsInRoot.intersect(other.touchBoundsInRoot)
    val tolerance = 4 * layoutInfo.density.density
    val nested = boundsInRoot.contains(other.boundsInRoot.center) || other.boundsInRoot.contains(boundsInRoot.center)
    return !nested && shared.width > tolerance && shared.height > tolerance
}

private val hasTextLayout = SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)

private fun SemanticsNode.isCutOff(): Boolean {
    val layouts = mutableListOf<TextLayoutResult>()
    config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
    // hasVisualOverflow can't be used: it is also true for text whose width was only rounded.
    return layouts.any { layout ->
        layout.multiParagraph.didExceedMaxLines || (0 until layout.lineCount).any { line ->
            layout.isLineEllipsized(line) || layout.getLineRight(line) - layout.getLineLeft(line) > layout.size.width + 1
        } || layout.multiParagraph.height > layout.size.height + 1
    }
}

private fun SemanticsNode.label(): String = listOfNotNull(
    config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text },
    config.getOrNull(SemanticsProperties.EditableText)?.text,
    config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(" "),
).joinToString(" ").trim()

private fun SemanticsNode.describe(): String {
    val name = label().ifEmpty { config.getOrNull(SemanticsProperties.TestTag) ?: "unnamed element" }
    val position = positionInRoot
    val density = layoutInfo.density.density
    return "\"${name.take(60)}\" at ${(position.x / density).toInt()},${(position.y / density).toInt()}dp"
}
