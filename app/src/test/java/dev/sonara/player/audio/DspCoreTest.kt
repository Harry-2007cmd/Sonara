package dev.sonara.player.audio

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

class DspCoreTest {

    @Test
    fun `unity settings pass 16-bit samples through unchanged`() {
        val core = DspCore()
        core.configure(48000, 2)
        core.setParams(DspCore.Params(eqEnabled = false, normalizationEnabled = false))
        val input = shortArrayOf(1000, -1000, 20000, -20000, 32767, -32768)
        val output = ShortArray(input.size)

        core.process(input, output, 3)

        assertArrayEquals(input, output)
    }

    @Test
    fun `normalization applies capped gain after ramp`() {
        val core = DspCore()
        core.configure(48000, 1)
        // 10 dB requested, peak -6 dBFS -> capped at 5 dB (1.7783x).
        core.setParams(
            DspCore.Params(eqEnabled = false, normalizationEnabled = true, trackGainDb = 10f, trackPeakDb = -6f),
        )
        val input = ShortArray(960) { 4096 }
        val output = ShortArray(960)
        core.process(input, output, 960)
        val second = ShortArray(960)
        core.process(input, second, 960)

        val average = second.takeLast(480).sumOf { it.toInt() }.toDouble() / 480.0
        assertEquals(4096.0 * 1.7783, average, 40.0)
    }

    @Test
    fun `bass boost with headroom stays inside full scale`() {
        val core = DspCore()
        core.configure(48000, 1)
        core.setParams(
            DspCore.Params(eqEnabled = true, bassDb = 6f, trebleDb = 0f, normalizationEnabled = false),
        )
        val chunk = 1024
        val totalFrames = 48000 * 2
        var maxAbs = 0
        var frame = 0
        val input = ShortArray(chunk)
        val output = ShortArray(chunk)
        while (frame < totalFrames) {
            val n = minOf(chunk, totalFrames - frame)
            for (k in 0 until n) {
                val t = frame + k
                val value = 0.9 * sin(2.0 * PI * 50.0 * t / 48000.0)
                input[k] = (value * 32768.0).roundToInt().toShort()
            }
            core.process(input, output, n)
            for (k in 0 until n) maxAbs = maxOf(maxAbs, abs(output[k].toInt()))
            frame += n
        }

        assertTrue("peak was $maxAbs", maxAbs in 26000..31130)
    }

    @Test
    fun `gain change ramps smoothly`() {
        val core = DspCore()
        core.configure(48000, 1)
        core.setParams(DspCore.Params(eqEnabled = false, normalizationEnabled = false))
        val warmInput = ShortArray(480) { 8192 }
        val warmOutput = ShortArray(480)
        core.process(warmInput, warmOutput, 480)
        assertEquals(8192, warmOutput.last().toInt())

        core.setParams(DspCore.Params(eqEnabled = false, normalizationEnabled = true, trackGainDb = -6f))
        val input = ShortArray(960) { 8192 }
        val output = ShortArray(960)
        core.process(input, output, 960)

        assertTrue("first sample jumped to ${output[0]}", abs(output[0].toInt() - 8192) < 20)
        val expected = 8192.0 * 10.0.pow(-6.0 / 20.0)
        assertTrue("last sample was ${output.last()}, expected ~$expected", abs(output.last() - expected) < 30.0)
    }

    @Test
    fun `reset snaps gain without ramp`() {
        val core = DspCore()
        core.configure(48000, 1)
        core.setParams(DspCore.Params(eqEnabled = false, normalizationEnabled = false))
        val warmInput = ShortArray(480) { 8192 }
        val warmOutput = ShortArray(480)
        core.process(warmInput, warmOutput, 480)

        core.setParams(DspCore.Params(eqEnabled = false, normalizationEnabled = true, trackGainDb = -6f))
        core.reset()
        val input = ShortArray(16) { 8192 }
        val output = ShortArray(16)
        core.process(input, output, 16)

        val expected = 8192.0 * 10.0.pow(-6.0 / 20.0)
        assertTrue("first sample was ${output[0]}, expected ~$expected", abs(output[0] - expected) < 30.0)
    }

    @Test
    fun `extreme normalized gain still processes zero samples without crashing`() {
        val core = DspCore()
        core.configure(48000, 1)
        core.setParams(
            DspCore.Params(
                eqEnabled = true,
                bassDb = 6f,
                trebleDb = 6f,
                normalizationEnabled = true,
                trackGainDb = 1000f,
                trackPeakDb = -800f,
            ),
        )
        val input = ShortArray(64) { if (it % 2 == 0) 0 else 1000 }
        val output = ShortArray(64)

        core.process(input, output, 64)

        assertEquals(0, output[0].toInt())
        assertEquals(64, output.size)
    }
}
