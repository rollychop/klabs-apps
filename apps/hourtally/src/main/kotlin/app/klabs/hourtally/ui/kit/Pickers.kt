package app.klabs.hourtally.ui.kit

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.klabs.core.designsystem.ButtonKind
import app.klabs.core.designsystem.Kl
import app.klabs.core.designsystem.KlButton
import app.klabs.hourtally.R
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateDialog(initial: LocalDate, latest: LocalDate?, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) =
                latest == null || !Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate().isAfter(latest)
        },
    )
    val colors = DatePickerDefaults.colors(containerColor = Kl.colors.bg)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        colors = colors,
        confirmButton = {
            KlButton(stringResource(R.string.done), {
                state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) } ?: onDismiss()
            }, kind = ButtonKind.QUIET)
        },
        dismissButton = { KlButton(stringResource(R.string.cancel), onDismiss, kind = ButtonKind.QUIET) },
    ) {
        Box(Modifier.verticalScroll(rememberScrollState())) { DatePicker(state, colors = colors) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeDialog(title: String, initial: LocalTime, onPick: (LocalTime) -> Unit, onDismiss: () -> Unit) {
    val state = rememberTimePickerState(initial.hour, initial.minute, android.text.format.DateFormat.is24HourFormat(LocalContext.current))
    val colors = TimePickerDefaults.colors(
        clockDialColor = Kl.colors.surface, selectorColor = Kl.colors.accent, clockDialSelectedContentColor = Kl.colors.onAccent,
        timeSelectorSelectedContainerColor = Kl.colors.accent, timeSelectorSelectedContentColor = Kl.colors.onAccent,
        timeSelectorUnselectedContainerColor = Kl.colors.surface,
        periodSelectorSelectedContainerColor = Kl.colors.accent, periodSelectorSelectedContentColor = Kl.colors.onAccent,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Kl.colors.bg,
        title = { Text(title, style = Kl.type.title, color = Kl.colors.ink) },
        text = {
            Box(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), Alignment.Center) {
                // The dial needs height. Short or sideways screens get the two number boxes.
                if (LocalConfiguration.current.screenHeightDp >= 600) TimePicker(state, colors = colors) else TimeInput(state, colors = colors)
            }
        },
        confirmButton = { KlButton(stringResource(R.string.done), { onPick(LocalTime.of(state.hour, state.minute)) }, kind = ButtonKind.QUIET) },
        dismissButton = { KlButton(stringResource(R.string.cancel), onDismiss, kind = ButtonKind.QUIET) },
    )
}
