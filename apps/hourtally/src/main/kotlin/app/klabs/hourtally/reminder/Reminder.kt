package app.klabs.hourtally.reminder

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.klabs.hourtally.App
import app.klabs.hourtally.MainActivity
import app.klabs.hourtally.R
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/** One "still working?" notification, so a forgotten clock-out doesn't become a 20-hour shift. */
class Reminder(private val context: Context) {
    fun schedule(startMillis: Long, hours: Int, now: Long = System.currentTimeMillis()) {
        if (hours <= 0) return cancel()
        val delay = startMillis + TimeUnit.HOURS.toMillis(hours.toLong()) - now
        // Already past: the person is in the app, so there is nothing to remind them of.
        if (delay <= 0) return cancel()
        val work = OneTimeWorkRequestBuilder<ReminderWorker>().setInitialDelay(delay, TimeUnit.MILLISECONDS).build()
        WorkManager.getInstance(context).enqueueUniqueWork(NAME, ExistingWorkPolicy.REPLACE, work)
    }

    fun cancel() {
        WorkManager.getInstance(context).cancelUniqueWork(NAME)
        NotificationManagerCompat.from(context).cancel(ID)
    }

    companion object {
        private const val NAME = "still_working"
        private const val CHANNEL = "reminders"
        private const val ID = 1

        fun allowed(context: Context): Boolean =
            NotificationManagerCompat.from(context).areNotificationsEnabled() &&
                (Build.VERSION.SDK_INT < 33 ||
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)

        @SuppressLint("MissingPermission") // allowed() checks it.
        fun show(context: Context, hours: Int) {
            if (!allowed(context)) return
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL, context.getString(R.string.reminder_channel), NotificationManager.IMPORTANCE_HIGH),
            )
            val open = PendingIntent.getActivity(
                context, 0,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            NotificationManagerCompat.from(context).notify(
                ID,
                NotificationCompat.Builder(context, CHANNEL)
                    .setSmallIcon(R.drawable.ic_stat_tally)
                    .setContentTitle(context.getString(R.string.reminder_title))
                    .setContentText(context.getString(R.string.reminder_text, hours))
                    .setContentIntent(open).setAutoCancel(true).build(),
            )
        }
    }
}

class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val repository = (applicationContext as App).repository
        // The clock may have been stopped since this was scheduled.
        if (repository.openShift.first() != null) Reminder.show(applicationContext, repository.prefs.first().reminderHours)
        return Result.success()
    }
}
