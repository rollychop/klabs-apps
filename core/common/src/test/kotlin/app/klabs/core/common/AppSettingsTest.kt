package app.klabs.core.common

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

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
}
