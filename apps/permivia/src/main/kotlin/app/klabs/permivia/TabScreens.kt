package app.klabs.permivia

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.klabs.core.ads.KlabsNativeCard
import app.klabs.core.appshell.Group
import app.klabs.core.designsystem.ButtonKind
import app.klabs.core.designsystem.Kl
import app.klabs.core.designsystem.KlButton
import app.klabs.core.designsystem.KlCard
import app.klabs.core.designsystem.KlChip
import app.klabs.core.designsystem.KlPage
import app.klabs.core.designsystem.KlPageFrame
import app.klabs.core.designsystem.KlRow
import app.klabs.core.designsystem.KlSegmented
import app.klabs.core.designsystem.KlSpace
import app.klabs.core.designsystem.RollingNumber
import app.klabs.core.designsystem.SectionTitle
import app.klabs.permivia.engine.Language
import app.klabs.permivia.engine.Picker
import app.klabs.permivia.engine.QuestionBank
import app.klabs.permivia.engine.Session
import app.klabs.permivia.engine.Topic
import app.klabs.permivia.engine.passMark

@Composable
fun WelcomeScreen(language: Language, onLanguage: (Language) -> Unit, onStart: () -> Unit) {
    KlPage(stringResource(R.string.app_name)) {
        SignPanel {
            Text(stringResource(R.string.welcome_title), style = Kl.type.display, color = Kl.colors.onHighlight)
            Text(stringResource(R.string.welcome_body), style = Kl.type.body, color = Kl.colors.onHighlight)
        }
        Column(Modifier.padding(top = KlSpace.m), Arrangement.spacedBy(KlSpace.s)) {
            SectionTitle(stringResource(R.string.welcome_language))
            LanguageChoice(language, onLanguage)
            Text(stringResource(R.string.welcome_switch), style = Kl.type.bodyS, color = Kl.colors.inkMuted)
        }
        Column(Modifier.padding(vertical = KlSpace.m), Arrangement.spacedBy(KlSpace.xs)) {
            Text(stringResource(R.string.welcome_unofficial_title), style = Kl.type.titleS, color = Kl.colors.ink)
            Text(stringResource(R.string.welcome_unofficial), style = Kl.type.bodyS, color = Kl.colors.inkMuted)
        }
        KlButton(stringResource(R.string.welcome_start), onStart, Modifier.fillMaxWidth())
    }
}

@Composable
private fun LanguageChoice(language: Language, onLanguage: (Language) -> Unit) =
    KlSegmented(Language.entries, language, onLanguage, {
        stringResource(if (it == Language.ENGLISH) R.string.english else R.string.spanish)
    })

@Composable
fun PracticeScreen(
    bank: QuestionBank,
    study: Study,
    onContinue: () -> Unit,
    onTopic: (Topic) -> Unit,
    onMissed: () -> Unit,
) {
    val learned = Topic.entries.associateWith { study.progress.learned(bank.of(it)) }
    val total = bank.questions.size
    val missed = study.progress.missed(bank).size
    val open = study.sessions[Slot.PRACTICE]?.takeIf { !it.isFinished }
    val weakest = Topic.entries.minBy { learned.getValue(it) * 1000 / bank.of(it).size }

    KlPage(stringResource(R.string.app_name)) {
        SignPanel {
            Column(Modifier.semantics(mergeDescendants = true) {}) {
                RollingNumber(learned.values.sum().toString(), color = Kl.colors.onHighlight)
                Text(stringResource(R.string.learned_of, total), style = Kl.type.titleS, color = Kl.colors.onHighlight)
            }
            RoadProgress(learned.values.sum() / total.toFloat(), Modifier.padding(vertical = KlSpace.xs), onYellow = true)
        }
        if (open != null) {
            KlButton(stringResource(R.string.continue_set, open.index + 1, open.items.size), onContinue, Modifier.fillMaxWidth())
        } else {
            KlButton(stringResource(R.string.practice_next, topicName(weakest)), { onTopic(weakest) }, Modifier.fillMaxWidth())
        }
        if (missed > 0) {
            KlCard(onClick = onMissed) {
                Text(stringResource(R.string.missed_title), style = Kl.type.title, color = Kl.colors.ink)
                Text(pluralStringResource(R.plurals.missed_body, missed, missed), style = Kl.type.bodyS, color = Kl.colors.inkMuted)
            }
        }
        SectionTitle(stringResource(R.string.topics), Modifier.padding(top = KlSpace.m))
        Topic.entries.forEachIndexed { i, topic ->
            TopicCard(topic, learned.getValue(topic), bank.of(topic).size) { onTopic(topic) }
            if (i == 2) KlabsNativeCard(Ads.TopicsNative)
        }
    }
}

