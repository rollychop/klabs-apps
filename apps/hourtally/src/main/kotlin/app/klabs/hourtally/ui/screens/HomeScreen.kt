package app.klabs.hourtally.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import app.klabs.core.designsystem.ButtonKind
import app.klabs.core.designsystem.Kl
import app.klabs.core.designsystem.KlButton
import app.klabs.core.designsystem.KlCard
import app.klabs.core.designsystem.KlIconButton
import app.klabs.core.designsystem.KlPage
import app.klabs.core.designsystem.KlSpace
import app.klabs.core.designsystem.KlSwitchRow
import app.klabs.core.designsystem.RollingNumber
import app.klabs.core.designsystem.rememberHaptics
import app.klabs.hourtally.R
import app.klabs.hourtally.cardColors
import app.klabs.hourtally.data.Job
import app.klabs.hourtally.engine.PayEngine
import app.klabs.hourtally.ui.HourState
import app.klabs.hourtally.ui.HourViewModel
import app.klabs.hourtally.ui.clockHours
import app.klabs.hourtally.ui.fullDate
import app.klabs.hourtally.ui.kit.Confirm
import app.klabs.hourtally.ui.kit.Line
import app.klabs.hourtally.ui.kit.Note
import app.klabs.hourtally.ui.kit.Problem
import app.klabs.hourtally.ui.kit.PunchCard
import app.klabs.hourtally.ui.kit.TimeDialog
import app.klabs.hourtally.ui.kit.WeekTallies
import app.klabs.hourtally.ui.kit.icon
import app.klabs.hourtally.ui.money
import app.klabs.hourtally.ui.monthDay
import app.klabs.hourtally.ui.rememberTimeText
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** The clock and this week's card. No ads here, ever: people open it with one thing to do. */
@Composable
fun HomeScreen(state: HourState, now: Long, vm: HourViewModel, onAddShift: (LocalDate?) -> Unit, onEditJob: (Long) -> Unit) {
    val job = state.job ?: return
    val today = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate()
    val running = state.running(now)
    val runningMinutes = running?.let(PayEngine::workedMinutes) ?: 0
    // The ticking second changes nothing until a whole minute has passed.
    val work = remember(state.shifts, job.id, state.open, runningMinutes) { state.workOf(job.id) + listOfNotNull(running) }
    val terms = remember(job) { job.terms() }
    val week = remember(work, terms, today) { PayEngine.week(today, work, terms) }
    val days = remember(work, terms, today) { PayEngine.dayTallies(week.start, work, terms) }

    KlPage(job.name, actions = { if (state.open == null) JobSwitch(state, job, vm::selectJob) }) {
        Clock(state, job, now, runningMinutes, week.totalMinutes, vm)

        PunchCard(Modifier.padding(top = KlSpace.s)) {
            Text(stringResource(R.string.week_of, monthDay(week.start)), style = Kl.type.titleS, color = Kl.colors.ink)
            val left = week.minutesToWeeklyOvertime
            when {
                week.overtimeMinutes > 0 -> Text(
                    stringResource(R.string.overtime_so_far, clockHours(week.overtimeMinutes)),
                    style = Kl.type.bodyS, color = cardColors.overtimeText,
                )
                left != null -> Text(stringResource(R.string.until_overtime, clockHours(left)), style = Kl.type.bodyS, color = Kl.colors.inkMuted)
            }
            WeekTallies(days, today, onAddShift, Modifier.padding(vertical = KlSpace.s))
            if (state.open != null) Line(stringResource(R.string.week_total), clockHours(week.totalMinutes), strong = true)
            if (job.rateMilli > 0) {
                Line(stringResource(R.string.gross_estimate), money(week.gross), strong = true)
                if (week.unratedMinutes > 0) Note(stringResource(R.string.unrated_hours, clockHours(week.unratedMinutes)))
            }
        }
        if (job.rateMilli == 0L) {
            KlButton(stringResource(R.string.add_rate), { onEditJob(job.id) }, Modifier.fillMaxWidth(), ButtonKind.QUIET)
        }
        KlButton(stringResource(R.string.add_past_shift), { onAddShift(null) }, Modifier.fillMaxWidth(), ButtonKind.SECONDARY, icon(R.drawable.ic_plus))
    }
}

