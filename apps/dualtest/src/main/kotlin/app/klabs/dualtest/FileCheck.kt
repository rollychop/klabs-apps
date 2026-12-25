package app.klabs.dualtest

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

/** Reads a saved video back and measures what is really in it. */
data class FileCheck(
    val width: Int,
    val height: Int,
    val videoSeconds: Double,
    val audioSeconds: Double,
    val fps: Double,
    val longestPictureGapMs: Long,
    val longestSoundGapMs: Long,
    val startOffsetMs: Long,
    val endOffsetMs: Long,
    val soundType: String,
    val loudness: String,
) {
    val hasSound get() = audioSeconds > 0
    val is720 get() = minOf(width, height) >= 720

    override fun toString() = String.format(
        Locale.US,
        "%dx%d, picture %.1f s at %.1f fps (longest gap %d ms), sound %s %s (longest gap %d ms), sound vs picture: start %+d ms, end %+d ms, heard: %s",
        width, height, videoSeconds, fps, longestPictureGapMs,
        if (hasSound) String.format(Locale.US, "%.1f s", audioSeconds) else "NONE", soundType, longestSoundGapMs, startOffsetMs, endOffsetMs, loudness,
    )

    private class Track(var first: Long = Long.MAX_VALUE, var last: Long = Long.MIN_VALUE, var count: Int = 0, var gap: Long = 0, var type: String = "")

    companion object {
        fun of(context: Context, uri: Uri): FileCheck {
            val retriever = MediaMetadataRetriever()
            val (w, h) = try {
                retriever.setDataSource(context, uri)
                val turned = retriever.number(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION) % 180 != 0
                val a = retriever.number(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                val b = retriever.number(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                if (turned) b to a else a to b
            } finally {
                retriever.release()
            }
            val video = track(context, uri, "video/")
            val audio = track(context, uri, "audio/")
            val seconds = if (video.count > 0) (video.last - video.first) / 1e6 else 0.0
            return FileCheck(
                width = w,
                height = h,
                videoSeconds = seconds,
                audioSeconds = if (audio.count > 0) (audio.last - audio.first) / 1e6 else 0.0,
                fps = if (seconds > 0) (video.count - 1) / seconds else 0.0,
                longestPictureGapMs = video.gap / 1000,
                longestSoundGapMs = audio.gap / 1000,
                startOffsetMs = if (audio.count > 0) (audio.first - video.first) / 1000 else 0,
                endOffsetMs = if (audio.count > 0) (audio.last - video.last) / 1000 else 0,
                soundType = audio.type,
                loudness = runCatching { Loudness.of(context, uri) }.getOrElse { "could not play the sound back: $it" },
            )
        }

        private fun MediaMetadataRetriever.number(key: Int) = extractMetadata(key)?.toIntOrNull() ?: 0

        private fun track(context: Context, uri: Uri, kind: String): Track {
            val result = Track()
            val extractor = MediaExtractor()
            try {
                extractor.setDataSource(context, uri, null)
                val index = (0 until extractor.trackCount).firstOrNull {
                    extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME).orEmpty().startsWith(kind)
                } ?: return result
                extractor.selectTrack(index)
                result.type = extractor.getTrackFormat(index).getString(MediaFormat.KEY_MIME).orEmpty()
                var previous = Long.MIN_VALUE
                // Ask for the track, not the time: joined files start their sound slightly before zero,
                // so a negative time doesn't mean the end of the file.
                while (extractor.sampleTrackIndex >= 0) {
                    val t = extractor.sampleTime
                    if (previous != Long.MIN_VALUE) result.gap = max(result.gap, abs(t - previous))
                    previous = t
                    result.first = minOf(result.first, t)
                    result.last = max(result.last, t)
                    result.count++
                    if (!extractor.advance()) break
                }
            } finally {
                extractor.release()
            }
            return result
        }
    }
}
