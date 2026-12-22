package app.klabs.core.designsystem

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow

/**
 * A formatted number whose changed digits roll: up when a digit grows, down when it shrinks.
 * Digits keep their place counted from the right, so 9 to 10 rolls the units and adds a ten.
 * TalkBack reads the whole value. With reduced motion the text simply changes.
 */
@Composable
fun RollingNumber(
    value: String,
    modifier: Modifier = Modifier,
    style: TextStyle = Kl.type.numeralL,
    color: Color = Kl.colors.ink,
    maxLines: Int = 1,
    overflow: TextOverflow = TextOverflow.Clip,
) {
    if (Kl.reduceMotion) {
        Text(value, modifier, color = color, style = style, maxLines = maxLines, overflow = overflow)
        return
    }
    Row(modifier.clearAndSetSemantics { text = AnnotatedString(value) }) {
        value.forEachIndexed { i, ch ->
            key(value.length - i) {
                AnimatedContent(
                    ch,
                    transitionSpec = {
                        val up = targetState >= initialState
                        (slideInVertically(digitSpec()) { if (up) it / 2 else -it / 2 } + fadeIn(digitSpec()))
                            .togetherWith(slideOutVertically(digitSpec()) { if (up) -it / 2 else it / 2 } + fadeOut(digitSpec()))
                            .using(SizeTransform(clip = false))
                    },
                    label = "digit",
                ) { Text(it.toString(), color = color, style = style, maxLines = 1) }
            }
        }
    }
}

private fun <T> digitSpec(): androidx.compose.animation.core.FiniteAnimationSpec<T> =
    androidx.compose.animation.core.spring(dampingRatio = 0.9f, stiffness = 500f)
