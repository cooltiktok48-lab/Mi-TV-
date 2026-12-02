package com.micinematic.launcher.standby

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.service.dreams.DreamService
import android.view.View
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * "Mi Cinematic StandBy": Android's own screen saver slot (Settings > Screen saver).
 * Shows the launcher's current wallpaper, dimmed, with a large 12-hour clock that moves a
 * little every minute. The launcher keeps a copy of the wallpaper in its private files for this.
 */
class StandByDream : DreamService() {

    private val handler = Handler(Looper.getMainLooper())
    private var view: ClockView? = null
    private val ticker = object : Runnable {
        override fun run() {
            view?.invalidate()
            handler.postDelayed(this, 1000L - System.currentTimeMillis() % 1000L)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = false
        isFullscreen = true
        isScreenBright = false
        val v = ClockView(this)
        view = v
        setContentView(v)
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        view?.alpha = 0f
        view?.animate()?.alpha(1f)?.setDuration(1200)?.start()
        handler.post(ticker)
    }

    override fun onDreamingStopped() {
        handler.removeCallbacks(ticker)
        super.onDreamingStopped()
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacks(ticker)
        super.onDetachedFromWindow()
    }

    private class ClockView(context: Context) : View(context) {
        private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        private val wallpaper: Bitmap? = runCatching {
            val f = File(context.filesDir, WALLPAPER_FILE)
            if (prefs.getBoolean(KEY_ON_WALLPAPER, true) && f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
        }.getOrNull()
        private val color = prefs.getInt(KEY_COLOR, Color.WHITE)
        private val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = this@ClockView.color
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
            setShadowLayer(18f, 0f, 3f, 0x99000000.toInt())
        }
        private val ampmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = Color.argb(180, Color.red(this@ClockView.color), Color.green(this@ClockView.color), Color.blue(this@ClockView.color))
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            textAlign = Paint.Align.LEFT
        }
        private val dim = Paint().apply { this.color = 0x8C000000.toInt() }
        private val bmpPaint = Paint(Paint.FILTER_BITMAP_FLAG)
        private val time = SimpleDateFormat("h:mm", Locale.US)
        private val ampm = SimpleDateFormat("a", Locale.US)

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            canvas.drawColor(Color.BLACK)
            wallpaper?.let { b ->
                val scale = maxOf(w / b.width, h / b.height)
                val sw = (w / scale).toInt(); val sh = (h / scale).toInt()
                val src = Rect((b.width - sw) / 2, (b.height - sh) / 2, (b.width + sw) / 2, (b.height + sh) / 2)
                canvas.drawBitmap(b, src, Rect(0, 0, width, height), bmpPaint)
                canvas.drawRect(0f, 0f, w, h, dim)
            }
            val now = Date()
            val minute = (System.currentTimeMillis() / 60000L).toInt()
            val dx = ((minute * 37) % 41 - 20) * resources.displayMetrics.density
            val dy = ((minute * 23) % 31 - 15) * resources.displayMetrics.density
            timePaint.textSize = h * 0.22f
            ampmPaint.textSize = h * 0.055f
            val t = time.format(now)
            val cx = w / 2f + dx
            val cy = h / 2f + dy + timePaint.textSize * 0.35f
            canvas.drawText(t, cx, cy, timePaint)
            canvas.drawText(ampm.format(now), cx + timePaint.measureText(t) / 2f + 12f, cy, ampmPaint)
        }
    }

    companion object {
        const val PREFS = "standby_dream"
        const val KEY_COLOR = "color"
        const val KEY_ON_WALLPAPER = "on_wallpaper"
        const val WALLPAPER_FILE = "standby_wallpaper.jpg"

        /** Called by the launcher when the wallpaper or StandBy settings change. */
        fun saveSettings(context: Context, color: Int, onWallpaper: Boolean) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putInt(KEY_COLOR, color).putBoolean(KEY_ON_WALLPAPER, onWallpaper).apply()
        }

        fun saveWallpaper(context: Context, bmp: Bitmap) {
            runCatching {
                val scale = minOf(1f, 1280f / bmp.width)
                val out = if (scale < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt(), (bmp.height * scale).toInt(), true) else bmp
                File(context.filesDir, WALLPAPER_FILE).outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            }
        }
    }
}
