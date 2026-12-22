package app.klabs.eqtest

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.audiofx.AudioEffect
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import kotlin.math.PI
import kotlin.math.sin

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var log: TextView
    private lateinit var compare: Button
    private var tone: AudioTrack? = null
    private val handler = Handler(Looper.getMainLooper())
    private val refresh = object : Runnable {
        override fun run() {
            show()
            handler.postDelayed(this, 1_000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (16 * resources.displayMetrics.density).toInt()
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }
        fun text(value: String = "") = TextView(this).apply { text = value }.also(column::addView)
        fun button(label: String, click: () -> Unit) = Button(this).apply {
            text = label
            isAllCaps = false
            setOnClickListener {
                click()
                show()
            }
        }.also(column::addView)

        text("Start, then play music in another app. It should sound muffled, as if through a wall.")
        status = text().apply { textSize = 18f }
        val modes = RadioGroup(this)
        Mode.entries.forEach { mode ->
            modes.addView(RadioButton(this).apply {
                id = mode.ordinal + 1
                text = mode.label
            })
        }
        modes.check(Store.mode(this).ordinal + 1)
        modes.setOnCheckedChangeListener { _, id ->
            Store.setMode(this, Mode.entries[id - 1])
            if (Store.wanted(this)) EqService.start(this, "mode changed")
        }
        column.addView(modes)
        button("Start") { start() }
        button("Stop") {
            Store.setWanted(this, false)
            stopService(Intent(this, EqService::class.java))
        }
        compare = button("") {
            EqService.on = !EqService.on
            if (Store.wanted(this)) EqService.start(this, "compare switch")
        }
        button("Play or stop a built-in test noise") { toggleTone() }
        button("Open battery settings") { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
        button("Copy report") {
            getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("EQ report", Store.report(this)))
        }
        button("Share report") {
            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, Store.report(this))
            startActivity(Intent.createChooser(send, "Share report"))
        }
        button("Clear log") { Store.clear(this) }
        log = text().apply {
            textSize = 11f
            setTextIsSelectable(true)
        }
        setContentView(ScrollView(this).apply {
            fitsSystemWindows = true
            addView(column)
        })

        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        // For the automated emulator check: am start ... --es mode PHONE_DP
        intent.getStringExtra("mode")?.let {
            modes.check(Mode.valueOf(it).ordinal + 1)
            start()
            // Later, so that the service is listening when the noise announces itself.
            if (intent.getBooleanExtra("tone", false)) handler.postDelayed({ toggleTone() }, 3_000)
        }
    }

    private fun start() {
        EqService.on = true
        Store.setWanted(this, true)
        EqService.start(this, "Start tapped")
    }

    /** Noise with an announced audio session, which is how a well behaved music player appears to mode C. */
    private fun toggleTone() {
        tone?.let {
            announce(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION, it.audioSessionId)
            it.release()
            tone = null
            return
        }
        val rate = 44_100
        val random = java.util.Random(1)
        // Hiss plus a low hum: muffling removes the hiss and leaves the hum.
        val samples = ShortArray(rate) { i ->
            (random.nextGaussian() * 2_000 + 4_000 * sin(2 * PI * 150 * i / rate)).toInt().coerceIn(-32_000, 32_000).toShort()
        }
        val track = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(samples.size * 2)
            .build()
        track.write(samples, 0, samples.size)
        track.setLoopPoints(0, samples.size, -1)
        announce(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION, track.audioSessionId)
        track.play()
        tone = track
    }

    private fun announce(action: String, session: Int) {
        sendBroadcast(Intent(action).setPackage(packageName)
            .putExtra(AudioEffect.EXTRA_AUDIO_SESSION, session)
            .putExtra(AudioEffect.EXTRA_PACKAGE_NAME, packageName))
    }

    private fun show() {
        status.text = when {
            !Store.wanted(this) -> "Stopped"
            EqService.on -> "Running: muffle ON"
            else -> "Running: muffle OFF (comparing)"
        }
        compare.text = if (EqService.on) "Compare: turn muffle off" else "Compare: turn muffle back on"
        val newest = Store.report(this).trimEnd().lines().takeLast(40).joinToString("\n")
        if (log.text.toString() != newest) log.text = newest
    }

    override fun onResume() {
        super.onResume()
        refresh.run()
    }

    override fun onPause() {
        handler.removeCallbacks(refresh)
        super.onPause()
    }

    override fun onDestroy() {
        if (tone != null) toggleTone()
        super.onDestroy()
    }
}
