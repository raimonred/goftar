package ir.ammar.goftar

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ArrayAdapter
import android.widget.ListView
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import kotlin.math.abs
import kotlin.math.max
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

private val BG = 0xFF0A1626.toInt()
private val CARD = 0xFF12263F.toInt()
private val CARD2 = 0xFF17334F.toInt()
private val TEAL = 0xFF35E0C8.toInt()
private val MUTED = 0xFF9FB3C8.toInt()

/** Simple live waveform bars. */
class WaveformView(context: android.content.Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = TEAL
        strokeWidth = 5f
        strokeCap = Paint.Cap.ROUND
    }
    private val levels = FloatArray(36) { 0.08f }
    private var index = 0

    fun pushLevel(level: Float) {
        levels[index % levels.size] = level.coerceIn(0.05f, 1f)
        index++
        postInvalidate()
    }

    fun reset() {
        levels.fill(0.08f)
        postInvalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val step = w / levels.size
        for (i in levels.indices) {
            val level = levels[(index + i) % levels.size]
            val barH = max(6f, level * h * 0.92f)
            val x = step * i + step / 2
            canvas.drawLine(x, (h - barH) / 2, x, (h + barH) / 2, paint)
        }
    }
}

class MainActivity : Activity() {
    private lateinit var langButton: Button
    private lateinit var recordButton: Button
    private lateinit var statusText: TextView
    private lateinit var waveform: WaveformView
    private lateinit var textBox: EditText
    private lateinit var progress: ProgressBar

