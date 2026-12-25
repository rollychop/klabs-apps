package app.klabs.dualtest

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.TotalCaptureResult
import android.media.MediaFormat
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.CameraSelector
import androidx.camera.core.CompositionSettings
import androidx.camera.core.ConcurrentCamera.SingleCameraConfig
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.AudioStats
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.PendingRecording
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.completeWith
import java.io.File
import java.util.concurrent.ConcurrentHashMap

enum class Layout { SMALL_WINDOW, SIDE_BY_SIDE }

/** What one recording ended with. [uri] is null only if nothing usable was saved. */
class Take(val uri: Uri?, val error: Int, val soundLost: String?, val stalls: String?)

/** Turns the cameras on and records, for both tests. */
class Filming(
    private val context: Context,
    private val owner: LifecycleOwner,
    private val preview: PreviewView,
    private val report: Report,
) {
    private var provider: ProcessCameraProvider? = null
    private var video: VideoCapture<Recorder>? = null
    private var recording: Recording? = null
    private val pulse = Pulse()

    private suspend fun provider(): ProcessCameraProvider = provider ?: run {
        val ready = CompletableDeferred<ProcessCameraProvider>()
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({ ready.completeWith(runCatching { future.get() }) }, ContextCompat.getMainExecutor(context))
        ready.await().also { provider = it }
    }

    /** Shows both cameras in one picture. Throws if the phone refuses. */
    suspend fun showBoth(layout: Layout, quality: Quality) {
        val p = provider()
        p.unbindAll()
        pulse.reset()
        val group = useCases(quality)
        // The first camera fills the frame; the second is drawn over it.
        val (back, front) = when (layout) {
            Layout.SMALL_WINDOW -> CompositionSettings.DEFAULT to
                CompositionSettings.Builder().setOffset(0.6f, 0.6f).setScale(0.32f, 0.32f).build()
            Layout.SIDE_BY_SIDE -> CompositionSettings.Builder().setOffset(-0.5f, 0f).setScale(0.5f, 0.5f).build() to
                CompositionSettings.Builder().setOffset(0.5f, 0f).setScale(0.5f, 0.5f).build()
        }
        p.bindToLifecycle(
            listOf(
                SingleCameraConfig(CameraSelector.DEFAULT_BACK_CAMERA, group, back, owner),
                SingleCameraConfig(CameraSelector.DEFAULT_FRONT_CAMERA, group, front, owner),
            ),
        )
        report.add("both cameras on, layout=$layout, video size=${video?.resolutionInfo?.resolution}")
    }

    suspend fun showOne(front: Boolean) {
        val p = provider()
        p.unbindAll()
        pulse.reset()
        val side = if (front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
        p.bindToLifecycle(owner, side, useCases(Quality.HD))
    }

    fun off() {
        provider?.unbindAll()
        video = null
    }

    @OptIn(ExperimentalCamera2Interop::class)
    private fun useCases(quality: Quality): UseCaseGroup {
        // Same shape as the video, so what you see is what is saved.
        val wide = ResolutionSelector.Builder()
            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY).build()
        val show = Preview.Builder().setResolutionSelector(wide).also { Camera2Interop.Extender(it).setSessionCaptureCallback(pulse) }.build()
        show.surfaceProvider = preview.surfaceProvider
        val recorder = Recorder.Builder()
            // The sound format nearly every phone plays, whatever the camera profile says.
            .setAudioMimeType(MediaFormat.MIMETYPE_AUDIO_AAC)
            .setQualitySelector(QualitySelector.from(quality, FallbackStrategy.lowerQualityOrHigherThan(quality)))
            .build()
        val capture = VideoCapture.withOutput(recorder)
        video = capture
        return UseCaseGroup.Builder().addUseCase(show).addUseCase(capture).build()
    }

    suspend fun recordToGallery(name: String, seconds: Int, tick: (Int) -> Unit): Take = record(seconds, tick) {
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= 29) put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/TwoCameraTest")
        }
        it.prepareRecording(
            context,
            MediaStoreOutputOptions.Builder(context.contentResolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
                .setContentValues(values).build(),
        )
    }

    suspend fun recordToFile(file: File, seconds: Int, tick: (Int) -> Unit): Take =
        record(seconds, tick) { it.prepareRecording(context, FileOutputOptions.Builder(file).build()) }

    @SuppressLint("MissingPermission") // Asked for before any test can start.
    private suspend fun record(seconds: Int, tick: (Int) -> Unit, prepare: (Recorder) -> PendingRecording): Take {
        val capture = checkNotNull(video) { "camera is off" }
        val done = CompletableDeferred<VideoRecordEvent.Finalize>()
        var soundLost: String? = null
        var quietSince = 0L
        var longestQuiet = 0L
        var lastNote = 0
        var full = false
        pulse.reset()
        recording = prepare(capture.output).withAudioEnabled().start(ContextCompat.getMainExecutor(context)) { event ->
            val s = (event.recordingStats.recordedDurationNanos / 1_000_000_000).toInt()
            when (event) {
                is VideoRecordEvent.Status -> {
                    tick(s)
                    val audio = event.recordingStats.audioStats
                    if (audio.audioState != AudioStats.AUDIO_STATE_ACTIVE && soundLost == null) {
                        soundLost = "sound state ${audio.audioState} at $s s"
                        report.add("SOUND LOST: $soundLost ${audio.errorCause ?: ""}")
                    }
                    // Even a silent room gives a little signal, so exactly zero for long means a dead microphone.
                    val now = SystemClock.elapsedRealtime()
                    if (audio.audioAmplitude > 0.0) quietSince = now else if (quietSince == 0L) quietSince = now
                    longestQuiet = maxOf(longestQuiet, now - quietSince)
                    pulse.check(s, report)
                    if (s >= lastNote + 30) {
                        lastNote = s
                        report.add("$s s: ${pulse.rates()}, ${health()}, ${event.recordingStats.numBytesRecorded / 1_000_000} MB")
                    }
                    if (s >= seconds && !full) {
                        full = true
                        report.add("planned length reached, the app is stopping")
                        stop()
                    }
                }
                is VideoRecordEvent.Finalize -> done.complete(event)
                else -> Unit
            }
        }
        report.add("recording started, ${health()}")
        val end = done.await()
        recording = null
        report.add("recording ended, code ${end.error}${end.cause?.let { " $it" } ?: ""}, ${pulse.rates()}, ${health()}, longest fully silent stretch $longestQuiet ms")
        val uri = end.outputResults.outputUri.takeIf {
            it != Uri.EMPTY && end.error != VideoRecordEvent.Finalize.ERROR_NO_VALID_DATA
        }
        return Take(uri, end.error, soundLost, pulse.stalls())
    }

    fun stop() {
        recording?.stop()
    }

    private fun health(): String {
        val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val celsius = (battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10.0
        val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val heat = if (Build.VERSION.SDK_INT >= 29) context.getSystemService(PowerManager::class.java).currentThermalStatus else -1
        return "battery $level% ${celsius}C, heat level $heat"
    }
}

