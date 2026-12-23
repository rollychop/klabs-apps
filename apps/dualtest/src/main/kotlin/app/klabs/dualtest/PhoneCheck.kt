package app.klabs.dualtest

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.media.ImageReader
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicInteger

/** What the phone says about itself, and a direct try that ignores what it says. */
class PhoneCheck(private val context: Context, private val report: Report) {
    private val manager = context.getSystemService(CameraManager::class.java)

    /** True if the phone tells Android that a back and a front camera may run together. */
    fun says(): Boolean {
        if (Build.VERSION.SDK_INT < 30) return false
        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_CONCURRENT)) return false
        return runCatching {
            manager.concurrentCameraIds.any { set ->
                val sides = set.map { facing(it) }
                CameraCharacteristics.LENS_FACING_BACK in sides && CameraCharacteristics.LENS_FACING_FRONT in sides
            }
        }.getOrDefault(false)
    }

    fun describe() {
        report.add("PHONE ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}), chip ${Build.HARDWARE}")
        runCatching {
            for (id in manager.cameraIdList) {
                val c = manager.getCameraCharacteristics(id)
                report.add("camera $id side=${side(id)} level=${c.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL)}")
            }
            val feature = context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_CONCURRENT)
            val sets = if (Build.VERSION.SDK_INT >= 30) manager.concurrentCameraIds.toString() else "Android too old to say"
            report.add("says both work together=${says()} (feature=$feature sets=$sets)")
        }.onFailure { report.add("could not list the cameras: $it") }
    }

    private fun facing(id: String) = manager.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING)

    private fun side(id: String) = when (facing(id)) {
        CameraCharacteristics.LENS_FACING_BACK -> "back"
        CameraCharacteristics.LENS_FACING_FRONT -> "front"
        else -> "other"
    }

    /** Opens the back and front cameras at once for ten seconds and counts pictures from each. Saves nothing. */
    suspend fun tryBoth(): Boolean {
        val back = manager.cameraIdList.firstOrNull { side(it) == "back" }
        val front = manager.cameraIdList.firstOrNull { side(it) == "front" }
        if (back == null || front == null) {
            report.add("DIRECT TRY: this phone has no back or no front camera")
            return false
        }
        val thread = HandlerThread("direct-try").apply { start() }
        val handler = Handler(thread.looper)
        val cams = listOf(OneCamera(back, "back", handler), OneCamera(front, "front", handler))
        try {
            for (c in cams) c.start()
            delay(1_500)
            cams.forEach { it.frames.set(0) }
            delay(10_000)
            val ok = cams.all { it.error == null && it.frames.get() >= 100 }
            cams.forEach {
                report.add("DIRECT TRY ${it.name} camera ${it.id}: ${it.frames.get()} pictures in 10 s, brightness ${it.brightness}, problem=${it.error ?: "none"}")
            }
            report.add("DIRECT TRY both ran together=$ok, phone said ${says()}")
            return ok
        } finally {
            cams.forEach { it.close() }
            thread.quitSafely()
        }
    }

    private inner class OneCamera(val id: String, val name: String, val handler: Handler) {
        val frames = AtomicInteger()
        @Volatile var brightness = -1
        @Volatile var error: String? = null
        private var device: CameraDevice? = null
        private val reader = ImageReader.newInstance(1280, 720, ImageFormat.YUV_420_888, 3)

        @SuppressLint("MissingPermission") // Asked for before any test can start.
        suspend fun start() {
            reader.setOnImageAvailableListener({ r ->
                r.acquireLatestImage()?.use { image ->
                    frames.incrementAndGet()
                    val plane = image.planes[0]
                    val buffer = plane.buffer
                    var sum = 0L
                    var n = 0
                    var i = 0
                    while (i < buffer.limit()) {
                        sum += buffer.get(i).toInt() and 0xff
                        n++
                        i += 4999
                    }
                    if (n > 0) brightness = (sum / n).toInt()
                }
            }, handler)
            val ready = CompletableDeferred<Unit>()
            try {
                manager.openCamera(id, object : CameraDevice.StateCallback() {
                    override fun onOpened(camera: CameraDevice) {
                        device = camera
                        runCatching { stream(camera, ready) }.onFailure { fail("$it", ready) }
                    }

                    override fun onDisconnected(camera: CameraDevice) {
                        fail("switched off by the phone", ready)
                        camera.close()
                    }

                    override fun onError(camera: CameraDevice, code: Int) {
                        fail("camera error $code", ready)
                        camera.close()
                    }
                }, handler)
            } catch (e: Exception) {
                fail("$e", ready)
            }
            withTimeoutOrNull(5_000) { ready.await() } ?: fail("did not start in 5 s", ready)
        }

        private fun fail(message: String, ready: CompletableDeferred<Unit>) {
            if (error == null) error = message
            ready.complete(Unit)
        }

        @Suppress("DEPRECATION") // The replacement needs Android 9; this also runs on Android 8.
        private fun stream(camera: CameraDevice, ready: CompletableDeferred<Unit>) {
            camera.createCaptureSession(listOf(reader.surface), object : CameraCaptureSession.StateCallback() {
                override fun onConfigured(session: CameraCaptureSession) {
                    runCatching {
                        val request = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW)
                        request.addTarget(reader.surface)
                        session.setRepeatingRequest(request.build(), null, handler)
                    }.onFailure { fail("$it", ready) }
                    ready.complete(Unit)
                }

                override fun onConfigureFailed(session: CameraCaptureSession) = fail("setup refused", ready)
            }, handler)
        }

        fun close() {
            runCatching { device?.close() }
            // On the camera's own thread, so no picture is being read while it closes.
            handler.post { runCatching { reader.close() } }
        }
    }
}
