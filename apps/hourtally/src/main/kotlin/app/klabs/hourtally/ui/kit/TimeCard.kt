package app.klabs.hourtally.ui.kit

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.klabs.hourtally.R
import app.klabs.hourtally.engine.DayTally
import app.klabs.core.designsystem.Kl
import app.klabs.core.designsystem.KlMotion
import app.klabs.hourtally.cardColors
import app.klabs.hourtally.ui.clockHours
import app.klabs.hourtally.ui.shortDay
import app.klabs.hourtally.ui.spokenDate
import java.time.LocalDate
import kotlin.math.min

/** A card with one corner cut off, like the ones that only fit the punch clock one way up. */
object PunchCardShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val cut = with(density) { 26.dp.toPx() }
        val r = with(density) { 6.dp.toPx() }
        return Outline.Generic(
            Path().apply {
                moveTo(r, 0f)
                lineTo(size.width - cut, 0f)
                lineTo(size.width, cut)
                lineTo(size.width, size.height - r)
                quadraticTo(size.width, size.height, size.width - r, size.height)
                lineTo(r, size.height)
                quadraticTo(0f, size.height, 0f, size.height - r)
                lineTo(0f, r)
                quadraticTo(0f, 0f, r, 0f)
                close()
            },
        )
    }
}

@Composable
fun PunchCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(PunchCardShape).background(cardColors.card)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        content = content,
    )
}

private class Stroke(val slot: Int, val amount: Float, val overtime: Boolean)

/** One stroke an hour in gates of five. A part of an hour is a shorter stroke. */
private fun strokes(day: DayTally): List<Stroke> = buildList {
    fun put(minutes: Int, overtime: Boolean) {
        repeat(minutes / 60) { add(Stroke(size, 1f, overtime)) }
        if (minutes % 60 > 0) add(Stroke(size, (minutes % 60) / 60f, overtime))
    }
    put(day.regularMinutes, false)
    put(day.overtimeMinutes, true)
}

@Composable
fun TallyMarks(day: DayTally, drawn: Float, modifier: Modifier = Modifier) {
    val ink = Kl.colors.ink
    val red = Kl.colors.highlight
    val marks = remember(day) { strokes(day) }
    Canvas(modifier.height(22.dp)) {
        if (marks.isEmpty()) return@Canvas
        val gates = (marks.size + 4) / 5
        // A gate is four uprights and one slash across them. Long days shrink to fit.
        val slot = min(9.dp.toPx(), size.width / (gates * 4.9f))
        val width = min(3.2.dp.toPx(), slot * 0.42f)
        val visible = drawn * marks.size
        for ((i, m) in marks.withIndex()) {
            val part = (visible - i).coerceIn(0f, 1f) * m.amount
            if (part <= 0f) continue
            val left = (m.slot / 5) * slot * 4.9f + slot * 0.5f
            val pos = m.slot % 5
            val color = if (m.overtime) red else ink
            if (pos < 4) {
                val x = left + pos * slot
                drawLine(color, Offset(x, size.height - width / 2), Offset(x, size.height - width / 2 - (size.height - width) * part), width, StrokeCap.Round)
            } else {
                val from = Offset(left - slot * 0.35f, size.height * 0.78f)
                val to = Offset(left + slot * 3.35f, size.height * 0.22f)
                drawLine(color, from, from + (to - from) * part, width, StrokeCap.Round)
            }
        }
    }
}

/** The week as a time card: seven rows of tally marks. Tapping a day adds a shift to it. */
@Composable
fun WeekTallies(days: List<DayTally>, today: LocalDate?, onDay: ((LocalDate) -> Unit)?, modifier: Modifier = Modifier) {
    // The strokes draw themselves once, not again each time the screen comes back.
    var seen by rememberSaveable { mutableStateOf(false) }
    val still = seen || Kl.reduceMotion
    val drawn = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) {
        seen = true
        drawn.animateTo(1f, tween(700, easing = KlMotion.standard))
    }
    Column(modifier) {
        days.forEachIndexed { i, day ->
            if (i > 0) HorizontalDivider(color = cardColors.line)
            DayRow(day, drawn.value, today, onDay)
        }
    }
}

@Composable
private fun DayRow(day: DayTally, drawn: Float, today: LocalDate?, onDay: ((LocalDate) -> Unit)?) {
    val isToday = day.date == today
    val future = today != null && day.date > today
    val spoken = when {
        day.totalMinutes == 0 -> stringResource(R.string.day_spoken_none, spokenDate(day.date))
        day.overtimeMinutes == 0 -> stringResource(R.string.day_spoken, spokenDate(day.date), day.totalMinutes / 60, day.totalMinutes % 60)
        else -> stringResource(
            R.string.day_spoken_overtime, spokenDate(day.date), day.totalMinutes / 60, day.totalMinutes % 60,
            day.overtimeMinutes / 60, day.overtimeMinutes % 60,
        )
    }
    val add = stringResource(R.string.add_shift)
    val clickable = onDay != null && !future
    Row(
        Modifier.fillMaxWidth()
            .then(if (clickable) Modifier.clickable(role = Role.Button) { onDay?.invoke(day.date) } else Modifier)
            .clearAndSetSemantics {
                contentDescription = spoken
                if (clickable) onClick(add) { onDay?.invoke(day.date); true }
            }
            .heightIn(min = 40.dp).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val c = Kl.colors
        Text(
            shortDay(day.date),
            // Grows with the text size, so the marks still start in one column.
            Modifier.widthIn(min = with(LocalDensity.current) { 68.sp.toDp() }).padding(end = 6.dp),
            style = Kl.type.body,
            fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal,
            color = if (isToday) c.ink else c.inkMuted,
        )
        TallyMarks(day, drawn, Modifier.weight(1f).padding(end = 10.dp))
        Text(
            if (day.totalMinutes == 0) (if (isToday) stringResource(R.string.today) else "") else clockHours(day.totalMinutes),
            style = if (day.totalMinutes == 0) Kl.type.bodyS else Kl.type.titleS,
            color = when {
                day.totalMinutes == 0 -> c.inkMuted
                day.overtimeMinutes > 0 -> cardColors.overtimeText
                else -> c.ink
            },
        )
    }
}
