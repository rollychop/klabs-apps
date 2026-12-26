package app.klabs.dualtest

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.video.Quality
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** One plain screen: pick a test, watch it, answer two or three questions, copy the report. */
class MainActivity : ComponentActivity() {
    private lateinit var report: Report
    private lateinit var check: PhoneCheck
    private lateinit var filming: Filming
    private lateinit var joiner: Joiner
    private lateinit var menu: LinearLayout
    private lateinit var menuScroll: ScrollView
    private lateinit var stage: FrameLayout
    private lateinit var caption: TextView
    private lateinit var stop: TextView
    private var busy = false
    private var stopEarly = false
    private var layout = Layout.SMALL_WINDOW
    private var quality: Quality = Quality.HD
    private var result = ""
    private var saved: Uri? = null
    private var questions = emptyList<String>()

    private val ask = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { showMenu() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        report = Report(this)
        check = PhoneCheck(this, report)
        joiner = Joiner(this)

        val preview = PreviewView(this).apply { scaleType = PreviewView.ScaleType.FIT_CENTER }
        filming = Filming(this, this, preview, report)
        caption = text("", 22f).apply {
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(12), dp(16), dp(12))
            setBackgroundColor(0xB0000000.toInt())
        }
        // Two taps, because a recording cut short by accident tells us nothing.
        stop = button(STOP) {
            if (stop.text == STOP) {
                stop.text = STOP_SURE
                stop.postDelayed({ stop.text = STOP }, 4_000)
            } else {
                stop.text = STOP
                stopEarly = true
                report.add("stopped early by tapping")
                filming.stop()
            }
        }
        stage = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            addView(preview, FrameLayout.LayoutParams(-1, -1))
            addView(caption, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))
            addView(stop, FrameLayout.LayoutParams(dp(260), dp(56), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = dp(24) })
            visibility = View.GONE
        }
        menu = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(40))
        }
        menuScroll = ScrollView(this).apply { addView(menu) }
        val root = FrameLayout(this).apply {
            setBackgroundColor(0xFF14171A.toInt())
            addView(menuScroll)
            addView(stage)
        }
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsetsCompat.CONSUMED
        }
        setContentView(root)
        // During a test, back means stop, so a stray swipe doesn't lose the recording.
        onBackPressedDispatcher.addCallback(this) {
            if (!busy) return@addCallback finish()
            report.add("Back was pressed")
            stop.performClick()
        }

        if (report.text().isEmpty()) check.describe()
        report.add("test app version ${packageManager.getPackageInfo(packageName, 0).versionName}")
        showMenu()
        if (!allowed()) {
            ask.launch(permissions())
        } else {
            // Lets the emulator check start a test without tapping.
            val seconds = intent.getIntExtra("seconds", 20)
            intent.getStringExtra("layout")?.let { layout = Layout.valueOf(it) }
            when (intent.getStringExtra("run")) {
                "both" -> bothCameras(seconds)
                "takes" -> twoTakes(seconds)
                "direct" -> directTry()
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (busy) report.add("app left the screen during a test")
    }

    private fun permissions() = buildList {
        add(Manifest.permission.CAMERA)
        add(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT <= 28) add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
    }.toTypedArray()

    private fun allowed() = permissions().all { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

    private fun showMenu() {
        stage.visibility = View.GONE
        menuScroll.visibility = View.VISIBLE
        menu.removeAllViews()
        menu.addView(text("Two-camera test", 26f))
        val says = check.says()
        menu.addView(
            text(
                if (says) "This phone says its front and back cameras can film together. Do tests 1, 2 and 3."
                else "This phone says its front and back cameras can't film together. Do tests 1 and 3.",
                17f,
                if (says) 0xFF8FE3B0.toInt() else 0xFFFFD27A.toInt(),
            ),
        )
        if (!allowed()) {
            menu.addView(text("The tests need the camera and microphone.", 16f))
            menu.addView(button("Allow camera and microphone") { ask.launch(permissions()) })
            menu.addView(button("Open this app's settings") {
                startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            })
            return
        }
        if (result.isNotEmpty()) {
            menu.addView(heading("Last result"))
            menu.addView(text(result, 16f))
            saved?.let { uri -> menu.addView(button("Play the video") { play(uri) }) }
            questions.forEach { menu.addView(question(it)) }
        }

        menu.addView(heading("1. Do both cameras really turn on?"))
        menu.addView(text("Takes 12 seconds and saves nothing. It ignores what the phone says and tries anyway.", 15f))
        menu.addView(button("Start test 1") { directTry() })

        if (says) {
            menu.addView(heading("2. Film with both for 10 minutes"))
            menu.addView(text("Keep talking or play music nearby. Point both cameras at something that moves.", 15f))
            menu.addView(
                button("Layout: " + if (layout == Layout.SMALL_WINDOW) "small window" else "side by side") {
                    layout = if (layout == Layout.SMALL_WINDOW) Layout.SIDE_BY_SIDE else Layout.SMALL_WINDOW
                    showMenu()
                },
            )
            menu.addView(
                button("Video size: " + if (quality == Quality.HD) "720p" else "try 1080p") {
                    quality = if (quality == Quality.HD) Quality.FHD else Quality.HD
                    showMenu()
                },
            )
            menu.addView(button("Film for 20 seconds first") { bothCameras(20) })
            menu.addView(button("Film for 10 minutes") { bothCameras(600) })
        }

        menu.addView(heading("3. Two short takes, joined"))
        menu.addView(text("Films 8 seconds with the back camera, then 8 with the front, then joins them three ways.", 15f))
        menu.addView(button("Start test 3") { twoTakes(8) })

        menu.addView(heading("When you're done"))
        menu.addView(button("Copy the report") {
            getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Two-camera test", report.text()))
            Toast.makeText(this, "Copied. Paste it to Claude.", Toast.LENGTH_LONG).show()
        })
        menu.addView(button("Share the report") {
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, report.text()), "Share the report"))
        })
        menu.addView(button("Clear the report") {
            report.clear()
            check.describe()
            report.add("test app version ${packageManager.getPackageInfo(packageName, 0).versionName}")
            result = ""
            questions = emptyList()
            saved = null
            showMenu()
        })
        menuScroll.scrollTo(0, 0)
    }

    /** Runs one test, and always comes back to the menu with something to read. */
    private fun test(name: String, block: suspend () -> Unit) {
        if (busy) return
        busy = true
        stopEarly = false
        saved = null
        questions = emptyList()
        report.add("")
        report.add("=== $name")
        menuScroll.visibility = View.GONE
        stage.visibility = View.VISIBLE
        stop.visibility = View.VISIBLE
        caption.text = "Starting the cameras"
        lifecycleScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                result = "This test failed: ${e.message ?: e}"
                report.add("FAILED $e cause=${e.cause}")
            } finally {
                filming.off()
                busy = false
            }
            showMenu()
        }
    }

    private fun directTry() = test("TEST 1 direct try") {
        stop.visibility = View.GONE
        caption.text = "Trying both cameras at once. This takes about 12 seconds, with no picture."
        filming.off()
        delay(500)
        val worked = check.tryBoth()
        result = when {
            worked && check.says() -> "Both cameras ran together, as the phone says."
            worked -> "Both cameras ran together, although the phone says they can't."
            check.says() -> "Both cameras did not run together, although the phone says they can."
            else -> "Both cameras did not run together, as the phone says."
        }
    }

    private fun bothCameras(seconds: Int) = test("TEST 2 both cameras, $seconds s, $layout, ${if (quality == Quality.HD) "720p" else "1080p"}") {
        filming.showBoth(layout, quality)
        delay(1_500)
        val name = "both-${stamp()}.mp4"
        val take = filming.recordToGallery(name, seconds) { caption.text = "Filming ${clock(it)} of ${clock(seconds)}\nIt stops by itself. Leave the phone alone." }
        filming.off()
        val uri = take.uri
        if (uri == null) {
            result = "Nothing was saved (code ${take.error})."
            return@test
        }
        stop.visibility = View.GONE
        caption.text = "Checking the saved video"
        val file = withContext(Dispatchers.IO) { FileCheck.of(this@MainActivity, uri) }
        report.add("FILE $file")
        val problems = buildList {
            if (take.error != VideoRecordEvent.Finalize.ERROR_NONE) add("the recording was cut off (code ${take.error})")
            if (!stopEarly && file.videoSeconds < seconds - 2) add("it is shorter than planned")
            if (!file.is720) add("it is below 720p")
            if (file.fps < 20) add("the picture is choppy, ${file.fps.toInt()} pictures a second")
            if (!file.hasSound) add("it has no sound")
            take.soundLost?.let { add("the sound failed ($it)") }
            take.stalls?.let { add("$it stopped sending pictures for a while") }
            if (file.longestPictureGapMs > 1_000) add("the picture froze for ${file.longestPictureGapMs} ms")
            if (file.longestSoundGapMs > 500) add("the sound dropped for ${file.longestSoundGapMs} ms")
            if (file.hasSound && maxOf(kotlin.math.abs(file.startOffsetMs), kotlin.math.abs(file.endOffsetMs)) > 500) add("sound and picture have different lengths")
        }
        saved = uri
        result = (if (stopEarly) "You stopped it early, so please run it again. " else "") + (if (problems.isEmpty()) "The app found no problem." else "Problems: ${problems.joinToString("; ")}.") +
            " Saved ${clock(file.videoSeconds.toInt())} at ${file.width}x${file.height} in Movies/TwoCameraTest. Play it to the end, then answer below."
        report.add("RESULT ${if (problems.isEmpty()) "no problem found" else problems.joinToString("; ")}")
        questions = listOf("Did either picture freeze or go black?", "Is the sound there all the way, in step with the picture?", "Did the phone get uncomfortably hot?")
    }

    private fun twoTakes(seconds: Int) = test("TEST 3 two takes, $seconds s each") {
        val dir = File(cacheDir, "takes").apply {
            deleteRecursively()
            mkdirs()
        }
        val takes = listOf(false, true).map { front ->
            val side = if (front) "front" else "back"
            stop.visibility = View.GONE
            filming.showOne(front)
            for (n in 3 downTo 1) {
                caption.text = "Take ${if (front) 2 else 1} of 2: $side camera in $n"
                delay(1_000)
            }
            stop.visibility = View.VISIBLE
            val file = File(dir, "$side.mp4")
            val take = filming.recordToFile(file, seconds) { caption.text = "Take ${if (front) 2 else 1} of 2, $side camera: ${clock(it)} of ${clock(seconds)}\nIt stops by itself." }
            check(take.uri != null) { "the $side take was not saved (code ${take.error})" }
            check(take.error == VideoRecordEvent.Finalize.ERROR_NONE) { "the $side take was cut off (code ${take.error})" }
            file
        }
        filming.off()
        stop.visibility = View.GONE
        val checks = takes.map { withContext(Dispatchers.IO) { FileCheck.of(this@MainActivity, Uri.fromFile(it)) } }
        report.add("back take $checks".replace("[", "").replace("]", ""))
        val length = (checks.minOf { it.videoSeconds } * 1000).toLong()
        val lines = mutableListOf<String>()
        for (how in Join.entries) {
            val label = when (how) {
                Join.ONE_AFTER_OTHER -> "one after the other"
                Join.STACKED -> "one above the other"
                Join.SMALL_WINDOW -> "small window"
            }
            caption.text = "Joining: $label"
            val out = File(dir, "joined-${how.name.lowercase(Locale.US)}-${stamp()}.mp4")
            try {
                val start = SystemClock.elapsedRealtime()
                joiner.join(takes[0], takes[1], length, how, out)
                val took = (SystemClock.elapsedRealtime() - start) / 1000.0
                val file = withContext(Dispatchers.IO) { FileCheck.of(this@MainActivity, Uri.fromFile(out)) }
                report.add("JOINED $how in $took s: $file")
                saved = joiner.toGallery(out)
                lines += String.format(Locale.US, "%s: joined in %.1f s%s", label, took, if (file.hasSound) ", sound found" else ", but with NO SOUND")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                report.add("JOIN FAILED $how $e cause=${e.cause}")
                lines += "$label: failed (${e.message})"
            }
        }
        result = (if (stopEarly) "You stopped a take early, so please run it again.\n" else "") + lines.joinToString("\n") + "\nAll are in your gallery, in Movies/TwoCameraTest. Watch each one."
        questions = listOf("Does a joined video look good enough that you'd share one?", "Is the sound right in all three?", "Did someone new to this like it?")
    }

    private fun play(uri: Uri) {
        val open = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "video/mp4").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        runCatching { startActivity(open) }.onFailure { Toast.makeText(this, "Open it from your gallery instead.", Toast.LENGTH_LONG).show() }
    }

    private fun question(q: String): View = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        val answer = text(q, 16f)
        addView(answer)
        addView(LinearLayout(context).apply {
            for (a in listOf("Yes", "No")) {
                addView(button(a) {
                    report.add("ANSWER $q $a")
                    answer.text = "$q  $a"
                }, LinearLayout.LayoutParams(0, dp(48), 1f).apply { setMargins(0, dp(4), dp(8), dp(4)) })
            }
        })
    }

    private fun stamp() = SimpleDateFormat("MMdd-HHmmss", Locale.US).format(Date())

    private fun clock(seconds: Int) = String.format(Locale.US, "%d:%02d", seconds / 60, seconds % 60)

    private fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()

    private fun text(s: String, size: Float, color: Int = 0xFFE9ECEF.toInt()) = TextView(this).apply {
        text = s
        textSize = size
        setTextColor(color)
        setPadding(0, dp(6), 0, dp(6))
    }

    private fun heading(s: String) = text(s, 19f).apply { setPadding(0, dp(24), 0, dp(2)) }

    private fun button(label: String, tap: () -> Unit) = text(label, 16f, Color.WHITE).apply {
        gravity = Gravity.CENTER
        minHeight = dp(52)
        background = GradientDrawable().apply {
            cornerRadius = dp(12).toFloat()
            setColor(0xFF2F6FED.toInt())
        }
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) }
        setOnClickListener { tap() }
    }

    private companion object {
        const val STOP = "Stop early"
        const val STOP_SURE = "Tap again to stop early"
    }
}
