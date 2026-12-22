package app.klabs.hourtally.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.klabs.hourtally.engine.Filing
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import java.io.IOException

/** What the worker typed on the Deduction tab. Money is in cents; null means not given. */
@Serializable
data class DeductionPrefs(
    val filing: Filing = Filing.SINGLE,
    val bracket: Int = 12,
    val incomeCents: Long? = null,
    val spouseCents: Long? = null,
    /** W-2 box 12 code TT, by tax year. */
    val w2Cents: Map<Int, Long> = emptyMap(),
)

@Serializable
data class AppPrefs(
    val onboarded: Boolean = false,
    val currentJobId: Long = 0,
    /** Hours after clock-in when the app asks "still working?". Zero is off. */
    val reminderHours: Int = 0,
    /** Whether the worker has already said yes or no to the reminder. */
    val reminderAsked: Boolean = false,
    /** Printed on time sheets. Optional. */
    val workerName: String = "",
    val deduction: DeductionPrefs = DeductionPrefs(),
)

private val Context.hourPrefs: DataStore<Preferences> by preferencesDataStore(
    "hourtally", corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

class PrefsStore(private val store: DataStore<Preferences>) {
    constructor(context: Context) : this(context.applicationContext.hourPrefs)

    val prefs: Flow<AppPrefs> = store.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }.map(::read)

    suspend fun update(change: (AppPrefs) -> AppPrefs) {
        store.edit { p -> write(p, change(read(p))) }
    }

    private fun read(p: Preferences) = AppPrefs(
        onboarded = p[ONBOARDED] ?: false,
        currentJobId = p[JOB] ?: 0,
        reminderHours = p[REMINDER] ?: 0,
        reminderAsked = p[ASKED] ?: false,
        workerName = p[NAME].orEmpty(),
        deduction = DeductionPrefs(
            filing = Filing.entries.firstOrNull { it.name == p[FILING] } ?: Filing.SINGLE,
            bracket = p[BRACKET] ?: 12,
            incomeCents = p[INCOME],
            spouseCents = p[SPOUSE],
            w2Cents = p[W2].orEmpty().split(';').mapNotNull {
                val (y, c) = it.split('=').takeIf { s -> s.size == 2 } ?: return@mapNotNull null
                (y.toIntOrNull() ?: return@mapNotNull null) to (c.toLongOrNull() ?: return@mapNotNull null)
            }.toMap(),
        ),
    )

    private fun write(p: MutablePreferences, v: AppPrefs) {
        p[ONBOARDED] = v.onboarded
        p[JOB] = v.currentJobId
        p[REMINDER] = v.reminderHours
        p[ASKED] = v.reminderAsked
        p[NAME] = v.workerName
        p[FILING] = v.deduction.filing.name
        p[BRACKET] = v.deduction.bracket
        v.deduction.incomeCents?.let { p[INCOME] = it } ?: p.remove(INCOME)
        v.deduction.spouseCents?.let { p[SPOUSE] = it } ?: p.remove(SPOUSE)
        p[W2] = v.deduction.w2Cents.entries.joinToString(";") { "${it.key}=${it.value}" }
    }

    private companion object {
        val ONBOARDED = booleanPreferencesKey("onboarded")
        val JOB = longPreferencesKey("current_job")
        val REMINDER = intPreferencesKey("reminder_hours")
        val ASKED = booleanPreferencesKey("reminder_asked")
        val NAME = stringPreferencesKey("worker_name")
        val FILING = stringPreferencesKey("filing")
        val BRACKET = intPreferencesKey("bracket")
        val INCOME = longPreferencesKey("income_cents")
        val SPOUSE = longPreferencesKey("spouse_cents")
        val W2 = stringPreferencesKey("w2_cents")
    }
}
