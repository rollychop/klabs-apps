package app.klabs.hourtally.ui.screens

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import app.klabs.core.designsystem.ButtonKind
import app.klabs.core.designsystem.Kl
import app.klabs.core.designsystem.KlButton
import app.klabs.core.designsystem.KlPage
import app.klabs.core.designsystem.KlSegmented
import app.klabs.core.designsystem.KlSpace
import app.klabs.core.designsystem.KlTextField
import app.klabs.hourtally.R
import app.klabs.hourtally.export.Timesheet
import app.klabs.hourtally.ui.ExportKind
import app.klabs.hourtally.ui.HourState
import app.klabs.hourtally.ui.HourViewModel
import app.klabs.hourtally.ui.Message
import app.klabs.hourtally.ui.fullDate
import app.klabs.hourtally.ui.kit.DateDialog
import app.klabs.hourtally.ui.kit.Note
import app.klabs.hourtally.ui.kit.Option
import app.klabs.hourtally.ui.kit.PickerField
import app.klabs.hourtally.ui.kit.RadioRows
import java.io.File
import java.time.LocalDate

/** Makes a PDF or CSV for the chosen dates. [onSaved] runs after a file is safely written. */
@Composable
fun ExportScreen(state: HourState, vm: HourViewModel, from: LocalDate, to: LocalDate, forJob: Long, onBack: () -> Unit, onShare: (File, String) -> Unit, onSaved: () -> Unit) {
    var start by rememberSaveable { mutableLongStateOf(from.toEpochDay()) }
    var end by rememberSaveable { mutableLongStateOf(to.toEpochDay()) }
    var jobId by rememberSaveable { mutableLongStateOf(forJob) }
    var kind by rememberSaveable { mutableStateOf(ExportKind.PDF) }
    var name by rememberSaveable { mutableStateOf(state.prefs.workerName) }
    var picking by rememberSaveable { mutableStateOf<String?>(null) }
    val sheet = remember(state.jobs, state.shifts, start, end, jobId, name) {
        Timesheet(
            if (jobId == 0L) state.jobs else state.jobs.filter { it.id == jobId }, state.shifts,
            LocalDate.ofEpochDay(start), LocalDate.ofEpochDay(end), name.trim(),
        )
    }
    val savers = ExportKind.entries.associateWith { k ->
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(k.mime)) { uri ->
            if (uri != null) vm.saveExport(sheet, k, uri, onSaved)
        }
    }

    KlPage(stringResource(R.string.export_hours), onBack = onBack) {
        Row(horizontalArrangement = Arrangement.spacedBy(KlSpace.m)) {
            PickerField(stringResource(R.string.from), fullDate(sheet.from), { picking = "from" }, Modifier.weight(1f))
            PickerField(stringResource(R.string.to), fullDate(sheet.to), { picking = "to" }, Modifier.weight(1f))
        }
        if (state.jobs.size > 1) RadioRows(
            listOf(Option(0L, stringResource(R.string.all_jobs))) + state.jobs.map { Option(it.id, it.name) }, jobId, { jobId = it },
        )
        KlSegmented(ExportKind.entries, kind, { kind = it }, { stringResource(if (it == ExportKind.PDF) R.string.pdf_kind else R.string.csv_kind) })
        if (kind == ExportKind.PDF) {
            KlTextField(name, { name = it.take(60); vm.setWorkerName(name) }, stringResource(R.string.worker_name), placeholder = stringResource(R.string.worker_name_hint), keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
        } else {
            Note(stringResource(R.string.csv_note))
        }
        val count = if (kind == ExportKind.PDF) sheet.rows.size else sheet.started.size
        Text(
            if (count == 0) stringResource(R.string.export_none) else pluralStringResource(R.plurals.export_count, count, count),
            style = Kl.type.titleS, color = Kl.colors.ink,
        )
        Note(stringResource(R.string.export_warning))
        KlButton(stringResource(R.string.save_file), {
            try {
                savers.getValue(kind).launch("${sheet.fileName}.${kind.extension}")
            } catch (_: ActivityNotFoundException) {
                vm.say(Message(R.string.msg_no_app))
            }
        }, Modifier.fillMaxWidth(), enabled = count > 0)
        KlButton(stringResource(R.string.share_file), { vm.shareExport(sheet, kind) { onShare(it, kind.mime) } }, Modifier.fillMaxWidth(), ButtonKind.SECONDARY, enabled = count > 0)
    }
    when (picking) {
        "from" -> DateDialog(sheet.from, null, { start = it.toEpochDay(); if (end < start) end = start; picking = null }, { picking = null })
        "to" -> DateDialog(sheet.to, null, { end = it.toEpochDay(); if (start > end) start = end; picking = null }, { picking = null })
    }
}
