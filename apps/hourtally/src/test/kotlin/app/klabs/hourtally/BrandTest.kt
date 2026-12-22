package app.klabs.hourtally

import app.klabs.core.designsystem.readabilityProblems
import org.junit.Assert.assertEquals
import org.junit.Test

class BrandTest {
    @Test fun `light colours are readable`() = assertEquals(emptyList<String>(), AppBrand.light.readabilityProblems())

    @Test fun `dark colours are readable`() = assertEquals(emptyList<String>(), AppBrand.dark.readabilityProblems())
}
