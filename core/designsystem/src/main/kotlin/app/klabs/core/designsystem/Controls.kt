package app.klabs.core.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Shrinks slightly while pressed. Shared by everything tappable that is bigger than an icon. */
@Composable
fun Modifier.pressScale(source: MutableInteractionSource, down: Float = 0.97f): Modifier {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && !Kl.reduceMotion) down else 1f, Kl.pressSpec(), label = "press")
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

enum class ButtonKind { PRIMARY, SECONDARY, QUIET, DANGER }

@Composable
fun KlButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.PRIMARY,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val c = Kl.colors
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val shape = RoundedCornerShape(Kl.shapes.button)
    val (fill, ink) = when (kind) {
        ButtonKind.PRIMARY -> c.accent to c.onAccent
        ButtonKind.SECONDARY -> c.sunk to c.ink
        ButtonKind.QUIET -> Color.Transparent to c.accentInk
        ButtonKind.DANGER -> c.error to c.onError
    }
    Row(
        modifier
            .pressScale(source)
            .alpha(if (enabled) 1f else 0.45f)
            .heightIn(min = if (kind == ButtonKind.QUIET) 48.dp else 54.dp)
            .clip(shape)
            .background(fill)
            .then(if (focused) Modifier.border(2.dp, c.ink, shape) else Modifier)
            .clickable(source, ripple(), enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = if (kind == ButtonKind.QUIET) KlSpace.m else KlSpace.xl, vertical = KlSpace.m),
        horizontalArrangement = Arrangement.spacedBy(KlSpace.s, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(20.dp), tint = ink)
        Text(text, style = Kl.type.label, color = ink, textAlign = TextAlign.Center)
    }
}

/** A round icon button with a 48dp target. [label] is read by TalkBack. */
@Composable
fun KlIconButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    enabled: Boolean = true,
) {
    val c = Kl.colors
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    Box(
        modifier
            .pressScale(source, 0.9f)
            .alpha(if (enabled) 1f else 0.45f)
            .size(48.dp)
            .clip(CircleShape)
            .background(if (filled) c.sunk else Color.Transparent)
            .then(if (focused) Modifier.border(2.dp, c.ink, CircleShape) else Modifier)
            .clickable(source, ripple(), enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, Modifier.size(24.dp), tint = c.ink) }
}

@Composable
fun KlCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    color: Color = Kl.colors.surface,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(Kl.shapes.card)
    val source = remember { MutableInteractionSource() }
    val base = if (onClick != null) {
        modifier.pressScale(source, 0.985f).clip(shape).background(color)
            .clickable(source, ripple(), role = Role.Button, onClick = onClick)
    } else {
        modifier.clip(shape).background(color)
    }
    Column(base.fillMaxWidth().padding(KlSpace.xl), Arrangement.spacedBy(KlSpace.s), content = content)
}

/**
 * A choice of a few options with a thumb that slides to the selected one. When a label doesn't fit
 * its slot (long words, large text) the options stack instead, so words never break in the middle.
 */
@Composable
fun <T> KlSegmented(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
) {
    val c = Kl.colors
    val haptics = rememberHaptics()
    val outer = RoundedCornerShape(Kl.shapes.control)
    val inner = RoundedCornerShape(Kl.shapes.control - 4.dp)
    val labels = options.map { label(it) }
    val style = Kl.type.label
    val measurer = rememberTextMeasurer()
    val widest = labels.maxOf { measurer.measure(it, style, maxLines = 1).size.width }
    val index = options.indexOf(selected).coerceAtLeast(0)

    val option: @Composable (Int, Modifier) -> Unit = { i, m ->
        val on = i == index
        val ink by animateColorAsState(if (on) c.bg else c.inkMuted, label = "ink")
        Box(
            m.heightIn(min = 44.dp).clip(inner)
                .selectable(on, role = Role.RadioButton) {
                    if (!on) {
                        haptics.tick()
                        onSelect(options[i])
                    }
                }
                .padding(horizontal = KlSpace.xs, vertical = KlSpace.s),
            contentAlignment = Alignment.Center,
        ) { Text(labels[i], style = style, color = ink, textAlign = TextAlign.Center) }
    }

    BoxWithConstraints(modifier.fillMaxWidth().clip(outer).background(c.sunk).padding(4.dp)) {
        val slot = maxWidth / options.size
        val fits = with(LocalDensity.current) { widest.toDp() } + KlSpace.s <= slot
        if (fits) {
            val x by animateDpAsState(slot * index, Kl.moveSpec(), label = "thumb")
            Box(Modifier.matchParentSize()) {
                Box(Modifier.offset(x = x).width(slot).fillMaxHeight().clip(inner).background(c.ink))
            }
            Row(Modifier.selectableGroup()) { options.indices.forEach { option(it, Modifier.width(slot)) } }
        } else {
            Column(Modifier.selectableGroup()) {
                options.indices.forEach { i ->
                    val fill by animateColorAsState(if (i == index) c.ink else Color.Transparent, label = "fill")
                    option(i, Modifier.fillMaxWidth().clip(inner).background(fill))
                }
            }
        }
    }
}

/** A filter chip. */
@Composable
fun KlChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = Kl.colors
    val source = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(Kl.shapes.control)
    val fill by animateColorAsState(if (selected) c.ink else c.sunk, label = "chip")
    val ink by animateColorAsState(if (selected) c.bg else c.ink, label = "chipInk")
    Box(
        modifier.pressScale(source).heightIn(min = 48.dp).clip(shape).background(fill)
            .selectable(selected, source, ripple(), role = Role.Checkbox, onClick = onClick)
            .padding(horizontal = KlSpace.l, vertical = KlSpace.s),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = Kl.type.label, color = ink) }
}

