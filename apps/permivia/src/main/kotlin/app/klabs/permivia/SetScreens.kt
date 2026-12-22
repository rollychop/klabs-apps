package app.klabs.permivia

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import app.klabs.core.ads.KlabsNativeCard
import app.klabs.core.designsystem.ButtonKind
import app.klabs.core.designsystem.EmptyState
import app.klabs.core.designsystem.Kl
import app.klabs.core.designsystem.KlButton
import app.klabs.core.designsystem.KlCard
import app.klabs.core.designsystem.KlChip
import app.klabs.core.designsystem.KlIconButton
import app.klabs.core.designsystem.KlPage
import app.klabs.core.designsystem.KlPageFrame
import app.klabs.core.designsystem.KlSpace
import app.klabs.core.designsystem.RollingNumber
import app.klabs.core.designsystem.SectionTitle
import app.klabs.core.designsystem.pressScale
import app.klabs.core.designsystem.rememberHaptics
import app.klabs.permivia.engine.Item
import app.klabs.permivia.engine.Language
import app.klabs.permivia.engine.Mode
import app.klabs.permivia.engine.Question
import app.klabs.permivia.engine.QuestionBank
import app.klabs.permivia.engine.Session
import app.klabs.permivia.engine.Topic
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withTimeoutOrNull

@Composable
fun QuestionScreen(
    bank: QuestionBank,
    session: Session,
    onClose: () -> Unit,
    onLanguage: (Language) -> Unit,
    /** Returns false if the tap came too early to count. */
    onChoose: (questionId: String, answer: Int) -> Boolean,
    onNext: () -> Unit,
    onSource: (String) -> Unit,
    onReport: (String) -> Unit,
) {
    // While the result page slides in, the finished set keeps showing its last question.
    val index = session.index.coerceAtMost(session.items.size - 1)
    val haptics = rememberHaptics()
    val language = LocalLanguage.current
    Box(
        Modifier.fillMaxSize().background(Kl.colors.bg)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(Modifier.widthIn(max = KlSpace.maxContent).fillMaxSize()) {
            Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = KlSpace.s), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                KlIconButton(Icons.Default.Close, stringResource(R.string.close), onClose)
                Text(
                    stringResource(R.string.question_of, index + 1, session.items.size),
                    Modifier.semantics { heading() }, style = Kl.type.title, color = Kl.colors.ink,
                )
                LanguageSwitch { onLanguage(if (language == Language.ENGLISH) Language.SPANISH else Language.ENGLISH) }
            }
            RoadProgress(
                (index + if (session.items[index].chosen != null) 1 else 0) / session.items.size.toFloat(),
                Modifier.padding(horizontal = KlSpace.margin).padding(bottom = KlSpace.s),
            )
            val calm = Kl.reduceMotion
            AnimatedContent(
                index, Modifier.weight(1f),
                transitionSpec = {
                    if (calm) fadeIn(Kl.fade()) togetherWith fadeOut(Kl.fade())
                    else (slideInHorizontally { it / 4 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 4 } + fadeOut())
                },
                label = "question",
            ) { i ->
                val item = session.items[i]
                val question = bank[item.questionId] ?: return@AnimatedContent
                QuestionBody(question, item, session.mode != Mode.MOCK && item.chosen != null, onSource, onReport) { answer ->
                    if (i != index || !onChoose(question.id, answer)) return@QuestionBody
                    if (session.mode == Mode.MOCK) haptics.tick() else if (answer == 0) haptics.confirm() else haptics.reject()
                }
            }
            KlButton(
                stringResource(if (index == session.items.size - 1) R.string.finish else R.string.next), onNext,
                Modifier.fillMaxWidth().padding(horizontal = KlSpace.margin, vertical = KlSpace.m),
                enabled = session.items[index].chosen != null,
            )
        }
    }
}

private fun Kl.fade() = tween<Float>(120)

