package app.klabs.dualtest

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.OverlaySettings
import androidx.media3.common.VideoCompositorSettings
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

enum class Join { ONE_AFTER_OTHER, STACKED, SMALL_WINDOW }

/** Joins a back take and a front take into one 720x1280 video, keeping the sound of both. */
@OptIn(UnstableApi::class)
class Joiner(private val context: Context) {

    suspend fun join(back: File, front: File, length: Long, how: Join, out: File) {
        val composition = when (how) {
            Join.ONE_AFTER_OTHER -> {
                val takes = listOf(back, front).map { item(it, C.TIME_END_OF_SOURCE, W, H) }
                Composition.Builder(sequence(*takes.toTypedArray())).build()
            }
            // Media3 draws the first sequence on top.
            Join.STACKED -> Composition.Builder(
                sequence(item(front, length, W, H / 2)),
                sequence(item(back, length, W, H / 2)),
            ).setVideoCompositorSettings(Place(front = at(0f, -0.5f), back = at(0f, 0.5f))).build()
            Join.SMALL_WINDOW -> Composition.Builder(
                sequence(item(front, length, 232, 412)),
                sequence(item(back, length, W, H)),
            ).setVideoCompositorSettings(Place(front = at(0.6f, 0.6f), back = at(0f, 0f))).build()
        }
        val done = CompletableDeferred<Unit>()
        val transformer = Transformer.Builder(context).addListener(object : Transformer.Listener {
            override fun onCompleted(composition: Composition, result: ExportResult) {
                done.complete(Unit)
            }

            override fun onError(composition: Composition, result: ExportResult, error: ExportException) {
                done.completeExceptionally(error)
            }
        }).build()
        transformer.start(composition, out.path)
        try {
            done.await()
        } finally {
            if (!done.isCompleted) transformer.cancel()
        }
    }

    private fun sequence(vararg items: EditedMediaItem) =
        EditedMediaItemSequence.Builder(setOf(C.TRACK_TYPE_AUDIO, C.TRACK_TYPE_VIDEO)).addItems(*items).build()

    private fun item(file: File, endMs: Long, w: Int, h: Int): EditedMediaItem {
        val media = MediaItem.Builder().setUri(Uri.fromFile(file))
            .setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setEndPositionMs(endMs).build())
            .build()
        val fit: List<Effect> = listOf(Presentation.createForWidthAndHeight(w, h, Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP))
        return EditedMediaItem.Builder(media).setEffects(Effects(emptyList(), fit)).build()
    }

    private fun at(x: Float, y: Float): OverlaySettings =
        StaticOverlaySettings.Builder().setBackgroundFrameAnchor(x, y).setOverlayFrameAnchor(0f, 0f).build()

    private class Place(val front: OverlaySettings, val back: OverlaySettings) : VideoCompositorSettings {
        override fun getOutputSize(inputSizes: List<Size>) = Size(W, H)
        override fun getOverlaySettings(inputId: Int, presentationTimeUs: Long) = if (inputId == 0) front else back
    }

    /** Copies a finished file into the phone's gallery. */
    suspend fun toGallery(file: File): Uri = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, file.name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= 29) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/TwoCameraTest")
            } else {
                @Suppress("DEPRECATION")
                val movies = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES).apply { mkdirs() }
                @Suppress("DEPRECATION")
                put(MediaStore.Video.Media.DATA, File(movies, file.name).path)
            }
        }
        val uri = checkNotNull(resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)) { "gallery refused the file" }
        checkNotNull(resolver.openOutputStream(uri)) { "gallery refused the file" }.use { to -> file.inputStream().use { it.copyTo(to) } }
        uri
    }

    private companion object {
        const val W = 720
        const val H = 1280
    }
}
