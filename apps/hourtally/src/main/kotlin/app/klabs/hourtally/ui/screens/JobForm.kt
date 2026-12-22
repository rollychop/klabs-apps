package app.klabs.hourtally.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import app.klabs.core.designsystem.ButtonKind
import app.klabs.core.designsystem.Kl
import app.klabs.core.designsystem.KlButton
import app.klabs.core.designsystem.KlChip
import app.klabs.core.designsystem.KlSegmented
import app.klabs.core.designsystem.KlSpace
import app.klabs.core.designsystem.KlTextField
import app.klabs.core.designsystem.SectionTitle
import app.klabs.hourtally.R
import app.klabs.hourtally.data.Job
import app.klabs.hourtally.engine.Eligibility
import app.klabs.hourtally.engine.PayPeriodType
import app.klabs.hourtally.ui.HourViewModel
import app.klabs.hourtally.ui.fullDate
import app.klabs.hourtally.ui.kit.Confirm
import app.klabs.hourtally.ui.kit.DateDialog
import app.klabs.hourtally.ui.kit.FormPage
import app.klabs.hourtally.ui.kit.MoneyField
import app.klabs.hourtally.ui.kit.Note
import app.klabs.hourtally.ui.kit.Option
import app.klabs.hourtally.ui.kit.PickerField
import app.klabs.hourtally.ui.kit.RadioRows
import app.klabs.hourtally.ui.kit.StepperRow
import app.klabs.hourtally.ui.milliToField
import app.klabs.hourtally.ui.parseMilli
import kotlinx.serialization.json.Json
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

fun newJob(name: String): Job = Job(
    name = name, rateMilli = 0,
    periodAnchorDay = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY)).toEpochDay(),
)

private val JobSaver = Saver<Job, String>({ Json.encodeToString(Job.serializer(), it) }, { Json.decodeFromString(Job.serializer(), it) })

private enum class Rule { WEEK_40, DAY_8, DAY_8_12, NONE }

private val Job.rule: Rule
    get() = when {
        dailyAfterMinutes > 0 && dailySecondAfterMinutes > 0 -> Rule.DAY_8_12
        dailyAfterMinutes > 0 -> Rule.DAY_8
        weeklyAfterMinutes > 0 -> Rule.WEEK_40
        else -> Rule.NONE
    }

private fun Job.with(rule: Rule) = copy(
    weeklyAfterMinutes = if (rule == Rule.NONE) 0 else 2400,
    dailyAfterMinutes = if (rule == Rule.DAY_8 || rule == Rule.DAY_8_12) 480 else 0,
    dailySecondAfterMinutes = if (rule == Rule.DAY_8_12) 720 else 0,
)

/** The form's three groups. Onboarding shows them one at a time, the job page all together. */
@Composable
private fun NameAndRate(job: Job, onChange: (Job) -> Unit, rateText: String, onRate: (String) -> Unit, extraText: String, onExtra: (String) -> Unit) {
    KlTextField(
        job.name, { onChange(job.copy(name = it.take(40))) }, stringResource(R.string.job_name), placeholder = stringResource(R.string.job_name_hint),
        keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
    )
    MoneyField(
        rateText, onRate, stringResource(R.string.hourly_rate), suffix = stringResource(R.string.per_hour),
        help = if (job.id != 0L) stringResource(R.string.rate_help_edit) else null, error = badRate(rateText),
    )
    MoneyField(
        extraText, onExtra, stringResource(R.string.extra_pay), suffix = stringResource(R.string.per_hour),
        help = stringResource(R.string.extra_pay_help), error = badRate(extraText),
    )
}

