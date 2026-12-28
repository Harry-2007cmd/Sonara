package dev.sonara.player.data.loudness

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.sonara.player.audio.EbuR128
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.inject.Inject

/** Decodes a track and measures integrated loudness (EBU R128) and sample peak. */
class LoudnessAnalyzer @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    data class Measurement(val integratedLufs: Float, val peakDb: Float)

    suspend fun analyze(documentUri: String): Measurement? = withContext(Dispatchers.Default) {
        analyzeBlocking(documentUri)
    }

    private fun analyzeBlocking(documentUri: String): Measurement? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            val pfd = context.contentResolver.openFileDescriptor(Uri.parse(documentUri), "r") ?: return null
            pfd.use { descriptor ->
                extractor.setDataSource(descriptor.fileDescriptor)
                val trackIndex = (0 until extractor.trackCount).firstOrNull { i ->
                    extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
                } ?: return null
                extractor.selectTrack(trackIndex)
                val format = extractor.getTrackFormat(trackIndex)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: return null

                codec = MediaCodec.createDecoderByType(mime)
                val decoder = codec!!
                decoder.configure(format, null, null, 0)
                decoder.start()

                val info = MediaCodec.BufferInfo()
                var inputDone = false
                var outputDone = false
                var meter: EbuR128.Meter? = null
                var pcmEncoding = AudioFormat.ENCODING_PCM_16BIT
                var decodedChannels = 1
                var fullChannels = 1
                var lastProgress = System.nanoTime()

                while (!outputDone) {
                    if (System.nanoTime() - lastProgress > MAX_STALL_NANOS) return null

                    if (!inputDone) {
                        val inIndex = decoder.dequeueInputBuffer(DEQUEUE_TIMEOUT_US)
                        if (inIndex >= 0) {
                            val inputBuffer = decoder.getInputBuffer(inIndex)
                            if (inputBuffer == null) {
                                decoder.queueInputBuffer(inIndex, 0, 0, 0, 0)
                            } else {
                                val sampleSize = try {
                                    extractor.readSampleData(inputBuffer, 0)
                                } catch (e: Exception) {
                                    // A broken file must not be measured from a partial decode.
                                    return null
                                }
                                if (sampleSize < 0) {
                                    decoder.queueInputBuffer(inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                    inputDone = true
                                } else {
                                    decoder.queueInputBuffer(inIndex, 0, sampleSize, extractor.sampleTime, 0)
                                    extractor.advance()
                                }
                            }
                            lastProgress = System.nanoTime()
                        }
                    }

                    val outIndex = decoder.dequeueOutputBuffer(info, DEQUEUE_TIMEOUT_US)
                    when {
                        outIndex >= 0 -> {
                            lastProgress = System.nanoTime()
                            if (info.size > 0 && meter != null) {
                                val outBuffer = decoder.getOutputBuffer(outIndex)
                                if (outBuffer != null) {
                                    feedOutput(
                                        meter = meter,
                                        buffer = outBuffer,
                                        info = info,
                                        pcmEncoding = pcmEncoding,
                                        fullChannels = fullChannels,
                                        decodedChannels = decodedChannels,
                                    )
                                }
                            }
                            val endOfStream = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                            decoder.releaseOutputBuffer(outIndex, false)
                            if (endOfStream) outputDone = true
                        }
                        outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            lastProgress = System.nanoTime()
                            val outFormat = decoder.outputFormat
                            val sampleRate = outFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                            val channels = outFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                            if (sampleRate <= 0 || channels <= 0) return null
                            pcmEncoding = if (outFormat.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                                outFormat.getInteger(MediaFormat.KEY_PCM_ENCODING)
                            } else {
                                AudioFormat.ENCODING_PCM_16BIT
                            }
                            if (pcmEncoding != AudioFormat.ENCODING_PCM_16BIT &&
                                pcmEncoding != AudioFormat.ENCODING_PCM_FLOAT
                            ) {
                                return null
                            }
                            fullChannels = channels
                            decodedChannels = minOf(channels, 2)
                            meter = EbuR128.Meter(sampleRate, decodedChannels)
                        }
                        outIndex == MediaCodec.INFO_OUTPUT_BUFFERS_CHANGED -> {
                            lastProgress = System.nanoTime()
                        }
                    }
                }

                val activeMeter = meter ?: return null
                val lufs = activeMeter.integratedLufs() ?: return null
                if (!lufs.isFinite()) return null
                return Measurement(lufs, activeMeter.peakDb())
            }
        } catch (e: Exception) {
            return null
        } finally {
            try {
                codec?.stop()
            } catch (_: Exception) {
            }
            try {
                codec?.release()
            } catch (_: Exception) {
            }
            try {
                extractor.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun feedOutput(
        meter: EbuR128.Meter,
        buffer: ByteBuffer,
        info: MediaCodec.BufferInfo,
        pcmEncoding: Int,
        fullChannels: Int,
        decodedChannels: Int,
    ) {
        buffer.order(ByteOrder.LITTLE_ENDIAN)
        buffer.position(info.offset)
        buffer.limit(info.offset + info.size)

        if (pcmEncoding == AudioFormat.ENCODING_PCM_FLOAT) {
            val floats = buffer.asFloatBuffer()
            val available = floats.remaining()
            if (available <= 0) return
            val frames = available / fullChannels
            if (frames <= 0) return
            val out = FloatArray(frames * decodedChannels)
            for (frame in 0 until frames) {
                val srcBase = frame * fullChannels
                val dstBase = frame * decodedChannels
                for (ch in 0 until decodedChannels) out[dstBase + ch] = floats.get(srcBase + ch)
            }
            meter.add(out, frames)
        } else {
            val shorts = buffer.asShortBuffer()
            val available = shorts.remaining()
            if (available <= 0) return
            val frames = available / fullChannels
            if (frames <= 0) return
            val out = FloatArray(frames * decodedChannels)
            for (frame in 0 until frames) {
                val srcBase = frame * fullChannels
                val dstBase = frame * decodedChannels
                for (ch in 0 until decodedChannels) out[dstBase + ch] = shorts.get(srcBase + ch) / 32768f
            }
            meter.add(out, frames)
        }
    }

    private companion object {
        const val DEQUEUE_TIMEOUT_US = 10_000L
        const val MAX_STALL_NANOS = 5_000_000_000L
    }
}
