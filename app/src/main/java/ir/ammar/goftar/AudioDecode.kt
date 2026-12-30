package ir.ammar.goftar

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaCodecList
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
/**
 * The chosen decoder stalled (watchdog) or produced nothing but frame
 * errors. The caller should retry the whole file from the start with
 * the other decoder (default/hardware vs Android software); switching
 * decoder mid-stream stalls some codecs, so it is never done here.
 */
class DecoderStalledException(message: String, cause: Throwable? = null) :
    IllegalStateException(message, cause)

fun decodeTo16kMono(
    context: Context,
    uri: Uri,
    cancelled: () -> Boolean,
    onProgress: (Float) -> Unit,
    onChunk: (FloatArray) -> Unit,
    preferSoftwareDecoder: Boolean = false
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

        // AAC files are decoded with the bundled pure-Java JAAD decoder
        // (public domain, see NOTICE) instead of the phone's MediaCodec:
        // on the user's Redmi Note 14 / HyperOS the system AAC decoder
        // (c2.android.aac.decoder, both default and software) stalls
        // after ~20 samples on a plain AAC-LC file. JAAD was verified on
        // the host against that exact file: all 7752 frames decoded,
        // 180.00 s of PCM matching ffmpeg's peak/RMS. The retry attempt
        // (preferSoftwareDecoder) still uses MediaCodec as a fallback,
        // and non-AAC codecs always use the MediaCodec path below.
        if (mime == MediaFormat.MIMETYPE_AUDIO_AAC && !preferSoftwareDecoder) {
            try {
                return decodeAacWithJaad(
                    extractor, format, durationUs, cancelled, onProgress, onChunk
                )
            } catch (e: DecoderStalledException) {
                throw e
            } catch (e: InterruptedException) {
                throw e
            } catch (e: net.sourceforge.jaad.aac.AACException) {
                // JAAD could not even start (unsupported profile etc.):
                // fall through to the MediaCodec path. The extractor is
                // rewound first because JAAD may have consumed samples.
                // Any other exception (e.g. from the resampler or the
                // chunk consumer) must NOT be masked here: the old
                // catch-all silently fell through to MediaCodec, which
                // hit the same resampler bug, so both attempts showed
                // c2.android.aac in the error and JAAD looked unused.
                extractor.seekTo(0, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            }
        }

        // Root cause of the old "1024 < 1025" / "2048 < 2049" errors:
        // that message is MediaExtractor.readSampleData complaining that
        // buffer.remaining() < sampleSize. The user's MP4 audio frames
        // are at most 562 bytes, so an audio frame alone could never
        // overflow a 1024-byte buffer — the old code read straight into
        // the codec input buffer, whose remaining() can be far smaller
        // than its capacity (position/limit left over from a previous
        // frame, tiny hardware-decoder buffers that ignore
        // KEY_MAX_INPUT_SIZE), and any sample bigger than that remaining
        // space threw. Fixes, all kept: (1) read into our own large
        // growable scratch buffer, never the codec buffer; (2) clear()
        // the codec buffer and compare size against remaining() before
        // copying/queueing, so queueInputBuffer never sees size >
        // remaining; (3) a frame that still does not fit is skipped,
        // not fatal. Decoder choice: the default (usually hardware)
        // decoder goes first — on the user's Redmi Note 14 the Android
        // software AAC decoder (c2.android.aac.decoder) stalled after
        // ~20 samples with 9 frame errors on a plain AAC-LC file. If
        // the watchdog sees a stall, DecoderStalledException tells the
        // caller to retry the whole file with the other decoder.
        // A huge KEY_MAX_INPUT_SIZE (1 MB) made c2.android.aac hand out
        // 1024-byte input buffers and reject frames with
        // "1025 > 1024"; ask for a sane size instead.
        var wantedMaxInput = maxOf(
            if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE))
                format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE) else 0,
            8192
        )
        // The Android software decoder for the same mime
        // (c2.android.*.decoder / OMX.google.*) is the retry option when
        // the default decoder stalls, and vice versa.
        fun softwareDecoderName(): String? {
            val infos = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
            val candidates = infos.filter { info ->
                !info.isEncoder && info.supportedTypes.any { it.equals(mime, true) }
            }
            return (candidates.firstOrNull {
                it.name.startsWith("c2.android.") && it.name.contains("decoder")
            } ?: candidates.firstOrNull {
                it.name.startsWith("OMX.google.")
            } ?: candidates.firstOrNull {
                it.name.startsWith("c2.android.")
            })?.name
        }
        var usingSoftwareDecoder = false
        var codecName = ""
        // Build a complete decoder format from the extractor track:
        // mime, exact sample rate / channel count, codec-specific data
        // (csd-0/1/2 — for AAC this is the AudioSpecificConfig the
        // software decoder needs), AAC profile and bitrate when the
        // extractor reports them. An incomplete format makes some
        // decoders reject frames (the 9 frame errors in 20 samples).
        fun decoderFormat(): MediaFormat {
            val sampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE))
                format.getInteger(MediaFormat.KEY_SAMPLE_RATE) else 44100
            val channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT))
                format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else 2
            val f = MediaFormat.createAudioFormat(mime, sampleRate, channels)
            for (key in listOf("csd-0", "csd-1", "csd-2")) {
                if (format.containsKey(key)) {
                    format.getByteBuffer(key)?.let {
                        val dup = it.duplicate()
                        dup.rewind()
                        f.setByteBuffer(key, dup)
                    }
                }
            }
            if (format.containsKey(MediaFormat.KEY_AAC_PROFILE)) {
                f.setInteger(
                    MediaFormat.KEY_AAC_PROFILE,
                    format.getInteger(MediaFormat.KEY_AAC_PROFILE)
                )
            }
            if (format.containsKey(MediaFormat.KEY_BIT_RATE)) {
                f.setInteger(MediaFormat.KEY_BIT_RATE, format.getInteger(MediaFormat.KEY_BIT_RATE))
            }
            f.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, wantedMaxInput)
            return f
        }
        fun newCodec(): MediaCodec {
            val swName = if (preferSoftwareDecoder) softwareDecoderName() else null
            val c = if (swName != null) {
                usingSoftwareDecoder = true
                MediaCodec.createByCodecName(swName)
            } else {
                usingSoftwareDecoder = false
                MediaCodec.createDecoderByType(mime)
            }
            codecName = c.name
            c.configure(decoderFormat(), null, null, 0)
            c.start()
            return c
        }
        // One decoder for the whole attempt; never switch mid-stream
        // (some codecs then never return input buffers and progress
        // sticks). A stall retries the file with the other decoder.
        var codec = newCodec()
        var codecRecreations = 0
        var frameErrors = 0
        var lastFrameError = ""
        try {
            var sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            var pcmFloat = false

            val resampler = Resampler16k(onChunk)
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var lastProgress = -1f
            fun reportProgress() {
                if (durationUs > 0) {
                    val t = extractor.sampleTime
                    if (t >= 0) {
                        val pr = (t.toFloat() / durationUs).coerceIn(0f, 1f)
                        if (pr - lastProgress > 0.005f) {
                            lastProgress = pr
                            onProgress(pr)
                        }
                    }
                }
            }
            var lastAdvanceMs = System.currentTimeMillis()
            var samplesAdvanced = 0L
            fun advanceSample() {
                reportProgress()
                extractor.advance()
                samplesAdvanced++
                lastAdvanceMs = System.currentTimeMillis()
            }
            var scratch = ByteBuffer.allocateDirect(256 * 1024)

            // Read the current sample into scratch (growing as needed).
            // Returns bytes read, or -1 at end of stream.
            fun readSample(): Int {
                while (true) {
                    val declared = extractor.sampleSize
                    if (declared < 0) return -1
                    if (declared > 16 * 1024 * 1024) {
                        throw IllegalStateException(
                            "نمونه صوتی غیرعادی بزرگ است: $declared بایت"
                        )
                    }
                    if (declared + 4096 > scratch.capacity()) {
                        scratch = ByteBuffer.allocateDirect(
                            maxOf(declared.toInt() + 4096, scratch.capacity() * 2)
                        )
                    }
                    scratch.clear()
                    try {
                        val n = extractor.readSampleData(scratch, 0)
                        // Never hand a bogus size to the codec queue:
                        // clamp to the declared sample size and to the
                        // scratch capacity, whichever is smaller.
                        if (n < 0) return n
                        var size = n
                        if (declared in 1..Int.MAX_VALUE && size > declared) {
                            size = declared.toInt()
                        }
                        if (size > scratch.capacity()) size = scratch.capacity()
                        return size
                    } catch (e: IllegalArgumentException) {
                        // sampleSize under-reported the real sample; grow
                        // and retry the same sample (not yet consumed).
                        if (scratch.capacity() >= 16 * 1024 * 1024)
                            throw IllegalStateException("خطا در خواندن نمونه: ${e.javaClass.simpleName}: ${e.message}", e)
                        scratch = ByteBuffer.allocateDirect(scratch.capacity() * 2)
                    }
                }
            }

            var consecutiveErrors = 0
            while (!outputDone) {
                if (cancelled()) throw InterruptedException("cancelled")
                if (System.currentTimeMillis() - lastAdvanceMs > 15_000) {
                    // Not a final error: the caller retries the whole
                    // file from the start with the other decoder.
                    throw DecoderStalledException(
                        "دیکد فایل متوقف شد: ۱۵ ثانیه هیچ نمونه‌ای جلو نرفت " +
                            "(نمونه‌های پردازش‌شده: $samplesAdvanced، " +
                            "دیکدر: $codecName، نرم‌افزاری: $usingSoftwareDecoder، " +
                            "خطای فریم: $frameErrors" +
                            (if (lastFrameError.isEmpty()) "" else "، آخرین خطا: $lastFrameError") +
                            ")"
                    )
                }
              try {

                if (!inputDone) {
                    val inIndex = codec.dequeueInputBuffer(10_000)
                    if (inIndex >= 0) {
                        val inBuf = codec.getInputBuffer(inIndex)!!
                        inBuf.clear()
                        val size = readSample()
                        when {
                            size < 0 -> {
                                codec.queueInputBuffer(
                                    inIndex, 0, 0, 0,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputDone = true
                                lastAdvanceMs = System.currentTimeMillis()
                            }
                            size > inBuf.remaining() && codecRecreations < 3 -> {
                                // Frame does not fit this decoder's buffer:
                                // recreate the SAME decoder asking for a
                                // larger buffer (never switch decoder type
                                // mid-stream). Retry the same sample
                                // (do not advance the extractor).
                                codecRecreations++
                                wantedMaxInput = maxOf(wantedMaxInput * 2, size * 2)
                                try {
                                    codec.queueInputBuffer(inIndex, 0, 0, 0, 0)
                                } catch (_: Exception) {}
                                try { codec.stop() } catch (_: Exception) {}
                                codec.release()
                                codec = newCodec()
                            }
                            size > inBuf.remaining() -> {
                                // Still too big: skip this frame only.
                                codec.queueInputBuffer(inIndex, 0, 0, 0, 0)
                                advanceSample()
                            }
                            else -> {
                                try {
                                    val safeSize = minOf(
                                        size, scratch.capacity(), inBuf.remaining()
                                    ).coerceAtLeast(0)
                                    scratch.position(0)
                                    scratch.limit(safeSize)
                                    inBuf.put(scratch)
                                    codec.queueInputBuffer(
                                        inIndex, 0, safeSize, extractor.sampleTime, 0
                                    )
                                } catch (e: IllegalArgumentException) {
                                    // Return the input buffer so the codec
                                    // does not stall, then let the loop
                                    // handler skip this frame / switch
                                    // decoder instead of failing the file.
                                    try {
                                        codec.queueInputBuffer(inIndex, 0, 0, 0, 0)
                                    } catch (_: Exception) {}
                                    throw e
                                } catch (e: Exception) {
                                    throw IllegalStateException(
                                        "خطا در تحویل به دیکدر: ${e.javaClass.simpleName}: ${e.message}", e
                                    )
                                }
                                advanceSample()
                            }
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
                            val safeOffset = info.offset.coerceIn(0, outBuf.capacity())
                            val safeEnd = minOf(
                                safeOffset + info.size, outBuf.capacity()
                            ).coerceAtLeast(safeOffset)
                            outBuf.clear()
                            outBuf.position(safeOffset)
                            outBuf.limit(safeEnd)
                            val mono = toMonoFloat(outBuf, channels, pcmFloat)
                            // onChunk may block while the model catches
                            // up; that is not a decoder stall, so the
                            // watchdog clock restarts after it returns.
                            resampler.push(mono, sampleRate)
                        }
                        lastAdvanceMs = System.currentTimeMillis()
                        codec.releaseOutputBuffer(outIndex, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                            outputDone = true
                        }
                    }
                }
                consecutiveErrors = 0
              } catch (e: IllegalArgumentException) {
                // A single bad frame / tiny decoder buffer must not kill
                // the whole file: count it, skip the current sample
                // (advance the extractor) and keep going with the same
                // decoder — never switch decoder type mid-stream. Only
                // after many errors in a row is this decoder declared
                // stalled, so the caller retries with the other one.
                frameErrors++
                consecutiveErrors++
                val frame = e.stackTrace.firstOrNull()
                lastFrameError = "${e.javaClass.simpleName}: ${e.message}" +
                    if (frame != null) {
                        " @ ${frame.className.substringAfterLast('.')}." +
                            "${frame.methodName}:${frame.lineNumber}"
                    } else ""
                if (consecutiveErrors > 50) {
                    throw DecoderStalledException(
                        "خطاهای پیاپی دیکد ($frameErrors فریم رد شد، " +
                            "دیکدر: $codecName، نرم‌افزاری: $usingSoftwareDecoder): " +
                            lastFrameError, e
                    )
                }
                try { advanceSample() } catch (_: Exception) {}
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

/**
 * Decode an AAC track with the bundled JAAD pure-Java decoder: frames
 * come from [extractor] (already positioned on the audio track), PCM is
 * downmixed to mono and resampled to 16 kHz for [onChunk]. Throws
 * [DecoderStalledException] if frames keep failing, so the caller can
 * retry the whole file through MediaCodec.
 */
private fun decodeAacWithJaad(
    extractor: MediaExtractor,
    format: MediaFormat,
    durationUs: Long,
    cancelled: () -> Boolean,
    onProgress: (Float) -> Unit,
    onChunk: (FloatArray) -> Unit
): Long {
    // DecoderSpecificInfo: the csd-0 AudioSpecificConfig from the
    // container, or one built from profile / sample rate / channels.
    val dsi: ByteArray = if (format.containsKey("csd-0")) {
        val csd = format.getByteBuffer("csd-0")!!.duplicate()
        csd.rewind()
        ByteArray(csd.remaining()).also { csd.get(it) }
    } else {
        val profile = if (format.containsKey(MediaFormat.KEY_AAC_PROFILE))
            format.getInteger(MediaFormat.KEY_AAC_PROFILE) else 2
        val sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        val channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
        val rates = intArrayOf(
            96000, 88200, 64000, 48000, 44100, 32000,
            24000, 22050, 16000, 12000, 11025, 8000, 7350
        )
        val sfIndex = rates.indexOf(sampleRate).coerceAtLeast(0)
        val bits = (profile shl 11) or (sfIndex shl 7) or (channels shl 3)
        byteArrayOf((bits shr 8).toByte(), bits.toByte())
    }
    val decoder = net.sourceforge.jaad.aac.Decoder(dsi)
    val buffer = net.sourceforge.jaad.aac.SampleBuffer()
    buffer.setBigEndian(false) // little-endian PCM16, read below
    val resampler = Resampler16k(onChunk)
    var scratch = ByteBuffer.allocate(64 * 1024)
    var framesDecoded = 0L
    var frameErrors = 0
    var lastError = ""
    var lastProgress = -1f
    while (true) {
        if (cancelled()) throw InterruptedException("cancelled")
        val declared = extractor.sampleSize
        if (declared < 0) break
        if (declared > scratch.capacity()) {
            scratch = ByteBuffer.allocate(
                maxOf(declared.toInt(), scratch.capacity() * 2)
            )
        }
        scratch.clear()
        val n = try {
            extractor.readSampleData(scratch, 0)
        } catch (e: IllegalArgumentException) {
            -1
        }
        val sampleTime = extractor.sampleTime
        extractor.advance()
        if (durationUs > 0 && sampleTime >= 0) {
            val p = (sampleTime.toFloat() / durationUs).coerceIn(0f, 1f)
            if (p - lastProgress > 0.005f) {
                lastProgress = p
                onProgress(p)
            }
        }
        if (n <= 0) continue
        val frame = ByteArray(minOf(n, declared.toInt().coerceAtLeast(0)))
        scratch.position(0)
        scratch.get(frame)
        try {
            decoder.decodeFrame(frame, buffer)
        } catch (e: Exception) {
            frameErrors++
            lastError = "${e.javaClass.simpleName}: ${e.message}"
            if (framesDecoded == 0L && frameErrors > 50) {
                throw DecoderStalledException(
                    "دیکدر داخلی AAC این فایل را نتوانست بخواند " +
                        "($frameErrors فریم خطا، آخرین خطا: $lastError)"
                )
            }
            continue
        }
        val pcm = buffer.data
        val channels = maxOf(1, buffer.channels)
        val sampleRate = if (buffer.sampleRate > 0) buffer.sampleRate
            else format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        val frames = pcm.size / 2 / channels
        if (frames <= 0) continue
        val mono = FloatArray(frames) { f ->
            var sum = 0
            for (c in 0 until channels) {
                val i = (f * channels + c) * 2
                var s = (pcm[i].toInt() and 0xFF) or (pcm[i + 1].toInt() shl 8)
                if (s >= 32768) s -= 65536
                sum += s
            }
            (sum.toFloat() / channels / 32768f).coerceIn(-1f, 1f)
        }
        framesDecoded++
        resampler.push(mono, sampleRate)
    }
    if (framesDecoded == 0L) {
        throw DecoderStalledException(
            "دیکدر داخلی AAC هیچ فریمی را نخواند (خطای فریم: $frameErrors" +
                (if (lastError.isEmpty()) "" else "، آخرین خطا: $lastError") + ")"
        )
    }
    resampler.finish()
    onProgress(1f)
    return durationUs / 1000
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
