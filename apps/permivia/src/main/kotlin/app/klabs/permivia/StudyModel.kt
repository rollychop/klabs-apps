package app.klabs.permivia

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.klabs.permivia.engine.Language
import app.klabs.permivia.engine.Mode
import app.klabs.permivia.engine.Picker
import app.klabs.permivia.engine.Progress
import app.klabs.permivia.engine.Session
import app.klabs.permivia.engine.Topic
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MOCKS_KEPT = 5

/** Changes the [Study] and saves each change. The state is null until the saved one has been read. */
class StudyModel(application: Application) : AndroidViewModel(application) {
    private val app = application as App
    private val saves = Channel<Study>(Channel.CONFLATED)
    private val _study = MutableStateFlow<Study?>(null)
    val study = _study.asStateFlow()
    private val picker by lazy { Picker(app.bank) }

    init {
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) { runCatching { app.study.load(app.bank) } }
            _study.value = saved.getOrDefault(Study())
            // What could not be read may be readable next time, so it is not written over.
            if (saved.isFailure) return@launch
            for (next in saves) {
                try {
                    app.study.save(next)
                } catch (_: IOException) {
                    // The phone is full. The next change tries again with everything in it.
                }
            }
        }
    }

    private fun update(change: (Study) -> Study) {
        val next = change(_study.value ?: return)
        _study.value = next
        saves.trySend(next)
    }

    fun setLanguage(language: Language) = update { it.copy(language = language) }
    fun welcome(language: Language) = update { it.copy(language = language, welcomed = true) }

    fun startPractice(topic: Topic) = update { it.with(picker.practice(topic, it.progress)) }
    fun startMissed() = update { s -> picker.missed(s.progress)?.let { s.with(it) } ?: s }
    fun startMock(size: Int) = update { it.with(picker.mock(size)) }

    /** [questionId] is the question the person saw; a tap on one that is already sliding away does nothing. */
    fun choose(slot: Slot, questionId: String, answer: Int) = update { s ->
        val before = s.sessions[slot] ?: return@update s
        if (before.current?.questionId != questionId) return@update s
        val after = before.choose(answer)
        if (after == before) return@update s
        val item = after.current
        // A mock test counts when it ends; practice counts at once.
        val progress = if (after.isRevealed && item != null) s.progress.answered(item.questionId, item.isRight) else s.progress
        s.with(after).copy(progress = progress)
    }

    /** Returns true if that was the last question. */
    fun next(slot: Slot): Boolean {
        val before = _study.value?.sessions?.get(slot) ?: return false
        if (before.isFinished) return false
        val after = before.next()
        update { s ->
            if (!after.isFinished || after.mode != Mode.MOCK) return@update s.with(after)
            s.with(after).copy(
                progress = after.items.fold(s.progress) { p, item -> p.answered(item.questionId, item.isRight) },
                mocks = (listOf(MockResult(after.right, after.items.size)) + s.mocks).take(MOCKS_KEPT),
            )
        }
        return after.isFinished
    }

    fun discard(slot: Slot) = update { it.copy(sessions = it.sessions - slot) }
    fun eraseProgress() = update { it.copy(progress = Progress(), sessions = emptyMap(), mocks = emptyList()) }

    private fun Study.with(session: Session) = copy(sessions = sessions + (session.slot to session))
}
