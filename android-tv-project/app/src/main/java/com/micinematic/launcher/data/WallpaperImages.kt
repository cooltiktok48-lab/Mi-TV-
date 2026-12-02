package com.micinematic.launcher.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.Shader
import android.net.Uri
import android.util.DisplayMetrics
import android.util.LruCache
import android.view.WindowManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream

/** The wallpaper at screen resolution plus a small pre-blurred copy for the glass panels. */
class WallpaperBitmaps(val full: Bitmap, val blurred: Bitmap, val glass: Bitmap = blurred)

/** An emoji wallpaper made in the app: one emoji on a two-color gradient. */
data class EmojiWallpaperSpec(val emoji: String, val topArgb: Long, val bottomArgb: Long) {
    fun toUri(): String = "emoji:$emoji|${java.lang.Long.toHexString(topArgb)}|${java.lang.Long.toHexString(bottomArgb)}"

    companion object {
        fun parse(uri: String): EmojiWallpaperSpec? {
            if (!uri.startsWith("emoji:")) return null
            val parts = uri.removePrefix("emoji:").split("|")
            if (parts.size != 3) return null
            return runCatching {
                EmojiWallpaperSpec(parts[0], parts[1].toLong(16), parts[2].toLong(16))
            }.getOrNull()
        }

        val PRESETS = listOf(
            EmojiWallpaperSpec("🌌", 0xFF0F172AL, 0xFF6D28D9L),
            EmojiWallpaperSpec("🎬", 0xFF111827L, 0xFFB91C1CL),
            EmojiWallpaperSpec("🎧", 0xFF0EA5E9L, 0xFF312E81L),
            EmojiWallpaperSpec("🌅", 0xFFF97316L, 0xFF7C2D12L),
            EmojiWallpaperSpec("🪔", 0xFFF59E0BL, 0xFF78350FL),
            EmojiWallpaperSpec("🌊", 0xFF06B6D4L, 0xFF1E3A8AL),
            EmojiWallpaperSpec("🌸", 0xFFF9A8D4L, 0xFF9D174DL),
            EmojiWallpaperSpec("🍿", 0xFFFDE68AL, 0xFFB45309L),
            EmojiWallpaperSpec("🏏", 0xFF22C55EL, 0xFF14532DL),
            EmojiWallpaperSpec("🚀", 0xFF1E293BL, 0xFF0EA5E9L),
            EmojiWallpaperSpec("🌙", 0xFF020617L, 0xFF334155L),
            EmojiWallpaperSpec("🦚", 0xFF0D9488L, 0xFF1E40AFL)
        )
    }
}

object WallpaperImages {

    private val cache = object : LruCache<String, WallpaperBitmaps>(3) {}

    /** Real panel resolution in pixels (e.g. 1920x1080), not the app window's scaled size. */
    fun screenSizePx(context: Context): Pair<Int, Int> {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val dm = DisplayMetrics()
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealMetrics(dm)
        val w = maxOf(dm.widthPixels, dm.heightPixels).coerceAtLeast(1280)
        val h = minOf(dm.widthPixels, dm.heightPixels).coerceAtLeast(720)
        return w to h
    }

    fun peek(uri: String): WallpaperBitmaps? = cache.get(uri)

    /** Decodes once on a background thread; both copies are cached. */
    suspend fun load(context: Context, uri: String): WallpaperBitmaps? = withContext(Dispatchers.IO) {
        cache.get(uri)?.let { return@withContext it }
        val (sw, sh) = screenSizePx(context)
        val full = runCatching {
            EmojiWallpaperSpec.parse(uri)?.let { renderEmoji(it, sw, sh) } ?: decodeForScreen(context, uri, sw, sh)
        }.getOrNull() ?: return@withContext null
        val blurred = runCatching { makeBlurred(full, sw, sh) }.getOrNull() ?: return@withContext null
        val glass = runCatching { makeLiquidGlass(full, sw, sh) }.getOrNull() ?: blurred
        val result = WallpaperBitmaps(full, blurred, glass)
        cache.put(uri, result)
        result
    }

    /** Pre-blurs any bitmap (e.g. album art) the same cheap way: downscale + box blur. */
    fun blurSmall(src: Bitmap, targetW: Int = 160, targetH: Int = 90, radius: Int = 4): Bitmap {
        val scaled = centerCropScaled(src, targetW, targetH)
        return boxBlur(scaled, radius, 3)
    }

    private fun openStream(context: Context, uri: String): InputStream? {
        return when {
            uri.startsWith("file:///android_asset/") ->
                context.assets.open(uri.removePrefix("file:///android_asset/"))
            uri.startsWith("file://") -> {
                val path = Uri.parse(uri).path ?: return null
                File(path).inputStream()
            }
            uri.startsWith("/") -> File(uri).inputStream()
            else -> context.contentResolver.openInputStream(Uri.parse(uri))
        }
    }

    /**
     * Full-quality decode: only downsample by powers of two while the image still covers the
     * whole screen, so a 4K photo becomes ~1080p and a 1080p photo stays untouched.
     */
    private fun decodeForScreen(context: Context, uri: String, sw: Int, sh: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        openStream(context, uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val needW = minCoverWidth(bounds.outWidth, bounds.outHeight, sw, sh)
        val needH = minCoverHeight(bounds.outWidth, bounds.outHeight, sw, sh)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= needW && bounds.outHeight / (sample * 2) >= needH) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inScaled = false
        }
        return openStream(context, uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    }

