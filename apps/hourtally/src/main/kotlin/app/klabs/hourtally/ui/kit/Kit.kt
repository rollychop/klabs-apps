package app.klabs.hourtally.ui.kit

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.klabs.hourtally.R
import app.klabs.hourtally.ui.Hour

@Composable
fun MainButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, spring(stiffness = Spring.StiffnessMedium), label = "press")
    Button(
        onClick, modifier.heightIn(min = 56.dp).graphicsLayer { scaleX = scale; scaleY = scale },
        enabled = enabled, interactionSource = source, shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Hour.colors.action, contentColor = Hour.colors.onAction,
            disabledContainerColor = Hour.colors.well, disabledContentColor = Hour.colors.muted,
        ),
    ) { Text(text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center) }
}

@Composable
fun SideButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    OutlinedButton(
        onClick, modifier.heightIn(min = 56.dp), enabled = enabled, shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = Hour.colors.ink),
        border = androidx.compose.foundation.BorderStroke(1.5.dp, if (enabled) Hour.colors.ink else Hour.colors.line),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
    ) { Text(text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center) }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text, modifier.fillMaxWidth().padding(top = 24.dp, bottom = 8.dp).semantics { heading() },
        style = MaterialTheme.typography.titleMedium,
    )
}

@Composable
fun Note(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = MaterialTheme.typography.bodySmall, color = Hour.colors.muted)
}

@Composable
fun FieldError(text: String?) {
    AnimatedVisibility(text != null) {
        Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_alert), null, tint = Hour.colors.error)
            Text(text.orEmpty(), Modifier.padding(start = 8.dp), style = MaterialTheme.typography.bodyMedium, color = Hour.colors.error)
        }
    }
}

/** A label on the left and a value on the right. The value wraps under the label in large text. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun Line(
    label: String, value: String, modifier: Modifier = Modifier,
    overtime: Boolean = false, strong: Boolean = false,
) {
    androidx.compose.foundation.layout.FlowRow(
        modifier.fillMaxWidth().padding(vertical = 6.dp).semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, Modifier.padding(end = 12.dp), style = MaterialTheme.typography.bodyLarge, color = if (strong) Hour.colors.ink else Hour.colors.muted)
        Text(value, style = MaterialTheme.typography.titleMedium, color = if (overtime) Hour.colors.overtimeText else Hour.colors.ink)
    }
}

@Composable
fun LinkRow(title: String, onClick: () -> Unit, modifier: Modifier = Modifier, detail: String? = null, danger: Boolean = false, external: Boolean = false) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 56.dp).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = if (danger) Hour.colors.error else Hour.colors.ink)
            if (detail != null) Note(detail)
        }
        Icon(painterResource(if (external) R.drawable.ic_open else R.drawable.ic_chevron), null, tint = Hour.colors.muted)
    }
}

@Composable
fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier, detail: String? = null) {
    Row(
        modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = 56.dp).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (detail != null) Note(detail)
        }
        Switch(
            checked, null,
            colors = SwitchDefaults.colors(
                checkedTrackColor = Hour.colors.action, checkedThumbColor = Hour.colors.onAction,
                uncheckedTrackColor = Hour.colors.well, uncheckedThumbColor = Hour.colors.muted, uncheckedBorderColor = Hour.colors.muted,
            ),
        )
    }
}

@Composable
fun <T> RadioRows(options: List<Triple<T, String, String?>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        for ((value, title, detail) in options) {
            Row(
                Modifier.fillMaxWidth().selectable(value == selected, role = Role.RadioButton) { onSelect(value) }
                    .heightIn(min = 52.dp).padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(value == selected, null, Modifier.padding(end = 14.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.bodyLarge)
                    if (detail != null) Note(detail)
                }
            }
        }
    }
}

/** Short choices in one row that scrolls sideways when the text is large. */
@Composable
fun <T> Chips(options: List<Pair<T, String>>, selected: T?, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
        for ((value, label) in options) {
            FilterChip(
                selected = value == selected, onClick = { onSelect(value) },
                label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                modifier = Modifier.heightIn(min = 48.dp),
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = Hour.colors.background, labelColor = Hour.colors.ink,
                    selectedContainerColor = Hour.colors.action, selectedLabelColor = Hour.colors.onAction,
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true, selected = value == selected, borderColor = Hour.colors.muted, selectedBorderColor = Hour.colors.action,
                ),
            )
        }
    }
}

