package app.klabs.hourtally.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.klabs.core.ads.KlabsNativeCard
import app.klabs.core.appshell.Group
import app.klabs.core.designsystem.ButtonKind
import app.klabs.core.designsystem.Kl
import app.klabs.core.designsystem.KlButton
import app.klabs.core.designsystem.KlCard
import app.klabs.core.designsystem.KlChip
import app.klabs.core.designsystem.KlPage
import app.klabs.core.designsystem.KlProgress
import app.klabs.core.designsystem.KlRow
import app.klabs.core.designsystem.KlSpace
import app.klabs.core.designsystem.RollingNumber
import app.klabs.core.designsystem.SectionTitle
import app.klabs.hourtally.Ads
import app.klabs.hourtally.R
import app.klabs.hourtally.engine.Deduction
import app.klabs.hourtally.engine.DeductionInput
import app.klabs.hourtally.engine.DeductionNote
import app.klabs.hourtally.engine.Eligibility
import app.klabs.hourtally.engine.Filing
import app.klabs.hourtally.engine.PayEngine
import app.klabs.hourtally.ui.HourState
import app.klabs.hourtally.ui.HourViewModel
import app.klabs.hourtally.ui.cents
import app.klabs.hourtally.ui.kit.FormPage
import app.klabs.hourtally.ui.kit.Line
import app.klabs.hourtally.ui.kit.MoneyField
import app.klabs.hourtally.ui.kit.Note
import app.klabs.hourtally.ui.kit.Option
import app.klabs.hourtally.ui.kit.Problem
import app.klabs.hourtally.ui.kit.RadioRows
import app.klabs.hourtally.ui.milliToField
import app.klabs.hourtally.ui.money
import app.klabs.hourtally.ui.parseMilli
import app.klabs.hourtally.ui.wholeMoney
import java.math.BigDecimal
import java.time.LocalDate

/** The federal overtime deduction, worked out from the log and checked against the W-2. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DeductionScreen(state: HourState, vm: HourViewModel, onSources: () -> Unit, onW2: (Int) -> Unit) {
    val years = remember { Deduction.LIMITS.keys.sorted().filter { it <= LocalDate.now().year.coerceAtLeast(2026) }.ifEmpty { listOf(2026) } }
    var year by rememberSaveable { mutableIntStateOf(likelyTaxYear(LocalDate.now(), years)) }
    val p = state.prefs.deduction
    val logged = remember(state.shifts, state.jobs, year) { state.loggedPremium(year) }
    val r = state.estimate(year, logged)

    KlPage(stringResource(R.string.deduction_title)) {
        if (years.size > 1) FlowRow(horizontalArrangement = Arrangement.spacedBy(KlSpace.s)) {
            for (y in years) KlChip(stringResource(R.string.tax_year, y), y == year, { year = y })
        }
        KlCard {
            Text(stringResource(R.string.deduction_estimate, year), style = Kl.type.titleS, color = Kl.colors.inkMuted)
            RollingNumber(wholeMoney(r.deduction), style = Kl.type.display)
            if (p.filing != Filing.MARRIED_SEPARATE) {
                KlProgress(if (r.cap.signum() == 0) 0f else (r.basis.toFloat() / r.cap.toFloat()), color = Kl.colors.highlight)
                Note(stringResource(R.string.deduction_cap, wholeMoney(r.basis), wholeMoney(r.cap)))
            }
            Line(stringResource(R.string.deduction_saving, p.bracket), stringResource(R.string.about, wholeMoney(r.estimatedSaving(p.bracket))), strong = true)
            if (r.reduction.signum() > 0) Note(stringResource(R.string.deduction_reduced, wholeMoney(r.reduction)))
            if (r.note == DeductionNote.MUST_FILE_JOINTLY) Problem(stringResource(R.string.deduction_separate))
        }
        for (j in state.jobs) when (j.eligibility) {
            Eligibility.NOT_SURE -> Problem(stringResource(R.string.eligibility_unsure, j.name), serious = false)
            Eligibility.NO -> Note(stringResource(R.string.eligibility_no, j.name))
            Eligibility.HOSPITAL_8_80 -> Note(stringResource(R.string.eligibility_hospital, j.name))
            Eligibility.YES -> Unit
        }
        Note(stringResource(R.string.deduction_disclaimer))
        KlButton(stringResource(R.string.how_calculated), onSources, kind = ButtonKind.QUIET)

        Group(stringResource(R.string.w2_title)) {
            val w2 = p.w2Cents[year]
            KlRow(
                stringResource(if (w2 == null) R.string.w2_compare else R.string.w2_change), { onW2(year) },
                detail = when (r.note) {
                    DeductionNote.W2_LOWER_THAN_LOG -> stringResource(R.string.w2_lower_short, money(r.difference))
                    DeductionNote.W2_HIGHER_THAN_LOG -> stringResource(R.string.w2_higher_short, money(r.difference))
                    else -> stringResource(if (w2 == null) R.string.w2_row else R.string.w2_match)
                },
                value = w2?.let { money(cents(it)) },
            )
        }

        SectionTitle(stringResource(R.string.your_return), Modifier.padding(top = KlSpace.m))
        RadioRows(
            listOf(
                Option(Filing.SINGLE, stringResource(R.string.filing_single)),
                Option(Filing.JOINT, stringResource(R.string.filing_joint)),
                Option(Filing.MARRIED_SEPARATE, stringResource(R.string.filing_separate)),
            ),
            p.filing, { f -> vm.setDeduction { it.copy(filing = f) } },
        )
        Text(stringResource(R.string.bracket), style = Kl.type.label, color = Kl.colors.ink)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(KlSpace.s), verticalArrangement = Arrangement.spacedBy(KlSpace.s)) {
            for (b in listOf(10, 12, 22, 24, 32, 35, 37)) KlChip("$b%", b == p.bracket, { vm.setDeduction { it.copy(bracket = b) } })
        }
        AmountEntry("income-${state.replaced}", p.incomeCents, stringResource(R.string.income), stringResource(R.string.income_help)) { v -> vm.setDeduction { it.copy(incomeCents = v) } }
        if (p.filing == Filing.JOINT) {
            AmountEntry("spouse-${state.replaced}", p.spouseCents, stringResource(R.string.spouse), stringResource(R.string.spouse_help)) { v -> vm.setDeduction { it.copy(spouseCents = v) } }
        }
        // Last on the page and only once there is a result, so it never sits between the inputs and the answer.
        if (logged.signum() > 0 || p.w2Cents[year] != null) KlabsNativeCard(Ads.DeductionNative, Modifier.padding(top = KlSpace.xl))
    }
}

/** Until the filing deadline in April people have last year's W-2 in hand. */
internal fun likelyTaxYear(today: LocalDate, years: List<Int>): Int {
    val filing = today.year - 1
    return if (filing in years && today <= LocalDate.of(today.year, 4, 15)) filing else years.last()
}

