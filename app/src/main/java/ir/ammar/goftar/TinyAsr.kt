package ir.ammar.goftar

/** JNI bridge to tinyasr (Apache-2.0) — on-device speech recognition. */
object TinyAsr {
    init { System.loadLibrary("tinyasr_jni") }

    external fun lastError(): String
    external fun load(modelPath: String, vadPath: String): Long
    external fun setThreads(handle: Long, n: Int)
    external fun free(handle: Long)
    external fun fileNew(handle: Long, lang: String): Long
    external fun filePush(file: Long, pcm: FloatArray)
    external fun fileNext(file: Long): String?
    external fun fileFinish(file: Long)
    external fun fileProgress(file: Long): Float
    external fun fileFree(file: Long)
    external fun sessionNew(handle: Long, lang: String): Long
    external fun sessionPush(session: Long, pcm: FloatArray): String?
    external fun sessionFinish(session: Long): String?
    external fun sessionFree(session: Long)
}

data class Word(val text: String, val startMs: Long, val endMs: Long)

private val WORD_JSON = Regex(
    """\{"text":"((?:[^"\\]|\\.)*)","start":([0-9.]+),"end":([0-9.]+)\}"""
)

/** Parse a tinyasr_file_next JSON array of {"text","start","end"} (seconds). */
fun parseWordsJson(json: String): List<Word> =
    WORD_JSON.findAll(json).map { m ->
        Word(
            text = unescapeJson(m.groupValues[1]),
            startMs = Math.round(m.groupValues[2].toDouble() * 1000),
            endMs = Math.round(m.groupValues[3].toDouble() * 1000)
        )
    }.filter { it.text.isNotBlank() }.toList()

fun unescapeJson(s: String): String {
    if (!s.contains('\\')) return s
    val sb = StringBuilder(s.length)
    var i = 0
    while (i < s.length) {
        val c = s[i]
        if (c == '\\' && i + 1 < s.length) {
            when (val n = s[i + 1]) {
                'n' -> { sb.append('\n'); i += 2 }
                't' -> { sb.append('\t'); i += 2 }
                'r' -> { sb.append('\r'); i += 2 }
                'u' -> {
                    val hex = s.substring(i + 2, minOf(i + 6, s.length))
                    val code = hex.toIntOrNull(16)
                    if (code != null && hex.length == 4) { sb.append(code.toChar()); i += 6 }
                    else { sb.append(n); i += 2 }
                }
                else -> { sb.append(n); i += 2 }
            }
        } else {
            sb.append(c); i++
        }
    }
    return sb.toString()
}

/**
 * Live-session event accumulator.
 * tinyasr_session_push/finish return a JSON array of events:
 *  {"type":"commit","words":[{...}]}        final words, appended
 *  {"type":"replace","words":[{...}]}       replaces all committed words
 *  {"type":"partial","open":[...],"tail":[...]}  not-final words (replace previous partial)
 *  {"type":"eou",...}                        end-of-turn marker, ignored for text
 */
class LiveText {
    private val committed = mutableListOf<String>()
    private var partial: List<String> = emptyList()

    /** Feed one events JSON; returns true if visible text changed. */
    fun feed(json: String?): Boolean {
        if (json.isNullOrBlank()) return false
        var changed = false
        // Split into top-level event objects by "type" markers.
        val typeRegex = Regex(""""type"\s*:\s*"(commit|replace|partial|eou)"""")
        val matches = typeRegex.findAll(json).toList()
        for ((idx, m) in matches.withIndex()) {
            val from = m.range.first
            val to = if (idx + 1 < matches.size) matches[idx + 1].range.first else json.length
            val segment = json.substring(from, to)
            val words = parseWordsJson(segment).map { it.text }
            when (m.groupValues[1]) {
                "commit" -> if (words.isNotEmpty()) { committed.addAll(words); changed = true }
                "replace" -> { committed.clear(); committed.addAll(words); changed = true }
                "partial" -> { partial = words; changed = true }
                "eou" -> { /* marker only */ }
            }
        }
        return changed
    }

    fun committedText(): String = joinWords(committed)
    fun partialText(): String = joinWords(partial)
    fun fullText(): String = joinWords(committed + partial)
    fun isEmpty(): Boolean = committed.isEmpty() && partial.isEmpty()

    companion object {
        fun joinWords(words: List<String>): String =
            words.joinToString(" ").replace(Regex("""\s+([،؛؟.!…:])"""), "$1").trim()
    }
}
