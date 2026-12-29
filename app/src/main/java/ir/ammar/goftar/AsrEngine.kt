package ir.ammar.goftar

import android.content.Context
import java.io.File
import java.util.zip.GZIPInputStream

/** Shared preferences: recognition language ("fa" / "en"). */
object Prefs {
    fun lang(context: Context): String =
        context.getSharedPreferences("goftar", Context.MODE_PRIVATE)
            .getString("lang", "fa") ?: "fa"

    fun setLang(context: Context, lang: String) {
        context.getSharedPreferences("goftar", Context.MODE_PRIVATE)
            .edit().putString("lang", lang).apply()
    }
}

/**
 * Process-wide TinyASR model holder. The model (~36 MB) is extracted from
 * assets once and loaded once; only one recognition (mic / file / captions /
 * bubble) runs at a time.
 */
object AsrEngine {
    @Volatile private var models: Long = 0
    @Volatile var busy: Boolean = false
        private set

    @Synchronized
    fun acquire(): Boolean {
        if (busy) return false
        busy = true
        return true
    }

    @Synchronized
    fun release() { busy = false }

    /** Load model if needed. Call from a background thread. Throws on failure. */
    @Synchronized
    fun ensureLoaded(context: Context): Long {
        if (models != 0L) return models
        val (modelFile, vadFile) = ensureModelFiles(context)
        val handle = TinyAsr.load(modelFile.absolutePath, vadFile.absolutePath)
        if (handle == 0L) {
            throw IllegalStateException("مدل گفتار بارگذاری نشد: ${TinyAsr.lastError()}")
        }
        TinyAsr.setThreads(handle, 2)
        models = handle
        return handle
    }

    private fun ensureModelFiles(context: Context): Pair<File, File> {
        val dir = File(context.filesDir, "models").apply { mkdirs() }
        fun extract(asset: String, outName: String): File {
            val out = File(dir, outName)
            val tmp = File(dir, "$outName.tmp")
            if (out.exists() && out.length() > 1_000_000) return out
            context.assets.open(asset).use { input ->
                GZIPInputStream(input).use { gz ->
                    tmp.outputStream().use { gz.copyTo(it, 64 * 1024) }
                }
            }
            if (!tmp.renameTo(out)) {
                tmp.copyTo(out, overwrite = true)
                tmp.delete()
            }
            return out
        }
        return extract("en-fa.tzf.gz", "en-fa.tzf") to
            extract("silero_vad.onnx.gz", "silero_vad.onnx")
    }
}

/**
 * One live recognition session. Push 16 kHz mono float PCM chunks;
 * [onText] receives (committed, partial) whenever visible text changes.
 * Not thread-safe: push/finish from one thread.
 */
class LiveSession(
    context: Context,
    lang: String,
    private val onText: (committed: String, partial: String) -> Unit
) {
    private var session: Long = 0
    private val live = LiveText()

    init {
        val models = AsrEngine.ensureLoaded(context)
        session = TinyAsr.sessionNew(models, lang)
        if (session == 0L) {
            throw IllegalStateException("شروع تشخیص گفتار ناموفق بود: ${TinyAsr.lastError()}")
        }
    }

    fun push(pcm: FloatArray) {
        if (session == 0L) return
        val json = TinyAsr.sessionPush(session, pcm)
        if (live.feed(json)) onText(live.committedText(), live.partialText())
    }

    /** Flush and return the final full text. */
    fun finish(): String {
        if (session != 0L) {
            val json = TinyAsr.sessionFinish(session)
            live.feed(json)
            TinyAsr.sessionFree(session)
            session = 0
        }
        val text = live.fullText()
        onText(text, "")
        return text
    }

    fun close() {
        if (session != 0L) {
            TinyAsr.sessionFree(session)
            session = 0
        }
    }
}
