package com.micinematic.launcher.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import java.io.File
import java.io.FileOutputStream

data class InstalledTvApp(
    val packageName: String,
    val label: String,
    val customLabel: String?,
    val isLeanback: Boolean,
    val customIconFilePath: String?,
    val bannerDrawable: Drawable?,
    val iconDrawable: Drawable?,
    val dominantColorHex: Long
) {
    val displayLabel: String get() = customLabel?.takeIf { it.isNotBlank() } ?: label
}

class AppDiscoveryRepository(private val context: Context) {

    private val customIconsDir = File(context.filesDir, "custom_app_icons").apply { mkdirs() }

    fun discoverInstalledApps(customLabels: Map<String, String>): List<InstalledTvApp> {
        val pm = context.packageManager
        val discovered = linkedMapOf<String, InstalledTvApp>()

        fun queryCategory(category: String, isLeanback: Boolean) {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(category)
            val activities = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }
            for (info in activities) {
                val pkg = info.activityInfo.packageName
                if (pkg == context.packageName || discovered.containsKey(pkg)) continue
                val label = info.loadLabel(pm)?.toString() ?: pkg
                val bannerDrawable = runCatching {
                    info.activityInfo.loadBanner(pm) ?: pm.getApplicationBanner(pkg)
                }.getOrNull()
                val appIcon = runCatching {
                    info.loadIcon(pm) ?: pm.getApplicationIcon(pkg)
                }.getOrNull()
                val customIconFile = File(customIconsDir, "$pkg.png")
                val brandHex = resolveBrandColor(pkg, label, appIcon ?: bannerDrawable)
                discovered[pkg] = InstalledTvApp(
                    packageName = pkg,
                    label = label,
                    customLabel = customLabels[pkg],
                    isLeanback = isLeanback,
                    customIconFilePath = customIconFile.takeIf { it.exists() }?.absolutePath,
                    bannerDrawable = bannerDrawable,
                    iconDrawable = appIcon ?: bannerDrawable,
                    dominantColorHex = brandHex
                )
            }
        }

        queryCategory(Intent.CATEGORY_LEANBACK_LAUNCHER, isLeanback = true)
        queryCategory(Intent.CATEGORY_LAUNCHER, isLeanback = false)
        return discovered.values.sortedBy { it.displayLabel.lowercase() }
    }

    private fun resolveBrandColor(packageName: String, label: String, drawable: Drawable?): Long {
        val key = "${packageName.lowercase()} ${label.lowercase()}"
        return when {
            "netflix" in key -> 0xFFB91C1CL
            "youtube" in key -> 0xFFDC2626L
            "prime" in key || "amazon" in key -> 0xFF0284C7L
            "hotstar" in key || "disney" in key -> 0xFF1D4ED8L
            "jiocinema" in key || "jio" in key -> 0xFFDB2777L
            "spotify" in key -> 0xFF15803DL
            "apple" in key || "tv+" in key -> 0xFF334155L
            "plex" in key -> 0xFFD97706L
            "kodi" in key -> 0xFF0EA5E9L
            "vlc" in key -> 0xFFEA580CL
            "sonyliv" in key -> 0xFF4F46E5L
            "zee5" in key -> 0xFF7C3AEDL
            else -> sampleCenterColor(drawable)
        }
    }

    private fun sampleCenterColor(drawable: Drawable?): Long {
        if (drawable == null) return 0xFF1E3A8AL
        return runCatching {
            val bmp = drawableToBitmap(drawable)
            val cx = (bmp.width / 2).coerceAtLeast(0)
            val cy = (bmp.height / 2).coerceAtLeast(0)
            val pixel = bmp.getPixel(cx, cy)
            val alpha = (pixel ushr 24) and 0xFF
            if (alpha < 40) return@runCatching 0xFF1E293BL
            val r = ((pixel ushr 16) and 0xFF).coerceIn(28, 210)
            val g = ((pixel ushr 8) and 0xFF).coerceIn(28, 210)
            val b = (pixel and 0xFF).coerceIn(36, 220)
            (0xFF000000L) or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong()
        }.getOrDefault(0xFF1E293BL)
    }

    fun launchApp(packageName: String): Result<Unit> = runCatching {
        val pm = context.packageManager
        val launchIntent = pm.getLeanbackLaunchIntentForPackage(packageName)
            ?: pm.getLaunchIntentForPackage(packageName)
            ?: error("Application $packageName does not expose a launchable TV or standard activity.")
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launchIntent)
    }

    fun saveCustomIconFromUri(packageName: String, sourceUri: Uri): Result<String> = runCatching {
        val target = File(customIconsDir, "$packageName.png")
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            FileOutputStream(target).use { output -> input.copyTo(output) }
        } ?: error("Unable to read selected image URI from local TV storage.")
        target.absolutePath
    }

    fun restoreOriginalIcon(packageName: String): Boolean {
        val target = File(customIconsDir, "$packageName.png")
        return !target.exists() || target.delete()
    }

    fun drawableToBitmap(drawable: Drawable): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) return drawable.bitmap
        val w = drawable.intrinsicWidth.coerceAtLeast(120)
        val h = drawable.intrinsicHeight.coerceAtLeast(120)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bmp
    }
}
