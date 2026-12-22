package app.klabs.permivia

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.klabs.permivia.engine.QuestionBank
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RoadSignTest {
    @get:Rule val compose = createComposeRule()

    @Test fun `every sign a question needs is drawn`() {
        val missing = QuestionBank.load().questions.mapNotNull { it.sign }.toSet() - RoadSign.all.map { it.id }.toSet()
        assertEquals(emptySet<String>(), missing)
    }

    /** Saves all signs on one page, build/signs.png, to look at after changing a drawing. */
    @OptIn(ExperimentalLayoutApi::class)
    @Config(qualifiers = "w1200dp-h1300dp-mdpi")
    @Test fun `signs on one page`() {
        compose.setContent {
            FlowRow(Modifier.background(Color(0xFFB9C4CC)).padding(8.dp)) {
                RoadSign.all.forEach { sign ->
                    Column(Modifier.padding(4.dp)) {
                        RoadSignImage(sign, sign.id, Modifier.size(140.dp))
                        Text(sign.id, fontSize = 11.sp)
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage("build/signs.png")
    }
}
