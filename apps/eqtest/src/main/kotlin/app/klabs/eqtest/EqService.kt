package app.klabs.eqtest

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.audiofx.AudioEffect
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock

class EqService : Service() {
    private val effects = mutableMapOf<Int, Muffle>()
    private val handler = Handler(Looper.getMainLooper())
    private var mode: Mode? = null
    private var lastState = ""
    private var lastElapsed = 0L
    private var lastUptime = 0L

    private val heartbeat = object : Runnable {
        override fun run() {
            checkIn()
            handler.postDelayed(this, 30_000)
        }
    }

    private val players = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            val session = i.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, -1)
            val app = i.getStringExtra(AudioEffect.EXTRA_PACKAGE_NAME) ?: "unknown app"
            if (session <= 0) return
            val opened = i.action == AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION
            Store.log(c, "$app ${if (opened) "opened" else "closed"} session $session")
            if (mode != Mode.PER_APP) return
            effects.remove(session)?.release()
            if (opened) Muffle.create(c, session, dynamics = true, on = on)?.let { effects[session] = it }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    @SuppressLint("UnspecifiedRegisterReceiverFlag") // Below API 33 there is no flag to pass.
    override fun onCreate() {
        super.onCreate()
        val filter = IntentFilter(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION)
        filter.addAction(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION)
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(players, filter, RECEIVER_EXPORTED)
        } else {
            registerReceiver(players, filter)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startInForeground()
        if (!Store.wanted(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        val why = intent?.getStringExtra(EXTRA_WHY) ?: "restarted by Android after being killed"
        if (mode == null) {
            val last = Store.lastAlive(this)
            Store.log(this, "service started: $why" + if (last > 0) " (last alive ${Store.time(last)})" else "")
        }
        if (mode != Store.mode(this)) apply(Store.mode(this))
        effects.values.forEach { it.setOn(on) }
        handler.removeCallbacks(heartbeat)
        heartbeat.run()
        return START_STICKY
    }

    private fun apply(next: Mode) {
        release()
        mode = next
        Store.log(this, "mode: ${next.label}")
        if (next != Mode.PER_APP) {
            Muffle.create(this, 0, dynamics = next == Mode.PHONE_DP, on = on)?.let { effects[0] = it }
        }
    }

    /** Logs only changes, plus any long stretch in which this process was not allowed to run. */
    private fun checkIn() {
        val elapsed = SystemClock.elapsedRealtime()
        val uptime = SystemClock.uptimeMillis()
        if (lastElapsed > 0) {
            // Time the phone slept doesn't count: compare time awake with the 30s between checks.
            val awake = uptime - lastUptime
            if (awake > 90_000) Store.log(this, "paused for ${awake / 1000}s while the phone was awake")
        }
        lastElapsed = elapsed
        lastUptime = uptime
        val state = effects.values.joinToString("; ") { it.state() }.ifEmpty { "no effect attached" }
        if (state != lastState) Store.log(this, "now: $state")
        lastState = state
        Store.setAlive(this)
    }

    private fun startInForeground() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("eq", "Equalizer running", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val note = Notification.Builder(this, "eq")
            .setSmallIcon(android.R.drawable.ic_lock_silent_mode_off)
            .setContentTitle("Equalizer test is running")
            .setContentText("Music should sound muffled")
            .setContentIntent(open)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, note)
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        Store.log(this, "app swiped away from recents")
    }

    private fun release() {
        effects.values.forEach { it.release() }
        effects.clear()
    }

    override fun onDestroy() {
        handler.removeCallbacks(heartbeat)
        unregisterReceiver(players)
        release()
        Store.log(this, "service stopped")
        super.onDestroy()
    }

    companion object {
        const val EXTRA_WHY = "why"

        /** The A/B switch: off leaves the effect attached but bypassed. Not saved: a restart turns it on. */
        var on = true

        fun start(c: Context, why: String) {
            try {
                c.startForegroundService(Intent(c, EqService::class.java).putExtra(EXTRA_WHY, why))
            } catch (e: RuntimeException) {
                Store.log(c, "START REFUSED by Android ($why): $e")
            }
        }
    }
}
