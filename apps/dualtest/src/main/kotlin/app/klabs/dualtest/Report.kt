package app.klabs.dualtest

import android.content.Context
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Everything the tests find, kept in a file so a crash or a killed app loses nothing. */
class Report(context: Context) {
    private val file = File(context.filesDir, "report.txt")
    private val clock = SimpleDateFormat("HH:mm:ss", Locale.US)

    init {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { add("CRASH ${Log.getStackTraceString(error).take(1500)}") }
            previous?.uncaughtException(thread, error)
        }
    }

    @Synchronized
    fun add(line: String) {
        Log.i("DualTest", line)
        file.appendText("${clock.format(Date())} $line\n")
    }

    @Synchronized
    fun text(): String = if (file.exists()) file.readText() else ""

    @Synchronized
    fun clear() {
        file.delete()
    }
}
