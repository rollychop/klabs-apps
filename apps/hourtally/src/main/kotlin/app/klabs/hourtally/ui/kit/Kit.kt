package app.klabs.hourtally.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.klabs.core.designsystem.ButtonKind
import app.klabs.core.designsystem.Kl
import app.klabs.core.designsystem.KlButton
import app.klabs.core.designsystem.KlIconButton
import app.klabs.core.designsystem.KlPage
import app.klabs.core.designsystem.KlSpace
import app.klabs.core.designsystem.KlTextField
import app.klabs.hourtally.R
import app.klabs.hourtally.cardColors

@Composable
fun icon(id: Int): ImageVector = ImageVector.vectorResource(id)

@Composable
fun Note(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = Kl.type.bodyS, color = Kl.colors.inkMuted)
}

/** Something that needs attention, with an icon so it never depends on colour alone. */
@Composable
fun Problem(text: String, modifier: Modifier = Modifier, serious: Boolean = true) {
    val tint = if (serious) Kl.colors.error else Kl.colors.ink
    Row(modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(KlSpace.s)) {
        Icon(icon(R.drawable.ic_alert), null, Modifier.size(20.dp), tint = tint)
        Text(text, style = Kl.type.bodyS, color = tint)
    }
}

/** A label on the left and a value on the right. The value drops below when the text is large. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Line(label: String, value: String, modifier: Modifier = Modifier, overtime: Boolean = false, strong: Boolean = false) {
    FlowRow(
        modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, Modifier.padding(end = KlSpace.m), style = if (strong) Kl.type.titleS else Kl.type.body, color = if (strong) Kl.colors.ink else Kl.colors.inkMuted)
        Text(value, style = Kl.type.titleS.copy(fontFeatureSettings = "tnum"), color = if (overtime) cardColors.overtimeText else Kl.colors.ink)
    }
}

data class Option<T>(val value: T, val title: String, val detail: String? = null)

@Composable
fun <T> RadioRows(options: List<Option<T>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    val c = Kl.colors
    Column(modifier.selectableGroup()) {
        for (o in options) {
            val on = o.value == selected
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(Kl.shapes.control))
                    .selectable(on, role = Role.RadioButton) { onSelect(o.value) }
                    .heightIn(min = 52.dp).padding(vertical = KlSpace.s),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(KlSpace.m),
            ) {
                Box(
                    Modifier.size(22.dp).border(2.dp, if (on) c.ink else c.outline, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { if (on) Box(Modifier.size(12.dp).clip(CircleShape).background(c.ink)) }
                Column(Modifier.weight(1f)) {
                    Text(o.title, style = Kl.type.body, color = c.ink)
                    if (o.detail != null) Note(o.detail)
                }
            }
        }
    }
}

/** A value that opens a picker. */
@Composable
fun PickerField(label: String, value: String, onClick: () -> Unit, modifier: Modifier = Modifier, detail: String? = null) {
    Column(
        modifier.clip(RoundedCornerShape(Kl.shapes.control)).background(Kl.colors.surface)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 68.dp).padding(horizontal = KlSpace.l, vertical = KlSpace.m),
        verticalArrangement = Arrangement.Center,
    ) {
        Note(label)
        Text(value, style = Kl.type.title.copy(fontFeatureSettings = "tnum"), color = Kl.colors.ink)
        if (detail != null) Note(detail)
    }
}

@Composable
fun StepperRow(title: String, value: String, onLess: (() -> Unit)?, onMore: (() -> Unit)?, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f).padding(end = KlSpace.s), style = Kl.type.body, color = Kl.colors.ink)
        KlIconButton(icon(R.drawable.ic_minus), stringResource(R.string.less_of, title), onLess ?: {}, filled = true, enabled = onLess != null)
        Text(value, Modifier.widthIn(min = 72.dp), style = Kl.type.titleS, color = Kl.colors.ink, textAlign = TextAlign.Center)
        KlIconButton(icon(R.drawable.ic_plus), stringResource(R.string.more_of, title), onMore ?: {}, filled = true, enabled = onMore != null)
    }
}

@Composable
fun MoneyField(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, help: String? = null, error: String? = null, suffix: String? = null) {
    KlTextField(
        value, { onChange(it.take(14)) }, label, modifier, prefix = "$", suffix = suffix, help = help, error = error,
        keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
    )
}

@Composable
fun Confirm(title: String, text: String, yes: String, no: String, onYes: () -> Unit, onNo: () -> Unit, onDismiss: () -> Unit = onNo, kind: ButtonKind = ButtonKind.DANGER) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Kl.colors.bg,
        title = { Text(title, style = Kl.type.headline, color = Kl.colors.ink) },
        text = { Text(text, style = Kl.type.body, color = Kl.colors.ink) },
        confirmButton = { KlButton(yes, onYes, kind = kind) },
        dismissButton = { KlButton(no, onNo, kind = ButtonKind.QUIET) },
    )
}

/** An inner page whose main button stays in reach above the keyboard. */
@Composable
fun FormPage(title: String, onBack: (() -> Unit)?, bar: @Composable () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().background(Kl.colors.bg).imePadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.weight(1f)) { KlPage(title, onBack = onBack, content = content) }
        Box(Modifier.widthIn(max = KlSpace.maxContent).fillMaxWidth().padding(horizontal = KlSpace.margin, vertical = KlSpace.m)) { bar() }
    }
}