@Composable
private fun badRate(text: String): String? =
    if (text.isNotBlank() && parseMilli(text, MAX_RATE) == null) stringResource(R.string.bad_amount) else null

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeekAndRule(job: Job, onChange: (Job) -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    if (job.id != 0L) Note(stringResource(R.string.rules_change_past))
    Text(stringResource(R.string.week_starts), style = Kl.type.label, color = Kl.colors.ink)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(KlSpace.s), verticalArrangement = Arrangement.spacedBy(KlSpace.s)) {
        for (d in listOf(7, 1, 2, 3, 4, 5, 6).map(DayOfWeek::of)) KlChip(d.getDisplayName(TextStyle.SHORT, Locale.US), d.value == job.weekStart, {
            val anchor = LocalDate.ofEpochDay(job.periodAnchorDay).with(TemporalAdjusters.previousOrSame(d))
            onChange(job.copy(weekStart = d.value, periodAnchorDay = anchor.toEpochDay()))
        })
    }
    Text(stringResource(R.string.paid_how_often), Modifier.padding(top = KlSpace.s), style = Kl.type.label, color = Kl.colors.ink)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(KlSpace.s), verticalArrangement = Arrangement.spacedBy(KlSpace.s)) {
        for (t in PayPeriodType.entries) KlChip(
            stringResource(
                when (t) {
                    PayPeriodType.WEEKLY -> R.string.weekly
                    PayPeriodType.BIWEEKLY -> R.string.biweekly
                    PayPeriodType.SEMI_MONTHLY -> R.string.semi_monthly
                    PayPeriodType.MONTHLY -> R.string.monthly
                },
            ),
            t == job.payPeriod, { onChange(job.copy(payPeriod = t)) },
        )
    }
    if (job.payPeriod == PayPeriodType.WEEKLY || job.payPeriod == PayPeriodType.BIWEEKLY) {
        PickerField(stringResource(R.string.period_starts), fullDate(LocalDate.ofEpochDay(job.periodAnchorDay)), { picking = true }, Modifier.fillMaxWidth())
    }
    StepperRow(
        stringResource(R.string.payday_after), stringResource(R.string.days, job.paydayLagDays),
        { onChange(job.copy(paydayLagDays = job.paydayLagDays - 1)) }.takeIf { job.paydayLagDays > 0 },
        { onChange(job.copy(paydayLagDays = job.paydayLagDays + 1)) }.takeIf { job.paydayLagDays < 31 },
    )
    SectionTitle(stringResource(R.string.overtime_rule), Modifier.padding(top = KlSpace.m))
    RadioRows(
        listOf(
            Option(Rule.WEEK_40, stringResource(R.string.rule_week), stringResource(R.string.rule_week_detail)),
            Option(Rule.DAY_8, stringResource(R.string.rule_day)),
            Option(Rule.DAY_8_12, stringResource(R.string.rule_day_12), stringResource(R.string.rule_day_12_detail)),
            Option(Rule.NONE, stringResource(R.string.rule_none)),
        ),
        job.rule, { onChange(job.with(it)) },
    )
    if (job.rule != Rule.NONE) {
        Text(stringResource(R.string.overtime_pays), style = Kl.type.label, color = Kl.colors.ink)
        KlSegmented(listOf(150, 200), job.weeklyMultiplier, { onChange(job.copy(weeklyMultiplier = it, dailyMultiplier = it)) }, {
            stringResource(if (it == 150) R.string.time_and_half else R.string.double_time)
        })
    }
    if (picking) DateDialog(LocalDate.ofEpochDay(job.periodAnchorDay), null, { onChange(job.copy(periodAnchorDay = it.toEpochDay())); picking = false }, { picking = false })
}

@Composable
private fun EligibilityChoice(job: Job, onChange: (Job) -> Unit) {
    Note(stringResource(R.string.eligibility_why))
    RadioRows(
        listOf(
            Option(Eligibility.YES, stringResource(R.string.eligible_yes), stringResource(R.string.eligible_yes_detail)),
            Option(Eligibility.NO, stringResource(R.string.eligible_no), stringResource(R.string.eligible_no_detail)),
            Option(Eligibility.HOSPITAL_8_80, stringResource(R.string.eligible_hospital), stringResource(R.string.eligible_hospital_detail)),
            Option(Eligibility.NOT_SURE, stringResource(R.string.eligible_unsure)),
        ),
        job.eligibility, { onChange(job.copy(eligibility = it)) },
    )
}

private fun Job.withRates(rate: String, extra: String): Job? {
    val r = if (rate.isBlank()) 0 else parseMilli(rate, MAX_RATE) ?: return null
    val e = if (extra.isBlank()) 0 else parseMilli(extra, MAX_RATE) ?: return null
    return if (name.isBlank()) null else copy(name = name.trim(), rateMilli = r, differentialMilli = e)
}

