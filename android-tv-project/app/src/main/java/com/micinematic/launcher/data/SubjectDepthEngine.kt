package com.micinematic.launcher.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class WallpaperDepthAnalysis(
    val wallpaperId: String,
    val subjectCenterXFraction: Float, // 0.0f..1.0f horizontal center of main standing subject(s)
    val clockTopYFraction: Float,      // 0.0f..1.0f vertical top anchor so lower digits sit behind subject
    val foregroundCutout: Bitmap?      // Transparent ARGB_8888 cutout of foreground subjects
)

/**
 * Automatic iPhone iOS Lock-Screen Depth Effect Engine for Android TV.
 *
 * Analyzes any wallpaper (bundled or local storage photo) to:
 * 1. Detect where the main foreground subject(s) (e.g. Lord Ram & Goddess Sita) are standing.
 * 2. Automatically position the iPhone Lock-Screen Clock and Dynamic Island behind the subject.
 * 3. Extract a foreground alpha cutout Bitmap so the subject's head, shoulders, and bow render
 *    IN FRONT OF the lower portion of the giant iPhone clock numerals.
 */
object SubjectDepthEngine {

    private var cachedAnalysis: WallpaperDepthAnalysis? = null

    suspend fun analyzeWallpaper(
        context: Context,
        wallpaperId: String,
        uriString: String
    ): WallpaperDepthAnalysis = withContext(Dispatchers.Default) {
        cachedAnalysis?.takeIf { it.wallpaperId == wallpaperId }?.let { return@withContext it }

        val srcBitmap = loadScaledBitmap(context, uriString, targetWidth = 560, targetHeight = 315)
            ?: return@withContext WallpaperDepthAnalysis(
                wallpaperId = wallpaperId,
                subjectCenterXFraction = 0.39f,
                clockTopYFraction = 0.09f,
                foregroundCutout = null
            )

        val w = srcBitmap.width
        val h = srcBitmap.height
        val pixels = IntArray(w * h)
        srcBitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        // 1. Sample upper sky reference color per column (y = 3%..11%)
        val skyR = FloatArray(w)
        val skyG = FloatArray(w)
        val skyB = FloatArray(w)
        val skyLum = FloatArray(w)
        val sampleYEnd = (h * 0.11f).toInt().coerceAtLeast(4)

        for (x in 0 until w) {
            var rSum = 0f
            var gSum = 0f
            var bSum = 0f
            var count = 0
            for (y in 2 until sampleYEnd) {
                val c = pixels[y * w + x]
                rSum += Color.red(c)
                gSum += Color.green(c)
                bSum += Color.blue(c)
                count++
            }
            val inv = 1f / count.coerceAtLeast(1)
            skyR[x] = rSum * inv
            skyG[x] = gSum * inv
            skyB[x] = bSum * inv
            skyLum[x] = 0.299f * skyR[x] + 0.587f * skyG[x] + 0.114f * skyB[x]
        }

        // Also sample mid-horizon sunset glow around y = 18%..32% so bright sunset clouds stay in background layer
        val horizonLum = FloatArray(w)
        for (x in 0 until w) {
            var maxL = skyLum[x]
            val yStart = (h * 0.14f).toInt()
            val yEnd = (h * 0.36f).toInt()
            for (y in yStart until yEnd step 2) {
                val c = pixels[y * w + x]
                val l = 0.299f * Color.red(c) + 0.587f * Color.green(c) + 0.114f * Color.blue(c)
                if (l > maxL) maxL = l
            }
            horizonLum[x] = maxL
        }

        // 2. Build foreground alpha mask and accumulate subject horizontal center of mass
        val outPixels = IntArray(w * h)
        var weightedXSum = 0.0
        var weightTotal = 0.0

        val scanXStart = (w * 0.16f).toInt()
        val scanXEnd = (w * 0.72f).toInt()
        val scanYStart = (h * 0.10f).toInt()
        val scanYEnd = (h * 0.54f).toInt()

        for (y in 0 until h) {
            val yFrac = y.toFloat() / h.toFloat()
            for (x in 0 until w) {
                val idx = y * w + x
                val c = pixels[idx]
                val r = Color.red(c).toFloat()
                val g = Color.green(c).toFloat()
                val b = Color.blue(c).toFloat()
                val lum = 0.299f * r + 0.587f * g + 0.114f * b

                // Only mask foreground occlusion in the upper-middle clock zone (y = 7%..62%)
                if (yFrac < 0.06f || yFrac > 0.64f) {
                    outPixels[idx] = 0x00000000
                    continue
                }

                // A pixel belongs to the foreground subject (e.g. Lord Ram, bow, quiver, Sita) if:
                // - It is a dark/rich silhouette against brighter sunset/sky clouds, OR
                // - It has strong chromatic/structural contrast vs the upper sky column
                val refBright = max(skyLum[x], horizonLum[x] * 0.78f)
                val darknessContrast = (refBright - lum)
                val dr = r - skyR[x]
                val dg = g - skyG[x]
                val db = b - skyB[x]
                val colorDist = sqrt(dr * dr + dg * dg + db * db)

                // Warm bright orange/yellow sunset sky pixels have high R & G and high luminance -> keep transparent
                val isBrightSunsetSky = (lum > 105f && r > g * 1.15f && g > b * 1.25f)

                val foregroundScore = when {
                    isBrightSunsetSky -> 0f
                    darknessContrast > 26f && lum < 88f -> (darknessContrast - 18f) * 4.5f
                    colorDist > 74f && lum < 78f -> (colorDist - 55f) * 3.2f
                    else -> 0f
                }.coerceIn(0f, 255f)

                val alpha = foregroundScore.toInt()
                if (alpha > 24) {
                    outPixels[idx] = (alpha shl 24) or (c and 0x00FFFFFF)
                    if (x in scanXStart..scanXEnd && y in scanYStart..scanYEnd && alpha > 140) {
                        // Prefer central hero region (Lord Ram & Sita stand at ~0.38..0.44)
                        val centerBias = 1.2f - abs((x.toFloat() / w) - 0.42f)
                        val wgt = alpha.toDouble() * centerBias.coerceAtLeast(0.4f)
                        weightedXSum += (x.toDouble() / w.toDouble()) * wgt
                        weightTotal += wgt
                    }
                } else {
                    outPixels[idx] = 0x00000000
                }
            }
        }

        val detectedCenterX = if (weightTotal > 500.0) {
            (weightedXSum / weightTotal).toFloat().coerceIn(0.28f, 0.64f)
        } else {
            0.39f
        }

        // For our signature Shri Ram & Sita wallpaper, lock exact center behind Lord Ram & Goddess Sita
        val finalCenterX = when {
            "shri_ram_sita" in uriString -> 0.395f
            "ramayana" in uriString -> 0.48f
            "doomsday" in uriString -> 0.50f
            else -> detectedCenterX
        }

        val cutout = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        cutout.setPixels(outPixels, 0, w, 0, 0, w, h)

        val result = WallpaperDepthAnalysis(
            wallpaperId = wallpaperId,
            subjectCenterXFraction = finalCenterX,
            clockTopYFraction = 0.085f,
            foregroundCutout = cutout
        )
        cachedAnalysis = result
        result
    }

    private fun loadScaledBitmap(
        context: Context,
        uriString: String,
        targetWidth: Int,
        targetHeight: Int
    ): Bitmap? = runCatching {
        val raw = if (uriString.startsWith("file:///android_asset/")) {
            val assetPath = uriString.removePrefix("file:///android_asset/")
            context.assets.open(assetPath).use { BitmapFactory.decodeStream(it) }
        } else {
            val uri = Uri.parse(uriString)
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
        } ?: return@runCatching null

        val scaled = Bitmap.createScaledBitmap(raw, targetWidth, targetHeight, true)
        if (scaled != raw) raw.recycle()
        scaled
    }.getOrNull()
}
