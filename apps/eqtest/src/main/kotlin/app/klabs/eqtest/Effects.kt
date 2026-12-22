package app.klabs.eqtest

import android.content.Context
import android.media.audiofx.AudioEffect
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer

/**
 * One effect on one audio session (0 = the whole phone's output). The sound is deliberately crude,
 * everything above the bass nearly removed, so that "is it on?" can be answered by ear.
 */
class Muffle private constructor(private val effect: AudioEffect, private val name: String) {

    fun setOn(on: Boolean) {
        effect.enabled = on
    }

    /** What the system says now. Another app or the phone maker's sound feature can take the effect over. */
    fun state(): String = try {
        "$name: enabled=${effect.enabled} control=${effect.hasControl()}"
    } catch (e: RuntimeException) {
        "$name: dead ($e)"
    }

    fun release() = effect.release()

    companion object {
        fun create(c: Context, session: Int, dynamics: Boolean, on: Boolean): Muffle? {
            val name = (if (dynamics) "DynamicsProcessing" else "Equalizer") + " on session $session"
            return try {
                val effect = if (dynamics) dynamicsMuffle(session) else equalizerMuffle(session)
                effect.enabled = on
                effect.setEnableStatusListener { _, enabled -> Store.log(c, "$name: switched by the system, enabled=$enabled") }
                effect.setControlStatusListener { _, mine -> Store.log(c, "$name: control ${if (mine) "regained" else "LOST to another app"}") }
                Muffle(effect, name).also { Store.log(c, "created ${it.state()}") }
            } catch (e: Exception) {
                Store.log(c, "$name: COULD NOT CREATE ($e)")
                null
            }
        }

        private fun equalizerMuffle(session: Int): AudioEffect = Equalizer(Int.MAX_VALUE, session).apply {
            val lowest = bandLevelRange[0]
            for (band in 0 until numberOfBands) {
                // Centre frequencies are in millihertz.
                setBandLevel(band.toShort(), if (getCenterFreq(band.toShort()) > 500_000) lowest else 0)
            }
        }

        private fun dynamicsMuffle(session: Int): AudioEffect {
            val cutoffs = floatArrayOf(500f, 20_000f)
            val config = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION, 2, true, cutoffs.size, false, 0, false, 0, false,
            ).build()
            return DynamicsProcessing(Int.MAX_VALUE, session, config).apply {
                cutoffs.forEachIndexed { i, hz ->
                    setPreEqBandAllChannelsTo(i, DynamicsProcessing.EqBand(true, hz, if (i == 0) 0f else -40f))
                }
            }
        }
    }
}
