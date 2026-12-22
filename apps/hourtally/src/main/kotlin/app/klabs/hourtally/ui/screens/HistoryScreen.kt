package app.klabs.hourtally.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.klabs.core.ads.KlabsNativeCard
import app.klabs.core.ads.LocalKlabsAds
import app.klabs.core.designsystem.ButtonKind
import app.klabs.core.designsystem.EmptyState
import app.klabs.core.designsystem.Kl
import app.klabs.core.designsystem.KlButton
import app.klabs.core.designsystem.KlCard
import app.klabs.core.designsystem.KlPage
import app.klabs.core.designsystem.KlPageFrame
import app.klabs.core.designsystem.KlRow
import app.klabs.core.designsystem.KlSpace
import app.klabs.core.designsystem.SectionTitle
import app.klabs.hourtally.Ads
import app.klabs.hourtally.R
import app.klabs.hourtally.cardColors
import app.klabs.hourtally.data.Job
import app.klabs.hourtally.data.Shift
import app.klabs.hourtally.engine.PayEngine
import app.klabs.hourtally.engine.PeriodSummary
import app.klabs.hourtally.export.endDate
import app.klabs.hourtally.export.startDate
import app.klabs.hourtally.ui.HourState
import app.klabs.hourtally.ui.HourViewModel
import app.klabs.hourtally.ui.clockHours
import app.klabs.hourtally.ui.fullDate
import app.klabs.hourtally.ui.kit.Line
import app.klabs.hourtally.ui.kit.Note
import app.klabs.hourtally.ui.kit.PunchCard
import app.klabs.hourtally.ui.kit.WeekTallies
import app.klabs.hourtally.ui.money
import app.klabs.hourtally.ui.range
import app.klabs.hourtally.ui.rememberTimeText
import java.time.LocalDate

