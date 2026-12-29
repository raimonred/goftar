package ir.ammar.goftar

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Decode the audio track of a media file (audio or video) to 16 kHz mono
 * float PCM in [-1, 1], streaming chunks to [onChunk].
 * [onProgress] receives 0..1 based on the extractor position.
 * Returns total duration in ms (0 if unknown). Throws on failure.
 */
fun decodeTo16kMono(
    context: Context,
    uri: Uri,
    cancelled: () -> Boolean,
    onProgress: (Float) -> Unit,
    onChunk: (FloatArray) -> Unit
): Long {
    val extractor = MediaExtractor()
    try {
        extractor.setDataSource(context, uri, null)
        var trackIndex = -1
        var format: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val f = extractor.getTrackFormat(i)
            val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith("audio/")) {
                trackIndex = i
                format = f
                break
            }
        }
        if (trackIndex < 0 || format == null) {
            throw IllegalStateException("در این فایل صدایی پیدا نشد")
        }
        extractor.selectTrack(trackIndex)
        val mime = format.getString(MediaFormat.KEY_MIME)!!
        val durationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) {
            format.getLong(MediaFormat.KEY_DURATION)
        } else 0L

        val codec = MediaCodec.createDecoderByType(mime)
        try {
            codec.configure(format, null, null, 0)
            codec.start()

            var sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            var pcmFloat = false

            val resampler = Resampler16k(onChunk)
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var lastProgress = -1f

            while (!outputDone) {
                if (cancelled()) throw InterruptedException("cancelled")

                if (!inputDone) {
                    val inIndex = codec.dequeueInputBuffer(10_000)
                    if (inIndex >= 0) {
                        val inBuf = codec.getInputBuffer(inIndex)!!
                        val size = extractor.readSampleData(inBuf, 0)
                        if (size < 0) {
                            codec.queueInputBuffer(
                                inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM
                            )
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(
                                inIndex, 0, size, extractor.sampleTime, 0
                            )
                            if (durationUs > 0) {
                                val p = (extractor.sampleTime.toFloat() / durationUs)
                                    .coerceIn(0f, 1f)
                                if (p - lastProgress > 0.01f) {
                                    lastProgress = p
                                    onProgress(p)
                                }
                            }
                            extractor.advance()
                        }
                    }
                }

                val outIndex = codec.dequeueOutputBuffer(info, 10_000)
                when {
                    outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFormat = codec.outputFormat
                        if (outFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            sampleRate = outFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (outFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            channels = outFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        }
                        if (outFormat.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                            pcmFloat = outFormat.getInteger(MediaFormat.KEY_PCM_ENCODING) ==
                                android.media.AudioFormat.ENCODING_PCM_FLOAT
                        }
                    }
                    outIndex >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIndex)
                        if (outBuf != null && info.size > 0) {
                            outBuf.position(info.offset)
                            outBuf.limit(info.offset + info.size)
                            val mono = toMonoFloat(outBuf, channels, pcmFloat)
                            resampler.push(mono, sampleRate)
                        }
                        codec.releaseOutputBuffer(outIndex, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                            outputDone = true
                        }
                    }
                }
            }
            resampler.finish()
            onProgress(1f)
            return durationUs / 1000
        } finally {
            try { codec.stop() } catch (_: Exception) {}
            codec.release()
        }
    } finally {
        extractor.release()
    }
}

private fun toMonoFloat(buf: ByteBuffer, channels: Int, pcmFloat: Boolean): FloatArray {
    val ch = maxOf(1, channels)
    buf.order(ByteOrder.LITTLE_ENDIAN)
    return if (pcmFloat) {
        val floats = buf.asFloatBuffer()
        val frames = floats.remaining() / ch
        FloatArray(frames) { f ->
            var sum = 0f
            for (c in 0 until ch) sum += floats.get(f * ch + c)
            (sum / ch).coerceIn(-1f, 1f)
        }
    } else {
        val shorts = buf.asShortBuffer()
        val frames = shorts.remaining() / ch
        FloatArray(frames) { f ->
            var sum = 0
            for (c in 0 until ch) sum += shorts.get(f * ch + c)
            (sum.toFloat() / ch / 32768f).coerceIn(-1f, 1f)
        }
    }
}

/** Streaming linear-interpolation resampler to 16 kHz, emitting ~1s chunks. */
private class Resampler16k(private val onChunk: (FloatArray) -> Unit) {
    private var pending = FloatArray(0)
    private var phase = 0.0 // position in pending of next output sample
    private val out = ArrayList<Float>(16000)

    fun push(samples: FloatArray, sampleRate: Int) {
        if (samples.isEmpty()) return
        if (sampleRate == 16000 && pending.isEmpty()) {
            emit(samples)
            return
        }
        val merged = FloatArray(pending.size + samples.size)
        System.arraycopy(pending, 0, merged, 0, pending.size)
        System.arraycopy(samples, 0, merged, pending.size, samples.size)
        val step = sampleRate / 16000.0
        var pos = phase
        while (pos + 1 < merged.size) {
            val i = pos.toInt()
            val frac = (pos - i).toFloat()
            out.add(merged[i] * (1 - frac) + merged[i + 1] * frac)
            if (out.size >= 16000) flushOut()
            pos += step
        }
        val consumed = pos.toInt()
        pending = merged.copyOfRange(consumed, merged.size)
        phase = pos - consumed
    }

    fun finish() {
        flushOut()
        pending = FloatArray(0)
        phase = 0.0
    }

    private fun emit(samples: FloatArray) {
        var offset = 0
        while (offset < samples.size) {
            val n = minOf(16000, samples.size - offset)
            onChunk(samples.copyOfRange(offset, offset + n))
            offset += n
        }
    }

    private fun flushOut() {
        if (out.isEmpty()) return
        onChunk(FloatArray(out.size) { out[it] })
        out.clear()
    }
}
