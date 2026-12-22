package app.klabs.core.ads

import android.os.SystemClock
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Loads Meta's real test ads. Needs a device and a network. */
@RunWith(AndroidJUnit4::class)
class MetaTestAdsOnDeviceTest {
    @Test fun metaTestAdsLoad() {
        ActivityScenario.launch(MetaTestAdsActivity::class.java).use { scenario ->
            var results = emptyMap<String, String>()
            val end = SystemClock.elapsedRealtime() + 90_000
            while (SystemClock.elapsedRealtime() < end && (results.isEmpty() || "loading" in results.values)) {
                SystemClock.sleep(1_000)
                scenario.onActivity { results = it.results.toMap() }
            }
            assertTrue("Meta answered: $results", results.values.all { it == "loaded" || it == "shown" })
        }
    }
}
