package dev.sonara.player.audio

import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Platform-independent audio processing: normalization gain, bass/treble shelves with automatic
 * headroom, gain ramping and filter crossfades so live changes do not click.
 */
class DspCore {
    data class Params(
        val eqEnabled: Boolean = true,
        val bassDb: Float = 2f,
        val trebleDb: Float = 1.5f,
        val normalizationEnabled: Boolean = true,
        val trackGainDb: Float = 0f,
        val trackPeakDb: Float? = null,
    )

    @Volatile
    private var requested = Params()

    private var sampleRateHz = 48000
    private var channelCount = 2
    private var rampFrames = 960

    private var applied: Params? = null
    private var currentGain = 1f
    private var targetGain = 1f
    private var gainRampRemaining = 0

    private var activeBass = Biquad().apply { setIdentity() }
    private var activeTreble = Biquad().apply { setIdentity() }
    private var fadeBass: Biquad? = null
    private var fadeTreble: Biquad? = null
    private var fadeRemaining = 0
    private var fadeTotal = 1

    fun configure(sampleRateHz: Int, channelCount: Int) {
        require(channelCount in 1..2) { "Only mono and stereo are supported" }
        require(sampleRateHz > 0) { "Invalid sample rate" }
        this.sampleRateHz = sampleRateHz
        this.channelCount = channelCount
        this.rampFrames = max(1, sampleRateHz * RAMP_MS / 1000)
        reset()
    }

    /** Safe to call from any thread; picked up at the start of the next buffer. */
    fun setParams(params: Params) {
        requested = params
    }

    /** Clears filter state and makes the next buffer snap to the requested parameters. */
    fun reset() {
        activeBass.reset()
        activeTreble.reset()
        fadeBass = null
        fadeTreble = null
        fadeRemaining = 0
        applied = null
    }

    fun process(input: ShortArray, output: ShortArray, frameCount: Int) {
        val params = requested
        val previous = applied
        if (previous == null) {
            snapTo(params)
        } else if (params != previous) {
            applyChange(previous, params)
        }

        var index = 0
        for (frame in 0 until frameCount) {
            if (gainRampRemaining > 0) {
                currentGain += (targetGain - currentGain) / gainRampRemaining
                gainRampRemaining--
            }
            val fading = fadeRemaining > 0
            val mix = if (fading) (fadeTotal - fadeRemaining).toFloat() / fadeTotal else 1f
            val oldBass = fadeBass
            val oldTreble = fadeTreble

            for (ch in 0 until channelCount) {
                var x = input[index] / 32768f
                x *= currentGain
                var y = activeTreble.process(ch, activeBass.process(ch, x))
                if (fading && oldBass != null && oldTreble != null) {
                    val old = oldTreble.process(ch, oldBass.process(ch, x))
                    y = old + (y - old) * mix
                }
                output[index] = (y * 32768f).roundToInt().coerceIn(-32768, 32767).toShort()
                index++
            }

            if (fading) {
                fadeRemaining--
                if (fadeRemaining == 0) {
                    fadeBass = null
                    fadeTreble = null
                }
            }
        }
    }

    private fun snapTo(params: Params) {
        applied = params
        activeBass = Biquad().apply { setLowShelf(sampleRateHz, BASS_HZ, shelfBass(params)) }
        activeTreble = Biquad().apply { setHighShelf(sampleRateHz, TREBLE_HZ, shelfTreble(params)) }
        fadeBass = null
        fadeTreble = null
        fadeRemaining = 0
        targetGain = targetGainFor(params)
        currentGain = targetGain
        gainRampRemaining = 0
    }

    private fun applyChange(previous: Params, params: Params) {
        val oldBass = shelfBass(previous)
        val oldTreble = shelfTreble(previous)
        val newBass = shelfBass(params)
        val newTreble = shelfTreble(params)
        if (newBass != oldBass || newTreble != oldTreble) {
            fadeBass = activeBass
            fadeTreble = activeTreble
            fadeRemaining = rampFrames
            fadeTotal = rampFrames
            activeBass = Biquad().apply { setLowShelf(sampleRateHz, BASS_HZ, newBass) }
            activeTreble = Biquad().apply { setHighShelf(sampleRateHz, TREBLE_HZ, newTreble) }
        }

        val newTarget = targetGainFor(params)
        if (newTarget != targetGain) {
            targetGain = newTarget
            gainRampRemaining = rampFrames
        }
        applied = params
    }

    private fun shelfBass(params: Params): Float =
        if (params.eqEnabled) params.bassDb.coerceIn(-MAX_EQ_DB, MAX_EQ_DB) else 0f

    private fun shelfTreble(params: Params): Float =
        if (params.eqEnabled) params.trebleDb.coerceIn(-MAX_EQ_DB, MAX_EQ_DB) else 0f

    private fun targetGainFor(params: Params): Float {
        val normDb = if (params.normalizationEnabled) {
            EbuR128.effectiveGainDb(params.trackGainDb, params.trackPeakDb)
        } else {
            0f
        }
        val headroomDb = max(0f, max(shelfBass(params), shelfTreble(params)))
        return 10f.pow((normDb - headroomDb) / 20f)
    }

    private companion object {
        const val BASS_HZ = 105f
        const val TREBLE_HZ = 10_000f
        const val RAMP_MS = 20
        const val MAX_EQ_DB = 6f
    }
}