@Composable
fun JobEditor(existing: Job?, canDelete: Boolean, unrated: Int, vm: HourViewModel, onClose: () -> Unit) {
    var job by rememberSaveable(stateSaver = JobSaver) { mutableStateOf(existing ?: newJob("")) }
    var rate by rememberSaveable { mutableStateOf(milliToField(existing?.rateMilli ?: 0)) }
    var extra by rememberSaveable { mutableStateOf(milliToField(existing?.differentialMilli ?: 0)) }
    var saved by remember { mutableStateOf(false) }
    var touched by rememberSaveable { mutableStateOf(false) }
    var asking by rememberSaveable { mutableStateOf<String?>(null) }
    val ready = job.withRates(rate, extra)
    fun save(fillRates: Boolean) {
        if (saved || ready == null) return
        saved = true
        asking = null
        vm.saveJob(ready, select = existing == null, fillRates, failed = { saved = false }, onClose)
    }
    val change = { j: Job -> job = j; touched = true }

    BackHandler(touched) { asking = "leave" }
    FormPage(
        stringResource(if (existing == null) R.string.new_job else R.string.edit_job), { if (touched) asking = "leave" else onClose() },
        bar = { KlButton(stringResource(R.string.save_job), {
            val newRate = ready != null && ready.rateMilli > 0 && ready.rateMilli != existing?.rateMilli
            if (unrated > 0 && newRate) asking = "rates" else save(false)
        }, Modifier.fillMaxWidth(), enabled = ready != null) },
    ) {
        NameAndRate(job, change, rate, { rate = it; touched = true }, extra, { extra = it; touched = true })
        SectionTitle(stringResource(R.string.pay_week), Modifier.padding(top = KlSpace.m))
        WeekAndRule(job, change)
        SectionTitle(stringResource(R.string.eligibility_title), Modifier.padding(top = KlSpace.m))
        EligibilityChoice(job, change)
        if (existing != null && canDelete) KlButton(stringResource(R.string.delete_job), { asking = "delete" }, Modifier.fillMaxWidth(), ButtonKind.QUIET)
    }
    when (asking) {
        "leave" -> Confirm(
            stringResource(R.string.leave_title), stringResource(R.string.leave_text), stringResource(R.string.leave_yes), stringResource(R.string.keep_editing),
            { asking = null; onClose() }, { asking = null },
        )
        "rates" -> Confirm(
            stringResource(R.string.fill_rates_title), pluralStringResource(R.plurals.fill_rates_text, unrated, unrated),
            stringResource(R.string.fill_rates_yes), stringResource(R.string.fill_rates_no),
            { save(true) }, { save(false) }, onDismiss = { asking = null }, kind = ButtonKind.PRIMARY,
        )
        "delete" -> if (existing != null) Confirm(
            stringResource(R.string.delete_job_title, existing.name), stringResource(R.string.delete_job_text), stringResource(R.string.delete), stringResource(R.string.keep),
            { asking = null; vm.deleteJob(existing, onClose) }, { asking = null },
        )
    }
}

/** Three short steps. Skipping any of them leaves sensible defaults that can be changed later. */
@Composable
fun Onboarding(vm: HourViewModel) {
    val fallback = stringResource(R.string.my_job)
    var step by rememberSaveable { mutableIntStateOf(0) }
    var job by rememberSaveable(stateSaver = JobSaver) { mutableStateOf(newJob("")) }
    var rate by rememberSaveable { mutableStateOf("") }
    var extra by rememberSaveable { mutableStateOf("") }
    val named = job.copy(name = job.name.ifBlank { fallback })
    val ready = named.withRates(rate, extra)
    BackHandler(step > 0) { step-- }

    FormPage(
        stringResource(listOf(R.string.setup_job, R.string.setup_week, R.string.setup_eligible)[step]),
        if (step > 0) ({ step-- }) else null,
        bar = {
            Row(horizontalArrangement = Arrangement.spacedBy(KlSpace.m)) {
                if (step == 0) KlButton(stringResource(R.string.skip), { vm.finishOnboarding(ready ?: newJob(fallback)) }, kind = ButtonKind.QUIET)
                KlButton(
                    stringResource(if (step < 2) R.string.next else R.string.start_tracking),
                    { if (step < 2) step++ else ready?.let(vm::finishOnboarding) }, Modifier.weight(1f), enabled = ready != null,
                )
            }
        },
    ) {
        Note(stringResource(R.string.setup_step, step + 1))
        when (step) {
            0 -> {
                Text(stringResource(R.string.setup_intro), style = Kl.type.body, color = Kl.colors.ink)
                NameAndRate(job, { job = it }, rate, { rate = it }, extra, { extra = it })
            }
            1 -> WeekAndRule(job) { job = it }
            else -> EligibilityChoice(job) { job = it }
        }
    }
}
