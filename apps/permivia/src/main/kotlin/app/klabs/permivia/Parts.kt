package app.klabs.permivia

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import app.klabs.core.designsystem.Kl
import app.klabs.core.designsystem.KlSpace
import app.klabs.permivia.engine.Topic

@Composable
fun topicName(topic: Topic): String = stringResource(
    when (topic) {
        Topic.SIGNS -> R.string.topic_signs
        Topic.LIGHTS -> R.string.topic_lights
        Topic.RIGHT_OF_WAY -> R.string.topic_right_of_way
        Topic.TURNS -> R.string.topic_turns
        Topic.SPEED -> R.string.topic_speed
        Topic.PARKING -> R.string.topic_parking
        Topic.SHARING -> R.string.topic_sharing
        Topic.ALCOHOL -> R.string.topic_alcohol
        Topic.SAFETY -> R.string.topic_safety
    },
)

/** Describes how a sign looks without giving its meaning away, because the picture is the question. */
@Composable
fun signLook(sign: RoadSign): String {
    val plate = stringResource(
        when (sign.plateName) {
            "OCTAGON" -> R.string.plate_octagon
            "TRIANGLE" -> R.string.plate_triangle
            "HOUSE" -> R.string.plate_house
            "DISC" -> R.string.plate_disc
            "PENNANT" -> R.string.plate_pennant
            "CROSSBUCK" -> R.string.plate_crossbuck
            "SLOW" -> R.string.plate_slow
            "DIAMOND" -> when (sign.colourName) {
                "LIME" -> R.string.plate_diamond_lime
                "ORANGE" -> R.string.plate_diamond_orange
                else -> R.string.plate_diamond_yellow
            }
            else -> when (sign.colourName) {
                "RED" -> R.string.plate_red
                "BLACK" -> R.string.plate_black
                "ORANGE" -> R.string.plate_orange
                "GREEN" -> R.string.plate_green
                "BLUE" -> R.string.plate_blue
                else -> R.string.plate_white
            }
        },
    )
    return when {
        sign.isBan -> stringResource(R.string.sign_ban, plate)
        sign.text.isNotEmpty() -> stringResource(R.string.sign_text, plate, sign.text)
        sign.plateName == "SLOW" || sign.plateName == "CROSSBUCK" -> plate
        else -> stringResource(R.string.sign_picture, plate)
    }
}

/** Progress as a road: the centre line is painted yellow as far as you have come. */
@Composable
fun RoadProgress(fraction: Float, modifier: Modifier = Modifier, onYellow: Boolean = false) {
    val f by animateFloatAsState(fraction.coerceIn(0f, 1f), Kl.dataSpec(), label = "road")
    val asphalt = if (Kl.colors.isDark && !onYellow) Color(0xFF0B0D0F) else Color(0xFF2A3036)
    Canvas(modifier.fillMaxWidth().height(14.dp)) {
        drawRoundRect(asphalt, cornerRadius = CornerRadius(4.dp.toPx()))
        val dash = 12.dp.toPx()
        val step = dash + 8.dp.toPx()
        val thick = 3.dp.toPx()
        val start = 8.dp.toPx()
        val count = ((size.width - 2 * start + step - dash) / step).toInt().coerceAtLeast(1)
        // Spread the dashes so that the last one ends as far from the edge as the first one starts.
        val even = if (count > 1) (size.width - 2 * start - dash) / (count - 1) else 0f
        repeat(count) { i ->
            val x = start + i * even
            val y = (size.height - thick) / 2
            drawRect(Color(0xFF6B747D), Offset(x, y), Size(dash, thick))
            val painted = (f * count - i).coerceIn(0f, 1f)
            if (painted > 0f) drawRect(Color(0xFFFFCB05), Offset(x, y), Size(dash * painted, thick))
        }
    }
}

/** A yellow panel with the black inner line of a warning sign. One per screen, for the number that matters. */
@Composable
fun SignPanel(modifier: Modifier = Modifier, plain: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val fill = if (plain) Kl.colors.surface else Kl.colors.highlight
    val line = if (plain) Kl.colors.ink else Kl.colors.onHighlight
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(fill)
            .padding(6.dp).border(2.5.dp, line, RoundedCornerShape(13.dp))
            .padding(horizontal = KlSpace.l, vertical = KlSpace.l),
        verticalArrangement = Arrangement.spacedBy(KlSpace.s),
        content = content,
    )
}

/** Opens an email about one question. Nothing about the person is added. False when the phone has no email app. */
fun App.reportMistake(questionId: String): Boolean {
    val subject = Uri.encode("Permivia ${BuildConfig.VERSION_NAME}: $questionId")
    val email = Intent(Intent.ACTION_SENDTO, "mailto:${info.supportEmail}?subject=$subject".toUri())
    return try {
        startActivity(email.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}
