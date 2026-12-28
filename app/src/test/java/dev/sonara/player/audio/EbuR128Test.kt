package dev.sonara.player.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class EbuR128Test {

    private fun tone(
        amplitude: Float,
        freqHz: Double,
        seconds: Double,
        sampleRate: Int = 48000,
        channels: Int = 2,
    ): FloatArray {
        val frames = (seconds * sampleRate).toInt()
        val out = FloatArray(frames * channels)
        for (i in 0 until frames) {
            val v = (amplitude * sin(2.0 * PI * freqHz * i / sampleRate)).toFloat()
            for (c in 0 until channels) out[i * channels + c] = v
        }
        return out
    }

    private fun feed(meter: EbuR128.Meter, samples: FloatArray, channels: Int, chunkFrames: Int = 1024) {
        val totalFrames = samples.size / channels
        var frame = 0
        while (frame < totalFrames) {
            val n = minOf(chunkFrames, totalFrames - frame)
            meter.add(samples.copyOfRange(frame * channels, (frame + n) * channels), n)
            frame += n
        }
    }

    @Test
    fun `stereo 1 kHz at peak minus 23 dBFS reads minus 23 LUFS at 48 kHz`() {
        val meter = EbuR128.Meter(48000, 2)
        feed(meter, tone(0.0708f, 1000.0, 2.0), 2)
        assertEquals(-23.0f, meter.integratedLufs()!!, 0.3f)
        assertEquals(-23.0f, meter.peakDb(), 0.05f)
    }

    @Test
    fun `stereo 1 kHz at peak minus 20 dBFS reads minus 20 LUFS at 44 point 1 kHz`() {
        val meter = EbuR128.Meter(44100, 2)
        feed(meter, tone(0.1f, 1000.0, 2.0, sampleRate = 44100), 2)
        assertEquals(-20.0f, meter.integratedLufs()!!, 0.3f)
    }

    @Test
    fun `mono 1 kHz at amplitude 0_1 reads 3 dB lower than stereo`() {
        val meter = EbuR128.Meter(48000, 1)
        feed(meter, tone(0.1f, 1000.0, 2.0, channels = 1), 1)
        assertEquals(-23.0f, meter.integratedLufs()!!, 0.3f)

        val stereo = EbuR128.Meter(48000, 2)
        feed(stereo, tone(0.1f, 1000.0, 2.0, channels = 2), 2)
        assertEquals(-20.0f, stereo.integratedLufs()!!, 0.3f)
    }

    @Test
    fun `silence and short clips return null`() {
        val silent = EbuR128.Meter(48000, 2)
        feed(silent, FloatArray(48000 * 2), 2)
        assertNull(silent.integratedLufs())

        val short = EbuR128.Meter(48000, 2)
        feed(short, tone(0.1f, 1000.0, 0.2), 2)
        assertNull(short.integratedLufs())

        val oneSecond = EbuR128.Meter(48000, 2)
        feed(oneSecond, tone(0.1f, 1000.0, 1.0), 2)
        assertNotNull(oneSecond.integratedLufs())
    }

    @Test
    fun `relative gate excludes quiet passages`() {
        val meter = EbuR128.Meter(48000, 2)
        feed(meter, tone(0.1f, 1000.0, 2.0), 2)
        feed(meter, tone(0.001f, 1000.0, 2.0), 2)
        assertEquals(-20.0f, meter.integratedLufs()!!, 0.4f)
    }

    @Test
    fun `gain policy applies target and peak ceiling`() {
        assertEquals(5.0f, EbuR128.analysisGainDb(-23f), 0.001f)
        assertEquals(5.0f, EbuR128.effectiveGainDb(5f, -6f), 0.001f)
        assertEquals(5.0f, EbuR128.effectiveGainDb(10f, -6f), 0.001f)
        assertEquals(0f, EbuR128.effectiveGainDb(8f, null), 0.001f)
        assertEquals(-4f, EbuR128.effectiveGainDb(-4f, -1f), 0.001f)
    }

    @Test
    fun `extreme gains are clamped and never non-finite`() {
        assertEquals(24f, EbuR128.effectiveGainDb(1000f, -800f), 0.001f)
        assertEquals(-60f, EbuR128.effectiveGainDb(-500f, null), 0.001f)
        assertEquals(0f, EbuR128.effectiveGainDb(Float.NaN, null), 0.001f)
        assertEquals(0f, EbuR128.effectiveGainDb(6f, Float.NaN), 0.001f)
    }
}