/** Shows the other language's code; its label is written in that language too. */
@Composable
private fun LanguageSwitch(onClick: () -> Unit) {
    val label = stringResource(R.string.switch_language)
    val source = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(Kl.shapes.control)
    Box(
        Modifier.pressScale(source, 0.92f).size(52.dp, 48.dp).padding(vertical = 4.dp).clip(shape).border(1.5.dp, Kl.colors.outline, shape)
            .selectable(false, source, ripple(), role = Role.Button, onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Text(stringResource(R.string.switch_short), style = Kl.type.label, color = Kl.colors.ink) }
}

@Composable
private fun QuestionBody(question: Question, item: Item, revealed: Boolean, onSource: (String) -> Unit, onReport: (String) -> Unit, onChoose: (Int) -> Unit) {
    val words = question.wording(LocalLanguage.current)
    val scroll = rememberScrollState()
    var answersTop by remember { mutableIntStateOf(0) }
    var rightAnswerTop by remember { mutableIntStateOf(Int.MAX_VALUE) }
    LaunchedEffect(revealed) {
        // The explanation unfolds below the answers. Follow it down, but never so far that the right answer leaves the screen.
        if (revealed) withTimeoutOrNull(1_200) {
            snapshotFlow { minOf(scroll.maxValue, rightAnswerTop) }.collectLatest { scroll.animateScrollTo(it) }
        }
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = KlSpace.margin).padding(top = KlSpace.s, bottom = KlSpace.l),
        verticalArrangement = Arrangement.spacedBy(KlSpace.m),
    ) {
        question.sign?.let { RoadSign[it] }?.let { sign ->
            RoadSignImage(sign, signLook(sign), Modifier.size(156.dp).align(Alignment.CenterHorizontally).padding(vertical = KlSpace.s))
        }
        Text(spoken(words.prompt), Modifier.padding(bottom = KlSpace.xs), style = Kl.type.title, color = Kl.colors.ink)
        Column(
            Modifier.onPlaced { answersTop = it.positionInParent().y.toInt() }.selectableGroup(),
            Arrangement.spacedBy(KlSpace.s),
        ) {
            item.order.forEachIndexed { place, answer ->
                AnswerOption(
                    "ABC"[place], words.answers[answer], chosen = item.chosen == answer,
                    verdict = if (!revealed) null else if (answer == 0) true else if (item.chosen == answer) false else null,
                    enabled = !revealed,
                    modifier = if (answer != 0) Modifier else Modifier.onPlaced { rightAnswerTop = answersTop + it.positionInParent().y.toInt() },
                ) { onChoose(answer) }
            }
        }
        AnimatedVisibility(revealed, enter = expandVertically() + fadeIn()) {
            Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(KlSpace.xs)) {
                Text(
                    stringResource(if (item.isRight) R.string.correct else R.string.incorrect),
                    style = Kl.type.title, color = if (item.isRight) Kl.colors.positive else Kl.colors.error,
                )
                Text(spoken(words.why), style = Kl.type.body, color = Kl.colors.ink)
                QuestionLinks(question, onSource, onReport)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuestionLinks(question: Question, onSource: (String) -> Unit, onReport: (String) -> Unit, number: Int? = null) {
    // Several of these are on the review page, so there the label says which question it is about.
    val report = if (number == null) stringResource(R.string.report_mistake) else stringResource(R.string.report_label, number)
    FlowRow(Modifier.offset(x = -KlSpace.m)) {
        KlButton(stringResource(R.string.check_source), { onSource(question.source.url) }, kind = ButtonKind.QUIET)
        KlButton(
            stringResource(R.string.report_mistake), { onReport(question.id) },
            Modifier.semantics { contentDescription = report }, ButtonKind.QUIET,
        )
    }
}

/** [verdict] is true for the right answer, false for a wrong choice, null while nothing is told. */
@Composable
private fun AnswerOption(letter: Char, text: String, chosen: Boolean, verdict: Boolean?, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = Kl.colors
    val source = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(Kl.shapes.control)
    val strong = when (verdict) {
        true -> c.positive
        false -> c.error
        null -> if (chosen) c.ink else Color.Transparent
    }
    val edge by animateColorAsState(strong, label = "edge")
    val badge by animateColorAsState(if (verdict == null && !chosen) c.sunk else strong, label = "badge")
    val note = when (verdict) {
        true -> stringResource(R.string.right_answer)
        false -> stringResource(R.string.your_answer)
        null -> null
    }
    Row(
        modifier.pressScale(source, 0.985f).fillMaxWidth().heightIn(min = 60.dp).clip(shape).background(c.surface).border(2.dp, edge, shape)
            .selectable(chosen, source, ripple(), enabled, Role.RadioButton, onClick)
            .then(if (note != null) Modifier.semantics { stateDescription = note } else Modifier)
            .padding(KlSpace.m),
        horizontalArrangement = Arrangement.spacedBy(KlSpace.m), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)).background(badge), contentAlignment = Alignment.Center) {
            val icon: ImageVector? = when (verdict) {
                true -> Icons.Default.Check
                false -> Icons.Default.Close
                null -> null
            }
            val ink = if (verdict == null && !chosen) c.ink else c.surface
            if (icon != null) Icon(icon, null, Modifier.size(20.dp), tint = ink) else Text(letter.toString(), style = Kl.type.label, color = ink)
        }
        Column(Modifier.weight(1f)) {
            Text(spoken(text), style = Kl.type.body, color = c.ink)
            if (note != null) Text(note, style = Kl.type.caption, color = strong)
        }
    }
}

