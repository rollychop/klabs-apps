package app.klabs.core.common

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

enum class ThemeChoice { SYSTEM, LIGHT, DARK }
enum class MotionChoice { SYSTEM, ON, OFF }

/** The settings every app has. Anything about one app's subject belongs in that app's own store. */
data class CommonSettings(
    val theme: ThemeChoice = ThemeChoice.SYSTEM,
    val reduceMotion: MotionChoice = MotionChoice.SYSTEM,
    val haptics: Boolean = true,
    val onboarded: Boolean = false,
)

private val Context.klabsStore by preferencesDataStore(
    name = "klabs_settings",
    // A damaged file falls back to defaults instead of crashing on every launch.
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

class AppSettings internal constructor(private val store: DataStore<Preferences>) {
    constructor(context: Context) : this(context.applicationContext.klabsStore)

    val values: Flow<CommonSettings> = store.data.map { p ->
        CommonSettings(
            theme = p[THEME].toEnum(ThemeChoice.SYSTEM),
            reduceMotion = p[MOTION].toEnum(MotionChoice.SYSTEM),
            haptics = p[HAPTICS] ?: true,
            onboarded = p[ONBOARDED] ?: false,
        )
    }.distinctUntilChanged()

    suspend fun setTheme(value: ThemeChoice) { store.edit { it[THEME] = value.name } }
    suspend fun setReduceMotion(value: MotionChoice) { store.edit { it[MOTION] = value.name } }
    suspend fun setHaptics(value: Boolean) { store.edit { it[HAPTICS] = value } }
    suspend fun setOnboarded(value: Boolean = true) { store.edit { it[ONBOARDED] = value } }

    private companion object {
        val THEME = stringPreferencesKey("theme")
        val MOTION = stringPreferencesKey("reduce_motion")
        val HAPTICS = booleanPreferencesKey("haptics")
        val ONBOARDED = booleanPreferencesKey("onboarded")
    }
}

/** The enum constant with this name, or [default] when it is missing or from a newer version. */
internal inline fun <reified T : Enum<T>> String?.toEnum(default: T): T =
    enumValues<T>().firstOrNull { it.name == this } ?: default