/** Pay periods, newest first. */
@Composable
fun HistoryScreen(state: HourState, vm: HourViewModel, onPeriod: (Long, LocalDate) -> Unit, onAddShift: (Long) -> Unit, onExport: (Long) -> Unit) {
    // The running job stays on the clock, but another job's history can still be read here.
    var viewed by rememberSaveable { mutableLongStateOf(0) }
    // Only for the shift it was picked in, so the next clock-in starts on its own job again.
    var viewedDuring by rememberSaveable { mutableLongStateOf(0) }
    val job = state.jobs.firstOrNull { state.open?.startMillis == viewedDuring && it.id == viewed } ?: state.job ?: return
    val periods = remember(state.shifts, job) { PayEngine.periods(state.workOf(job.id), job.terms()) }
    val today = LocalDate.now()
    val title = if (state.jobs.size > 1) stringResource(R.string.history_of, job.name) else stringResource(R.string.history)
    KlPageFrame(title, actions = { JobSwitch(state, job) {
        val open = state.open
        if (open == null) {
            vm.selectJob(it)
        } else {
            viewed = it
            viewedDuring = open.startMillis
        }
    } }) {
        val adsState by LocalKlabsAds.current.state.collectAsState()
        val canShowAds = adsState.canShowAds
        LazyColumn(
            Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(start = KlSpace.margin, end = KlSpace.margin, bottom = KlSpace.xl),
            verticalArrangement = Arrangement.spacedBy(KlSpace.m),
        ) {
            if (periods.isEmpty()) {
                item { EmptyState(stringResource(R.string.history_empty), stringResource(R.string.history_empty_text), stringResource(R.string.add_past_shift), { onAddShift(job.id) }) }
            } else {
                periods.forEachIndexed { i, p ->
                    item(key = p.period.start.toEpochDay()) {
                        PeriodCard(p, job, today in p.period.start..p.period.end) { onPeriod(job.id, p.period.start) }
                    }
                    if (i == AD_AFTER && canShowAds) item(key = "ad") { KlabsNativeCard(Ads.HistoryNative) }
                }
                item { KlButton(stringResource(R.string.export_hours), { onExport(job.id) }, Modifier.fillMaxWidth(), ButtonKind.SECONDARY) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PeriodCard(p: PeriodSummary, job: Job, current: Boolean, onClick: () -> Unit) {
    KlCard(onClick = onClick) {
        FlowRow(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Text(range(p.period), style = Kl.type.titleS, color = Kl.colors.ink)
            Note(if (current) stringResource(R.string.current_period) else stringResource(R.string.payday, fullDate(p.period.payday)))
        }
        FlowRow(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Arrangement.Bottom) {
            Text(clockHours(p.totalMinutes), style = Kl.type.numeralM, color = Kl.colors.ink)
            if (job.hasPay(p)) Text(money(p.gross), style = Kl.type.title.copy(fontFeatureSettings = "tnum"), color = Kl.colors.ink)
        }
        if (p.overtimeMinutes > 0) Text(
            if (job.hasPay(p)) stringResource(R.string.overtime_and_premium, clockHours(p.overtimeMinutes), money(p.premiumPay))
            else stringResource(R.string.overtime_so_far, clockHours(p.overtimeMinutes)),
            style = Kl.type.bodyS, color = cardColors.overtimeText,
        )
    }
}

/** The third period. A newer user sees no ad here. */
private const val AD_AFTER = 2

private fun Job.hasPay(p: PeriodSummary) = p.straightPay.signum() > 0

/** One pay period: what it should pay, its week cards and its shifts. */
@Composable
fun PeriodScreen(state: HourState, jobId: Long, start: LocalDate, onBack: () -> Unit, onShift: (Long) -> Unit, onExport: (LocalDate, LocalDate) -> Unit) {
    val job = state.jobs.firstOrNull { it.id == jobId } ?: return
    val terms = remember(job) { job.terms() }
    val work = remember(state.shifts, jobId) { state.workOf(jobId) }
    val period = remember(start, terms) { PayEngine.periodFor(start, terms) }
    val summary = remember(work, terms, period) { PayEngine.periods(work, terms).firstOrNull { it.period == period } }
    val weeks = remember(work, terms, period) {
        PayEngine.weeks(work, terms).filter { it.end >= period.start && it.start <= period.end }.sortedBy { it.start }
    }
    val shifts = remember(state.shifts, period) { state.shiftsOf(jobId).filter { startDate(it) in period.start..period.end } }

    KlPage(range(period), onBack = onBack) {
        if (summary == null) {
            Note(stringResource(R.string.period_empty))
            return@KlPage
        }
        KlCard {
            Line(stringResource(R.string.regular_hours), clockHours((summary.totalMinutes - summary.overtimeMinutes).coerceAtLeast(0)))
            Line(stringResource(R.string.overtime_hours), clockHours(summary.overtimeMinutes), overtime = summary.overtimeMinutes > 0)
            if (summary.straightPay.signum() > 0) {
                Line(stringResource(R.string.straight_pay_all), money(summary.straightPay))
                Line(stringResource(R.string.overtime_premium), money(summary.premiumPay), overtime = summary.premiumPay.signum() > 0)
                Line(stringResource(R.string.gross_estimate), money(summary.gross), strong = true)
                if (summary.unratedMinutes > 0) Note(stringResource(R.string.unrated_hours, clockHours(summary.unratedMinutes)))
            }
            Line(stringResource(R.string.payday_label), fullDate(period.payday))
            Note(stringResource(R.string.period_note))
        }
        KlButton(stringResource(R.string.export_period), { onExport(period.start, period.end) }, Modifier.fillMaxWidth(), ButtonKind.SECONDARY)
        for (w in weeks) {
            PunchCard {
                Text(range(w.start, w.end), style = Kl.type.titleS, color = Kl.colors.ink)
                WeekTallies(remember(work, w.start) { PayEngine.dayTallies(w.start, work, terms) }, null, null, Modifier.padding(vertical = KlSpace.xs))
                Line(stringResource(R.string.week_total), clockHours(w.totalMinutes), strong = true)
            }
        }
        SectionTitle(stringResource(R.string.shifts), Modifier.padding(top = KlSpace.s))
        if (shifts.any { startDate(it) != endDate(it) }) Note(stringResource(R.string.midnight_note))
        Column { for (s in shifts) ShiftRow(s) { onShift(s.id) } }
        // Keeps the last shift well clear of the banner below.
        Spacer(Modifier.height(48.dp))
    }
}

@Composable
private fun ShiftRow(s: Shift, onClick: () -> Unit) {
    val time = rememberTimeText()
    val times = "${time(s.startMillis, s.zone)} \u2013 ${time(s.endMillis, s.zone)}"
    val detail = buildList {
        add(times)
        if (s.breakMinutes > 0) add(stringResource(R.string.break_short, s.breakMinutes))
        if (s.note.isNotBlank()) add(s.note)
    }.joinToString("\n")
    KlRow(fullDate(startDate(s)), onClick, detail = detail, value = clockHours(PayEngine.workedMinutes(s.work())))
}
