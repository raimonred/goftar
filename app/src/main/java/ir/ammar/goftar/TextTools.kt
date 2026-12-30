package ir.ammar.goftar

import android.content.Context
import java.io.File

/** Persian number words -> digits, light punctuation. Conservative by design. */
object FaText {
    private val units = mapOf(
        "صفر" to 0L, "یک" to 1L, "دو" to 2L, "سه" to 3L, "چهار" to 4L, "پنج" to 5L,
        "شش" to 6L, "هفت" to 7L, "هشت" to 8L, "نه" to 9L, "ده" to 10L,
        "یازده" to 11L, "دوازده" to 12L, "سیزده" to 13L, "چهارده" to 14L,
        "پانزده" to 15L, "شانزده" to 16L, "هفده" to 17L, "هجده" to 18L, "نوزده" to 19L,
        "بیست" to 20L, "سی" to 30L, "چهل" to 40L, "پنجاه" to 50L, "شصت" to 60L,
        "هفتاد" to 70L, "هشتاد" to 80L, "نود" to 90L,
        "یکصد" to 100L, "دویست" to 200L, "سیصد" to 300L, "چهارصد" to 400L,
        "پانصد" to 500L, "ششصد" to 600L, "هفتصد" to 700L, "هشتصد" to 800L, "نهصد" to 900L
    )
    private val scales = mapOf("هزار" to 1_000L, "میلیون" to 1_000_000L, "میلیارد" to 1_000_000_000L)
    private val questionWords = setOf("آیا", "چرا", "چطور", "چگونه", "کجا", "چقدر", "کی", "چی", "مگه")
    private val punct = setOf('.', '،', '؟', '!', '؛', ':', '…')

    private fun isNumberWord(w: String) = w in units || w in scales || w == "صد"

    /** Parse a run of number words (with «و» between). Returns value or null. */
    private fun parseNumber(words: List<String>): Long? {
        var result = 0L
        var current = 0L
        var seen = false
        for (w in words) {
            when {
                w == "و" -> {}
                w == "صد" -> { current = (if (current == 0L) 1 else current) * 100; seen = true }
                w in scales -> {
                    val scale = scales.getValue(w)
                    result += (if (current == 0L) 1 else current) * scale
                    current = 0; seen = true
                }
                w in units -> { current += units.getValue(w); seen = true }
                else -> return null
            }
        }
        return if (seen) result + current else null
    }

    fun faDigits(value: Long): String {
        val s = value.toString()
        val grouped = StringBuilder()
        for ((i, c) in s.withIndex()) {
            if (i > 0 && (s.length - i) % 3 == 0) grouped.append('٬')
            grouped.append('۰' + (c - '0'))
        }
        return grouped.toString()
    }

    /** Convert spoken Persian numbers in [text] to Persian digits. */
    fun convertNumbers(text: String): String {
        val tokens = text.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val out = mutableListOf<String>()
        var i = 0
        while (i < tokens.size) {
            val clean = tokens[i].trim { it in punct }
            if (!isNumberWord(clean)) { out.add(tokens[i]); i++; continue }
            // collect run: number words joined by «و»
            var j = i
            val run = mutableListOf<String>()
            while (j < tokens.size) {
                val c = tokens[j].trim { it in punct }
                if (isNumberWord(c)) { run.add(c); j++ }
                else if (c == "و" && j + 1 < tokens.size &&
                    isNumberWord(tokens[j + 1].trim { it in punct })
                ) { run.add("و"); j++ }
                else break
            }
            val next = if (j < tokens.size) tokens[j].trim { it in punct } else ""
            val hasScale = run.any { it in scales }
            val multiWord = run.count { it != "و" } > 1
            val value = parseNumber(run)
            val shouldConvert = value != null &&
                (hasScale || multiWord || next == "درصد" || next == "تومان" || next == "ریال")
            if (!shouldConvert) {
                out.add(tokens[i]); i++; continue
            }
            val trailing = tokens[j - 1].takeLastWhile { it in punct }
            if (next == "درصد") {
                out.add(faDigits(value!!) + "٪" + tokens[j].takeLastWhile { it in punct })
                i = j + 1
            } else {
                out.add(faDigits(value!!) + trailing)
                i = j
            }
        }
        return out.joinToString(" ")
    }

