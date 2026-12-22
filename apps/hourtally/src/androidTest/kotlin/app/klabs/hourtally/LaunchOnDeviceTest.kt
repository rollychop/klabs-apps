package app.klabs.hourtally

import android.content.Context
import android.os.SystemClock
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Opens the app with Google's real ads SDK, which works in the background while the window is built. */
@RunWith(AndroidJUnit4::class)
class LaunchOnDeviceTest {
    @Test fun opensAgainAndAgainWithRealAds() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val app = context.applicationContext as App
        Seed.worker(context)
        // The journeys leave a fake here. Like Application.onCreate, this runs on the main thread.
        InstrumentationRegistry.getInstrumentation().runOnMainSync { app.ads = app.newAds() }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            repeat(6) { scenario.recreate() } // While the SDK starts.
            waitForAds(app)
            repeat(12) { scenario.recreate() } // Once it runs.
            waitForAds(app)
        }
    }

    private fun waitForAds(app: App) {
        val end = SystemClock.elapsedRealtime() + 120_000
        while (!app.ads.state.value.canShowAds && SystemClock.elapsedRealtime() < end) SystemClock.sleep(200)
        assertTrue("The ads SDK never started", app.ads.state.value.canShowAds)
    }
}