/** Counts pictures from each camera separately, because one can stop while the video keeps going. */
private class Pulse : CameraCaptureSession.CaptureCallback() {
    private class One {
        @Volatile var count = 0
        @Volatile var first = 0L
        @Volatile var last = 0L
        @Volatile var stalledAt = -1
        @Volatile var worst = 0L
    }

    private val cameras = ConcurrentHashMap<String, One>()

    fun reset() = cameras.clear()

    override fun onCaptureCompleted(session: CameraCaptureSession, request: CaptureRequest, result: TotalCaptureResult) {
        val id = runCatching { session.device.id }.getOrNull()
            ?: (if (Build.VERSION.SDK_INT >= 31) result.cameraId else "?")
        val one = cameras.getOrPut(id) { One() }
        val now = SystemClock.elapsedRealtime()
        if (one.count == 0) one.first = now else one.worst = maxOf(one.worst, now - one.last)
        one.last = now
        one.count++
    }

    fun check(second: Int, report: Report) {
        val now = SystemClock.elapsedRealtime()
        for ((id, one) in cameras) {
            if (now - one.last > 1_500 && one.stalledAt < 0) {
                one.stalledAt = second
                report.add("CAMERA $id STOPPED sending pictures at $second s")
            } else if (now - one.last < 500 && one.stalledAt >= 0) {
                report.add("camera $id came back at $second s")
                one.stalledAt = -1
            }
        }
    }

    fun rates(): String = cameras.entries.sortedBy { it.key }.joinToString { (id, one) ->
        val s = (one.last - one.first) / 1000.0
        "camera $id ${if (s > 0) ((one.count - 1) / s).toInt() else 0} fps (worst gap ${one.worst} ms)"
    }.ifEmpty { "no per-camera count" }

    fun stalls(): String? = cameras.filter { it.value.worst > 1_500 || it.value.stalledAt >= 0 }.keys
        .takeIf { it.isNotEmpty() }?.joinToString(prefix = "camera ") { it }
}
