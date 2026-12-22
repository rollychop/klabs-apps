package app.klabs.hourtally.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.klabs.core.designsystem.ButtonKind
import app.klabs.core.designsystem.KlButton
import app.klabs.core.designsystem.KlChip
import app.klabs.core.designsystem.KlSpace
import app.klabs.core.designsystem.KlSwitchRow
import app.klabs.core.designsystem.KlTextField
import app.klabs.core.designsystem.rememberHaptics
import app.klabs.hourtally.R
import app.klabs.hourtally.data.Shift
import app.klabs.hourtally.engine.PayEngine
import app.klabs.hourtally.engine.ShiftCheck
import app.klabs.hourtally.engine.ShiftProblem
import app.klabs.hourtally.ui.HourState
import app.klabs.hourtally.ui.HourViewModel
import app.klabs.hourtally.ui.clockHours
import app.klabs.hourtally.ui.fullDate
import app.klabs.hourtally.ui.kit.Confirm
import app.klabs.hourtally.ui.kit.DateDialog
import app.klabs.hourtally.ui.kit.FormPage
import app.klabs.hourtally.ui.kit.Line
import app.klabs.hourtally.ui.kit.MoneyField
import app.klabs.hourtally.ui.kit.PickerField
import app.klabs.hourtally.ui.kit.Problem
import app.klabs.hourtally.ui.kit.StepperRow
import app.klabs.hourtally.ui.kit.TimeDialog
import app.klabs.hourtally.ui.milliToField
import app.klabs.hourtally.ui.money
import app.klabs.hourtally.ui.parseMilli
import app.klabs.hourtally.ui.rate
import app.klabs.hourtally.ui.rememberTimeText
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Adds a shift, or edits [shift]. Without a [date] it suggests the last day a 9 to 5 shift could have ended. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShiftEditor(state: HourState, shift: Shift?, date: LocalDate?, forJob: Long, vm: HourViewModel, onClose: () -> Unit) {
    val zone = ZoneId.of(shift?.zone ?: ZoneId.systemDefault().id)
    val first = shift?.let { Instant.ofEpochMilli(it.startMillis).atZone(zone) }
    val last = shift?.let { Instant.ofEpochMilli(it.endMillis).atZone(zone) }
    val haptics = rememberHaptics()
    val time = rememberTimeText()

    var jobId by rememberSaveable { mutableLongStateOf(shift?.jobId ?: forJob.takeIf { it > 0 } ?: state.job?.id ?: 0) }
    var day by rememberSaveable { mutableLongStateOf((first?.toLocalDate() ?: date ?: LocalDate.now().minusDays(if (LocalTime.now().hour < 17) 1 else 0)).toEpochDay()) }
    var start by rememberSaveable { mutableIntStateOf(first?.toLocalTime()?.toMinute() ?: (9 * 60)) }
    var end by rememberSaveable { mutableIntStateOf(last?.toLocalTime()?.toMinute() ?: (17 * 60)) }
    var endDays by rememberSaveable { mutableIntStateOf(if (first == null || last == null) 0 else ChronoUnit.DAYS.between(first.toLocalDate(), last.toLocalDate()).toInt()) }
    var breakMinutes by rememberSaveable { mutableIntStateOf(shift?.breakMinutes ?: 0) }
    val job = state.jobs.firstOrNull { it.id == jobId } ?: return
    var rateText by rememberSaveable { mutableStateOf(milliToField(shift?.rateMilli ?: job.rateMilli)) }
    var extra by rememberSaveable { mutableStateOf((shift?.differentialMilli ?: 0) > 0) }
    var note by rememberSaveable { mutableStateOf(shift?.note.orEmpty()) }
    var saved by remember { mutableStateOf(false) }
    var touched by rememberSaveable { mutableStateOf(false) }
    var asking by rememberSaveable { mutableStateOf<String?>(null) }

    val startDate = LocalDate.ofEpochDay(day)
    val rateMilli = if (rateText.isBlank()) 0L else parseMilli(rateText, MAX_RATE)
    // Keep the extra pay a saved shift already had, even if the job's amount has changed since.
    val extraMilli = if (!extra) 0L else shift?.differentialMilli?.takeIf { it > 0 && shift.jobId == jobId } ?: job.differentialMilli
    // Times nobody touched keep their exact instant: 1:30 AM happens twice when clocks go back.
    val sameStart = first != null && startDate == first.toLocalDate() && start == first.toLocalTime().toMinute()
    val endDate = startDate.plusDays(endDays.toLong())
    val sameEnd = last != null && endDate == last.toLocalDate() && end == last.toLocalTime().toMinute()
    val draft = Shift(
        id = shift?.id ?: 0, jobId = jobId,
        startMillis = if (sameStart && shift != null) shift.startMillis else startDate.atTime(start.toTime()).atZone(zone).toInstant().toEpochMilli(),
        endMillis = if (sameEnd && shift != null) shift.endMillis else endDate.atTime(end.toTime()).atZone(zone).toInstant().toEpochMilli(),
        zone = zone.id, breakMinutes = breakMinutes, rateMilli = rateMilli ?: 0, differentialMilli = extraMilli, note = note.trim(),
    )
    val others = state.shiftsOf(jobId).filter { it.id != draft.id }
        .map { Instant.ofEpochMilli(it.startMillis) to Instant.ofEpochMilli(it.endMillis) } +
        listOfNotNull(state.open?.takeIf { it.jobId == jobId }?.let { Instant.ofEpochMilli(it.startMillis) to Instant.MAX })
    val problems = ShiftCheck.problems(draft.work(), others)
    val inFuture = draft.endMillis > System.currentTimeMillis()
    val ready = problems.isEmpty() && rateMilli != null && !inFuture
    val close = { if (touched) asking = "leave" else onClose() }
    fun setTimes(s: Int, e: Int) {
        start = s
        end = e
        endDays = if (e > s) 0 else 1
        touched = true
    }

    BackHandler(touched) { asking = "leave" }
    FormPage(
        stringResource(if (shift == null) R.string.add_shift else R.string.edit_shift), close,
        bar = {
            KlButton(stringResource(R.string.save_shift), {
                if (!saved) {
                    saved = true
                    haptics.confirm()
                    vm.saveShift(draft, failed = { saved = false }, onClose)
                }
            }, Modifier.fillMaxWidth(), enabled = ready)
        },
    ) {
        if (state.jobs.size > 1) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(KlSpace.s), verticalArrangement = Arrangement.spacedBy(KlSpace.s)) {
                for (j in state.jobs) KlChip(j.name, j.id == jobId, {
                    if (j.id != jobId) {
                        jobId = j.id
                        rateText = milliToField(if (shift?.jobId == j.id) shift.rateMilli else j.rateMilli)
                        extra = false
                        touched = true
                    }
                })
            }
        }
        PickerField(stringResource(R.string.date), fullDate(startDate), { asking = "date" }, Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(KlSpace.m)) {
            PickerField(stringResource(R.string.start), time(start.toTime()), { asking = "start" }, Modifier.weight(1f))
            PickerField(
                stringResource(R.string.end), time(end.toTime()), { asking = "end" }, Modifier.weight(1f),
                detail = when {
                    endDays == 1 -> stringResource(R.string.next_day)
                    endDays > 1 -> fullDate(startDate.plusDays(endDays.toLong()))
                    else -> null
                },
            )
        }
        StepperRow(
            stringResource(R.string.unpaid_break), stringResource(R.string.minutes, breakMinutes),
            { breakMinutes = ((breakMinutes - 1) / 5 * 5).coerceAtLeast(0); touched = true }.takeIf { breakMinutes > 0 },
            { breakMinutes = (breakMinutes / 5 + 1) * 5; touched = true }.takeIf { breakMinutes < 600 },
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(KlSpace.s), verticalArrangement = Arrangement.spacedBy(KlSpace.s)) {
            for (m in listOf(0, 30, 45, 60)) KlChip(stringResource(R.string.minutes, m), breakMinutes == m, { breakMinutes = m; touched = true })
        }
        if (job.differentialMilli > 0 || extra) {
            KlSwitchRow(
                stringResource(R.string.extra_pay_shift), extra, { extra = it; touched = true },
                detail = stringResource(R.string.extra_pay_amount, rate(if (extraMilli > 0) extraMilli else job.differentialMilli)),
            )
        }
        MoneyField(
            rateText, { rateText = it; touched = true }, stringResource(R.string.hourly_rate), suffix = stringResource(R.string.per_hour),
            error = if (rateMilli == null) stringResource(R.string.bad_amount) else null,
        )
        KlTextField(note, { note = it.take(200); touched = true }, stringResource(R.string.note), placeholder = stringResource(R.string.note_hint))

        for (p in problems) Problem(
            stringResource(
                when (p) {
                    ShiftProblem.END_NOT_AFTER_START -> R.string.problem_end
                    ShiftProblem.BREAK_TOO_LONG -> R.string.problem_break
                    ShiftProblem.LONGER_THAN_24H -> R.string.problem_24h
                    ShiftProblem.OVERLAPS_ANOTHER -> R.string.problem_overlap
                },
            ),
        )
        if (inFuture && problems.isEmpty()) Problem(stringResource(R.string.problem_future))
        if (ShiftProblem.END_NOT_AFTER_START !in problems && ShiftProblem.BREAK_TOO_LONG !in problems) {
            val minutes = PayEngine.workedMinutes(draft.work())
            Line(stringResource(R.string.paid_hours), clockHours(minutes), strong = true)
            if ((rateMilli ?: 0) > 0) {
                val w = draft.work()
                val pay = (w.baseRate + w.differentialRate) * BigDecimal(minutes) / BigDecimal(60)
                Line(stringResource(R.string.straight_pay), money(pay))
            }
        }
        if (shift != null) KlButton(stringResource(R.string.delete_shift), { vm.deleteShift(shift); onClose() }, Modifier.fillMaxWidth(), ButtonKind.QUIET)
    }

    when (asking) {
        "date" -> DateDialog(startDate, LocalDate.now(zone), { day = it.toEpochDay(); touched = true; asking = null }, { asking = null })
        "start" -> TimeDialog(stringResource(R.string.start), start.toTime(), { setTimes(it.toMinute(), end); asking = null }, { asking = null })
        "end" -> TimeDialog(stringResource(R.string.end), end.toTime(), { setTimes(start, it.toMinute()); asking = null }, { asking = null })
        "leave" -> Confirm(
            stringResource(R.string.leave_title), stringResource(R.string.leave_text), stringResource(R.string.leave_yes), stringResource(R.string.keep_editing),
            { asking = null; onClose() }, { asking = null },
        )
    }
}

const val MAX_RATE = 10_000_000L // $10,000 an hour catches a yearly salary typed by mistake.

private fun LocalTime.toMinute() = hour * 60 + minute
private fun Int.toTime(): LocalTime = LocalTime.of(this / 60, this % 60)
