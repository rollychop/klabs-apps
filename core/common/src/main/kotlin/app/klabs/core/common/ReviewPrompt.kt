package app.klabs.core.common

import android.app.Activity
import android.content.Context
import androidx.core.content.edit
import com.google.android.play.core.ktx.launchReview
import com.google.android.play.core.ktx.requestReview
import com.google.android.play.core.review.ReviewManagerFactory
import kotlinx.coroutines.CancellationException

private const val DAY = 24 * 60 * 60 * 1000L

/** When to ask for a rating: after real use, and rarely. */
data class ReviewPolicy(val minGoodMoments: Int = 5, val minDaysInstalled: Int = 3, val daysBetweenAsks: Int = 90) {
    fun shouldAsk(goodMoments: Int, installedAt: Long, lastAskedAt: Long?, now: Long): Boolean =
        goodMoments >= minGoodMoments &&
            now - installedAt >= minDaysInstalled * DAY &&
            (lastAskedAt == null || now - lastAskedAt >= daysBetweenAsks * DAY)
}

/**
 * Play's in-app rating card. Call [onGoodMoment] when the person has just finished something that
 * went well; it counts the moment and asks when [policy] allows. Play may still show nothing, and
 * its rules forbid asking "do you like the app?" first or offering a reward.
 */
class ReviewPrompt(
    context: Context,
    private val policy: ReviewPolicy = ReviewPolicy(),
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("klabs_review", Context.MODE_PRIVATE)

    /** Returns true if Play was asked to show the card. Don't show a full-screen ad right after. */
    suspend fun onGoodMoment(activity: Activity): Boolean {
        val moments = prefs.getInt(MOMENTS, 0) + 1
        prefs.edit { putInt(MOMENTS, moments) }
        val installed = app.packageManager.getPackageInfo(app.packageName, 0).firstInstallTime
        val last = prefs.getLong(ASKED, -1L).takeIf { it >= 0 }
        if (!policy.shouldAsk(moments, installed, last, now())) return false
        return try {
            val manager = ReviewManagerFactory.create(app)
            manager.launchReview(activity, manager.requestReview())
            prefs.edit {
                putLong(ASKED, now())
                putInt(MOMENTS, 0)
            }
            true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // No Play Store or no network. Try again at the next good moment.
            false
        }
    }

    private companion object {
        const val MOMENTS = "good_moments"
        const val ASKED = "asked_at"
    }
}