@Composable
private fun Clock(state: HourState, job: Job, now: Long, shiftMinutes: Int, weekMinutes: Int, vm: HourViewModel) {
    val haptics = rememberHaptics()
    val open = state.open
    val time = rememberTimeText()
    var asking by rememberSaveable { mutableStateOf<String?>(null) }
    var extra by rememberSaveable(job.id) { mutableStateOf(false) }
    val onBreak = open?.breakStartMillis != null

    Column(verticalArrangement = Arrangement.spacedBy(KlSpace.xs)) {
        AnimatedContent(
            when { open == null -> R.string.off_the_clock; onBreak -> R.string.on_break; else -> R.string.on_the_clock },
            transitionSpec = { fadeIn(Kl_fade) togetherWith fadeOut(Kl_fade) }, label = "status",
        ) { Text(stringResource(it), style = Kl.type.titleS, color = Kl.colors.inkMuted) }

        // One big number: this shift while the clock runs, the week when it doesn't.
        RollingNumber(clockHours(if (open != null) shiftMinutes else weekMinutes))
        if (open == null) {
            Text(stringResource(R.string.hours_this_week), style = Kl.type.body, color = Kl.colors.inkMuted)
        } else {
            val breakMinutes = (open.breakMillisAt(now) / 60_000).toInt()
            val started = Instant.ofEpochMilli(open.startMillis).atZone(ZoneId.of(open.zone)).toLocalDate()
            val today = Instant.ofEpochMilli(now).atZone(ZoneId.of(open.zone)).toLocalDate()
            val since = time(open.startMillis, open.zone)
            Text(
                if (started == today) stringResource(R.string.since, since) else stringResource(R.string.since_day, fullDate(started), since),
                style = Kl.type.body, color = Kl.colors.inkMuted,
            )
            AnimatedVisibility(breakMinutes > 0 || onBreak) {
                Text(stringResource(R.string.break_so_far, breakMinutes), style = Kl.type.body, color = Kl.colors.inkMuted)
            }
        }
    }
    if (open != null && now < open.startMillis - 60_000) Problem(stringResource(R.string.msg_clock_behind))
    if (open != null && now - open.startMillis > LONG_SHIFT) Problem(stringResource(R.string.long_shift), serious = false)

    if (open == null) {
        if (job.differentialMilli > 0) KlSwitchRow(stringResource(R.string.extra_pay_shift), extra, { extra = it }, detail = stringResource(R.string.extra_pay_amount, app.klabs.hourtally.ui.rate(job.differentialMilli)))
        KlButton(stringResource(R.string.clock_in), { haptics.confirm(); vm.clockIn(job.id, extra) }, Modifier.fillMaxWidth())
    } else {
        if (job.differentialMilli > 0) KlSwitchRow(stringResource(R.string.extra_pay_shift), open.withDifferential, vm::setOpenDifferential)
        Row(horizontalArrangement = Arrangement.spacedBy(KlSpace.m)) {
            KlButton(
                stringResource(if (onBreak) R.string.end_break else R.string.start_break),
                { haptics.tick(); vm.toggleBreak() }, Modifier.weight(1f), ButtonKind.SECONDARY,
            )
            KlButton(stringResource(R.string.clock_out), { haptics.confirm(); vm.clockOut() }, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            KlButton(stringResource(R.string.change_start), { asking = "start" }, kind = ButtonKind.QUIET)
            KlButton(stringResource(R.string.discard), { asking = "discard" }, kind = ButtonKind.QUIET)
        }
        if (state.prefs.reminderHours == 0 && !state.prefs.reminderAsked) ReminderOffer(vm)
    }

    if (open != null && asking == "start") {
        val zone = ZoneId.of(open.zone)
        val start = Instant.ofEpochMilli(open.startMillis).atZone(zone)
        TimeDialog(stringResource(R.string.change_start), start.toLocalTime(), { picked ->
            asking = null
            // A time later than now means yesterday: the shift can't start in the future.
            val nowThere = Instant.ofEpochMilli(now).atZone(zone)
            var chosen = nowThere.toLocalDate().atTime(picked).atZone(zone)
            if (chosen.isAfter(nowThere)) chosen = nowThere.toLocalDate().minusDays(1).atTime(picked).atZone(zone)
            vm.setOpenStart(chosen.toInstant().toEpochMilli())
        }, { asking = null })
    }
    if (open != null && asking == "discard") {
        Confirm(
            stringResource(R.string.discard_title), stringResource(R.string.discard_text),
            stringResource(R.string.discard), stringResource(R.string.keep),
            { asking = null; vm.discardOpen() }, { asking = null },
        )
    }
}

/** Shown once, at the first clock-in, when a forgotten clock-out starts to matter. */
@Composable
private fun ReminderOffer(vm: HourViewModel) {
    val setReminder = rememberReminderSwitch(vm)
    KlCard {
        Text(stringResource(R.string.reminder_offer, DEFAULT_REMINDER), style = Kl.type.body, color = Kl.colors.ink)
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(KlSpace.s), Alignment.CenterVertically) {
            KlButton(stringResource(R.string.reminder_yes), { setReminder(true) }, kind = ButtonKind.SECONDARY)
            KlButton(stringResource(R.string.reminder_no), vm::declineReminder, kind = ButtonKind.QUIET)
        }
    }
}

private val Kl_fade = androidx.compose.animation.core.tween<Float>(160)
private const val LONG_SHIFT = 16 * 60 * 60 * 1000L

/** Changes the job on the screen. */
@Composable
fun JobSwitch(state: HourState, job: Job, onSelect: (Long) -> Unit) {
    if (state.jobs.size < 2) return
    var expanded by remember { mutableStateOf(false) }
    Box {
        KlIconButton(icon(R.drawable.ic_down), stringResource(R.string.change_job), { expanded = true })
        DropdownMenu(expanded, { expanded = false }, containerColor = Kl.colors.surface) {
            for (j in state.jobs) {
                DropdownMenuItem(
                    text = { Text(j.name, style = Kl.type.body, color = Kl.colors.ink) },
                    onClick = { expanded = false; onSelect(j.id) },
                    trailingIcon = if (j.id == job.id) ({ androidx.compose.material3.Icon(icon(R.drawable.ic_check), stringResource(R.string.selected), tint = Kl.colors.ink) }) else null,
                )
            }
        }
    }
}
