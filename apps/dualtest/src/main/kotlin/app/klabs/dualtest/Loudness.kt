package app.klabs.dualtest

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.SystemClock
import java.nio.ByteOrder
import java.util.Locale
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max

/** Plays a file's sound back without a speaker, because a sound track can exist and still be silent. */
object Loudness {
    /** For example "8 of 8 seconds, loudest -12 dB". A second counts if anything in it rises above -60 dB. */
    fun of(context: Context, uri: Uri): String {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)
            val index = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME).orEmpty().startsWith("audio/")
            } ?: return "no sound track"
            extractor.selectTrack(index)
            val format = extractor.getTrackFormat(index)
            val decoder = MediaCodec.createDecoderByType(checkNotNull(format.getString(MediaFormat.KEY_MIME)))
            codec = decoder
            decoder.configure(format, null, null, 0)
            decoder.start()

            val peaks = sortedMapOf<Long, Int>()
            val info = MediaCodec.BufferInfo()
            var sentAll = false
            var progress = SystemClock.elapsedRealtime()
            while (true) {
                check(SystemClock.elapsedRealtime() - progress < 5_000) { "the decoder stopped" }
                if (!sentAll) {
                    val slot = decoder.dequeueInputBuffer(5_000)
                    if (slot >= 0) {
                        val size = extractor.readSampleData(checkNotNull(decoder.getInputBuffer(slot)), 0)
                        if (size < 0) {
                            decoder.queueInputBuffer(slot, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            sentAll = true
                        } else {
                            decoder.queueInputBuffer(slot, 0, size, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                val out = decoder.dequeueOutputBuffer(info, 5_000)
                if (out < 0) continue
                progress = SystemClock.elapsedRealtime()
                if (info.size > 0) {
                    val samples = checkNotNull(decoder.getOutputBuffer(out)).order(ByteOrder.nativeOrder()).asShortBuffer()
                    var peak = 0
                    while (samples.hasRemaining()) peak = max(peak, abs(samples.get().toInt()))
                    val second = max(0L, info.presentationTimeUs / 1_000_000)
                    peaks[second] = max(peaks[second] ?: 0, peak)
                }
                decoder.releaseOutputBuffer(out, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
            }
            val loudest = peaks.values.maxOrNull() ?: 0
            val db = if (loudest > 0) String.format(Locale.US, "%.0f dB", 20 * log10(loudest / 32768.0)) else "silent"
            return "${peaks.count { it.value > 32 }} of ${peaks.size} seconds, loudest $db"
        } finally {
            runCatching { codec?.release() }
            extractor.release()
        }
    }
}