    /**
     * Numbers + light punctuation. [sentenceEnd] adds . / ؟ at the end
     * (off for subtitle cues). Only for Persian text.
     */
    fun polish(text: String, sentenceEnd: Boolean = true): String {
        var t = convertNumbers(text.trim())
        if (t.isEmpty()) return t
        // comma before اما/ولی when a clause precedes it
        t = t.replace(Regex("(?<=\\S{2})\\s+(اما|ولی)\\s+")) { m ->
            val before = t.substring(0, m.range.first)
            if (before.last() in punct || before.split(Regex("\\s+")).size < 2) m.value
            else "، ${m.groupValues[1]} "
        }
        if (sentenceEnd && t.last() !in punct) {
            val first = t.split(Regex("\\s+")).first().trim { it in punct }
            t += if (first in questionWords) "؟" else "."
        }
        return t
    }
}

/** Build an SRT subtitle from timed words. */
object Srt {
    private fun ts(ms: Long): String {
        val h = ms / 3_600_000; val m = (ms / 60_000) % 60
        val s = (ms / 1000) % 60; val milli = ms % 1000
        return "%02d:%02d:%02d,%03d".format(h, m, s, milli)
    }

    fun build(words: List<Word>, fa: Boolean): String {
        if (words.isEmpty()) return ""
        val cues = mutableListOf<List<Word>>()
        var cur = mutableListOf<Word>()
        fun flush() { if (cur.isNotEmpty()) { cues.add(cur); cur = mutableListOf() } }
        for (w in words) {
            if (cur.isNotEmpty()) {
                val gap = w.startMs - cur.last().endMs
                val dur = w.endMs - cur.first().startMs
                val len = cur.sumOf { it.text.length + 1 }
                if (gap > 700 || dur > 6000 || len > 84) flush()
            }
            cur.add(w)
            if (w.text.lastOrNull() in setOf('.', '؟', '!', '…')) flush()
        }
        flush()
        val sb = StringBuilder()
        cues.forEachIndexed { idx, cue ->
            var text = LiveText.joinWords(cue.map { it.text })
            if (fa) text = FaText.polish(text, sentenceEnd = false)
            val start = cue.first().startMs
            var end = cue.last().endMs
            if (end <= start) end = start + 1000
            sb.append(idx + 1).append('\n')
            sb.append(ts(start)).append(" --> ").append(ts(end)).append('\n')
            if (fa) sb.append('\u202B') // RTL embedding for players
            sb.append(text).append("\n\n")
        }
        return sb.toString()
    }
}

data class HistoryEntry(val timeMs: Long, val source: String, val text: String)

/** Internal history storage: one escaped entry per line, newest first. */
object History {
    private const val MAX = 200

    private fun file(context: Context) = File(context.filesDir, "history.tsv")

    private fun escape(s: String) =
        s.replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n")

    private fun unescape(s: String): String {
        val sb = StringBuilder(); var i = 0
        while (i < s.length) {
            if (s[i] == '\\' && i + 1 < s.length) {
                when (s[i + 1]) {
                    'n' -> sb.append('\n'); 't' -> sb.append('\t'); '\\' -> sb.append('\\')
                    else -> sb.append(s[i + 1])
                }
                i += 2
            } else { sb.append(s[i]); i++ }
        }
        return sb.toString()
    }

    fun load(context: Context): MutableList<HistoryEntry> {
        val f = file(context)
        if (!f.exists()) return mutableListOf()
        return f.readLines(Charsets.UTF_8).mapNotNull { line ->
            val parts = line.split("\t", limit = 3)
            if (parts.size < 2) null
            else HistoryEntry(parts[0].toLongOrNull() ?: 0L, parts[1], unescape(parts[2]))
        }.toMutableList()
    }

    private fun save(context: Context, entries: List<HistoryEntry>) {
        file(context).writeText(
            entries.take(MAX).joinToString("\n") {
                "${it.timeMs}\t${it.source}\t${escape(it.text)}"
            },
            Charsets.UTF_8
        )
    }

    fun add(context: Context, source: String, text: String) {
        if (text.isBlank()) return
        val entries = load(context)
        if (entries.firstOrNull()?.text == text) return
        entries.add(0, HistoryEntry(System.currentTimeMillis(), source, text))
        save(context, entries)
    }

    fun remove(context: Context, entry: HistoryEntry) {
        val entries = load(context)
        entries.removeAll { it.timeMs == entry.timeMs && it.text == entry.text }
        save(context, entries)
    }

    fun clear(context: Context) = save(context, emptyList())
}