@Composable
private fun TopicCard(topic: Topic, learned: Int, total: Int, onClick: () -> Unit) {
    KlCard(onClick = onClick) {
        val label = stringResource(R.string.learned_label, learned, total)
        Row(horizontalArrangement = Arrangement.spacedBy(KlSpace.m), verticalAlignment = Alignment.CenterVertically) {
            Text(topicName(topic), Modifier.weight(1f), style = Kl.type.title, color = Kl.colors.ink)
            Text(
                stringResource(R.string.question_of, learned, total), Modifier.semantics { contentDescription = label },
                style = Kl.type.bodyS, color = Kl.colors.inkMuted,
            )
        }
        RoadProgress(learned / total.toFloat())
    }
}

@Composable
fun MockScreen(
    running: Session?,
    recent: List<MockResult>,
    onContinue: () -> Unit,
    onRestart: () -> Unit,
    onStart: (Int) -> Unit,
) {
    var asking by rememberSaveable { mutableStateOf(false) }
    if (asking) {
        ConfirmDialog(
            stringResource(R.string.restart_title), stringResource(R.string.restart_body), stringResource(R.string.mock_restart),
            onDismiss = { asking = false }, onConfirm = onRestart,
        )
    }
    KlPage(stringResource(R.string.tab_mock)) {
        if (running != null) {
            SignPanel {
                Text(stringResource(R.string.mock_running), style = Kl.type.title, color = Kl.colors.onHighlight)
                RoadProgress(running.index / running.items.size.toFloat(), Modifier.padding(vertical = KlSpace.xs), onYellow = true)
            }
            KlButton(stringResource(R.string.continue_set, running.index + 1, running.items.size), onContinue, Modifier.fillMaxWidth())
            KlButton(stringResource(R.string.mock_restart), { asking = true }, Modifier.fillMaxWidth(), ButtonKind.SECONDARY)
        } else {
            Text(stringResource(R.string.mock_intro), style = Kl.type.body, color = Kl.colors.ink)
            TestCard(stringResource(R.string.mock_short), Picker.SHORT_MOCK, onStart)
            TestCard(stringResource(R.string.mock_long), Picker.LONG_MOCK, onStart)
        }
        Text(stringResource(R.string.mock_note), style = Kl.type.bodyS, color = Kl.colors.inkMuted)
        if (recent.isNotEmpty()) {
            SectionTitle(stringResource(R.string.mock_recent), Modifier.padding(top = KlSpace.m))
            KlCard {
                recent.forEach { r ->
                    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text(stringResource(R.string.question_of, r.right, r.size), style = Kl.type.titleS, color = Kl.colors.ink)
                        Text(
                            stringResource(if (r.passed) R.string.passed else R.string.not_passed),
                            style = Kl.type.label, color = if (r.passed) Kl.colors.positive else Kl.colors.inkMuted,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TestCard(title: String, size: Int, onStart: (Int) -> Unit) {
    KlCard(onClick = { onStart(size) }) {
        Row(horizontalArrangement = Arrangement.spacedBy(KlSpace.l), verticalAlignment = Alignment.CenterVertically) {
            Text(size.toString(), style = Kl.type.numeralL, color = Kl.colors.ink)
            Column {
                Text(title, style = Kl.type.title, color = Kl.colors.ink)
                Text(stringResource(R.string.mock_rule, size, passMark(size)), style = Kl.type.bodyS, color = Kl.colors.inkMuted)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SignsScreen(bank: QuestionBank) {
    var kind by rememberSaveable { mutableStateOf<SignKind?>(null) }
    val language = LocalLanguage.current
    // The explanation of the first question about a sign doubles as its meaning here.
    val meanings = remember(bank) { bank.of(Topic.SIGNS).filter { it.sign != null }.groupBy { it.sign }.mapValues { it.value.first() } }
    KlPageFrame(stringResource(R.string.tab_signs)) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = KlSpace.margin, end = KlSpace.margin, bottom = KlSpace.xl),
            verticalArrangement = Arrangement.spacedBy(KlSpace.m),
        ) {
            item {
                Text(stringResource(R.string.signs_intro), style = Kl.type.body, color = Kl.colors.ink)
                FlowRow(
                    Modifier.padding(top = KlSpace.m).selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(KlSpace.s), verticalArrangement = Arrangement.spacedBy(KlSpace.s),
                ) {
                    KlChip(stringResource(R.string.signs_all), kind == null, { kind = null })
                    SignKind.entries.forEach { k ->
                        KlChip(
                            stringResource(
                                when (k) {
                                    SignKind.RULE -> R.string.signs_rules
                                    SignKind.WARNING -> R.string.signs_warnings
                                    SignKind.WORK -> R.string.signs_work
                                    SignKind.GUIDE -> R.string.signs_guide
                                },
                            ),
                            kind == k, { kind = k },
                        )
                    }
                }
            }
            items(RoadSign.all.filter { kind == null || it.kind == kind }, key = { it.id }) { sign ->
                KlCard(Modifier.animateItem()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(KlSpace.l), verticalAlignment = Alignment.CenterVertically) {
                        RoadSignImage(sign, signLook(sign), Modifier.size(84.dp))
                        Column(Modifier.weight(1f), Arrangement.spacedBy(KlSpace.xs)) {
                            val name = if (language == Language.SPANISH) sign.spanish else sign.english
                            Text(spoken(name), style = Kl.type.title, color = Kl.colors.ink)
                            meanings[sign.id]?.let { Text(spoken(it.wording(language).why), style = Kl.type.bodyS, color = Kl.colors.inkMuted) }
                        }
                    }
                }
            }
        }
    }
}

/** The app's own part of the settings page. */
@Composable
fun StudySettings(onLanguage: (Language) -> Unit, onSources: () -> Unit, onErase: () -> Unit) {
    var asking by rememberSaveable { mutableStateOf(false) }
    Group(stringResource(R.string.settings_study)) {
        Column(Modifier.padding(horizontal = KlSpace.xl, vertical = KlSpace.m), Arrangement.spacedBy(KlSpace.s)) {
            Text(stringResource(R.string.settings_language), style = Kl.type.titleS, color = Kl.colors.ink)
            LanguageChoice(LocalLanguage.current, onLanguage)
        }
        KlRow(stringResource(R.string.settings_sources), onSources)
        KlRow(stringResource(R.string.settings_erase), { asking = true })
    }
    if (asking) {
        ConfirmDialog(
            stringResource(R.string.erase_title), stringResource(R.string.erase_body), stringResource(R.string.erase_confirm),
            onDismiss = { asking = false }, onConfirm = onErase,
        )
    }
}

/** Takes finished text: inside a dialog, strings come from the phone's language instead of the chosen one. */
@Composable
private fun ConfirmDialog(title: String, body: String, confirm: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val cancel = stringResource(R.string.cancel)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = Kl.type.title) },
        text = { Text(body, style = Kl.type.body) },
        confirmButton = {
            TextButton({ onDismiss(); onConfirm() }) { Text(confirm, style = Kl.type.label, color = Kl.colors.error) }
        },
        dismissButton = { TextButton(onDismiss) { Text(cancel, style = Kl.type.label, color = Kl.colors.ink) } },
    )
}

private const val HANDBOOK_URL = "https://www.dmv.ca.gov/portal/handbook/california-driver-handbook/"
private const val PERMIT_URL = "https://www.dmv.ca.gov/portal/driver-licenses-identification-cards/learners-permits/"
private const val LAW_URL = "https://leginfo.legislature.ca.gov/faces/codesTOCSelected.xhtml?tocCode=VEH"

@Composable
fun SourcesScreen(onBack: () -> Unit, onOpen: (String) -> Unit) {
    KlPage(stringResource(R.string.settings_sources), onBack = onBack) {
        SignPanel { Text(stringResource(R.string.sources_unofficial), style = Kl.type.titleS, color = Kl.colors.onHighlight) }
        Text(stringResource(R.string.sources_questions), style = Kl.type.body, color = Kl.colors.ink)
        Text(stringResource(R.string.sources_checked), style = Kl.type.bodyS, color = Kl.colors.inkMuted)
        Group(stringResource(R.string.sources_official)) {
            @Composable fun link(name: Int, url: String) = KlRow(stringResource(name), { onOpen(url) }, detail = url.substringAfter("://").substringBefore("/"))
            link(R.string.source_handbook, HANDBOOK_URL)
            link(R.string.source_permit, PERMIT_URL)
            link(R.string.source_retry, HANDBOOK_URL + "the-testing-process/")
            link(R.string.source_law, LAW_URL)
            link(R.string.source_signs, "https://mutcd.fhwa.dot.gov/")
        }
    }
}
