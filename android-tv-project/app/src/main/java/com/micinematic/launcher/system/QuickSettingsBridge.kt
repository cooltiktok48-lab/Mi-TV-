package com.micinematic.launcher.system

import android.content.Context
import android.content.Intent
import android.provider.Settings

class QuickSettingsBridge(private val context: Context) {

    fun openWifiSettings(): Result<Unit> = launchIntent(
        Intent(Settings.ACTION_WIFI_SETTINGS),
        "Wi-Fi settings screen is not exposed by this TV firmware."
    )

    fun openAndroidSystemSettings(): Result<Unit> = launchIntent(
        Intent(Settings.ACTION_SETTINGS),
        "Android System Settings could not be opened."
    )

    fun openDefaultHomeSelector(): Result<Unit> = launchIntent(
        Intent(Settings.ACTION_HOME_SETTINGS),
        "Default Home app settings are restricted on this Android TV build. Use ADB to switch the default launcher safely."
    )

    fun launchStockTvLauncherRecovery(): Result<Unit> {
        val candidates = listOf(
            "com.google.android.tvlauncher",
            "com.mitv.tvhome",
            "com.xiaomi.mitv.tvhome"
        )
        for (pkg in candidates) {
            val intent = context.packageManager.getLeanbackLaunchIntentForPackage(pkg)
                ?: context.packageManager.getLaunchIntentForPackage(pkg)
            if (intent != null) {
                return launchIntent(intent, "Could not launch stock launcher $pkg.")
            }
        }
        return Result.failure(IllegalStateException("No stock Android TV or Mi PatchWall launcher package was found."))
    }

    private fun launchIntent(intent: Intent, fallbackMessage: String): Result<Unit> = runCatching {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val resolved = intent.resolveActivity(context.packageManager)
            ?: error(fallbackMessage)
        context.startActivity(intent)
    }
}
