package dev.sonara.player.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sin

class BiquadTest {

    private fun gainDbAt(filter: Biquad, freqHz: Double, sampleRate: Int = 48000): Double {
        val w = 2.0 * PI * freqHz / sampleRate
        val settle = sampleRate / 2
        val measure = sampleRate / 4
        var outPower = 0.0
        var inPower = 0.0
        for (i in 0 until settle + measure) {
            val x = (0.25 * sin(w * i)).toFloat()
            val y = filter.process(0, x)
            if (i >= settle) {
                outPower += y.toDouble() * y
                inPower += x.toDouble() * x
            }
        }
        return 10.0 * log10(outPower / inPower)
    }

    @Test
    fun `low shelf boosts lows and leaves highs alone`() {
        val low = Biquad().apply { setLowShelf(48000, 105f, 6f) }
        assertTrue(abs(gainDbAt(low, 30.0) - 6.0) < 0.5)

        val highCheck = Biquad().apply { setLowShelf(48000, 105f, 6f) }
        assertTrue(abs(gainDbAt(highCheck, 5000.0)) < 0.2)
    }

    @Test
    fun `high shelf boosts highs and leaves lows alone`() {
        val lowCheck = Biquad().apply { setHighShelf(48000, 10000f, 6f) }
        assertTrue(abs(gainDbAt(lowCheck, 200.0)) < 0.2)

        val high = Biquad().apply { setHighShelf(48000, 10000f, 6f) }
        assertTrue(abs(gainDbAt(high, 18000.0) - 6.0) < 1.0)
    }

    @Test
    fun `identity passes every sample unchanged`() {
        val filter = Biquad().apply { setIdentity() }
        for (x in floatArrayOf(-1f, -0.5f, 0f, 0.25f, 1f)) {
            assertEquals(x, filter.process(0, x), 0f)
            assertEquals(x, filter.process(1, x), 0f)
        }
    }

    @Test
    fun `zero gain shelf is unity`() {
        val low = Biquad().apply { setLowShelf(48000, 105f, 0f) }
        assertTrue(abs(gainDbAt(low, 30.0)) < 0.01)

        val high = Biquad().apply { setHighShelf(48000, 10000f, 0f) }
        assertTrue(abs(gainDbAt(high, 5000.0)) < 0.01)

        val direct = Biquad().apply { setLowShelf(48000, 105f, 0f) }
        val samples = floatArrayOf(-0.75f, 0.1f, 0.33f, -0.9f, 0.5f)
        for (x in samples) assertEquals(x, direct.process(0, x), 1e-5f)
    }
}
