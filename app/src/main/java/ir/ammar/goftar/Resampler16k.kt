package ir.ammar.goftar

/**
 * Streaming linear-interpolation resampler to 16 kHz, emitting ~1 s chunks.
 * Pure Kotlin (no Android types) so it can be unit-tested on the host JVM
 * with the exact chunk sizes real decoders produce.
 */
internal class Resampler16k(private val onChunk: (FloatArray) -> Unit) {
    private var pending = FloatArray(0)
    // Position, in samples from the start of [pending] (or of the next
    // chunk when pending is empty), of the next output sample.
    private var phase = 0.0
    // Primitive buffer (no Float boxing): resampling a long file through
    // ArrayList<Float> was needlessly slow on the decode thread.
    private val out = FloatArray(16000)
    private var outCount = 0

    fun push(samples: FloatArray, sampleRate: Int) {
        if (samples.isEmpty() || sampleRate <= 0) return
        if (sampleRate == 16000 && pending.isEmpty() && phase == 0.0) {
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
            out[outCount++] = merged[i] * (1 - frac) + merged[i + 1] * frac
            if (outCount >= out.size) flushOut()
            pos += step
        }
        // pos is the next output position; the last step can carry it
        // past the end of merged (e.g. merged.size = 2049, step = 2.75625
        // at 44.1 kHz: pos jumps from ~2047.5 to ~2050.3). Clamp the
        // consumed count to the buffer size and keep the overshoot in
        // phase, so the next chunk resumes at the correct sample offset.
        // The old code did copyOfRange(2050, 2049) here and threw
        // IllegalArgumentException "2050 > 2049" (likewise "1025 > 1024"
        // etc.) on both the JAAD and MediaCodec paths.
        val consumed = pos.toInt().coerceIn(0, merged.size)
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
            val end = minOf(samples.size, offset + 16000).coerceAtLeast(offset)
            onChunk(samples.copyOfRange(offset, end))
            offset = end
        }
    }

    private fun flushOut() {
        if (outCount == 0) return
        onChunk(out.copyOf(outCount.coerceIn(0, out.size)))
        outCount = 0
    }
}
