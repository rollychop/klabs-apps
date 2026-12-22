package app.klabs.core.designsystem

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

class ContrastTest {
    @Test fun `black on white is 21 to 1, either way round`() {
        assertEquals(21f, contrast(Color.Black, Color.White), 0.01f)
        assertEquals(21f, contrast(Color.White, Color.Black), 0.01f)
    }

    @Test fun `same colour is 1 to 1`() = assertEquals(1f, contrast(Color.Red, Color.Red), 0.001f)
}
