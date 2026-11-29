# MI CINEMATIC LAUNCHER — Android TV (API 28+ / Xiaomi Mi TV)

## 1. Build Real APK (Android Studio or GitHub Actions)
- **Android Studio**: Open this folder in Android Studio Jellyfish/Koala+, wait for Gradle sync, and select **Build -> Build Bundle(s) / APK(s) -> Build APK(s)**.
- **GitHub Actions (Zero Local Setup)**: Push this folder to a GitHub repository. The included `.github/workflows/build-apk.yml` workflow compiles and publishes `mi-cinematic-launcher-debug-apk` and `mi-cinematic-launcher-release-apk` under **Actions -> Artifacts**.

## 2. Install on Xiaomi / Mi Android TV via ADB (USB Debugging)
1. On your Mi TV: **Settings -> Device Preferences -> About -> Build** (press OK 7 times to enable Developer Options).
2. Go to **Developer Options -> Enable USB Debugging**.
3. Note your TV's IP address under **Settings -> Network & Internet**.
4. From your computer terminal:
```bash
adb connect <MI_TV_IP>:5555
adb install -r app-debug.apk
```

## 3. Set as Default Home Launcher (With Safe Recovery)
Standard Android TV method:
```bash
adb shell cmd package set-home-activity com.micinematic.launcher/.MainActivity
```
If Mi TV Android 9 firmware overrides the default launcher back to PatchWall / Google TV Home, keep the original launcher installed (never uninstall it!) and only disable it if needed:
```bash
# Safe temporary switch (recoverable anytime)
adb shell pm disable-user --user 0 com.google.android.tvlauncher
# Recovery command to restore stock launcher immediately:
adb shell pm enable com.google.android.tvlauncher
```

## 4. Enable Notification Access for Live Music Player Control
On Mi TV, grant notification listener access either inside **Launcher Settings -> Music -> Open Notification Access** or via ADB:
```bash
adb shell cmd notification allow_listener com.micinematic.launcher/com.micinematic.launcher.media.TvMediaNotificationListener
```
