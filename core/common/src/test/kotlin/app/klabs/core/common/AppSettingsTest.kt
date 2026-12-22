package app.klabs.core.common

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException

class AppSettingsTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun `starts with defaults and keeps changes`() = runTest {
        val settings = AppSettings(PreferenceDataStoreFactory.create(scope = backgroundScope) { folder.root.resolve("a.preferences_pb") })
        assertEquals(CommonSettings(), settings.values.first())
        settings.setTheme(ThemeChoice.DARK)
        settings.setReduceMotion(MotionChoice.ON)
        settings.setHaptics(false)
        settings.setOnboarded()
        assertEquals(CommonSettings(ThemeChoice.DARK, MotionChoice.ON, haptics = false, onboarded = true), settings.values.first())
    }

    @Test fun `an unknown saved value falls back to the default`() = runTest {
        val store = PreferenceDataStoreFactory.create(scope = backgroundScope) { folder.root.resolve("b.preferences_pb") }
        store.edit { it[stringPreferencesKey("theme")] = "SEPIA" }
        assertEquals(ThemeChoice.SYSTEM, AppSettings(store).values.first().theme)
    }

    @Test fun `a full phone keeps the old value instead of crashing`() = runTest {
        val full = object : DataStore<Preferences> {
            override val data = flowOf(emptyPreferences())
            override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
                throw IOException("No space left on device")
        }
        assertFalse(AppSettings(full).setHaptics(false))
        assertTrue(AppSettings(full).values.first().haptics)
    }

    @Test fun `unreadable settings fall back to defaults`() = runTest {
        val broken = object : DataStore<Preferences> {
            override val data = flow<Preferences> { throw IOException("read failed") }
            override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences) = emptyPreferences()
        }
        assertEquals(CommonSettings(), AppSettings(broken).values.first())
    }
}
