package com.micinematic.launcher.system

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings

data class RecentAppEntry(val packageName: String, val lastUsedMs: Long)

data class RamInfo(val usedBytes: Long, val totalBytes: Long) {
    fun label(): String {
        val gb = 1024.0 * 1024.0 * 1024.0
        return String.format(java.util.Locale.US, "%.1f GB used of %.1f GB", usedBytes / gb, totalBytes / gb)
    }
}

/**
 * Opens Android's own settings screens. A launcher can't switch Wi-Fi, Bluetooth or VPN
 * itself on Android 9/10, so every row here says "Opens TV settings" and opens the real screen.
 */
class QuickSettingsBridge(private val context: Context) {

    fun openWifiSettings(): Result<Unit> = launchFirst(
        listOf(Intent(Settings.ACTION_WIFI_SETTINGS), Intent(Settings.ACTION_WIRELESS_SETTINGS)),
        "This TV doesn't expose a Wi-Fi settings screen to other apps."
    )

    fun openBluetoothSettings(): Result<Unit> = launchFirst(
        listOf(
            Intent(Settings.ACTION_BLUETOOTH_SETTINGS),
            Intent().setClassName("com.android.tv.settings", "com.android.tv.settings.accessories.AccessoriesActivity"),
            Intent(Settings.ACTION_WIRELESS_SETTINGS)
        ),
        "This TV doesn't expose a Bluetooth settings screen to other apps."
    )

    fun openVpnSettings(): Result<Unit> = launchFirst(
        listOf(Intent("android.net.vpn.SETTINGS"), Intent(Settings.ACTION_WIRELESS_SETTINGS)),
        "This TV doesn't expose a VPN settings screen."
    )

    fun openAndroidSystemSettings(): Result<Unit> = launchFirst(
        listOf(Intent(Settings.ACTION_SETTINGS)),
        "Android TV Settings could not be opened."
    )

    fun openDisplaySettings(): Result<Unit> = launchFirst(
        listOf(Intent(Settings.ACTION_DISPLAY_SETTINGS), Intent(Settings.ACTION_SETTINGS)),
        "Display settings could not be opened."
    )

    fun openSoundSettings(): Result<Unit> = launchFirst(
        listOf(Intent(Settings.ACTION_SOUND_SETTINGS), Intent(Settings.ACTION_SETTINGS)),
        "Sound settings could not be opened."
    )

    fun openDateSettings(): Result<Unit> = launchFirst(
        listOf(Intent(Settings.ACTION_DATE_SETTINGS), Intent(Settings.ACTION_SETTINGS)),
        "Date & time settings could not be opened."
    )

