package app.klabs.hourtally.ui.screens

import android.Manifest
import android.content.ActivityNotFoundException
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.klabs.core.appshell.Group
import app.klabs.core.designsystem.KlRow
import app.klabs.core.designsystem.KlSpace
import app.klabs.core.designsystem.KlSwitchRow
import app.klabs.hourtally.R
import app.klabs.hourtally.reminder.Reminder
import app.klabs.hourtally.ui.HourState
import app.klabs.hourtally.ui.HourViewModel
import app.klabs.hourtally.ui.Message
import app.klabs.hourtally.ui.kit.Confirm
import app.klabs.hourtally.ui.kit.Note
import app.klabs.hourtally.ui.kit.StepperRow
import app.klabs.hourtally.ui.rate
import java.time.LocalDate

/** HourTally's own part of the shared settings screen. */
@Composable
fun ColumnScope.HourSettings(state: HourState, vm: HourViewModel, onJob: (Long) -> Unit, onExport: () -> Unit, onSources: () -> Unit) {
    var asking by rememberSaveable { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val hours = state.prefs.reminderHours
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.setReminder(DEFAULT_REMINDER) else vm.say(Message(R.string.msg_notifications_off))
    }
    val saveBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { it?.let(vm::saveBackup) }
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(vm::restore) }
    fun tryTo(launch: () -> Unit) = try {
        launch()
    } catch (_: ActivityNotFoundException) {
        vm.say(Message(R.string.msg_no_app))
    }

    Group(stringResource(R.string.jobs)) {
        for (j in state.jobs) KlRow(j.name, { onJob(j.id) }, value = if (j.rateMilli > 0) stringResource(R.string.rate_an_hour, rate(j.rateMilli)) else null)
        KlRow(stringResource(R.string.add_job), { onJob(0) })
    }
    Group(stringResource(R.string.reminder)) {
        KlSwitchRow(stringResource(R.string.reminder_switch), hours > 0, { on ->
            when {
                !on -> vm.setReminder(0)
                Reminder.allowed(context) -> vm.setReminder(DEFAULT_REMINDER)
                Build.VERSION.SDK_INT >= 33 -> askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                else -> vm.say(Message(R.string.msg_notifications_off))
            }
        }, detail = stringResource(R.string.reminder_detail))
        if (hours > 0) StepperRow(
            stringResource(R.string.reminder_after), stringResource(R.string.hours_count, hours),
            { vm.setReminder(hours - 1) }.takeIf { hours > 1 }, { vm.setReminder(hours + 1) }.takeIf { hours < 24 },
            Modifier.padding(horizontal = KlSpace.xl),
        )
    }
    Group(stringResource(R.string.your_data)) {
        KlRow(stringResource(R.string.export_hours), onExport, detail = stringResource(R.string.export_detail))
        KlRow(stringResource(R.string.back_up), { tryTo { saveBackup.launch("hourtally-backup-${LocalDate.now()}.json") } }, detail = stringResource(R.string.back_up_detail))
        KlRow(stringResource(R.string.restore), { asking = "restore" }, detail = stringResource(R.string.restore_detail))
        KlRow(stringResource(R.string.delete_all), { asking = "delete" })
        Note(stringResource(R.string.data_note), Modifier.padding(horizontal = KlSpace.xl, vertical = KlSpace.s))
    }
    Group(stringResource(R.string.about_numbers)) {
        KlRow(stringResource(R.string.sources_title), onSources, detail = stringResource(R.string.sources_detail))
    }

    when (asking) {
        "restore" -> Confirm(
            stringResource(R.string.restore_title), stringResource(R.string.restore_text), stringResource(R.string.choose_file), stringResource(R.string.cancel),
            { asking = null; tryTo { openBackup.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) } }, { asking = null },
        )
        "delete" -> Confirm(
            stringResource(R.string.delete_all_title), stringResource(R.string.delete_all_text), stringResource(R.string.delete), stringResource(R.string.keep_data),
            { asking = null; vm.deleteEverything() }, { asking = null },
        )
    }
}

private const val DEFAULT_REMINDER = 10
