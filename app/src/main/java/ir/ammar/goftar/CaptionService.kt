package ir.ammar.goftar

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import android.widget.Toast

fun ensureChannel(context: Context) {
    val nm = context.getSystemService(NotificationManager::class.java)
    if (nm.getNotificationChannel("goftar") == null) {
        nm.createNotificationChannel(
            NotificationChannel("goftar", "گفتار", NotificationManager.IMPORTANCE_LOW)
        )
    }
}

fun serviceNotification(context: Context, text: String): Notification {
    ensureChannel(context)
    val open = PendingIntent.getActivity(
        context, 0, Intent(context, MainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE
    )
    return Notification.Builder(context, "goftar")
        .setContentTitle("گفتار")
        .setContentText(text)
        .setSmallIcon(android.R.drawable.ic_btn_speak_now)
        .setContentIntent(open)
        .setOngoing(true)
        .build()
}

fun overlayParams(
    width: Int, height: Int, gravity: Int, x: Int = 0, y: Int = 0
): WindowManager.LayoutParams {
    val type = if (Build.VERSION.SDK_INT >= 26)
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
    else
        @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
    return WindowManager.LayoutParams(
        width, height, type,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
        PixelFormat.TRANSLUCENT
    ).apply {
        this.gravity = gravity
        this.x = x
        this.y = y
    }
}

fun roundedBg(color: Int, radiusPx: Float): GradientDrawable =
    GradientDrawable().apply {
        setColor(color)
        cornerRadius = radiusPx
    }

/**
 * «صدای گوشی»: live captions over other apps.
 * Captures other apps' audio playback (MediaProjection + AudioPlaybackCapture,
 * Android 10+) and shows live Persian/English text in a floating bar.
 * Note: apps can opt out of playback capture; some (e.g. DRM video) stay silent.
 */
class CaptionService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var windowManager: WindowManager? = null
    private var captionView: TextView? = null
    private var projection: MediaProjection? = null
    @Volatile private var running = false
    private var worker: Thread? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (running) return START_NOT_STICKY
        val resultCode = intent?.getIntExtra("resultCode", 0) ?: 0
        @Suppress("DEPRECATION")
        val data: Intent? = intent?.getParcelableExtra("data")
        if (data == null) { stopSelf(); return START_NOT_STICKY }
        if (!AsrEngine.acquire()) {
            Toast.makeText(this, "تشخیص گفتار دیگری در حال اجراست", Toast.LENGTH_SHORT).show()
            stopSelf(); return START_NOT_STICKY
        }
        running = true
        startForeground(
            11, serviceNotification(this, "متن زنده صدای گوشی روشن است"),
            if (Build.VERSION.SDK_INT >= 29)
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION else 0
        )
        showCaptionBar()
        worker = Thread { runCapture(resultCode, data) }.apply { start() }
        return START_NOT_STICKY
    }

    private fun showCaptionBar() {
        val wm = getSystemService(WindowManager::class.java)
        windowManager = wm
        val density = resources.displayMetrics.density
        val tv = TextView(this).apply {
            text = "در حال گوش دادن به صدای گوشی… (برای بستن، نگه دار)"
            setTextColor(Color.WHITE)
            textSize = 17f
            setPadding((16 * density).toInt(), (10 * density).toInt(),
                (16 * density).toInt(), (10 * density).toInt())
            background = roundedBg(0xCC0B1D33.toInt(), 18 * density)
            gravity = Gravity.CENTER
            setOnLongClickListener { stopSelf(); true }
        }
        captionView = tv
        val params = overlayParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL,
            y = (90 * density).toInt()
        )
        try { wm.addView(tv, params) } catch (_: Exception) {}
    }

    private fun setCaption(committed: String, partial: String) {
        handler.post {
            val tv = captionView ?: return@post
            val tail = (committed + " " + partial).trim()
            // Keep the last ~220 chars so the bar stays readable.
            tv.text = if (tail.length > 220) "…" + tail.takeLast(220) else tail
        }
    }

    private fun runCapture(resultCode: Int, data: Intent) {
        var recorder: AudioRecord? = null
        var session: LiveSession? = null
        try {
            val mpm = getSystemService(MediaProjectionManager::class.java)
            val proj = mpm.getMediaProjection(resultCode, data)
            projection = proj
            proj.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() { stopSelf() }
            }, handler)

            val config = AudioPlaybackCaptureConfiguration.Builder(proj)
                .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                .addMatchingUsage(AudioAttributes.USAGE_GAME)
                .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                .build()
            val minBuf = AudioRecord.getMinBufferSize(
                16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_FLOAT
            )
            recorder = AudioRecord.Builder()
                .setAudioPlaybackCaptureConfig(config)
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                        .setSampleRate(16000)
                        .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                        .build()
                )
                .setBufferSizeInBytes(maxOf(minBuf, 16000 * 4))
                .build()
            session = LiveSession(this, Prefs.lang(this)) { c, p -> setCaption(c, p) }
            recorder.startRecording()
            val buf = FloatArray(1600) // 100 ms
            while (running) {
                val n = recorder.read(buf, 0, buf.size, AudioRecord.READ_BLOCKING)
                if (n > 0) {
                    session.push(if (n == buf.size) buf else buf.copyOf(n))
                } else if (n < 0) break
            }
            session.finish()
        } catch (e: Exception) {
            handler.post {
                Toast.makeText(this, "متن زنده متوقف شد: ${e.message}", Toast.LENGTH_LONG).show()
            }
        } finally {
            try { recorder?.stop() } catch (_: Exception) {}
            recorder?.release()
            session?.close()
            AsrEngine.release()
            handler.post { stopSelf() }
        }
    }

    override fun onDestroy() {
        running = false
        worker?.interrupt()
        captionView?.let { try { windowManager?.removeView(it) } catch (_: Exception) {} }
        captionView = null
        try { projection?.stop() } catch (_: Exception) {}
        projection = null
        super.onDestroy()
    }
}
