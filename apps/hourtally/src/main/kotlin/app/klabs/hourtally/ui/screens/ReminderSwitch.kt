package app.klabs.hourtally.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.klabs.hourtally.R
import app.klabs.hourtally.reminder.Reminder
import app.klabs.hourtally.ui.HourViewModel
import app.klabs.hourtally.ui.Message

const val DEFAULT_REMINDER = 10

/** Turns the clock-out reminder on or off. Asks for the notification permission first when it is missing. */
@Composable
fun rememberReminderSwitch(vm: HourViewModel): (Boolean) -> Unit {
    val context = LocalContext.current
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.setReminder(DEFAULT_REMINDER) else vm.say(Message(R.string.msg_notifications_off))
    }
    return { on ->
        when {
            !on -> vm.setReminder(0)
            Reminder.allowed(context) -> vm.setReminder(DEFAULT_REMINDER)
            Build.VERSION.SDK_INT >= 33 -> ask.launch(Manifest.permission.POST_NOTIFICATIONS)
            else -> vm.say(Message(R.string.msg_notifications_off))
        }
    }
}

/** Whether Android lets the reminder show. Checked again each time the app comes back to the front. */
@Composable
fun rememberNotificationsAllowed(): Boolean {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(Reminder.allowed(context)) }
    LifecycleResumeEffect(context) {
        allowed = Reminder.allowed(context)
        onPauseOrDispose {}
    }
    return allowed
}
