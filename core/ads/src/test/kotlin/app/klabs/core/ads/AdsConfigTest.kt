package app.klabs.core.ads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AdsConfigTest {
    private val config = AdsConfig(units = AdUnits(banner = "ca-app-pub-1/2", rewarded = ""))
    private val banner = AdPlacement("b", AdFormat.Banner)

    @Test fun debugBuildsOnlyRequestTestAds() {
        assertEquals(AdUnits.Test.banner, config.unitFor(banner, debuggable = true))
        assertEquals("ca-app-pub-1/2", config.unitFor(banner, debuggable = false))
    }

    @Test fun formatWithoutAUnitIsOffEvenInDebug() {
        val rewarded = AdPlacement("r", AdFormat.Rewarded)
        assertNull(config.unitFor(rewarded, debuggable = true))
    }
}
