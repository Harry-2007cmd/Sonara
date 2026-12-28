package dev.sonara.player.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.tan

/** Per-track loudness result: gain to reach the target and sample peak relative to full scale. */
data class TrackLoudness(val gainDb: Float, val peakDb: Float?)

/** EBU R128 / ITU-R BS.1770 integrated loudness measurement and gain policy. */
object EbuR128 {
    const val TARGET_LUFS = -18f
    const val PEAK_CEILING_DB = -1f

    /** Bounds keep extreme tag values from overflowing the linear gain to infinity/NaN. */
    const val MAX_GAIN_DB = 24f
    const val MIN_GAIN_DB = -60f

    fun analysisGainDb(integratedLufs: Float): Float = TARGET_LUFS - integratedLufs

    fun effectiveGainDb(gainDb: Float, peakDb: Float?): Float {
        if (!gainDb.isFinite()) return 0f
        val peakCap = if (peakDb != null && peakDb.isFinite()) PEAK_CEILING_DB - peakDb else 0f
        return min(gainDb, peakCap).coerceIn(MIN_GAIN_DB, MAX_GAIN_DB)
    }

    class Meter(private val sampleRateHz: Int, private val channels: Int) {
        private val shelf = Array(channels) { Biquad() }
        private val highPass = Array(channels) { Biquad() }
        private val hopTarget = sampleRateHz / 10
        private val hopSums = DoubleArray(channels)
        private val ring = Array(4) { DoubleArray(channels) }
        private var ringIndex = 0
        private var hopsSeen = 0
        private var hopFrames = 0
        private val blockEnergies = ArrayList<Double>()
        private var maxPeak = 0f

        init {
            require(channels in 1..2) { "Only mono and stereo are supported" }
            require(sampleRateHz > 0) { "Invalid sample rate" }
            configureFilters()
        }

        private fun configureFilters() {
            val fs = sampleRateHz.toDouble()

            // Stage 1: high-shelf pre-filter.
            val shelfF0 = 1681.974450955533
            val shelfGain = 3.999843853973347
            val shelfQ = 0.7071752369554196
            val k1 = tan(PI * shelfF0 / fs)
            val vh = 10.0.pow(shelfGain / 20.0)
            val vb = vh.pow(0.4996667741545416)
            val a0 = 1.0 + k1 / shelfQ + k1 * k1
            val sb0 = ((vh + vb * k1 / shelfQ + k1 * k1) / a0).toFloat()
            val sb1 = (2.0 * (k1 * k1 - vh) / a0).toFloat()
            val sb2 = ((vh - vb * k1 / shelfQ + k1 * k1) / a0).toFloat()
            val sa1 = (2.0 * (k1 * k1 - 1.0) / a0).toFloat()
            val sa2 = ((1.0 - k1 / shelfQ + k1 * k1) / a0).toFloat()

            // Stage 2: RLB high-pass. BS.1770 keeps the numerator as [1, -2, 1].
            val hpF0 = 38.13547087602444
            val hpQ = 0.5003270373238773
            val k2 = tan(PI * hpF0 / fs)
            val ha0 = 1.0 + k2 / hpQ + k2 * k2
            val hb0 = 1f
            val hb1 = -2f
            val hb2 = 1f
            val ha1 = (2.0 * (k2 * k2 - 1.0) / ha0).toFloat()
            val ha2 = ((1.0 - k2 / hpQ + k2 * k2) / ha0).toFloat()

            for (ch in 0 until channels) {
                shelf[ch].setCoefficients(sb0, sb1, sb2, sa1, sa2)
                highPass[ch].setCoefficients(hb0, hb1, hb2, ha1, ha2)
            }
        }

        /** [interleaved] holds [frameCount] frames of raw (unweighted) samples for [channels] channels. */
        fun add(interleaved: FloatArray, frameCount: Int) {
            require(interleaved.size >= frameCount * channels) { "Buffer smaller than frame count" }
            for (frame in 0 until frameCount) {
                val base = frame * channels
                for (ch in 0 until channels) {
                    val raw = interleaved[base + ch]
                    val magnitude = abs(raw)
                    if (magnitude > maxPeak) maxPeak = magnitude
                    val weighted = highPass[ch].process(ch, shelf[ch].process(ch, raw))
                    hopSums[ch] += weighted.toDouble() * weighted
                }
                hopFrames++
                if (hopFrames == hopTarget) completeHop()
            }
        }

        private fun completeHop() {
            val slot = ring[ringIndex]
            for (ch in 0 until channels) {
                slot[ch] = hopSums[ch]
                hopSums[ch] = 0.0
            }
            ringIndex = (ringIndex + 1) % 4
            hopFrames = 0
            hopsSeen++
            if (hopsSeen >= 4) {
                var total = 0.0
                for (h in 0 until 4) {
                    for (ch in 0 until channels) total += ring[h][ch]
                }
                blockEnergies.add(total / (4.0 * hopTarget))
            }
        }

        fun integratedLufs(): Float? {
            val absoluteGate = -70.0
            var absSum = 0.0
            var absCount = 0
            for (energy in blockEnergies) {
                if (energy <= 0.0) continue
                if (loudnessOf(energy) > absoluteGate) {
                    absSum += energy
                    absCount++
                }
            }
            if (absCount == 0) return null
            val relativeGate = loudnessOf(absSum / absCount) - 10.0

            var finalSum = 0.0
            var finalCount = 0
            for (energy in blockEnergies) {
                if (energy <= 0.0) continue
                val loudness = loudnessOf(energy)
                if (loudness > absoluteGate && loudness > relativeGate) {
                    finalSum += energy
                    finalCount++
                }
            }
            if (finalCount == 0) return null
            return loudnessOf(finalSum / finalCount).toFloat()
        }

        /** Sample peak in dBFS, floored at -120 dB. */
        fun peakDb(): Float = (20.0 * log10(max(maxPeak.toDouble(), 1e-6))).toFloat()

        private fun loudnessOf(energy: Double): Double = -0.691 + 10.0 * log10(energy)
    }
}