private fun HourState.loggedPremium(year: Int): BigDecimal =
    jobs.fold(BigDecimal("0.00")) { a, j -> a + PayEngine.qualifiedForTaxYear(year, workOf(j.id), j.terms()) }

private fun HourState.estimate(year: Int, logged: BigDecimal) = prefs.deduction.let { p ->
    Deduction.estimate(
        DeductionInput(year, logged, p.filing, p.w2Cents[year]?.let(::cents), p.incomeCents?.let(::cents), p.spouseCents?.let(::cents) ?: BigDecimal.ZERO),
    )
}

/** Compares W-2 box 12, code TT, with the log. */
@Composable
fun W2Screen(state: HourState, vm: HourViewModel, year: Int, onBack: () -> Unit, onDone: () -> Unit) {
    val logged = remember(state.shifts, state.jobs, year) { state.loggedPremium(year) }
    val r = state.estimate(year, logged)
    val w2 = state.prefs.deduction.w2Cents[year]
    FormPage(
        stringResource(R.string.w2_page, year), onBack,
        bar = { KlButton(stringResource(R.string.done), { vm.finishW2(onDone) }, Modifier.fillMaxWidth(), enabled = w2 != null) },
    ) {
        Text(stringResource(if (state.jobs.size > 1) R.string.w2_text_jobs else R.string.w2_text), style = Kl.type.body, color = Kl.colors.ink)
        AmountEntry("w2-$year-${state.replaced}", w2, stringResource(R.string.w2_field)) { v ->
            vm.setDeduction { it.copy(w2Cents = if (v == null) it.w2Cents - year else it.w2Cents + (year to v)) }
        }
        KlCard {
            Line(stringResource(R.string.w2_on_form), w2?.let { money(cents(it)) } ?: "\u2013")
            Line(stringResource(R.string.w2_in_log), money(logged))
        }
        if (w2 != null) when {
            r.difference.signum() == 0 -> Text(stringResource(R.string.w2_match), style = Kl.type.body, color = Kl.colors.positive)
            cents(w2) < logged -> Problem(stringResource(R.string.w2_lower, money(r.difference)))
            else -> Problem(stringResource(R.string.w2_higher, money(r.difference)), serious = false)
        }
        Note(stringResource(R.string.deduction_disclaimer))
    }
}

/** An optional dollar amount that saves as it is typed. A new [key] starts it again from [saved], even when the tab is reopened. */
@Composable
private fun AmountEntry(key: String, saved: Long?, label: String, help: String? = null, onSave: (Long?) -> Unit) = key(key) {
    var text by rememberSaveable { mutableStateOf(saved?.let { if (it == 0L) "0" else milliToField(it * 10) }.orEmpty()) }
    val value = parseMilli(text)
    MoneyField(
        text, { t ->
            text = t
            if (t.isBlank()) onSave(null) else parseMilli(t)?.let { onSave(it / 10) }
        }, label, help = help,
        error = if (text.isNotBlank() && value == null) stringResource(R.string.bad_amount) else null,
    )
}

/** How the numbers are worked out, with the official pages. */
@Composable
fun SourcesScreen(onBack: () -> Unit, onOpen: (String) -> Unit) {
    KlPage(stringResource(R.string.sources_title), onBack = onBack) {
        SectionTitle(stringResource(R.string.not_government))
        Text(stringResource(R.string.not_government_text), style = Kl.type.body, color = Kl.colors.ink)
        SectionTitle(stringResource(R.string.estimates_only))
        Text(stringResource(R.string.estimates_only_text), style = Kl.type.body, color = Kl.colors.ink)
        SectionTitle(stringResource(R.string.how_overtime))
        Text(stringResource(R.string.how_overtime_text), style = Kl.type.body, color = Kl.colors.ink)
        SectionTitle(stringResource(R.string.how_deduction))
        Text(stringResource(R.string.how_deduction_text), style = Kl.type.body, color = Kl.colors.ink)
        SectionTitle(stringResource(R.string.official_sources))
        KlButton(stringResource(R.string.source_irs), { onOpen("https://www.irs.gov/pub/taxpros/fs-2026-13.pdf") }, kind = ButtonKind.QUIET)
        KlButton(stringResource(R.string.source_dol), { onOpen("https://www.dol.gov/agencies/whd/fact-sheets/23-flsa-overtime-pay") }, kind = ButtonKind.QUIET)
    }
}
