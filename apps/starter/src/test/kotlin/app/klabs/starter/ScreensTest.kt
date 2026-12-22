package app.klabs.starter

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import app.klabs.core.appshell.KlabsRoot
import app.klabs.core.appshell.SettingsActions
import app.klabs.core.common.AppInfo
import app.klabs.core.common.CommonSettings
import app.klabs.core.common.ThemeChoice
import app.klabs.core.designsystem.Kl
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Walks through the real app UI and saves a picture of each screen to build/screens. */
@RunWith(RobolectricTestRunner::class)
@OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-xxhdpi")
class ScreensTest {
    @get:Rule val rule = createComposeRule()

    private val app = AppInfo("Starter", "in.klabs.starter", "0.1.0", "https://example.com/privacy", "support@example.com")

    @Test fun light() = walk("light", ThemeChoice.LIGHT)

    @Test fun dark() = walk("dark", ThemeChoice.DARK)

    @Config(fontScale = 1.6f)
    @Test fun bigText() = walk("big-text", ThemeChoice.LIGHT)

    @Config(qualifiers = "w800dp-h1280dp-xhdpi")
    @Test fun tablet() = walk("tablet", ThemeChoice.LIGHT)

    @Test fun `a settings choice is passed on`() {
        val chosen = mutableListOf<ThemeChoice>()
        start(ThemeChoice.LIGHT, SettingsActions(setTheme = { chosen += it }))
        tab("Settings").performClick()
        rule.onNodeWithText("Dark").performClick()
        assertEquals(listOf(ThemeChoice.DARK), chosen)
    }

    private fun walk(look: String, theme: ThemeChoice) {
        start(theme)
        rule.onNodeWithText("4 to go").assertIsDisplayed()
        shot("1-home-$look")

        rule.onNodeWithText("Add one").performScrollTo().performClick()
        rule.onNodeWithText("3 to go").assertExists()
        shot("2-home-added-$look")

        tab("Controls").performClick()
        tab("Controls").assertIsSelected()
        shot("3-controls-$look")

        tab("Settings").performClick()
        shot("4-settings-$look")
        rule.onNodeWithText("Starter 0.1.0").performScrollTo().assertIsDisplayed()
        shot("5-settings-end-$look")

        tab("Home").performClick()
        rule.onNodeWithText("3 to go").assertExists()
    }

    private fun tab(name: String) = rule.onNode(hasText(name) and isSelectable())

    private fun start(theme: ThemeChoice, actions: SettingsActions = SettingsActions()) = rule.setContent {
        KlabsRoot(AppBrand, CommonSettings(theme = theme)) {
            StarterUi(app, CommonSettings(theme = theme), actions, adSlot = { SampleAd() })
        }
    }

    private fun shot(name: String) {
        rule.waitForIdle()
        captureScreenRoboImage("build/screens/$name.png")
    }
}

/** Stands in for a real banner, so pictures show the space it takes. */
@Composable
private fun SampleAd() {
    Box(Modifier.fillMaxWidth().height(60.dp).background(Kl.colors.sunk), contentAlignment = Alignment.Center) {
        Text("Ad", style = Kl.type.caption, color = Kl.colors.inkMuted)
    }
}
