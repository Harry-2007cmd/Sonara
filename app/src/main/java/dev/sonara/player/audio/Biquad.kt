package dev.sonara.player.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * One second-order section (transposed Direct Form II) with a separate state per channel.
 * Shelf coefficients follow the RBJ audio EQ cookbook with shelf slope S = 1.
 */
class Biquad {
    private var b0 = 1f
    private var b1 = 0f
    private var b2 = 0f
    private var a1 = 0f
    private var a2 = 0f

    private val z1 = FloatArray(2)
    private val z2 = FloatArray(2)

    fun setLowShelf(sampleRateHz: Int, freqHz: Float, gainDb: Float) {
        val w0 = 2.0 * PI * freqHz / sampleRateHz
        val cosW0 = cos(w0)
        val alpha = sin(w0) / 2.0 * sqrt(2.0)
        val a = 10.0.pow(gainDb / 40.0)
        val sqrtA = sqrt(a)

        val b0 = a * ((a + 1) - (a - 1) * cosW0 + 2 * sqrtA * alpha)
        val b1 = 2 * a * ((a - 1) - (a + 1) * cosW0)
        val b2 = a * ((a + 1) - (a - 1) * cosW0 - 2 * sqrtA * alpha)
        val a0 = (a + 1) + (a - 1) * cosW0 + 2 * sqrtA * alpha
        val a1 = -2 * ((a - 1) + (a + 1) * cosW0)
        val a2 = (a + 1) + (a - 1) * cosW0 - 2 * sqrtA * alpha

        setCoefficients(
            (b0 / a0).toFloat(), (b1 / a0).toFloat(), (b2 / a0).toFloat(),
            (a1 / a0).toFloat(), (a2 / a0).toFloat(),
        )
    }

    fun setHighShelf(sampleRateHz: Int, freqHz: Float, gainDb: Float) {
        val w0 = 2.0 * PI * freqHz / sampleRateHz
        val cosW0 = cos(w0)
        val alpha = sin(w0) / 2.0 * sqrt(2.0)
        val a = 10.0.pow(gainDb / 40.0)
        val sqrtA = sqrt(a)

        val b0 = a * ((a + 1) + (a - 1) * cosW0 + 2 * sqrtA * alpha)
        val b1 = -2 * a * ((a - 1) + (a + 1) * cosW0)
        val b2 = a * ((a + 1) + (a - 1) * cosW0 - 2 * sqrtA * alpha)
        val a0 = (a + 1) - (a - 1) * cosW0 + 2 * sqrtA * alpha
        val a1 = 2 * ((a - 1) - (a + 1) * cosW0)
        val a2 = (a + 1) - (a - 1) * cosW0 - 2 * sqrtA * alpha

        setCoefficients(
            (b0 / a0).toFloat(), (b1 / a0).toFloat(), (b2 / a0).toFloat(),
            (a1 / a0).toFloat(), (a2 / a0).toFloat(),
        )
    }

    fun setIdentity() = setCoefficients(1f, 0f, 0f, 0f, 0f)

    /** Coefficients are normalized so a0 == 1: (b0 + b1 z^-1 + b2 z^-2) / (1 + a1 z^-1 + a2 z^-2). */
    fun setCoefficients(b0: Float, b1: Float, b2: Float, a1: Float, a2: Float) {
        this.b0 = b0
        this.b1 = b1
        this.b2 = b2
        this.a1 = a1
        this.a2 = a2
    }

    fun reset() {
        z1.fill(0f)
        z2.fill(0f)
    }

    fun process(channel: Int, input: Float): Float {
        val y = b0 * input + z1[channel]
        z1[channel] = b1 * input - a1 * y + z2[channel]
        z2[channel] = b2 * input - a2 * y
        return y
    }
}
