package app.klabs.core.designsystem

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class TabBarTest {
    @get:Rule val rule = createComposeRule()

    @Config(sdk = [35], qualifiers = "w320dp-h640dp-xhdpi", fontScale = 2f)
    @Test fun `names fit four tabs on a small phone with the largest text`() {
        val names = listOf("Practice", "Settings", "Progress", "Controls")
        rule.setContent {
            KlTheme(TestBrand, dark = false) {
                KlTabBar(names.map { KlTab(it, it, Icons.Default.Home) }, names[0], {})
            }
        }
        val shortened = names.filter { name ->
            val layouts = mutableListOf<TextLayoutResult>()
            rule.onNodeWithText(name, useUnmergedTree = true).fetchSemanticsNode()
                .config[SemanticsActions.GetTextLayoutResult].action!!(layouts)
            layouts.single().isLineEllipsized(0)
        }
        assertEquals(emptyList<String>(), shortened)
    }
}

private val TestBrand = KlColors(
    bg = Color.White, surface = Color.White, sunk = Color.LightGray, ink = Color.Black, inkMuted = Color.DarkGray,
    outline = Color.Gray, hairline = Color.LightGray, accent = Color.Black, onAccent = Color.White, accentInk = Color.Black,
    highlight = Color.Yellow, onHighlight = Color.Black, positive = Color.Black, error = Color.Red, onError = Color.White,
    isDark = false,
).let { KlBrand(it, it) }
