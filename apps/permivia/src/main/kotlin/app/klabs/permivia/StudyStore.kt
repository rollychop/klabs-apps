package app.klabs.permivia

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.klabs.permivia.engine.Language
import app.klabs.permivia.engine.Mode
import app.klabs.permivia.engine.Progress
import app.klabs.permivia.engine.QuestionBank
import app.klabs.permivia.engine.Session
import app.klabs.permivia.engine.passMark
import kotlinx.coroutines.flow.first

/** A practice set and a mock test can both be half done at the same time. */
enum class Slot { PRACTICE, MOCK }

val Session.slot get() = if (mode == Mode.MOCK) Slot.MOCK else Slot.PRACTICE

data class MockResult(val right: Int, val size: Int) {
    val passed get() = right >= passMark(size)
}

/** Everything the app remembers. */
data class Study(
    /** Null until the person picks one; the phone's language is used meanwhile. */
    val language: Language? = null,
    val welcomed: Boolean = false,
    val progress: Progress = Progress(),
    val sessions: Map<Slot, Session> = emptyMap(),
    /** Newest first. */
    val mocks: List<MockResult> = emptyList(),
)

private val Context.studyStore by preferencesDataStore(
    name = "study",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

class StudyStore(context: Context) {
    private val store = context.applicationContext.studyStore

    suspend fun load(bank: QuestionBank): Study {
        val p = store.data.first()
        return Study(
            language = Language.entries.firstOrNull { it.code == p[LANGUAGE] },
            welcomed = p[WELCOMED] ?: false,
            progress = Progress.decode(p[PROGRESS].orEmpty()),
            sessions = Slot.entries.mapNotNull { slot ->
                p[slot.key]?.let { Session.decode(it, bank) }?.let { slot to it }
            }.toMap(),
            mocks = p[MOCKS].orEmpty().split(",").mapNotNull { entry ->
                val (right, size) = entry.split("/").mapNotNull(String::toIntOrNull).takeIf { it.size == 2 } ?: return@mapNotNull null
                MockResult(right, size)
            },
        )
    }

    suspend fun save(study: Study) {
        store.edit { p ->
            study.language?.let { p[LANGUAGE] = it.code }
            p[WELCOMED] = study.welcomed
            p[PROGRESS] = study.progress.encode()
            Slot.entries.forEach { slot ->
                val session = study.sessions[slot]
                if (session == null) p.remove(slot.key) else p[slot.key] = session.encode()
            }
            p[MOCKS] = study.mocks.joinToString(",") { "${it.right}/${it.size}" }
        }
    }

    private val Slot.key get() = stringPreferencesKey("session_${name.lowercase()}")

    private companion object {
        val LANGUAGE = stringPreferencesKey("language")
        val WELCOMED = booleanPreferencesKey("welcomed")
        val PROGRESS = stringPreferencesKey("progress")
        val MOCKS = stringPreferencesKey("mocks")
    }
}
