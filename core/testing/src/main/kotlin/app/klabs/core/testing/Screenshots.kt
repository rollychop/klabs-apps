package app.klabs.core.testing

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import androidx.test.platform.app.InstrumentationRegistry
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.io.File

internal val isRobolectric: Boolean get() = Build.FINGERPRINT == "robolectric"

/** Saves everything on screen, dialogs and bottom sheets included. */
internal fun takeScreenshot(file: File) {
    if (isRobolectric) JvmScreenshots.capture(file) else captureOnDevice(file)
}

private fun captureOnDevice(file: File) {
    val bitmap = checkNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()) {
        "The device returned no screenshot"
    }
    file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    bitmap.recycle()
}

/** Kept in its own object so that Roborazzi classes are never loaded on a device. */
private object JvmScreenshots {
    @OptIn(ExperimentalRoborazziApi::class)
    fun capture(file: File) =
        captureScreenRoboImage(file, RoborazziOptions(taskType = RoborazziTaskType.Record))
}

internal fun File.isSingleColour(): Boolean {
    val bitmap = BitmapFactory.decodeFile(path) ?: return true
    val row = IntArray(bitmap.width)
    val first = bitmap.getPixel(0, 0)
    return (0 until bitmap.height).all { y ->
        bitmap.getPixels(row, 0, bitmap.width, 0, y, bitmap.width, 1)
        row.all { it == first }
    }.also { bitmap.recycle() }
}