@Composable
fun Field(
    value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier,
    money: Boolean = false, error: String? = null, help: String? = null, lines: Int = 1, maxLength: Int = 60,
) {
    OutlinedTextField(
        value, { onChange(it.take(maxLength)) }, modifier.fillMaxWidth(),
        label = { Text(label) }, isError = error != null, singleLine = lines == 1, maxLines = lines,
        prefix = if (money) ({ Text("$") }) else null,
        supportingText = (error ?: help)?.let { { Text(it, style = MaterialTheme.typography.bodySmall) } },
        keyboardOptions = if (money) KeyboardOptions(keyboardType = KeyboardType.Decimal) else KeyboardOptions.Default,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Hour.colors.ink, unfocusedBorderColor = Hour.colors.muted,
            focusedLabelColor = Hour.colors.ink, cursorColor = Hour.colors.ink,
        ),
    )
}

/** A value that opens a picker. */
@Composable
fun PickerField(label: String, value: String, onClick: () -> Unit, modifier: Modifier = Modifier, detail: String? = null) {
    Column(
        modifier.clip(RoundedCornerShape(10.dp)).background(Hour.colors.well)
            .clickable(role = Role.Button, onClick = onClick).heightIn(min = 64.dp).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Note(label)
        Text(value, style = MaterialTheme.typography.titleLarge)
        if (detail != null) Note(detail)
    }
}

@Composable
fun StepperRow(title: String, value: String, onLess: () -> Unit, onMore: () -> Unit, canLess: Boolean, canMore: Boolean, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f).padding(end = 8.dp), style = MaterialTheme.typography.bodyLarge)
        IconButton(onLess, enabled = canLess) { Icon(painterResource(R.drawable.ic_minus), stringResource(R.string.less_of, title)) }
        Text(value, Modifier.widthIn(min = 64.dp), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        IconButton(onMore, enabled = canMore) { Icon(painterResource(R.drawable.ic_plus), stringResource(R.string.more_of, title)) }
    }
}

@Composable
fun Confirm(title: String, text: String, yes: String, no: String, onYes: () -> Unit, onNo: () -> Unit, danger: Boolean = true) {
    AlertDialog(
        onDismissRequest = onNo,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = { Text(text, style = MaterialTheme.typography.bodyLarge) },
        confirmButton = { TextButton(onYes) { Text(yes, color = if (danger) Hour.colors.error else Hour.colors.ink, style = MaterialTheme.typography.labelLarge) } },
        dismissButton = { TextButton(onNo) { Text(no, color = Hour.colors.ink, style = MaterialTheme.typography.labelLarge) } },
        containerColor = Hour.colors.background,
    )
}

/** A full screen with a back arrow, scrolling content and an optional button bar that stays in reach. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubScreen(title: String, onBack: () -> Unit, bar: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Scaffold(
        modifier = Modifier.imePadding(),
        topBar = {
            TopAppBar(
                title = { Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge) },
                navigationIcon = { IconButton(onBack) { Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back)) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Hour.colors.background),
            )
        },
        bottomBar = {
            if (bar != null) Box(Modifier.fillMaxWidth().background(Hour.colors.background).navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp)) { bar() }
        },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad), Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = 640.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, bottom = 32.dp),
                content = content,
            )
        }
    }
}

@Composable
fun ScreenTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.padding(top = 12.dp, bottom = 12.dp).semantics { heading() }, style = MaterialTheme.typography.headlineLarge)
}