    /** Smallest image width that still covers the screen once Crop-scaled (never upscaled). */
    private fun minCoverWidth(iw: Int, ih: Int, sw: Int, sh: Int): Int {
        val imgAspect = iw.toFloat() / ih
        val scrAspect = sw.toFloat() / sh
        return if (imgAspect >= scrAspect) (sh * imgAspect).toInt() else sw
    }

    private fun minCoverHeight(iw: Int, ih: Int, sw: Int, sh: Int): Int {
        val imgAspect = iw.toFloat() / ih
        val scrAspect = sw.toFloat() / sh
        return if (imgAspect >= scrAspect) sh else (sw / imgAspect).toInt()
    }

    private fun makeBlurred(full: Bitmap, sw: Int, sh: Int): Bitmap {
        // Same framing as ContentScale.Crop on a screen-sized box, at 1/10 size.
        val tw = (sw / 10).coerceAtLeast(96)
        val th = (sh / 10).coerceAtLeast(54)
        val small = centerCropScaled(full, tw, th)
        return boxBlur(small, 5, 3)
    }

    /**
     * "Liquid" glass source, the way tvOS-style launchers do it on Android 9/10 (no RenderEffect):
     * the wallpaper at 1/8 size, three box-blur passes of radius 2 and saturation x0.92.
     * Panels draw the slice of it that sits behind them, so nothing is blurred per frame.
     */
    private fun makeLiquidGlass(full: Bitmap, sw: Int, sh: Int): Bitmap {
        val small = centerCropScaled(full, (sw / 8).coerceAtLeast(120), (sh / 8).coerceAtLeast(68))
        val blurred = boxBlur(small, 2, 3)
        return saturate(blurred, 0.92f)
    }

    fun saturate(bmp: Bitmap, sat: Float): Bitmap {
        val out = Bitmap.createBitmap(bmp.width, bmp.height, Bitmap.Config.ARGB_8888)
        val cm = android.graphics.ColorMatrix().apply { setSaturation(sat) }
        Canvas(out).drawBitmap(bmp, 0f, 0f, Paint().apply { colorFilter = android.graphics.ColorMatrixColorFilter(cm) })
        return out
    }

    private fun centerCropScaled(src: Bitmap, tw: Int, th: Int): Bitmap {
        val srcAspect = src.width.toFloat() / src.height
        val dstAspect = tw.toFloat() / th
        val crop = if (srcAspect > dstAspect) {
            val w = (src.height * dstAspect).toInt()
            Rect((src.width - w) / 2, 0, (src.width - w) / 2 + w, src.height)
        } else {
            val h = (src.width / dstAspect).toInt()
            Rect(0, (src.height - h) / 2, src.width, (src.height - h) / 2 + h)
        }
        val out = Bitmap.createBitmap(tw, th, Bitmap.Config.ARGB_8888)
        Canvas(out).drawBitmap(src, crop, Rect(0, 0, tw, th), Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        return out
    }

    /** Separable box blur, repeated passes approximate a gaussian. Runs on a tiny bitmap. */
    private fun boxBlur(bmp: Bitmap, radius: Int, passes: Int): Bitmap {
        val w = bmp.width
        val h = bmp.height
        var src = IntArray(w * h)
        bmp.getPixels(src, 0, w, 0, 0, w, h)
        var dst = IntArray(w * h)
        repeat(passes) {
            blurLine(src, dst, w, h, radius, horizontal = true)
            blurLine(dst, src, w, h, radius, horizontal = false)
        }
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(src, 0, w, 0, 0, w, h)
        return out
    }

    private fun blurLine(input: IntArray, output: IntArray, w: Int, h: Int, r: Int, horizontal: Boolean) {
        val lines = if (horizontal) h else w
        val len = if (horizontal) w else h
        val div = (r * 2 + 1)
        for (line in 0 until lines) {
            var sa = 0; var sr = 0; var sg = 0; var sb = 0
            fun idx(i: Int): Int {
                val c = i.coerceIn(0, len - 1)
                return if (horizontal) line * w + c else c * w + line
            }
            for (i in -r..r) {
                val p = input[idx(i)]
                sa += (p ushr 24) and 0xFF; sr += (p shr 16) and 0xFF; sg += (p shr 8) and 0xFF; sb += p and 0xFF
            }
            for (i in 0 until len) {
                output[idx(i)] = ((sa / div) shl 24) or ((sr / div) shl 16) or ((sg / div) shl 8) or (sb / div)
                val pOut = input[idx(i - r)]
                val pIn = input[idx(i + r + 1)]
                sa += ((pIn ushr 24) and 0xFF) - ((pOut ushr 24) and 0xFF)
                sr += ((pIn shr 16) and 0xFF) - ((pOut shr 16) and 0xFF)
                sg += ((pIn shr 8) and 0xFF) - ((pOut shr 8) and 0xFF)
                sb += (pIn and 0xFF) - (pOut and 0xFF)
            }
        }
    }

    fun renderEmoji(spec: EmojiWallpaperSpec, w: Int, h: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, w * 0.6f, h.toFloat(), spec.topArgb.toInt(), spec.bottomArgb.toInt(), Shader.TileMode.CLAMP)
        }
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bg)
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(w * 0.5f, h * 0.42f, h * 0.55f, 0x40FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)
        }
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), glow)
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = h * 0.34f
            textAlign = Paint.Align.CENTER
        }
        val y = h * 0.42f - (text.descent() + text.ascent()) / 2f
        c.drawText(spec.emoji, w / 2f, y, text)
        return bmp
    }
}
