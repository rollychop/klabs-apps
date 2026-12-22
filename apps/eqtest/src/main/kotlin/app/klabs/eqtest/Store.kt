package app.klabs.eqtest

import android.content.Context
import android.os.Build
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class Mode(val label: String) {
    PHONE_EQ("A. Whole phone (standard equalizer)"),
    PHONE_DP("B. Whole phone (newer DynamicsProcessing)"),
    PER_APP("C. Only players that announce themselves"),
}

/** What must survive the process dying: the chosen mode, whether it should be running, and the log. */
object Store {
    private fun prefs(c: Context) = c.getSharedPreferences("eq", Context.MODE_PRIVATE)
    private fun logFile(c: Context) = File(c.filesDir, "log.txt")

    fun mode(c: Context) = Mode.valueOf(prefs(c).getString("mode", null) ?: Mode.PHONE_EQ.name)
    fun setMode(c: Context, m: Mode) = prefs(c).edit().putString("mode", m.name).apply()
    fun wanted(c: Context) = prefs(c).getBoolean("wanted", false)
    fun setWanted(c: Context, v: Boolean) = prefs(c).edit().putBoolean("wanted", v).commit()
    fun lastAlive(c: Context) = prefs(c).getLong("alive", 0)
    fun setAlive(c: Context) = prefs(c).edit().putLong("alive", System.currentTimeMillis()).apply()

    fun time(ms: Long): String = SimpleDateFormat("MM-dd HH:mm:ss", Locale.US).format(Date(ms))

    @Synchronized
    fun log(c: Context, line: String) {
        Log.i("EQTEST", line)
        val f = logFile(c)
        if (f.length() > 100_000) f.writeText(f.readText().takeLast(50_000))
        f.appendText("${time(System.currentTimeMillis())} $line\n")
    }

    fun report(c: Context): String = buildString {
        appendLine("EQ test report")
        appendLine("Phone: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        appendLine()
        append(if (logFile(c).exists()) logFile(c).readText() else "(nothing logged yet)\n")
    }

    fun clear(c: Context) {
        logFile(c).delete()
    }
}