    @Volatile private var recording = false
    @Volatile private var fileBusy = false
    @Volatile private var fileCancelled = false
    private var baseText = "" // text before current dictation/file result
    private var lastCues: List<Word> = emptyList() // timed words of last file

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = BG
        setContentView(buildUi())
        updateLangButton()
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 7)
        }
    }

    // ---------- UI ----------
    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun label(text: String, size: Float = 15f, color: Int = Color.WHITE, bold: Boolean = false) =
        TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = roundedBg(CARD, dp(18).toFloat())
        setPadding(dp(16), dp(14), dp(16), dp(14))
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(12) }
    }

    private fun actionButton(text: String, primary: Boolean = false): Button = Button(this).apply {
        this.text = text
        textSize = 16f
        setTextColor(if (primary) 0xFF06231F.toInt() else Color.WHITE)
        background = roundedBg(if (primary) TEAL else CARD2, dp(14).toFloat())
        minHeight = dp(54)
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            .apply { marginStart = dp(4); marginEnd = dp(4) }
    }

    private fun buildUi(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(BG)
            setPadding(dp(16), dp(14), dp(16), dp(20))
        }

        // Header: name + version + language
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }
        val titleBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleBox.addView(label("🎙 گفتار", 26f, TEAL, bold = true))
        titleBox.addView(label("نسخه ۱٫۳ • تبدیل گفتار به متن، آفلاین", 13f, MUTED))
        header.addView(titleBox)
        langButton = Button(this).apply {
            textSize = 15f
            setTextColor(TEAL)
            background = roundedBg(CARD, dp(12).toFloat())
            setOnClickListener {
                val next = if (Prefs.lang(this@MainActivity) == "fa") "en" else "fa"
                Prefs.setLang(this@MainActivity, next)
                updateLangButton()
            }
        }
        header.addView(langButton)
        root.addView(header)

        // Record card
        val recordCard = card()
        waveform = WaveformView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(64)
            )
        }
        recordCard.addView(waveform)
        recordButton = Button(this).apply {
            text = "🎤 شروع ضبط"
            textSize = 20f
            setTextColor(0xFF06231F.toInt())
            background = roundedBg(TEAL, dp(28).toFloat())
            minHeight = dp(64)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
            setOnClickListener { toggleRecording() }
        }
        recordCard.addView(recordButton)
        statusText = label("برای شروع، دکمه ضبط را بزن و صحبت کن.", 14f, MUTED).apply {
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }
        recordCard.addView(statusText)
        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }
        recordCard.addView(progress)
        root.addView(recordCard)

        // File / video row
        val fileRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }
        fileRow.addView(actionButton("🎵 فایل صوتی").apply {
            setOnClickListener { pickFile("audio/*") }
        })
        fileRow.addView(actionButton("🎬 ویدیو").apply {
            setOnClickListener { pickFile("video/*") }
        })
        root.addView(fileRow)

        // Live captions / floating typing
        root.addView(label("متن زنده روی برنامه‌های دیگر", 15f, MUTED, bold = true).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        })
        val overlayRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(6) }
        }
        overlayRow.addView(actionButton("📺 صدای گوشی\nویدیو، پادکست و ویس").apply {
            textSize = 14f
            setOnClickListener { startCaptionsFlow() }
        })
        overlayRow.addView(actionButton("⌨️ تایپ شناور\nتایپ در برنامه‌ها").apply {
            textSize = 14f
            setOnClickListener { startBubbleFlow() }
        })
        root.addView(overlayRow)
        val linksRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        linksRow.addView(label("آموزش استفاده از گفتار ›", 15f, TEAL).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(12))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { showHelp() }
        })
        linksRow.addView(label("درباره گفتار ›", 15f, TEAL).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(12))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { showAbout() }
        })
        root.addView(linksRow)

        // Text box
        val textCard = card()
        textCard.addView(label("متن گفتار", 16f, Color.WHITE, bold = true))
        textBox = EditText(this).apply {
            hint = "متن رو اینجا می‌بینی…"
            setHintTextColor(MUTED)
            setTextColor(Color.WHITE)
            textSize = 17f
            gravity = Gravity.TOP or Gravity.START
            minLines = 6
            background = null
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        textCard.addView(textBox)
        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }
        btnRow.addView(actionButton("ذخیره").apply { setOnClickListener { saveText() } })
        btnRow.addView(actionButton("ارسال").apply { setOnClickListener { shareText() } })
        btnRow.addView(actionButton("کپی").apply { setOnClickListener { copyText() } })
        textCard.addView(btnRow)
        val btnRow2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }
        btnRow2.addView(actionButton("🎬 زیرنویس SRT").apply { setOnClickListener { exportSrt() } })
        btnRow2.addView(actionButton("🕘 تاریخچه").apply { setOnClickListener { showHistory() } })
        textCard.addView(btnRow2)
        root.addView(textCard)

        root.addView(label(
            "همه‌چیز روی خود گوشی انجام می‌شود؛ این برنامه مجوز اینترنت ندارد و صدایت جایی فرستاده نمی‌شود.",
            13f, MUTED
        ).apply { gravity = Gravity.CENTER })

        return ScrollView(this).apply {
            setBackgroundColor(BG)
            addView(root)
        }
    }

    private fun updateLangButton() {
        langButton.text = if (Prefs.lang(this) == "fa") "فارسی · fa ▾" else "English · en ▾"
    }

    private fun toast(msg: String) =
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()

    private fun setStatus(msg: String) = runOnUiThread { statusText.text = msg }

    // ---------- Mic dictation ----------
    private fun toggleRecording() {
        if (recording) {
            recording = false
            return
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1)
            return
        }
        if (!AsrEngine.acquire()) {
            toast("تشخیص گفتار دیگری در حال اجراست (متن زنده یا تایپ شناور را ببند)")
            return
        }
        recording = true
        baseText = textBox.text.toString().trim()
        recordButton.text = "⏹ توقف ضبط"
        recordButton.background = roundedBg(0xFFE05252.toInt(), dp(28).toFloat())
        setStatus("در حال گوش دادن… صحبت کن")
        Thread { runMic() }.start()
    }

    private fun runMic() {
        var recorder: AudioRecord? = null
        var session: LiveSession? = null
        try {
            val minBuf = AudioRecord.getMinBufferSize(
                16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_FLOAT
            )
            recorder = AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION, 16000,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_FLOAT,
                max(minBuf, 16000 * 4)
            )
            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                throw IllegalStateException("میکروفون آماده نشد")
            }
            setStatus("در حال آماده‌سازی مدل گفتار…")
            session = LiveSession(this, Prefs.lang(this)) { committed, partial ->
                runOnUiThread {
                    val live = (committed + " " + partial).trim()
                    textBox.setText(
                        if (baseText.isEmpty()) live else "$baseText\n$live"
                    )
                    textBox.setSelection(textBox.text.length)
                }
            }
            setStatus("در حال گوش دادن… صحبت کن")
            recorder.startRecording()
            val buf = FloatArray(1600)
            while (recording) {
                val n = recorder.read(buf, 0, buf.size, AudioRecord.READ_BLOCKING)
                if (n > 0) {
                    val chunk = if (n == buf.size) buf else buf.copyOf(n)
                    var peak = 0f
                    for (s in chunk) peak = max(peak, abs(s))
                    waveform.pushLevel(peak * 1.6f)
                    session.push(chunk)
                } else if (n < 0) break
            }
            val rawFinal = session.finish()
            val finalText = if (Prefs.lang(this) == "fa") FaText.polish(rawFinal) else rawFinal
            if (finalText.isNotBlank()) History.add(this, "دیکته", finalText)
            runOnUiThread {
                textBox.setText(if (baseText.isEmpty()) finalText else "$baseText\n$finalText")
                if (finalText.isBlank() && baseText.isEmpty()) {
                    setStatus("گفتاری تشخیص داده نشد؛ نزدیک‌تر صحبت کن یا زبان را چک کن.")
                } else {
                    setStatus("تمام شد ✅ می‌توانی متن را ویرایش، کپی یا ذخیره کنی.")
                }
            }
        } catch (e: Exception) {
            runOnUiThread {
                setStatus("خطا: ${e.message}")
                toast("خطا در ضبط: ${e.message}")
            }
        } finally {
            try { recorder?.stop() } catch (_: Exception) {}
            recorder?.release()
            session?.close()
            AsrEngine.release()
            recording = false
            runOnUiThread {
                recordButton.text = "🎤 شروع ضبط"
                recordButton.background = roundedBg(TEAL, dp(28).toFloat())
                waveform.reset()
            }
        }
    }

    // ---------- File transcription ----------
    private fun pickFile(mime: String) {
        if (fileBusy || recording) {
            toast("اول کار فعلی را تمام کن")
            return
        }
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = mime
        }
        startActivityForResult(intent, 2)
    }

    private fun transcribeFile(uri: Uri) {
        if (!AsrEngine.acquire()) {
            toast("تشخیص گفتار دیگری در حال اجراست")
            return
        }
        fileBusy = true
        fileCancelled = false
        baseText = textBox.text.toString().trim()
        progress.visibility = View.VISIBLE
        progress.progress = 0
        setStatus("در حال آماده‌سازی مدل گفتار…")
        Thread {
            var file = 0L
            var models = 0L
            // Shared pipeline state for the watchdog / diagnostics.
            val stage = AtomicReference("آماده‌سازی مدل")
            val lastDecodeMs = AtomicLong(System.currentTimeMillis())
            val lastModelMs = AtomicLong(System.currentTimeMillis())
            val decodePercent = AtomicInteger(0)
            val modelSeconds = AtomicLong(0)
            val pipelineDone = AtomicBoolean(false)
            try {
                models = AsrEngine.ensureLoaded(this)
                // File transcription is not latency-sensitive: give the
                // model more threads than live dictation, restore after.
                TinyAsr.setThreads(models, 4)
                // One full transcription attempt with one decoder.
                // Decode and model run on separate threads joined by a
                // bounded queue (~32 s of PCM); progress follows the
                // decoded position while the model works through it.
                // A decoder stall throws DecoderStalledException and
                // the whole attempt (fresh model file, fresh decode
                // from sample 0) is retried with the other decoder —
                // never a mid-stream switch, never duplicated text.
                fun runAttempt(preferSoftware: Boolean): List<Word> {
                    val attemptFile = TinyAsr.fileNew(models, Prefs.lang(this))
                    if (attemptFile == 0L) throw IllegalStateException(TinyAsr.lastError())
                    try {
                        val words = mutableListOf<Word>()
                        fun drain() {
                            while (true) {
                                val json = TinyAsr.fileNext(attemptFile) ?: break
                                words.addAll(parseWordsJson(json))
                            }
                        }
                        val queue = ArrayBlockingQueue<FloatArray>(32)
                        val poison = FloatArray(0)
                        val decodeError = AtomicReference<Throwable?>(null)
                        val attemptAborted = AtomicBoolean(false)
                        val attemptDone = AtomicBoolean(false)
                        stage.set("دیکد")
                        val decodeThread = Thread {
                            try {
                                stage.set("دیکد")
                                decodeTo16kMono(
                                    this, uri,
                                    cancelled = { fileCancelled },
                                    onProgress = { p ->
                                        lastDecodeMs.set(System.currentTimeMillis())
                                        decodePercent.set((p * 100).toInt())
                                        runOnUiThread {
                                            progress.progress = decodePercent.get()
                                            setStatus(
                                                "در حال پیاده‌سازی فایل… ${decodePercent.get()}٪" +
                                                    " (مدل: ${modelSeconds.get()} ثانیه)"
                                            )
                                        }
                                    },
                                    onChunk = { pcm ->
                                        // Bounded queue: block (with
                                        // cancellation checks) only when
                                        // the model is >32 s behind.
                                        while (!queue.offer(pcm, 500, TimeUnit.MILLISECONDS)) {
                                            if (fileCancelled || attemptAborted.get()) {
                                                throw InterruptedException("cancelled")
                                            }
                                            lastDecodeMs.set(System.currentTimeMillis())
                                        }
                                    },
                                    preferSoftwareDecoder = preferSoftware
                                )
                            } catch (t: Throwable) {
                                decodeError.set(t)
                            } finally {
                                // Wake the model thread, unless the
                                // attempt is already being torn down.
                                while (!queue.offer(poison, 500, TimeUnit.MILLISECONDS)) {
                                    if (fileCancelled || attemptAborted.get()) break
                                }
                            }
                        }
                        decodeThread.isDaemon = true
                        decodeThread.start()

                        // Watchdog: if neither decode nor model advanced
                        // for 30 s, say which stage is stuck instead of
                        // spinning silently. (The 15 s decode watchdog
                        // inside decodeTo16kMono triggers the retry.)
                        val watchdog = Thread {
                            var reported = false
                            while (!attemptDone.get()) {
                                Thread.sleep(5_000)
                                if (attemptDone.get()) break
                                val now = System.currentTimeMillis()
                                val stalledFor = now - maxOf(lastDecodeMs.get(), lastModelMs.get())
                                if (stalledFor > 30_000 && !reported) {
                                    reported = true
                                    val where = if (queue.isEmpty()) "دیکد" else "مدل"
                                    setStatus(
                                        "پیاده‌سازی کند شده: ۳۰ ثانیه پیشرفتی نبود " +
                                            "(مرحله: $where، دیکد: ${decodePercent.get()}٪، " +
                                            "مدل: ${modelSeconds.get()} ثانیه). هنوز ادامه دارد…"
                                    )
                                } else if (stalledFor <= 30_000) {
                                    reported = false
                                }
                            }
                        }
                        watchdog.isDaemon = true
                        watchdog.start()

                        try {
                            stage.set("مدل")
                            var slicesSinceDrain = 0
                            while (true) {
                                if (fileCancelled) throw InterruptedException("cancelled")
                                // A stalled decoder aborts the attempt
                                // at once; queued audio is discarded
                                // and the retry starts from zero.
                                decodeError.get()?.let {
                                    if (it is DecoderStalledException) throw it
                                }
                                val pcm = queue.poll(1, TimeUnit.SECONDS)
                                if (pcm == null) {
                                    decodeError.get()?.let { throw it }
                                    if (!decodeThread.isAlive && queue.isEmpty()) break
                                    continue
                                }
                                if (pcm === poison) break
                                // Small slices (0.1 s) keep each native
                                // call short; drain every ~0.5 s.
                                var off = 0
                                while (off < pcm.size) {
                                    val n = minOf(1600, pcm.size - off)
                                    try {
                                        TinyAsr.filePush(attemptFile, pcm.copyOfRange(off, minOf(pcm.size, off + n)))
                                    } catch (e: Exception) {
                                        throw IllegalStateException(
                                            "خطا در filePush مدل: ${e.javaClass.simpleName}: ${e.message}", e
                                        )
                                    }
                                    off += n
                                    if (++slicesSinceDrain >= 5) {
                                        slicesSinceDrain = 0
                                        drain()
                                    }
                                }
                                modelSeconds.addAndGet((pcm.size / 16000).toLong())
                                lastModelMs.set(System.currentTimeMillis())
                            }
                            decodeThread.join(5_000)
                            decodeError.get()?.let { throw it }
                            if (fileCancelled) throw InterruptedException("cancelled")
                            stage.set("پایان مدل")
                            TinyAsr.fileFinish(attemptFile)
                            drain()
                            return words
                        } finally {
                            attemptAborted.set(true)
                            attemptDone.set(true)
                            decodeThread.join(2_000)
                        }
                    } finally {
                        TinyAsr.fileFree(attemptFile)
                    }
                }

                // Default/hardware decoder first (the software AAC
                // decoder stalls on this phone); if it stalls, retry
                // the whole file with the software decoder, and the
                // reverse order would apply the same way. Only if
                // both stall is a final, clear error shown.
                var words: List<Word>? = null
                var firstStall: DecoderStalledException? = null
                // AAC goes through the bundled JAAD decoder on the
                // first attempt; the retry is the phone's MediaCodec.
                val attempts = listOf(false, true)
                for ((index, preferSoftware) in attempts.withIndex()) {
                    try {
                        words = runAttempt(preferSoftware)
                        break
                    } catch (e: DecoderStalledException) {
                        if (fileCancelled) throw InterruptedException("cancelled")
                        if (index < attempts.lastIndex) {
                            firstStall = e
                            decodePercent.set(0)
                            modelSeconds.set(0)
                            lastDecodeMs.set(System.currentTimeMillis())
                            lastModelMs.set(System.currentTimeMillis())
                            runOnUiThread {
                                progress.progress = 0
                                setStatus("دیکدر قفل کرد؛ تلاش دوباره با مسیر دیگر…")
                            }
                        } else {
                            throw IllegalStateException(
                                "دیکدر داخلی و دیکدر گوشی برای این فایل قفل کردند و پیاده‌سازی انجام نشد. " +
                                    "دیکدر اول: ${firstStall?.message} — دیکدر دوم: ${e.message}",
                                e
                            )
                        }
                    }
                }
                val finalWords = words
                    ?: throw IllegalStateException("پیاده‌سازی فایل انجام نشد")
                lastCues = finalWords
                val rawText = LiveText.joinWords(finalWords.map { it.text })
                val text = if (Prefs.lang(this) == "fa") FaText.polish(rawText) else rawText
                if (text.isNotBlank()) History.add(this, "فایل", text)
                runOnUiThread {
                    if (text.isBlank()) {
                        setStatus("گفتار قابل‌تشخیصی در این فایل پیدا نشد.")
                    } else {
                        textBox.setText(if (baseText.isEmpty()) text else "$baseText\n$text")
                        setStatus("تمام شد ✅ متن فایل آماده است.")
                    }
                }
            } catch (e: InterruptedException) {
                setStatus("پیاده‌سازی متوقف شد.")
            } catch (e: Exception) {
                // Show exactly where it failed: exception class, message
                // and the first stack frames (method + line), so a bug
                // report screenshot pinpoints the failing call.
                val detail = buildString {
                    append("مرحله ").append(stage.get()).append(" — ")
                        .append(e.javaClass.simpleName).append(": ").append(e.message)
                    var cause: Throwable? = e.cause
                    while (cause != null) {
                        append(" ← ").append(cause.javaClass.simpleName)
                            .append(": ").append(cause.message)
                        cause = cause.cause
                    }
                    e.stackTrace.take(4).forEach { f ->
                        append("\n").append(f.className.substringAfterLast('.'))
                            .append('.').append(f.methodName)
                            .append(':').append(f.lineNumber)
                    }
                }
                runOnUiThread {
                    setStatus("خطا: $detail")
                    toast("خطا در پیاده‌سازی فایل: ${e.javaClass.simpleName}: ${e.message}")
                }
            } finally {
                pipelineDone.set(true)
                if (file != 0L) TinyAsr.fileFree(file)
                if (models != 0L) TinyAsr.setThreads(models, 2)
                AsrEngine.release()
                fileBusy = false
                runOnUiThread { progress.visibility = View.GONE }
            }
        }.start()
    }

    // ---------- Live captions (phone audio) ----------
    private fun startCaptionsFlow() {
        if (!Settings.canDrawOverlays(this)) {
            AlertDialog.Builder(this)
                .setTitle("متن زنده صدای گوشی")
                .setMessage(
                    "برای نمایش متن روی برنامه‌های دیگر، اول باید اجازه «نمایش روی برنامه‌های دیگر» را به گفتار بدهی.\n\n" +
                        "بعد از آن، اندروید یک بار اجازه ضبط صدای گوشی را می‌پرسد؛ صدا فقط روی خود گوشی به متن تبدیل می‌شود و جایی فرستاده نمی‌شود.\n\n" +
                        "نکته: بعضی برنامه‌ها (مثل ویدیوهای دارای قفل) اجازه برداشتن صدا نمی‌دهند و متنی نمی‌آید."
                )
                .setPositiveButton("رفتن به تنظیمات") { _, _ ->
                    startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:$packageName")
                        )
                    )
                }
                .setNegativeButton("انصراف", null)
                .show()
            return
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 3)
            return
        }
        val mpm = getSystemService(MediaProjectionManager::class.java)
        startActivityForResult(mpm.createScreenCaptureIntent(), 4)
    }

    // ---------- Floating typing ----------
    private fun startBubbleFlow() {
        if (!Settings.canDrawOverlays(this)) {
            AlertDialog.Builder(this)
                .setTitle("تایپ شناور")
                .setMessage(
                    "یک دکمه میکروفون شناور روی همه برنامه‌ها می‌آید؛ رویش می‌زنی، صحبت می‌کنی و متن آماده می‌شود.\n\n" +
                        "برای درج خودکار متن در کادر تایپ، دستیار «گفتار» را هم در تنظیمات دسترس‌پذیری روشن کن؛ وگرنه متن کپی می‌شود و خودت پیست می‌کنی.\n\n" +
                        "اول اجازه «نمایش روی برنامه‌های دیگر» را بده."
                )
                .setPositiveButton("رفتن به تنظیمات") { _, _ ->
                    startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:$packageName")
                        )
                    )
                }
                .setNegativeButton("انصراف", null)
                .show()
            return
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 5)
            return
        }
        startForegroundService(Intent(this, BubbleService::class.java))
        if (!InsertAccessibilityService.isEnabled(this)) {
            AlertDialog.Builder(this)
                .setTitle("دکمه شناور آمد 🎤")
                .setMessage(
                    "روی دکمه شناور بزن و صحبت کن؛ دوباره بزن تا متن آماده شود. نگه داشتن دکمه آن را می‌بندد.\n\n" +
                        "برای اینکه متن خودش داخل کادر تایپ درج شود، دستیار «گفتار» را در دسترس‌پذیری روشن کن. تا وقتی روشنش نکنی، متن کپی می‌شود."
                )
                .setPositiveButton("روشن کردن دستیار") { _, _ ->
                    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }
                .setNegativeButton("بعداً", null)
                .show()
        } else {
            toast("دکمه شناور آمد؛ رویش بزن و صحبت کن. برای بستن نگهش دار.")
        }
    }

    // ---------- Text actions ----------
    private fun copyText() {
        val text = textBox.text.toString()
        if (text.isBlank()) { toast("متنی نیست"); return }
        getSystemService(ClipboardManager::class.java)
            .setPrimaryClip(ClipData.newPlainText("goftar", text))
        toast("کپی شد ✅")
    }

    private fun shareText() {
        val text = textBox.text.toString()
        if (text.isBlank()) { toast("متنی نیست"); return }
        startActivity(
            Intent.createChooser(
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, text)
                }, "ارسال متن"
            )
        )
    }

    private fun saveText() {
        if (textBox.text.isBlank()) { toast("متنی نیست"); return }
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "text/plain"
            putExtra(Intent.EXTRA_TITLE, "goftar.txt")
        }
        startActivityForResult(intent, 6)
    }

    private fun exportSrt() {
        if (lastCues.isEmpty()) {
            toast("اول یک فایل صوتی یا ویدیو را پیاده کن تا زیرنویسش ساخته شود")
            return
        }
        val srt = Srt.build(lastCues, Prefs.lang(this) == "fa")
        AlertDialog.Builder(this)
            .setTitle("زیرنویس SRT")
            .setMessage("فایل زیرنویس با تایم‌کد آماده است. ذخیره‌اش کنم یا ارسال؟")
            .setPositiveButton("ذخیره") { _, _ ->
                pendingSrt = srt
                val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "application/x-subrip"
                    putExtra(Intent.EXTRA_TITLE, "goftar.srt")
                }
                startActivityForResult(intent, 8)
            }
            .setNeutralButton("ارسال") { _, _ ->
                startActivity(
                    Intent.createChooser(
                        Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "goftar.srt")
                            putExtra(Intent.EXTRA_TEXT, srt)
                        }, "ارسال زیرنویس"
                    )
                )
            }
            .setNegativeButton("انصراف", null)
            .show()
    }

    private var pendingSrt: String = ""

    private fun showHistory() {
        val all = History.load(this)
        if (all.isEmpty()) { toast("تاریخچه خالی است"); return }
        val search = EditText(this).apply { hint = "جست‌وجو در تاریخچه…" }
        val list = ListView(this)
        val fmt = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.US)
        var shown = all.toList()
        fun refresh(q: String) {
            shown = all.filter { q.isBlank() || it.text.contains(q, ignoreCase = true) }
            list.adapter = ArrayAdapter(
                this, android.R.layout.simple_list_item_2, android.R.id.text1,
                shown.map { "${it.source} • ${fmt.format(Date(it.timeMs))}" }
            ).apply {
                // second line via custom binding below is skipped; title carries meta
            }
            // simple two-line rows
            list.adapter = object : ArrayAdapter<HistoryEntry>(
                this, android.R.layout.simple_list_item_2, shown
            ) {
                override fun getView(pos: Int, convertView: View?, parent: ViewGroup): View {
                    val v = super.getView(pos, convertView, parent)
                    val e = shown[pos]
                    v.findViewById<TextView>(android.R.id.text1).text =
                        e.text.replace("\n", " ").take(90)
                    v.findViewById<TextView>(android.R.id.text2).text =
                        "${e.source} • ${fmt.format(Date(e.timeMs))}"
                    return v
                }
            }
        }
        refresh("")
        search.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(s: android.text.Editable?) = refresh(s?.toString() ?: "")
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(8))
            addView(search); addView(list)
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("تاریخچه متن‌ها")
            .setView(box)
            .setNegativeButton("بستن", null)
            .setNeutralButton("پاک‌کردن همه") { _, _ ->
                History.clear(this); toast("تاریخچه پاک شد")
            }
            .create()
        list.setOnItemClickListener { _, _, pos, _ ->
            textBox.setText(shown[pos].text)
            textBox.setSelection(textBox.text.length)
            dialog.dismiss()
            toast("در کادر متن بارگذاری شد")
        }
        list.setOnItemLongClickListener { _, _, pos, _ ->
            History.remove(this, shown[pos])
            all.remove(shown[pos])
            refresh(search.text.toString())
            toast("حذف شد")
            true
        }
        dialog.show()
    }

    /** Owner / Github / X block, left-to-right, centered as a block. */
    private fun ownerBlock(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        layoutDirection = View.LAYOUT_DIRECTION_LTR
        setPadding(0, dp(6), 0, dp(2))
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { gravity = Gravity.CENTER_HORIZONTAL }
        fun line(text: String, url: String? = null) = label(text, 14f, TEAL).apply {
            gravity = Gravity.START
            textDirection = View.TEXT_DIRECTION_LTR
            setPadding(0, dp(2), 0, dp(2))
            if (url != null) setOnClickListener {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            }
        }
        addView(line("Owner : AmmAR"))
        addView(line("Github : github.com/raimonred/goftar", "https://github.com/raimonred/goftar"))
        addView(line("X : x.com/raimon_red", "https://x.com/raimon_red"))
    }

    private fun showAbout() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(4))
        }
        box.addView(label(
            "گفتار، تبدیل گفتار فارسی و انگلیسی به متن است؛ کاملاً آفلاین و روی خود گوشی، بدون نیاز به اینترنت و بدون ارسال صدا به هیچ سروری.",
            15f, Color.WHITE
        ).apply { setPadding(0, 0, 0, dp(10)) })
        box.addView(label("نسخه ۱٫۳", 14f, MUTED).apply {
            setPadding(0, 0, 0, dp(6))
        })
        box.addView(ownerBlock())
        AlertDialog.Builder(this)
            .setTitle("درباره گفتار")
            .setView(box)
            .setPositiveButton("بستن", null)
            .show()
    }

    private fun showHelp() {
        AlertDialog.Builder(this)
            .setTitle("آموزش استفاده از گفتار")
            .setMessage(
                "🎤 شروع ضبط: صحبت کن، متن زنده نوشته می‌شود؛ دوباره بزن تا تمام شود.\n\n" +
                    "🎵 فایل صوتی / 🎬 ویدیو: فایل را انتخاب کن تا گفتارش به متن تبدیل شود.\n\n" +
                    "📺 صدای گوشی: متن زنده روی ویدیو، پادکست و پیام صوتی برنامه‌های دیگر. نیازمند اجازه نمایش روی برنامه‌ها و اجازه ضبط صدای گوشی است. برای بستن، نوار متن را نگه دار. بعضی برنامه‌ها اجازه برداشتن صدا نمی‌دهند.\n\n" +
                    "⌨️ تایپ شناور: دکمه میکروفون شناور در همه برنامه‌ها. بزن، صحبت کن، دوباره بزن؛ متن درج یا کپی می‌شود. برای درج خودکار، دستیار گفتار را در دسترس‌پذیری روشن کن. نگه داشتن دکمه آن را می‌بندد.\n\n" +
                    "🎬 زیرنویس SRT: بعد از پیاده‌سازی فایل، زیرنویس زمان‌دار می‌سازد. 🕘 تاریخچه: متن‌های قبلی با جست‌وجو؛ ضربه بارگذاری، نگه‌داشتن حذف.\n\n" +
                    "زبان را از بالای صفحه بین فارسی و English عوض کن؛ مدل هر دو زبان داخل برنامه است.\n\n" +
                    "همه‌چیز آفلاین و روی خود گوشی است؛ برنامه مجوز اینترنت ندارد."
            )
            .setPositiveButton("فهمیدم", null)
            .show()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        val granted = grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED
        when (requestCode) {
            1 -> if (granted) toggleRecording() else toast("بدون اجازه میکروفون ضبط ممکن نیست")
            3 -> if (granted) startCaptionsFlow() else toast("بدون اجازه میکروفون متن زنده ممکن نیست")
            5 -> if (granted) startBubbleFlow() else toast("بدون اجازه میکروفون تایپ شناور ممکن نیست")
        }
    }

    @Deprecated("startActivityForResult")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        when (requestCode) {
            2 -> if (resultCode == RESULT_OK) data?.data?.let { transcribeFile(it) }
            4 -> {
                if (resultCode == RESULT_OK && data != null) {
                    val intent = Intent(this, CaptionService::class.java).apply {
                        putExtra("resultCode", resultCode)
                        putExtra("data", data)
                    }
                    startForegroundService(intent)
                    toast("متن زنده روشن شد؛ برو سراغ ویدیو یا پادکست. برای بستن نوار متن را نگه دار.")
                } else {
                    toast("اجازه ضبط صدای گوشی داده نشد")
                }
            }
            8 -> if (resultCode == RESULT_OK) {
                val uri = data?.data ?: return
                try {
                    contentResolver.openOutputStream(uri)?.use {
                        it.write(pendingSrt.toByteArray(Charsets.UTF_8))
                    }
                    toast("زیرنویس ذخیره شد ✅")
                } catch (e: Exception) {
                    toast("خطا در ذخیره زیرنویس: ${e.message}")
                }
            }
            6 -> if (resultCode == RESULT_OK) {
                val uri = data?.data ?: return
                try {
                    contentResolver.openOutputStream(uri)?.use {
                        it.write(textBox.text.toString().toByteArray(Charsets.UTF_8))
                    }
                    toast("ذخیره شد ✅")
                } catch (e: Exception) {
                    toast("خطا در ذخیره: ${e.message}")
                }
            }
        }
    }

    override fun onDestroy() {
        recording = false
        fileCancelled = true
        super.onDestroy()
    }
}
