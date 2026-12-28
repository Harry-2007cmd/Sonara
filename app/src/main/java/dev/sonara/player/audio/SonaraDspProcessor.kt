package dev.sonara.player.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Thin Media3 wrapper around [DspCore]. Sits in the default audio sink chain, so Media3 hands it
 * 16-bit PCM on the playback thread and it only needs to move samples through the core.
 */
@UnstableApi
class SonaraDspProcessor : BaseAudioProcessor() {
    private val core = DspCore()

    @Volatile
    private var requested = DspCore.Params()

    fun setParams(params: DspCore.Params) {
        requested = params
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) return AudioProcessor.AudioFormat.NOT_SET
        if (inputAudioFormat.channelCount !in 1..2) return AudioProcessor.AudioFormat.NOT_SET
        if (inputAudioFormat.sampleRate <= 0) return AudioProcessor.AudioFormat.NOT_SET
        core.configure(inputAudioFormat.sampleRate, inputAudioFormat.channelCount)
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val channels = inputAudioFormat.channelCount
        val bytesPerFrame = 2 * channels
        val frameCount = inputBuffer.remaining() / bytesPerFrame
        if (frameCount <= 0) return

        val sampleCount = frameCount * channels
        val input = ShortArray(sampleCount)
        inputBuffer.duplicate().order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(input)
        inputBuffer.position(inputBuffer.position() + sampleCount * 2)
        val output = ShortArray(sampleCount)

        core.setParams(requested)
        core.process(input, output, frameCount)

        val byteCount = sampleCount * 2
        val out = replaceOutputBuffer(byteCount)
        out.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(output)
        out.position(byteCount)
        out.flip()
    }

    override fun onFlush() {
        core.reset()
    }

    override fun onReset() {
        core.reset()
    }
}
