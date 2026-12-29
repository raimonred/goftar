package ir.ammar.goftar

import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Color
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.TextView
import android.widget.Toast
import kotlin.math.abs

/**
 * «تایپ شناور»: floating mic bubble over other apps.
 * Tap = start/stop dictation; on stop the text is inserted into the focused
 * field (if the accessibility helper is enabled) or copied to clipboard.
 * Long-press the bubble to close it. Drag to move.
 */
class BubbleService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var windowManager: WindowManager? = null
    private var bubble: TextView? = null
    private var params: WindowManager.LayoutParams? = null
    @Volatile private var recording = false
    private var worker: Thread? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (bubble != null) return START_NOT_STICKY
        startForeground(
            12, serviceNotification(this, "تایپ شناور روشن است؛ روی دکمه شناور بزن"),
            if (Build.VERSION.SDK_INT >= 29)
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else 0
        )
        showBubble()
        return START_NOT_STICKY
    }

    private fun showBubble() {
        val wm = getSystemService(WindowManager::class.java)
        windowManager = wm
        val density = resources.displayMetrics.density
        val size = (62 * density).toInt()
        val tv = TextView(this).apply {
            text = "🎤"
            textSize = 26f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = roundedBg(0xE60E7C86.toInt(), size / 2f)
        }
        bubble = tv
        val p = overlayParams(
            size, size, Gravity.TOP or Gravity.START,
            x = (16 * density).toInt(), y = (220 * density).toInt()
        )
        params = p
        var downX = 0f; var downY = 0f; var startX = 0; var startY = 0
        var downTime = 0L; var moved = false
        tv.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX; downY = event.rawY
                    startX = p.x; startY = p.y
                    downTime = System.currentTimeMillis(); moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downX).toInt()
                    val dy = (event.rawY - downY).toInt()
                    if (abs(dx) + abs(dy) > 24) moved = true
                    if (moved) {
                        p.x = startX + dx; p.y = startY + dy
                        try { wm.updateViewLayout(tv, p) } catch (_: Exception) {}
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        if (System.currentTimeMillis() - downTime > 600) {
                            Toast.makeText(this, "تایپ شناور بسته شد", Toast.LENGTH_SHORT).show()
                            stopSelf()
                        } else {
                            toggleRecording()
                        }
                    }
                    true
                }
                else -> false
            }
        }
        try { wm.addView(tv, p) } catch (e: Exception) {
            Toast.makeText(this, "نمایش شناور ممکن نشد: ${e.message}", Toast.LENGTH_LONG).show()
            stopSelf()
        }
    }

    private fun setBubbleRecording(on: Boolean) {
        handler.post {
            bubble?.apply {
                text = if (on) "⏹" else "🎤"
                background = roundedBg(
                    if (on) 0xE6C0392B.toInt() else 0xE60E7C86.toInt(),
                    (62 * resources.displayMetrics.density) / 2f
                )
            }
        }
    }

    private fun toggleRecording() {
        if (recording) {
            recording = false // worker finishes and delivers text
            return
        }
        if (!AsrEngine.acquire()) {
            Toast.makeText(this, "تشخیص گفتار دیگری در حال اجراست", Toast.LENGTH_SHORT).show()
            return
        }
        recording = true
        setBubbleRecording(true)
        worker = Thread { runDictation() }.apply { start() }
    }

    private fun runDictation() {
        var recorder: AudioRecord? = null
        var session: LiveSession? = null
        var finalText = ""
        try {
            val minBuf = AudioRecord.getMinBufferSize(
                16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_FLOAT
            )
            recorder = AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION, 16000,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_FLOAT,
                maxOf(minBuf, 16000 * 4)
            )
            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                throw IllegalStateException("میکروفون آماده نشد")
            }
            session = LiveSession(this, Prefs.lang(this)) { _, _ -> }
            recorder.startRecording()
            val buf = FloatArray(1600)
            while (recording) {
                val n = recorder.read(buf, 0, buf.size, AudioRecord.READ_BLOCKING)
                if (n > 0) session.push(if (n == buf.size) buf else buf.copyOf(n))
                else if (n < 0) break
            }
            finalText = session.finish()
        } catch (e: Exception) {
            handler.post {
                Toast.makeText(this, "خطا در تایپ شناور: ${e.message}", Toast.LENGTH_LONG).show()
            }
        } finally {
            try { recorder?.stop() } catch (_: Exception) {}
            recorder?.release()
            session?.close()
            AsrEngine.release()
            recording = false
            setBubbleRecording(false)
            if (finalText.isNotBlank()) deliver(finalText)
        }
    }

    private fun deliver(text: String) {
        handler.post {
            val inserted = InsertAccessibilityService.instance?.insertText(text) ?: false
            if (inserted) {
                Toast.makeText(this, "متن درج شد ✅", Toast.LENGTH_SHORT).show()
            } else {
                val cm = getSystemService(ClipboardManager::class.java)
                cm.setPrimaryClip(ClipData.newPlainText("goftar", text))
                Toast.makeText(
                    this,
                    "متن کپی شد؛ در کادر متن پیست کن (برای درج خودکار، دستیار «گفتار» را در دسترس‌پذیری روشن کن)",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    override fun onDestroy() {
        recording = false
        worker?.interrupt()
        bubble?.let { try { windowManager?.removeView(it) } catch (_: Exception) {} }
        bubble = null
        super.onDestroy()
    }
}
