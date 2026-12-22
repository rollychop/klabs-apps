package app.klabs.eqtest

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        if (!Store.wanted(context)) return
        val why = if (intent.action == Intent.ACTION_BOOT_COMPLETED) "phone restarted" else "app updated"
        EqService.start(context, why)
    }
}