@Composable
fun ResultScreen(bank: QuestionBank, session: Session, onReview: () -> Unit, onPractice: (Topic) -> Unit, onDone: () -> Unit) {
    val mock = session.mode == Mode.MOCK
    val good = if (mock) session.passed else session.right == session.items.size
    KlPage(
        stringResource(if (!mock) R.string.result_set else if (good) R.string.result_passed else R.string.result_not_passed),
    ) {
        SignPanel(plain = mock && !good) {
            val ink = if (mock && !good) Kl.colors.ink else Kl.colors.onHighlight
            Row(
                Modifier.semantics(mergeDescendants = true) {},
                Arrangement.spacedBy(KlSpace.m), Alignment.CenterVertically,
            ) {
                RollingNumber(session.right.toString(), color = ink)
                Text(stringResource(R.string.result_out_of, session.items.size), style = Kl.type.title, color = ink)
            }
            RoadProgress(session.right / session.items.size.toFloat(), Modifier.padding(vertical = KlSpace.xs), onYellow = !mock || good)
            Text(
                when {
                    mock -> stringResource(R.string.result_needed, session.needed)
                    good -> stringResource(R.string.result_perfect)
                    else -> stringResource(R.string.result_misses)
                },
                style = Kl.type.body, color = ink,
            )
        }
        KlButton(stringResource(R.string.review_answers), onReview, Modifier.fillMaxWidth())
        if (mock && !good) {
            val weakest = session.items.groupBy { bank[it.questionId]?.topic }.maxBy { (_, items) -> items.count { !it.isRight } / items.size.toFloat() }.key
            if (weakest != null) {
                KlButton(stringResource(R.string.practice_next, topicName(weakest)), { onPractice(weakest) }, Modifier.fillMaxWidth(), ButtonKind.SECONDARY)
            }
        }
        KlButton(stringResource(R.string.done), onDone, Modifier.fillMaxWidth(), ButtonKind.SECONDARY)
        if (mock) {
            SectionTitle(stringResource(R.string.by_topic), Modifier.padding(top = KlSpace.m))
            KlCard {
                session.items.groupBy { bank[it.questionId]?.topic }.entries.sortedBy { it.key?.ordinal }.forEach { (topic, items) ->
                    if (topic == null) return@forEach
                    val right = items.count { it.isRight }
                    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, Arrangement.spacedBy(KlSpace.m), Alignment.CenterVertically) {
                        Text(topicName(topic), Modifier.weight(1f), style = Kl.type.body, color = Kl.colors.ink)
                        Text(
                            stringResource(R.string.question_of, right, items.size), style = Kl.type.label,
                            color = if (right == items.size) Kl.colors.positive else Kl.colors.ink,
                        )
                    }
                }
            }
        }
        Box(Modifier.padding(top = KlSpace.m)) { KlabsNativeCard(Ads.ResultNative) }
    }
}

@Composable
fun ReviewScreen(bank: QuestionBank, session: Session, onBack: () -> Unit, onSource: (String) -> Unit, onReport: (String) -> Unit) {
    var onlyMissed by rememberSaveable { mutableStateOf(session.right < session.items.size) }
    val language = LocalLanguage.current
    val shown = session.items.withIndex().filter { !onlyMissed || !it.value.isRight }
    KlPageFrame(stringResource(R.string.review_answers), onBack = onBack) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = KlSpace.margin, end = KlSpace.margin, bottom = KlSpace.xl),
            verticalArrangement = Arrangement.spacedBy(KlSpace.m),
        ) {
            item {
                Row(Modifier.selectableGroup(), Arrangement.spacedBy(KlSpace.s)) {
                    KlChip(stringResource(R.string.review_only_missed), onlyMissed, { onlyMissed = true })
                    KlChip(stringResource(R.string.signs_all), !onlyMissed, { onlyMissed = false })
                }
            }
            if (shown.isEmpty()) item {
                EmptyState(stringResource(R.string.nothing_missed_title), stringResource(R.string.nothing_missed_body), null, {})
            }
            itemsIndexed(shown, key = { _, it -> it.value.questionId }) { _, (number, item) ->
                val question = bank[item.questionId] ?: return@itemsIndexed
                val words = question.wording(language)
                KlCard {
                    Row(horizontalArrangement = Arrangement.spacedBy(KlSpace.m)) {
                        Text("${number + 1}", style = Kl.type.title, color = Kl.colors.inkMuted)
                        Text(spoken(words.prompt), Modifier.weight(1f), style = Kl.type.titleS, color = Kl.colors.ink)
                        question.sign?.let { RoadSign[it] }?.let { RoadSignImage(it, signLook(it), Modifier.size(64.dp)) }
                    }
                    if (!item.isRight) item.chosen?.let {
                        Verdict(Icons.Default.Close, stringResource(R.string.your_answer), words.answers[it], Kl.colors.error)
                    }
                    Verdict(Icons.Default.Check, stringResource(R.string.right_answer), words.answers[0], Kl.colors.positive)
                    Text(spoken(words.why), style = Kl.type.bodyS, color = Kl.colors.inkMuted)
                    QuestionLinks(question, onSource, onReport, number + 1)
                }
            }
        }
    }
}

@Composable
private fun Verdict(icon: ImageVector, label: String, text: String, color: Color) {
    Row(Modifier.semantics(mergeDescendants = true) {}, Arrangement.spacedBy(KlSpace.s)) {
        Icon(icon, null, Modifier.padding(top = 2.dp).size(20.dp), tint = color)
        Column {
            Text(label, style = Kl.type.caption, color = color)
            Text(spoken(text), style = Kl.type.body, color = Kl.colors.ink)
        }
    }
}
