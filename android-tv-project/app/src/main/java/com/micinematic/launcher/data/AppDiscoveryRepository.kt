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

/**
 * One launchable app. Discovery only reads names and component names, which is fast;
 * icons are loaded lazily on a background thread by [IconRepository] and cached.
 */
data class InstalledTvApp(
    val packageName: String,
    /** Launcher activity class, used to match icon-pack entries (ComponentInfo{pkg/activity}). */
    val activityName: String,
    val label: String,
    val customLabel: String?,
    val isLeanback: Boolean,
    val customIconFilePath: String?,
    val dominantColorHex: Long
) {
    val displayLabel: String get() = customLabel?.takeIf { it.isNotBlank() } ?: label
}

class AppDiscoveryRepository(private val context: Context) {

    private val customIconsDir = File(context.filesDir, "custom_app_icons").apply { mkdirs() }

    /** Call from a background thread. */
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
                val label = runCatching { info.loadLabel(pm)?.toString() }.getOrNull() ?: pkg
                val customIconFile = File(customIconsDir, "$pkg.png")
                discovered[pkg] = InstalledTvApp(
                    packageName = pkg,
                    activityName = info.activityInfo.name,
                    label = label,
                    customLabel = customLabels[pkg],
                    isLeanback = isLeanback,
                    customIconFilePath = customIconFile.takeIf { it.exists() }?.absolutePath,
                    dominantColorHex = brandColorGuess(pkg, label)
                )
            }
        }

        queryCategory(Intent.CATEGORY_LEANBACK_LAUNCHER, isLeanback = true)
        queryCategory(Intent.CATEGORY_LAUNCHER, isLeanback = false)
        val result = discovered.values.sortedBy { it.displayLabel.lowercase() }
        lastDiscovered = result
        return result
    }

    private fun brandColorGuess(packageName: String, label: String): Long {
        val key = "${packageName.lowercase()} ${label.lowercase()}"
        return when {
            "netflix" in key -> 0xFFE50914L
            "youtube" in key -> 0xFFFF0033L
            "prime" in key || "amazon" in key -> 0xFF00A8E1L
            "hotstar" in key || "disney" in key -> 0xFF1F80E0L
            "jio" in key -> 0xFFD9008DL
            "spotify" in key -> 0xFF1DB954L
            "plex" in key -> 0xFFE5A00DL
            "kodi" in key -> 0xFF17B2E7L
            "vlc" in key -> 0xFFFF8800L
            "sonyliv" in key -> 0xFF4F46E5L
            "zee5" in key -> 0xFF8230C6L
            else -> 0xFF64748BL
        }
    }

    fun launchApp(packageName: String): Result<Unit> = runCatching {
        val pm = context.packageManager
        val launchIntent = pm.getLeanbackLaunchIntentForPackage(packageName)
            ?: pm.getLaunchIntentForPackage(packageName)
            ?: error("This app doesn't have a screen that can be opened from a TV launcher.")
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launchIntent)
    }

    fun saveCustomIconFromUri(packageName: String, sourceUri: Uri): Result<String> = runCatching {
        val target = File(customIconsDir, "$packageName.png")
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            FileOutputStream(target).use { output -> input.copyTo(output) }
        } ?: error("Unable to read the selected image from TV storage.")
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

    companion object {
        /** Last discovery result, shown instantly when the launcher is recreated. */
        @Volatile
        var lastDiscovered: List<InstalledTvApp> = emptyList()
    }
}
