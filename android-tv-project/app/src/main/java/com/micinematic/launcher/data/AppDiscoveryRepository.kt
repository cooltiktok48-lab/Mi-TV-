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
    val iconDrawable: Drawable?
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
                val bannerOrIcon = runCatching {
                    if (isLeanback) info.activityInfo.loadBanner(pm) ?: info.loadIcon(pm)
                    else info.loadIcon(pm)
                }.getOrNull()
                val customIconFile = File(customIconsDir, "$pkg.png")
                discovered[pkg] = InstalledTvApp(
                    packageName = pkg,
                    label = label,
                    customLabel = customLabels[pkg],
                    isLeanback = isLeanback,
                    customIconFilePath = customIconFile.takeIf { it.exists() }?.absolutePath,
                    iconDrawable = bannerOrIcon
                )
            }
        }

        queryCategory(Intent.CATEGORY_LEANBACK_LAUNCHER, isLeanback = true)
        queryCategory(Intent.CATEGORY_LAUNCHER, isLeanback = false)
        return discovered.values.sortedBy { it.displayLabel.lowercase() }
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
        val w = drawable.intrinsicWidth.coerceAtLeast(96)
        val h = drawable.intrinsicHeight.coerceAtLeast(96)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bmp
    }
}