/** The switch drawing on its own. Put it in a row that is itself toggleable, like [KlSwitchRow]. */
@Composable
fun KlSwitch(checked: Boolean, modifier: Modifier = Modifier) {
    val c = Kl.colors
    val x by animateDpAsState(if (checked) 22.dp else 0.dp, Kl.moveSpec(), label = "switch")
    val track by animateColorAsState(if (checked) c.accent else c.sunk, label = "track")
    val edge by animateColorAsState(if (checked) c.accent else c.outline, label = "edge")
    Box(modifier.size(52.dp, 30.dp).clip(CircleShape).background(track).border(1.5.dp, edge, CircleShape).padding(5.dp)) {
        Box(Modifier.offset(x = x).size(20.dp).clip(CircleShape).background(if (checked) c.onAccent else c.outline))
    }
}

@Composable
fun KlSwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier, detail: String? = null) {
    val haptics = rememberHaptics()
    KlRowFrame(
        title, detail,
        modifier.toggleable(checked, role = Role.Switch) {
            haptics.tick()
            onChange(it)
        },
    ) { KlSwitch(checked) }
}

/** A tappable settings or list row. [value] is the current choice, shown at the end. */
@Composable
fun KlRow(title: String, onClick: () -> Unit, modifier: Modifier = Modifier, detail: String? = null, value: String? = null) {
    KlRowFrame(title, detail, modifier.clickable(role = Role.Button, onClick = onClick)) {
        if (value != null) Text(value, style = Kl.type.bodyS, color = Kl.colors.inkMuted)
    }
}

@Composable
private fun KlRowFrame(title: String, detail: String?, modifier: Modifier, end: @Composable () -> Unit) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = KlSpace.xl, vertical = KlSpace.m),
        horizontalArrangement = Arrangement.spacedBy(KlSpace.l),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = Kl.type.titleS, color = Kl.colors.ink)
            if (detail != null) Text(detail, style = Kl.type.bodyS, color = Kl.colors.inkMuted)
        }
        end()
    }
}

/** A labelled input. The label stays visible while typing; [error] replaces [help] below it. */
@Composable
fun KlTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    prefix: String? = null,
    suffix: String? = null,
    help: String? = null,
    error: String? = null,
    singleLine: Boolean = true,
    keyboard: KeyboardOptions = KeyboardOptions.Default,
    actions: KeyboardActions = KeyboardActions.Default,
) {
    val c = Kl.colors
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val shape: Shape = RoundedCornerShape(Kl.shapes.control)
    val edge by animateColorAsState(if (error != null) c.error else if (focused) c.accentInk else c.outline, label = "field")
    Column(modifier) {
        Text(label, style = Kl.type.label, color = c.ink, modifier = Modifier.clearAndSetSemantics {})
        Spacer(Modifier.height(KlSpace.s))
        BasicTextField(
            value, onValueChange,
            Modifier.fillMaxWidth().semantics {
                contentDescription = label
                if (error != null) error(error)
            },
            textStyle = Kl.type.body.copy(color = c.ink),
            singleLine = singleLine,
            keyboardOptions = keyboard,
            keyboardActions = actions,
            interactionSource = source,
            cursorBrush = SolidColor(c.accentInk),
            decorationBox = { field ->
                Row(
                    Modifier.heightIn(min = 54.dp).clip(shape).background(c.surface)
                        .border(BorderStroke(if (focused || error != null) 2.dp else 1.dp, edge), shape)
                        .padding(horizontal = KlSpace.l, vertical = KlSpace.m),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(KlSpace.xs),
                ) {
                    if (prefix != null) Text(prefix, style = Kl.type.body, color = c.inkMuted)
                    Box(Modifier.weight(1f)) {
                        if (value.isEmpty()) Text(placeholder, style = Kl.type.body, color = c.inkMuted)
                        field()
                    }
                    if (suffix != null) Text(suffix, style = Kl.type.body, color = c.inkMuted)
                }
            },
        )
        val note = error ?: help
        if (note != null) {
            Spacer(Modifier.height(KlSpace.xs))
            Text(note, style = Kl.type.bodyS, color = if (error != null) c.error else c.inkMuted)
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.semantics { heading() }, style = Kl.type.title, color = Kl.colors.ink)
}

/** A progress bar that glides to [fraction]. Give it a [label] unless the number is written next to it. */
@Composable
fun KlProgress(fraction: Float, modifier: Modifier = Modifier, label: String? = null, color: Color = Kl.colors.accent) {
    val f by animateFloatAsState(fraction.coerceIn(0f, 1f), Kl.dataSpec(), label = "progress")
    Box(
        modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(Kl.colors.sunk)
            .then(if (label != null) Modifier.semantics { contentDescription = label } else Modifier),
    ) { Box(Modifier.fillMaxWidth(f).fillMaxHeight().clip(CircleShape).background(color)) }
}

/** What an empty list says: what goes here and the button that starts it. */
@Composable
fun EmptyState(title: String, body: String, action: String?, onAction: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(vertical = KlSpace.xxl), verticalArrangement = Arrangement.spacedBy(KlSpace.s)) {
        Text(title, style = Kl.type.headline, color = Kl.colors.ink)
        Text(body, style = Kl.type.body, color = Kl.colors.inkMuted)
        if (action != null) {
            Spacer(Modifier.height(KlSpace.s))
            KlButton(action, onAction)
        }
    }
}

/** A label over a number. */
@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(Kl.shapes.card)).background(Kl.colors.surface).padding(KlSpace.l)
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(KlSpace.xs),
    ) {
        Text(label, style = Kl.type.bodyS, color = Kl.colors.inkMuted)
        RollingNumber(value, style = Kl.type.numeralM, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
