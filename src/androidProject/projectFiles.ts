import JSZip from 'jszip';

export interface AndroidProjectFile {
  path: string;
  language: 'kotlin' | 'xml' | 'yaml' | 'markdown' | 'properties';
  summary: string;
  content: string;
}

export const ANDROID_TV_PROJECT_FILES: AndroidProjectFile[] = [
  {
    path: 'settings.gradle.kts',
    language: 'kotlin',
    summary: 'Root Gradle settings and plugin repositories',
    content: `pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "MiCinematicLauncher"
include(":app")
`,
  },
  {
    path: 'build.gradle.kts',
    language: 'kotlin',
    summary: 'Root build configuration with AGP 8.5 and Kotlin 2.0',
    content: `plugins {
    id("com.android.application") version "8.5.2" apply false
    id("org.jetbrains.kotlin.android") version "2.0.20" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.20" apply false
    id("org.jetbrains.kotlin.plugin.serialization") version "2.0.20" apply false
}
`,
  },
  {
    path: 'gradle.properties',
    language: 'properties',
    summary: 'Gradle JVM and AndroidX build flags',
    content: `org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
android.useAndroidX=true
kotlin.code.style=official
android.nonTransitiveRClass=true
`,
  },
  {
    path: 'gradle/wrapper/gradle-wrapper.properties',
    language: 'properties',
    summary: 'Gradle 8.7 wrapper distribution descriptor',
    content: `distributionBase=GRADLE_USER_HOME
distributionPath=wrapper/dists
distributionUrl=https\\://services.gradle.org/distributions/gradle-8.7-bin.zip
networkTimeout=10000
validateDistributionUrl=true
zipStoreBase=GRADLE_USER_HOME
zipStorePath=wrapper/dists
`,
  },
  {
    path: 'app/build.gradle.kts',
    language: 'kotlin',
    summary: 'App module targeting Android 9 (API 28) through Android 14 (API 34) with Compose for TV, DataStore, WorkManager, and Coil',
    content: `plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "com.micinematic.launcher"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.micinematic.launcher"
        minSdk = 28 // Xiaomi / Mi Android TV 9 baseline
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0"
        vectorDrawables.useSupportLibrary = true
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            // Configure release signing via environment variables in CI or local keystore.properties
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.09.02"))
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.6")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    // Android TV Compose & Leanback compatibility
    implementation("androidx.tv:tv-foundation:1.0.0-alpha11")
    implementation("androidx.tv:tv-material:1.0.0-alpha10")
    implementation("androidx.leanback:leanback:1.0.0")

    // Persistence, Media, Background Daily Wallpaper Rotation, Image Loading
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    implementation("androidx.documentfile:documentfile:1.0.1")
    implementation("androidx.media:media:1.7.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.2")
}
`,
  },
  {
    path: 'app/src/main/AndroidManifest.xml',
    language: 'xml',
    summary: 'Android TV Home launcher intent filters, NotificationListenerService for live media sessions, and local storage permissions',
    content: `<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:tools="http://schemas.android.com/tools">

    <uses-feature android:name="android.software.leanback" android:required="false" />
    <uses-feature android:name="android.hardware.touchscreen" android:required="false" />
    <uses-feature android:name="android.hardware.microphone" android:required="false" />

    <!-- Local wallpaper & custom icon reading across API 28 (Android 9) and API 33+ -->
    <uses-permission android:name="android.permission.READ_EXTERNAL_STORAGE" android:maxSdkVersion="32" />
    <uses-permission android:name="android.permission.READ_MEDIA_IMAGES" />
    <uses-permission android:name="android.permission.RECORD_AUDIO" />
    <uses-permission android:name="android.permission.QUERY_ALL_PACKAGES"
        tools:ignore="QueryAllPackagesPermission" />

    <queries>
        <intent>
            <action android:name="android.intent.action.MAIN" />
            <category android:name="android.intent.category.LEANBACK_LAUNCHER" />
        </intent>
        <intent>
            <action android:name="android.intent.action.MAIN" />
            <category android:name="android.intent.category.LAUNCHER" />
        </intent>
    </queries>

    <application
        android:allowBackup="true"
        android:banner="@drawable/tv_banner"
        android:icon="@mipmap/ic_launcher"
        android:label="@string/app_name"
        android:supportsRtl="true"
        android:theme="@style/Theme.MiCinematicLauncher">

        <activity
            android:name=".MainActivity"
            android:configChanges="keyboard|keyboardHidden|navigation|screenSize|smallestScreenSize|screenLayout|orientation"
            android:exported="true"
            android:launchMode="singleTask"
            android:stateNotNeeded="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.HOME" />
                <category android:name="android.intent.category.DEFAULT" />
                <category android:name="android.intent.category.LEANBACK_LAUNCHER" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>

        <!-- Required by MediaSessionManager.getActiveSessions() for real TV music playback control -->
        <service
            android:name=".media.TvMediaNotificationListener"
            android:exported="true"
            android:label="@string/media_listener_label"
            android:permission="android.permission.BIND_NOTIFICATION_LISTENER_SERVICE">
            <intent-filter>
                <action android:name="android.service.notification.NotificationListenerService" />
            </intent-filter>
        </service>
    </application>
</manifest>
`,
  },
  {
    path: 'app/src/main/res/values/strings.xml',
    language: 'xml',
    summary: 'Application string resources',
    content: `<resources>
    <string name="app_name">MI CINEMATIC LAUNCHER</string>
    <string name="media_listener_label">Mi Cinematic Media Session Bridge</string>
</resources>
`,
  },
  {
    path: 'app/src/main/res/values/themes.xml',
    language: 'xml',
    summary: 'Dark fullscreen TV theme with no action bar',
    content: `<resources>
    <style name="Theme.MiCinematicLauncher" parent="android:Theme.Material.NoActionBar">
        <item name="android:windowBackground">#05070C</item>
        <item name="android:windowFullscreen">true</item>
        <item name="android:windowOverscan">true</item>
    </style>
</resources>
`,
  },
  {
    path: 'app/src/main/res/drawable/tv_banner.xml',
    language: 'xml',
    summary: '320x180 Android TV Leanback banner drawable',
    content: `<layer-list xmlns:android="http://schemas.android.com/apk/res/android">
    <item>
        <shape android:shape="rectangle">
            <gradient
                android:angle="135"
                android:startColor="#05070C"
                android:centerColor="#0F172A"
                android:endColor="#1D4ED8" />
            <corners android:radius="12dp" />
        </shape>
    </item>
</layer-list>
`,
  },
  {
    path: 'app/src/main/res/drawable/ic_launcher_background.xml',
    language: 'xml',
    summary: 'Adaptive icon dark cinematic gradient background',
    content: `<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">
    <gradient
        android:angle="135"
        android:startColor="#05070C"
        android:centerColor="#0F172A"
        android:endColor="#1E3A8A" />
</shape>
`,
  },
  {
    path: 'app/src/main/res/drawable/ic_launcher_foreground.xml',
    language: 'xml',
    summary: 'Adaptive icon vector foreground mark',
    content: `<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path
        android:fillColor="#FFFFFF"
        android:pathData="M34,36h8l12,18 12,-18h8v36h-8V50l-12,17 -12,-17v22h-8z" />
</vector>
`,
  },
  {
    path: 'app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml',
    language: 'xml',
    summary: 'Adaptive launcher icon definition for Android 8/9+ TV',
    content: `<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/ic_launcher_background" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
</adaptive-icon>
`,
  },
  {
    path: 'app/proguard-rules.pro',
    language: 'properties',
    summary: 'ProGuard / R8 keep rules for Kotlinx Serialization and Android TV services',
    content: `-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep class com.micinematic.launcher.data.** { *; }
-keep class com.micinematic.launcher.media.TvMediaNotificationListener { *; }
`,
  },
  {
    path: 'app/src/main/java/com/micinematic/launcher/data/AppDiscoveryRepository.kt',
    language: 'kotlin',
    summary: 'Real PackageManager TV app discovery, intent launching, and persistent local custom icon overrides',
    content: `package com.micinematic.launcher.data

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
`,
  },
  {
    path: 'app/src/main/java/com/micinematic/launcher/data/WallpaperRepository.kt',
    language: 'kotlin',
    summary: 'Local SAF wallpaper picker, 5 collections, persistent permissions, and WorkManager daily balanced rotation',
    content: `package com.micinematic.launcher.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.serialization.Serializable
import java.util.concurrent.TimeUnit

@Serializable
enum class WallpaperCollection {
    CINEMA, FAMILY, FESTIVAL, MUSIC, CUSTOM
}

@Serializable
data class LocalWallpaperEntry(
    val id: String,
    val uriString: String,
    val title: String,
    val collection: WallpaperCollection,
    val favorite: Boolean = false
)

class WallpaperRepository(private val context: Context) {

    fun persistUriReadPermission(uri: Uri): Result<Unit> = runCatching {
        context.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION
        )
    }

    fun importLocalFolder(treeUri: Uri, collection: WallpaperCollection): List<LocalWallpaperEntry> {
        persistUriReadPermission(treeUri)
        val root = DocumentFile.fromTreeUri(context, treeUri) ?: return emptyList()
        return root.listFiles()
            .filter { it.isFile && (it.type?.startsWith("image/") == true) }
            .map { doc ->
                LocalWallpaperEntry(
                    id = "local_\${doc.uri.toString().hashCode()}",
                    uriString = doc.uri.toString(),
                    title = doc.name?.substringBeforeLast('.') ?: "Local Wallpaper",
                    collection = collection
                )
            }
    }

    fun pickBalancedNextWallpaper(
        allWallpapers: List<LocalWallpaperEntry>,
        enabledCollections: Set<WallpaperCollection>,
        currentId: String?,
        lastCategoryIndex: Int
    ): Pair<LocalWallpaperEntry?, Int> {
        val eligibleCategories = enabledCollections.filter { cat ->
            allWallpapers.any { it.collection == cat }
        }
        if (eligibleCategories.isEmpty()) return null to 0

        val nextCatIdx = (lastCategoryIndex + 1) % eligibleCategories.size
        val targetCategory = eligibleCategories[nextCatIdx]
        val candidates = allWallpapers.filter { it.collection == targetCategory && it.id != currentId }
            .ifEmpty { allWallpapers.filter { it.collection == targetCategory } }
        return candidates.randomOrNull() to nextCatIdx
    }

    fun scheduleAutomaticRotation(intervalHours: Long) {
        val wm = WorkManager.getInstance(context)
        if (intervalHours <= 0L) {
            wm.cancelUniqueWork(WORK_NAME)
            return
        }
        val request = PeriodicWorkRequestBuilder<DailyWallpaperWorker>(
            intervalHours.coerceAtLeast(1L),
            TimeUnit.HOURS
        ).build()
        wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    companion object {
        private const val WORK_NAME = "mi_cinematic_daily_wallpaper_rotation"
    }
}

class DailyWallpaperWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val store = ProfileStore(applicationContext)
        val repo = WallpaperRepository(applicationContext)
        val state = store.readSnapshot()
        val activeProfile = state.activeProfile()
        val (nextWp, nextCatIdx) = repo.pickBalancedNextWallpaper(
            allWallpapers = state.wallpapers,
            enabledCollections = activeProfile.rotationCollections,
            currentId = activeProfile.activeWallpaperId,
            lastCategoryIndex = activeProfile.lastRotationCategoryIndex
        )
        if (nextWp != null) {
            store.updateActiveProfile {
                copy(
                    activeWallpaperId = nextWp.id,
                    lastRotationCategoryIndex = nextCatIdx,
                    lastRotatedAtEpochMs = System.currentTimeMillis()
                )
            }
        }
        return Result.success()
    }
}
`,
  },
  {
    path: 'app/src/main/java/com/micinematic/launcher/data/ProfileStore.kt',
    language: 'kotlin',
    summary: 'DataStore multi-profile persistent storage for favorites, custom icons, folders, clock, depth, screensaver, and watchlist',
    content: `package com.micinematic.launcher.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.launcherDataStore by preferencesDataStore(name = "mi_cinematic_profiles")

@Serializable
data class DynamicClockConfig(
    val visible: Boolean = true,
    val sizeScale: Float = 1.0f,
    val anchor: String = "AUTO", // AUTO, TOP_RIGHT, TOP_LEFT, TOP_CENTER, MIDDLE_RIGHT
    val glassAlpha: Float = 0.36f,
    val blurRadiusDp: Float = 20f,
    val borderAlpha: Float = 0.16f,
    val cornerRadiusDp: Float = 28f,
    val shadowAlpha: Float = 0.55f,
    val glowAlpha: Float = 0.25f,
    val animationStyle: String = "SLIDE",
    val depthCoupled: Boolean = true
)

@Serializable
data class WatchlistRecord(
    val id: String,
    val title: String,
    val packageName: String,
    val deepLinkUri: String? = null,
    val availability: String = "UNKNOWN" // INCLUDED, RENT, BUY, UNKNOWN
)

@Serializable
data class FolderRecord(
    val id: String,
    val name: String,
    val packages: List<String> = emptyList()
)

@Serializable
data class LauncherProfileConfig(
    val id: String = "default",
    val name: String = "Living Room",
    val favoritePackages: List<String> = emptyList(),
    val hiddenPackages: Set<String> = emptySet(),
    val customLabels: Map<String, String> = emptyMap(),
    val folders: List<FolderRecord> = emptyList(),
    val watchlist: List<WatchlistRecord> = emptyList(),
    val activeWallpaperId: String? = null,
    val rotationHours: Long = 24L,
    val rotationCollections: Set<WallpaperCollection> = WallpaperCollection.entries.toSet(),
    val lastRotationCategoryIndex: Int = 0,
    val lastRotatedAtEpochMs: Long = 0L,
    val wallpaperBlurDp: Float = 0f,
    val depthEnabled: Boolean = true,
    val depthIntensity: Float = 0.45f,
    val screensaverTimeoutSec: Int = 180,
    val showMusicWidget: Boolean = true,
    val showAppLabels: Boolean = true,
    val iconSizeDp: Int = 72,
    val clock: DynamicClockConfig = DynamicClockConfig(),
    val micOffMode: Boolean = false,
    val voiceSpeechRate: Float = 1.0f,
    val searchHistory: List<String> = emptyList()
)

@Serializable
data class PersistedLauncherState(
    val activeProfileId: String = "default",
    val profiles: List<LauncherProfileConfig> = listOf(LauncherProfileConfig()),
    val wallpapers: List<LocalWallpaperEntry> = emptyList()
) {
    fun activeProfile(): LauncherProfileConfig =
        profiles.firstOrNull { it.id == activeProfileId } ?: profiles.first()
}

class ProfileStore(private val context: Context) {
    private val key = stringPreferencesKey("launcher_state_json")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    val stateFlow: Flow<PersistedLauncherState> = context.launcherDataStore.data.map { prefs ->
        prefs[key]?.let { raw ->
            runCatching { json.decodeFromString<PersistedLauncherState>(raw) }.getOrNull()
        } ?: PersistedLauncherState()
    }

    suspend fun readSnapshot(): PersistedLauncherState = stateFlow.first()

    suspend fun save(state: PersistedLauncherState) {
        context.launcherDataStore.edit { it[key] = json.encodeToString(state) }
    }

    suspend fun updateActiveProfile(transform: LauncherProfileConfig.() -> LauncherProfileConfig) {
        val current = readSnapshot()
        val updated = current.copy(
            profiles = current.profiles.map {
                if (it.id == current.activeProfileId) it.transform() else it
            }
        )
        save(updated)
    }
}
`,
  },
  {
    path: 'app/src/main/java/com/micinematic/launcher/media/TvMediaNotificationListener.kt',
    language: 'kotlin',
    summary: 'Real Android NotificationListenerService required by MediaSessionManager to observe TV music apps',
    content: `package com.micinematic.launcher.media

import android.service.notification.NotificationListenerService

/**
 * Bound by Android system when the user grants Notification Access.
 * Enables MediaSessionManager.getActiveSessions(ComponentName) on Android 9+ TV devices
 * so Mi Cinematic Launcher can display real album art, metadata, playback state, and controls.
 */
class TvMediaNotificationListener : NotificationListenerService()
`,
  },
  {
    path: 'app/src/main/java/com/micinematic/launcher/media/TvMediaSessionBridge.kt',
    language: 'kotlin',
    summary: 'Real Android MediaSessionManager bridge with permission detection, Settings intent, live metadata/artwork, and transport controls',
    content: `package com.micinematic.launcher.media

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ActiveMediaSnapshot(
    val permissionGranted: Boolean = false,
    val hasActiveSession: Boolean = false,
    val sourcePackage: String? = null,
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val artwork: Bitmap? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val canSeek: Boolean = false,
    val statusExplanation: String = ""
)

class TvMediaSessionBridge(private val context: Context) {

    private val componentName = ComponentName(context, TvMediaNotificationListener::class.java)
    private val mediaSessionManager =
        context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager

    private var activeController: MediaController? = null
    private val _snapshot = MutableStateFlow(ActiveMediaSnapshot())
    val snapshot: StateFlow<ActiveMediaSnapshot> = _snapshot.asStateFlow()

    private val controllerCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = pushControllerState()
        override fun onPlaybackStateChanged(state: PlaybackState?) = pushControllerState()
    }

    private val sessionsChangedListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            bindBestController(controllers.orEmpty())
        }

    fun isNotificationListenerEnabled(): Boolean {
        val flat = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        return flat.contains(componentName.flattenToString()) ||
            flat.contains(context.packageName)
    }

    fun openNotificationAccessSettings(): Result<Unit> = runCatching {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun startObserving() {
        if (!isNotificationListenerEnabled()) {
            _snapshot.value = ActiveMediaSnapshot(
                permissionGranted = false,
                statusExplanation = "Enable Notification Access for MI CINEMATIC LAUNCHER in Android TV Settings so the launcher can read active sessions from Spotify, YouTube Music, or Plexamp."
            )
            return
        }
        runCatching {
            val sessions = mediaSessionManager.getActiveSessions(componentName)
            bindBestController(sessions)
            mediaSessionManager.addOnActiveSessionsChangedListener(sessionsChangedListener, componentName)
        }.onFailure { err ->
            _snapshot.value = ActiveMediaSnapshot(
                permissionGranted = false,
                statusExplanation = "Android TV firmware denied MediaSession access: \${err.message ?: "SecurityException"}"
            )
        }
    }

    fun stopObserving() {
        runCatching { mediaSessionManager.removeOnActiveSessionsChangedListener(sessionsChangedListener) }
        activeController?.unregisterCallback(controllerCallback)
        activeController = null
    }

    private fun bindBestController(controllers: List<MediaController>) {
        activeController?.unregisterCallback(controllerCallback)
        val chosen = controllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: controllers.firstOrNull()

        activeController = chosen
        if (chosen == null) {
            _snapshot.value = ActiveMediaSnapshot(
                permissionGranted = true,
                hasActiveSession = false,
                statusExplanation = "No active music session detected. Start playback in Spotify, YouTube Music, or another Android TV media app."
            )
            return
        }
        chosen.registerCallback(controllerCallback)
        pushControllerState()
    }

    private fun pushControllerState() {
        val controller = activeController ?: return
        val meta = controller.metadata
        val state = controller.playbackState
        val actions = state?.actions ?: 0L
        _snapshot.value = ActiveMediaSnapshot(
            permissionGranted = true,
            hasActiveSession = true,
            sourcePackage = controller.packageName,
            title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty().ifBlank { "Untitled Track" },
            artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty(),
            album = meta?.getString(MediaMetadata.METADATA_KEY_ALBUM).orEmpty(),
            artwork = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART),
            isPlaying = state?.state == PlaybackState.STATE_PLAYING,
            positionMs = state?.position ?: 0L,
            durationMs = meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L,
            canSeek = (actions and PlaybackState.ACTION_SEEK_TO) != 0L,
            statusExplanation = ""
        )
    }

    fun togglePlayPause() {
        val c = activeController ?: return
        if (c.playbackState?.state == PlaybackState.STATE_PLAYING) c.transportControls.pause()
        else c.transportControls.play()
    }

    fun skipNext() { activeController?.transportControls?.skipToNext() }
    fun skipPrevious() { activeController?.transportControls?.skipToPrevious() }
    fun seekTo(positionMs: Long) { activeController?.transportControls?.seekTo(positionMs) }
}
`,
  },
  {
    path: 'app/src/main/java/com/micinematic/launcher/system/QuickSettingsBridge.kt',
    language: 'kotlin',
    summary: 'Supported Wi-Fi, Android System Settings, and Default Home recovery intents (explicitly no Bluetooth shortcut)',
    content: `package com.micinematic.launcher.system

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
`,
  },
  {
    path: 'app/src/main/java/com/micinematic/launcher/voice/TvVoiceController.kt',
    language: 'kotlin',
    summary: 'Real Android SpeechRecognizer & TextToSpeech voice assistant with strict microphone privacy control',
    content: `package com.micinematic.launcher.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.core.content.ContextCompat
import java.util.Locale

class TvVoiceController(
    private val context: Context,
    private val onPartialResult: (String) -> Unit,
    private val onFinalResult: (String) -> Unit,
    private val onStateChanged: (listening: Boolean, error: String?) -> Unit
) {
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var micOffMode: Boolean = false

    init {
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.getDefault()
            }
        }
    }

    fun setMicOffMode(disabled: Boolean) {
        micOffMode = disabled
        if (disabled) stopListening()
    }

    fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun startListening() {
        if (micOffMode) {
            onStateChanged(false, "Microphone privacy mode is active. Disable Mic Off in Voice settings to use voice commands.")
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onStateChanged(false, "On-device SpeechRecognizer service is not installed on this Android TV.")
            return
        }
        if (!hasMicPermission()) {
            onStateChanged(false, "Microphone permission (RECORD_AUDIO) is required before listening.")
            return
        }

        stopListening()
        recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) = onStateChanged(true, null)
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() = onStateChanged(false, null)
                override fun onError(error: Int) =
                    onStateChanged(false, "Voice recognition error code $error. Verify TV remote microphone pairing.")
                override fun onResults(results: Bundle?) {
                    val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                    onStateChanged(false, null)
                    if (spoken.isNotBlank()) onFinalResult(spoken)
                }
                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                    if (partial.isNotBlank()) onPartialResult(partial)
                }
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            }
            startListening(intent)
        }
    }

    fun stopListening() {
        recognizer?.stopListening()
        recognizer?.destroy()
        recognizer = null
        onStateChanged(false, null)
    }

    fun speak(message: String, speechRate: Float) {
        tts?.setSpeechRate(speechRate.coerceIn(0.7f, 1.4f))
        tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "mi_voice_reply")
    }

    fun release() {
        stopListening()
        tts?.shutdown()
    }
}
`,
  },
  {
    path: 'app/src/main/java/com/micinematic/launcher/MainActivity.kt',
    language: 'kotlin',
    summary: 'Main Android TV Activity handling Home launch, D-pad key interception, idle screensaver timeout, and SAF pickers',
    content: `package com.micinematic.launcher

import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.lifecycleScope
import com.micinematic.launcher.data.AppDiscoveryRepository
import com.micinematic.launcher.data.LocalWallpaperEntry
import com.micinematic.launcher.data.ProfileStore
import com.micinematic.launcher.data.WallpaperCollection
import com.micinematic.launcher.data.WallpaperRepository
import com.micinematic.launcher.media.TvMediaSessionBridge
import com.micinematic.launcher.system.QuickSettingsBridge
import com.micinematic.launcher.ui.LauncherRootScreen
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var profileStore: ProfileStore
    private lateinit var appRepo: AppDiscoveryRepository
    private lateinit var wallpaperRepo: WallpaperRepository
    private lateinit var mediaBridge: TvMediaSessionBridge
    private lateinit var quickSettings: QuickSettingsBridge

    private val lastInteractionMs = mutableLongStateOf(System.currentTimeMillis())
    private val screensaverActive = mutableStateOf(false)
    private var pendingIconPackage: String? = null
    private var pendingWallpaperCollection: WallpaperCollection = WallpaperCollection.CUSTOM

    private val pickWallpaperLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri != null) {
                wallpaperRepo.persistUriReadPermission(uri)
                lifecycleScope.launch {
                    val state = profileStore.readSnapshot()
                    val entry = LocalWallpaperEntry(
                        id = "wp_\${System.currentTimeMillis()}",
                        uriString = uri.toString(),
                        title = uri.lastPathSegment?.substringAfterLast('/') ?: "Local Photo",
                        collection = pendingWallpaperCollection
                    )
                    profileStore.save(
                        state.copy(
                            wallpapers = state.wallpapers + entry,
                            profiles = state.profiles.map {
                                if (it.id == state.activeProfileId) it.copy(activeWallpaperId = entry.id) else it
                            }
                        )
                    )
                }
            }
        }

    private val pickCustomIconLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            val pkg = pendingIconPackage ?: return@registerForActivityResult
            if (uri != null) {
                appRepo.saveCustomIconFromUri(pkg, uri)
            }
            pendingIconPackage = null
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        profileStore = ProfileStore(this)
        appRepo = AppDiscoveryRepository(this)
        wallpaperRepo = WallpaperRepository(this)
        mediaBridge = TvMediaSessionBridge(this)
        quickSettings = QuickSettingsBridge(this)

        setContent {
            LauncherRootScreen(
                profileStore = profileStore,
                appRepo = appRepo,
                wallpaperRepo = wallpaperRepo,
                mediaBridge = mediaBridge,
                quickSettings = quickSettings,
                lastInteractionMs = lastInteractionMs.longValue,
                screensaverActive = screensaverActive.value,
                onEnterScreensaver = { screensaverActive.value = true },
                onExitScreensaver = {
                    screensaverActive.value = false
                    lastInteractionMs.longValue = System.currentTimeMillis()
                },
                onPickLocalWallpaper = { collection ->
                    pendingWallpaperCollection = collection
                    pickWallpaperLauncher.launch(arrayOf("image/*"))
                },
                onPickCustomAppIcon = { pkg ->
                    pendingIconPackage = pkg
                    pickCustomIconLauncher.launch(arrayOf("image/*"))
                }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        mediaBridge.startObserving()
        lastInteractionMs.longValue = System.currentTimeMillis()
    }

    override fun onPause() {
        super.onPause()
        mediaBridge.stopObserving()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            lastInteractionMs.longValue = System.currentTimeMillis()
            if (screensaverActive.value) {
                screensaverActive.value = false
                return true // Consume wakeup key so user doesn't trigger accidental action
            }
        }
        return super.dispatchKeyEvent(event)
    }
}
`,
  },
  {
    path: 'app/src/main/java/com/micinematic/launcher/ui/LauncherRootScreen.kt',
    language: 'kotlin',
    summary: 'Interactive Jetpack Compose for TV Home, Dynamic Island 12h AM/PM Clock, 2.5D Parallax Backdrop, Idle Screensaver, Watchlist, App Drawer, Music Player, and Settings',
    content: `package com.micinematic.launcher.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.micinematic.launcher.data.*
import com.micinematic.launcher.media.TvMediaSessionBridge
import com.micinematic.launcher.system.QuickSettingsBridge
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class TvTab { HOME, WATCHLIST, APPS, SETTINGS }

@Composable
fun LauncherRootScreen(
    profileStore: ProfileStore,
    appRepo: AppDiscoveryRepository,
    wallpaperRepo: WallpaperRepository,
    mediaBridge: TvMediaSessionBridge,
    quickSettings: QuickSettingsBridge,
    lastInteractionMs: Long,
    screensaverActive: Boolean,
    onEnterScreensaver: () -> Unit,
    onExitScreensaver: () -> Unit,
    onPickLocalWallpaper: (WallpaperCollection) -> Unit,
    onPickCustomAppIcon: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val persistedState by profileStore.stateFlow.collectAsState(initial = PersistedLauncherState())
    val activeProfile = persistedState.activeProfile()
    val mediaState by mediaBridge.snapshot.collectAsState()
    var activeTab by remember { mutableStateOf(TvTab.HOME) }
    var showMusicPlayer by remember { mutableStateOf(false) }
    var focusedIndex by remember { mutableIntStateOf(0) }
    var formattedClock by remember { mutableStateOf(format12HourTime()) }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    val installedApps = remember(activeProfile.customLabels) {
        appRepo.discoverInstalledApps(activeProfile.customLabels)
    }

    LaunchedEffect(Unit) {
        while (true) {
            formattedClock = format12HourTime()
            delay(1000L)
        }
    }

    LaunchedEffect(lastInteractionMs, activeProfile.screensaverTimeoutSec, screensaverActive) {
        val timeout = activeProfile.screensaverTimeoutSec
        if (timeout > 0 && !screensaverActive) {
            delay(timeout * 1000L)
            if (System.currentTimeMillis() - lastInteractionMs >= timeout * 1000L) {
                onEnterScreensaver()
            }
        }
    }

    val activeWallpaper = persistedState.wallpapers.firstOrNull { it.id == activeProfile.activeWallpaperId }
        ?: persistedState.wallpapers.firstOrNull()

    val parallaxX by animateFloatAsState(
        targetValue = if (activeProfile.depthEnabled) (focusedIndex - 3) * -6f * activeProfile.depthIntensity else 0f,
        animationSpec = tween(durationMillis = 520),
        label = "parallaxX"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF05070C))
            .clickable(enabled = screensaverActive) { onExitScreensaver() }
    ) {
        if (activeWallpaper != null) {
            AsyncImage(
                model = activeWallpaper.uriString,
                contentDescription = activeWallpaper.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = if (activeProfile.depthEnabled) 1.06f else 1f
                        scaleY = if (activeProfile.depthEnabled) 1.06f else 1f
                        translationX = parallaxX
                    }
                    .blur(if (activeTab == TvTab.HOME) activeProfile.wallpaperBlurDp.dp else 12.dp)
            )
        }

        AnimatedVisibility(visible = !screensaverActive, enter = fadeIn(), exit = fadeOut()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0x7005070C), Color(0x1F05070C), Color(0xC805070C))
                        )
                    )
            )
        }

        AnimatedVisibility(visible = !screensaverActive && !showMusicPlayer, enter = fadeIn(tween(240)), exit = fadeOut(tween(360))) {
            Box(modifier = Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 32.dp)) {
                // Top Navigation Bar: Home · Watchlist · Apps · Settings
                Row(
                    modifier = Modifier.align(Alignment.TopStart),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TvTab.entries.forEach { tab ->
                        val selected = tab == activeTab
                        var focused by remember { mutableStateOf(false) }
                        Text(
                            text = tab.name.lowercase().replaceFirstChar { it.uppercase() },
                            color = if (selected || focused) Color.White else Color(0xB3CBD5E1),
                            fontSize = 18.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (focused) Color(0x443B82F6) else if (selected) Color(0x28FFFFFF) else Color.Transparent)
                                .border(1.dp, if (focused) Color.White else Color.Transparent, RoundedCornerShape(10.dp))
                                .onFocusChanged { focused = it.isFocused }
                                .focusable()
                                .clickable { activeTab = tab; statusBanner = null }
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }

                // Dynamic Island Frosted-Glass Clock Pill (12h AM/PM only, no date)
                if (activeProfile.clock.visible && activeTab == TvTab.HOME) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .clip(RoundedCornerShape(activeProfile.clock.cornerRadiusDp.dp))
                            .background(Color(0xFF0B101B).copy(alpha = activeProfile.clock.glassAlpha))
                            .border(1.dp, Color.White.copy(alpha = activeProfile.clock.borderAlpha), RoundedCornerShape(activeProfile.clock.cornerRadiusDp.dp))
                            .padding(horizontal = 22.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = formattedClock,
                            color = Color.White,
                            fontSize = (20f * activeProfile.clock.sizeScale).sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.6.sp
                        )
                    }
                }

                // HOME SCREEN
                if (activeTab == TvTab.HOME) {
                    Row(
                        modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        val favorites = installedApps.filter { it.packageName in activeProfile.favoritePackages }
                            .ifEmpty { installedApps.take(6) }

                        LazyRow(
                            modifier = Modifier.weight(1f, fill = false),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            itemsIndexed(favorites) { idx, app ->
                                AppTileCard(
                                    app = app,
                                    appRepo = appRepo,
                                    showLabel = activeProfile.showAppLabels,
                                    onFocused = { focusedIndex = idx },
                                    onClick = {
                                        appRepo.launchApp(app.packageName).onFailure {
                                            statusBanner = it.message
                                        }
                                    }
                                )
                            }
                        }

                        if (activeProfile.showMusicWidget) {
                            Spacer(modifier = Modifier.width(20.dp))
                            var musicFocused by remember { mutableStateOf(false) }
                            Column(
                                modifier = Modifier
                                    .width(300.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Color(0x780B101B))
                                    .border(1.dp, if (musicFocused) Color.White else Color(0x28FFFFFF), RoundedCornerShape(20.dp))
                                    .onFocusChanged { musicFocused = it.isFocused }
                                    .focusable()
                                    .clickable { showMusicPlayer = true }
                                    .padding(16.dp)
                            ) {
                                Text(
                                    text = if (mediaState.hasActiveSession) mediaState.title else "Music Player",
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (mediaState.hasActiveSession) mediaState.artist
                                    else mediaState.statusExplanation.ifBlank { "Open to configure Notification Access" },
                                    color = Color(0xB3CBD5E1),
                                    fontSize = 12.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // WATCHLIST SCREEN
                if (activeTab == TvTab.WATCHLIST) {
                    Column(modifier = Modifier.fillMaxSize().padding(top = 72.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Watchlist", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                        if (activeProfile.watchlist.isEmpty()) {
                            Text("No saved watchlist entries yet. Add supported items from installed apps.", color = Color(0xB3CBD5E1), fontSize = 14.sp)
                        } else {
                            activeProfile.watchlist.forEach { item ->
                                TvActionButton("\${item.title} · \${item.availability}") {
                                    appRepo.launchApp(item.packageName).onFailure { statusBanner = it.message }
                                }
                            }
                        }
                    }
                }

                // APPS DRAWER
                if (activeTab == TvTab.APPS) {
                    Column(modifier = Modifier.fillMaxSize().padding(top = 68.dp)) {
                        Text("Installed TV Applications (\${installedApps.size})", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(16.dp))
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(5),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            items(installedApps.filter { it.packageName !in activeProfile.hiddenPackages }) { app ->
                                AppTileCard(
                                    app = app,
                                    appRepo = appRepo,
                                    showLabel = true,
                                    onFocused = {},
                                    onClick = {
                                        appRepo.launchApp(app.packageName).onFailure { statusBanner = it.message }
                                    }
                                )
                            }
                        }
                    }
                }

                // SETTINGS SCREEN
                if (activeTab == TvTab.SETTINGS) {
                    Column(modifier = Modifier.fillMaxSize().padding(top = 68.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Launcher Settings · Profile: \${activeProfile.name}", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            TvActionButton("Pick Local Wallpaper") { onPickLocalWallpaper(WallpaperCollection.CUSTOM) }
                            TvActionButton("Toggle Clock (\${if (activeProfile.clock.visible) "On" else "Off"})") {
                                scope.launch { profileStore.updateActiveProfile { copy(clock = clock.copy(visible = !clock.visible)) } }
                            }
                            TvActionButton("Toggle 2.5D Depth (\${if (activeProfile.depthEnabled) "On" else "Off"})") {
                                scope.launch { profileStore.updateActiveProfile { copy(depthEnabled = !depthEnabled) } }
                            }
                            TvActionButton("Idle Screensaver Now") { onEnterScreensaver() }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            TvActionButton("Wi-Fi Settings") { quickSettings.openWifiSettings().onFailure { statusBanner = it.message } }
                            TvActionButton("Android Settings") { quickSettings.openAndroidSystemSettings().onFailure { statusBanner = it.message } }
                            TvActionButton("Media Notification Access") { mediaBridge.openNotificationAccessSettings().onFailure { statusBanner = it.message } }
                            TvActionButton("Stock Launcher Recovery") { quickSettings.launchStockTvLauncherRecovery().onFailure { statusBanner = it.message } }
                        }
                        if (installedApps.isNotEmpty()) {
                            TvActionButton("Customize First App Icon (\${installedApps.first().displayLabel})") {
                                onPickCustomAppIcon(installedApps.first().packageName)
                            }
                        }
                        statusBanner?.let { msg ->
                            Text(msg, color = Color(0xFF93C5FD), fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
                        }
                    }
                }
            }
        }

        // FULL-SCREEN MUSIC PLAYER OVERLAY
        if (showMusicPlayer && !screensaverActive) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xEA05070C))
                    .padding(48.dp)
            ) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = if (mediaState.hasActiveSession) mediaState.title else "No Active Music Session",
                        color = Color.White,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (mediaState.hasActiveSession) mediaState.artist else mediaState.statusExplanation,
                        color = Color(0xB3CBD5E1),
                        fontSize = 15.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        if (!mediaState.permissionGranted) {
                            TvActionButton("Grant Notification Access") { mediaBridge.openNotificationAccessSettings() }
                        } else if (mediaState.hasActiveSession) {
                            TvActionButton("Previous") { mediaBridge.skipPrevious() }
                            TvActionButton(if (mediaState.isPlaying) "Pause" else "Play") { mediaBridge.togglePlayPause() }
                            TvActionButton("Next") { mediaBridge.skipNext() }
                        }
                        TvActionButton("Close Player") { showMusicPlayer = false }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppTileCard(
    app: InstalledTvApp,
    appRepo: AppDiscoveryRepository,
    showLabel: Boolean,
    onFocused: () -> Unit,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val bitmap = remember(app.packageName, app.iconDrawable) {
        app.iconDrawable?.let { runCatching { appRepo.drawableToBitmap(it).asImageBitmap() }.getOrNull() }
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(124.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (focused) Color(0x881E3A8A) else Color(0x660B101B))
            .border(if (focused) 2.dp else 1.dp, if (focused) Color.White else Color(0x28FFFFFF), RoundedCornerShape(18.dp))
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .focusable()
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        if (app.customIconFilePath != null && File(app.customIconFilePath).exists()) {
            AsyncImage(
                model = File(app.customIconFilePath),
                contentDescription = app.displayLabel,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(56.dp).clip(RoundedCornerShape(14.dp))
            )
        } else if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = app.displayLabel,
                modifier = Modifier.size(56.dp).clip(RoundedCornerShape(14.dp))
            )
        }
        if (showLabel) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = app.displayLabel,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TvActionButton(label: String, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (focused) Color(0xFF2563EB) else Color(0x33FFFFFF))
            .border(1.dp, if (focused) Color.White else Color(0x2EFFFFFF), RoundedCornerShape(12.dp))
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp)
    ) {
        Text(text = label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

private fun format12HourTime(): String =
    SimpleDateFormat("h:mm a", Locale.US).format(Date())
`,
  },
  {
    path: '.github/workflows/build-apk.yml',
    language: 'yaml',
    summary: 'GitHub Actions CI workflow that compiles and publishes real Debug & Release APK artifacts',
    content: `name: Build Mi Cinematic Launcher APK

on:
  push:
    branches: [ main, master ]
  workflow_dispatch:

jobs:
  build-android-tv-apk:
    runs-on: ubuntu-latest
    steps:
      - name: Checkout repository
        uses: actions/checkout@v4

      - name: Set up JDK 17
        uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '17'

      - name: Set up Gradle
        uses: gradle/actions/setup-gradle@v3
        with:
          gradle-version: '8.7'

      - name: Build Debug APK
        run: gradle :app:assembleDebug --stacktrace

      - name: Build Release Unsigned APK
        run: gradle :app:assembleRelease --stacktrace

      - name: Upload Debug APK Artifact
        uses: actions/upload-artifact@v4
        with:
          name: mi-cinematic-launcher-debug-apk
          path: app/build/outputs/apk/debug/*.apk

      - name: Upload Release APK Artifact
        uses: actions/upload-artifact@v4
        with:
          name: mi-cinematic-launcher-release-apk
          path: app/build/outputs/apk/release/*.apk
`,
  },
  {
    path: 'README.md',
    language: 'markdown',
    summary: 'Complete build, GitHub Actions APK generation, USB Debugging/ADB install, and Xiaomi Mi TV default Home setup & recovery guide',
    content: `# MI CINEMATIC LAUNCHER — Android TV (API 28+ / Xiaomi Mi TV)

## 1. Build Real APK (Android Studio or GitHub Actions)
- **Android Studio**: Open this folder in Android Studio Jellyfish/Koala+, wait for Gradle sync, and select **Build -> Build Bundle(s) / APK(s) -> Build APK(s)**.
- **GitHub Actions (Zero Local Setup)**: Push this folder to a GitHub repository. The included \`.github/workflows/build-apk.yml\` workflow compiles and publishes \`mi-cinematic-launcher-debug-apk\` and \`mi-cinematic-launcher-release-apk\` under **Actions -> Artifacts**.

## 2. Install on Xiaomi / Mi Android TV via ADB (USB Debugging)
1. On your Mi TV: **Settings -> Device Preferences -> About -> Build** (press OK 7 times to enable Developer Options).
2. Go to **Developer Options -> Enable USB Debugging**.
3. Note your TV's IP address under **Settings -> Network & Internet**.
4. From your computer terminal:
\`\`\`bash
adb connect <MI_TV_IP>:5555
adb install -r app-debug.apk
\`\`\`

## 3. Set as Default Home Launcher (With Safe Recovery)
Standard Android TV method:
\`\`\`bash
adb shell cmd package set-home-activity com.micinematic.launcher/.MainActivity
\`\`\`
If Mi TV Android 9 firmware overrides the default launcher back to PatchWall / Google TV Home, keep the original launcher installed (never uninstall it!) and only disable it if needed:
\`\`\`bash
# Safe temporary switch (recoverable anytime)
adb shell pm disable-user --user 0 com.google.android.tvlauncher
# Recovery command to restore stock launcher immediately:
adb shell pm enable com.google.android.tvlauncher
\`\`\`

## 4. Enable Notification Access for Live Music Player Control
On Mi TV, grant notification listener access either inside **Launcher Settings -> Music -> Open Notification Access** or via ADB:
\`\`\`bash
adb shell cmd notification allow_listener com.micinematic.launcher/com.micinematic.launcher.media.TvMediaNotificationListener
\`\`\`
`,
  },
];

export async function downloadAndroidTvProjectZip(): Promise<void> {
  const zip = new JSZip();
  for (const file of ANDROID_TV_PROJECT_FILES) {
    zip.file(file.path, file.content);
  }
  const blob = await zip.generateAsync({ type: 'blob' });
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = 'mi-cinematic-launcher-android-tv.zip';
  document.body.appendChild(a);
  a.click();
  document.body.removeChild(a);
  URL.revokeObjectURL(url);
}