    fun openAppsSettings(): Result<Unit> = launchFirst(
        listOf(Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS), Intent(Settings.ACTION_SETTINGS)),
        "Apps settings could not be opened."
    )

    fun openStorageSettings(): Result<Unit> = launchFirst(
        listOf(Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS), Intent(Settings.ACTION_SETTINGS)),
        "Storage settings could not be opened."
    )

    fun openDeveloperOptions(): Result<Unit> = launchFirst(
        listOf(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)),
        "Developer options aren't turned on. In TV Settings > Device Preferences > About, press OK on Build 7 times, then try again."
    )

    /**
     * The system "Home app" chooser. Tries Android's Home settings, then Default apps, then the
     * TV settings app's own Home screen page, then a plain Home chooser.
     */
    fun openDefaultHomeSelector(): Result<Unit> = launchFirst(
        listOf(
            Intent(Settings.ACTION_HOME_SETTINGS),
            Intent("android.settings.MANAGE_DEFAULT_APPS_SETTINGS"),
            Intent().setClassName("com.android.tv.settings", "com.android.tv.settings.device.apps.DefaultAppsActivity"),
            Intent.createChooser(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), "Choose your Home app")
        ),
        "This TV hides the Home app setting. Use the ADB command in Settings > Default Launcher."
    )

    fun openCastSettings(): Result<Unit> = launchFirst(
        listOf(Intent(Settings.ACTION_CAST_SETTINGS), Intent(Settings.ACTION_WIRELESS_SETTINGS)),
        "This TV doesn't expose a Cast settings screen."
    )

    /** The app's own system page (App info: force stop, disable, clear data, uninstall). */
    fun openAppDetails(packageName: String): Result<Unit> = launchFirst(
        listOf(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(Uri.parse("package:$packageName"))),
        "This TV doesn't show app details to other apps."
    )

    /** Android's own uninstall confirmation. System apps can't be uninstalled this way. */
    fun uninstall(packageName: String): Result<Unit> {
        val info = runCatching { context.packageManager.getApplicationInfo(packageName, 0) }.getOrNull()
        if (info != null && (info.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0 &&
            (info.flags and android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
        ) return Result.failure(IllegalStateException("This app came with the TV and can't be uninstalled. Use Disable App instead."))
        @Suppress("DEPRECATION")
        return launchFirst(
            listOf(
                Intent(Intent.ACTION_UNINSTALL_PACKAGE, Uri.parse("package:$packageName")),
                Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName"))
            ),
            "This TV didn't open the uninstall screen."
        )
    }

    fun openUsageAccessSettings(): Result<Unit> = launchFirst(
        listOf(
            Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS),
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(Uri.parse("package:${context.packageName}")),
            Intent(Settings.ACTION_SETTINGS)
        ),
        "This TV doesn't show the Usage Access screen. It can be granted with ADB: adb shell appops set ${context.packageName} GET_USAGE_STATS allow"
    )

    fun launchStockTvLauncherRecovery(): Result<Unit> {
        val candidates = listOf(
            "com.google.android.tvlauncher",
            "com.mitv.tvhome",
            "com.xiaomi.mitv.tvhome",
            "com.google.android.apps.tv.launcherx"
        )
        for (pkg in candidates) {
            val intent = context.packageManager.getLeanbackLaunchIntentForPackage(pkg)
                ?: context.packageManager.getLaunchIntentForPackage(pkg)
            if (intent != null) return launchFirst(listOf(intent), "Could not open $pkg.")
        }
        return Result.failure(IllegalStateException("No stock Android TV or PatchWall launcher was found."))
    }

    fun isDefaultLauncher(): Boolean = runCatching {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        @Suppress("DEPRECATION")
        val ri = context.packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
        ri?.activityInfo?.packageName == context.packageName
    }.getOrDefault(false)

    // ------------------------------------------------------------- status (read-only)

    fun wifiStatus(): String = runCatching {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork)
        when {
            caps == null -> "Not connected"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Connected"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Connected"
        }
    }.getOrDefault("Unknown")

    @SuppressLint("MissingPermission")
    fun bluetoothStatus(): String = runCatching {
        @Suppress("DEPRECATION")
        val adapter = BluetoothAdapter.getDefaultAdapter() ?: return@runCatching "Not available"
        if (adapter.isEnabled) "On" else "Off"
    }.getOrDefault("—")

    fun vpnActive(): Boolean = runCatching {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        cm.getNetworkCapabilities(cm.activeNetwork)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
    }.getOrDefault(false)

    // ------------------------------------------------------------- recents & memory

    fun hasUsageAccess(): Boolean = runCatching {
        val ops = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        @Suppress("DEPRECATION")
        val mode = ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        mode == AppOpsManager.MODE_ALLOWED
    }.getOrDefault(false)

    /** Apps used most recently (last 7 days), newest first. Needs Usage Access. Background thread. */
    fun recentApps(launchable: Set<String>, limit: Int = 12): List<RecentAppEntry> {
        if (!hasUsageAccess()) return emptyList()
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()
        val stats = runCatching {
            usm.queryUsageStats(UsageStatsManager.INTERVAL_BEST, now - 7L * 24 * 3600 * 1000, now)
        }.getOrNull().orEmpty()
        return stats
            .filter { it.packageName != context.packageName && it.packageName in launchable && it.lastTimeUsed > 0 }
            .groupBy { it.packageName }
            .map { (pkg, list) -> RecentAppEntry(pkg, list.maxOf { it.lastTimeUsed }) }
            .sortedByDescending { it.lastUsedMs }
            .take(limit)
    }

    fun ramInfo(): RamInfo {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        return RamInfo(usedBytes = (mi.totalMem - mi.availMem).coerceAtLeast(0L), totalBytes = mi.totalMem)
    }

    /** Frees the app's background processes. Android doesn't let a launcher force-stop apps. */
    fun closeBackgroundApp(packageName: String): Result<Unit> = runCatching {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        am.killBackgroundProcesses(packageName)
    }

    private fun launchFirst(intents: List<Intent>, failMessage: String): Result<Unit> {
        val pm = context.packageManager
        for (intent in intents) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (intent.resolveActivity(pm) != null) {
                val ok = runCatching { context.startActivity(intent) }.isSuccess
                if (ok) return Result.success(Unit)
            }
        }
        return Result.failure(IllegalStateException(failMessage))
    }

    @Suppress("unused")
    private val sdk = Build.VERSION.SDK_INT
}
