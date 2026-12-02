package com.micinematic.launcher.data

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

private val Context.launcherDataStore by preferencesDataStore(name = "mi_cinematic_profiles_v4")

fun defaultBundledWallpapers(): List<LocalWallpaperEntry> = listOf(
    LocalWallpaperEntry(
        id = "builtin_shri_ram_sita",
        uriString = "file:///android_asset/wallpapers/wallpaper_shri_ram_sita.jpg",
        title = "॥ श्री राम ॥ · Ram & Sita Sunset",
        collection = WallpaperCollection.CINEMA,
        favorite = true,
        accentHex = 0xFFD97706L, // Golden Sunset Amber
        clockAnchor = "AUTO"
    ),
    LocalWallpaperEntry(
        id = "builtin_ramayana_epic",
        uriString = "file:///android_asset/wallpapers/wallpaper_ramayana_epic.jpg",
        title = "Ramayana Sunrise Crest",
        collection = WallpaperCollection.CINEMA,
        favorite = true,
        accentHex = 0xFFD97706L,
        clockAnchor = "AUTO"
    ),
    LocalWallpaperEntry(
        id = "builtin_doomsday_epic",
        uriString = "file:///android_asset/wallpapers/wallpaper_doomsday_epic.jpg",
        title = "Doomsday Cosmic Horizon",
        collection = WallpaperCollection.CINEMA,
        favorite = true,
        accentHex = 0xFF10B981L,
        clockAnchor = "AUTO"
    ),
    LocalWallpaperEntry(
        id = "builtin_cinema_noir",
        uriString = "file:///android_asset/wallpapers/wallpaper_cinema_noir.jpg",
        title = "Midnight Fjord Pavilion",
        collection = WallpaperCollection.CINEMA,
        favorite = true,
        accentHex = 0xFF3B82F6L,
        clockAnchor = "AUTO"
    ),
    LocalWallpaperEntry(
        id = "builtin_alpine_dusk",
        uriString = "file:///android_asset/wallpapers/wallpaper_alpine_dusk.jpg",
        title = "Obsidian Alpine Reflection",
        collection = WallpaperCollection.CINEMA,
        favorite = true,
        accentHex = 0xFF0EA5E9L,
        clockAnchor = "AUTO"
    ),
    LocalWallpaperEntry(
        id = "builtin_festival_lanterns",
        uriString = "file:///android_asset/wallpapers/wallpaper_festival_lanterns.jpg",
        title = "Heritage Courtyard Lanterns",
        collection = WallpaperCollection.FESTIVAL,
        favorite = false,
        accentHex = 0xFFF59E0BL,
        clockAnchor = "AUTO"
    ),
    LocalWallpaperEntry(
        id = "builtin_music_vinyl",
        uriString = "file:///android_asset/wallpapers/wallpaper_music_vinyl.jpg",
        title = "Sapphire Vinyl Studio",
        collection = WallpaperCollection.MUSIC,
        favorite = true,
        accentHex = 0xFF6366F1L,
        clockAnchor = "AUTO"
    ),
    LocalWallpaperEntry(
        id = "builtin_family_golden",
        uriString = "file:///android_asset/wallpapers/wallpaper_family_golden.jpg",
        title = "Twilight Shoreline Walk",
        collection = WallpaperCollection.FAMILY,
        favorite = false,
        accentHex = 0xFFEC4899L,
        clockAnchor = "AUTO"
    )
)

@Serializable
data class DynamicClockConfig(
    val visible: Boolean = true,
    val style: String = "GLASS_PILL", // GLASS_PILL (compact frosted 12-hour pill) or IPHONE_DEPTH (large clock behind the subject)
    val sizeScale: Float = 1.0f,
    val anchor: String = "TOP_RIGHT", // TOP_RIGHT (in the top bar), AUTO (subject-aware), DEPTH_CENTER, TOP_LEFT, MIDDLE_RIGHT
    val glassAlpha: Float = 0.52f,
    val borderAlpha: Float = 0.22f,
    val cornerRadiusDp: Float = 28f,
    val glowAlpha: Float = 0.32f,
    val fontWeightStyle: String = "BOLD", // ULTRA_THIN, LIGHT, MEDIUM, BOLD (iPhone lock screen look)
    val animationStyle: String = "CROSSFADE",
    val depthCoupled: Boolean = true
)

@Serializable
data class WatchlistRecord(
    val id: String,
    val title: String,
    val packageName: String,
    val appName: String = "",
    val availability: String = "INCLUDED",
    val watched: Boolean = false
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
    val accentHex: Long = 0xFF38BDF8L,
    val autoThemeFromWallpaper: Boolean = true,
    val glassAlpha: Float = 0.58f,
    val borderAlpha: Float = 0.22f,
    val animationsEnabled: Boolean = true,
    val favoritePackages: List<String> = emptyList(),
    val hiddenPackages: Set<String> = emptySet(),
    val customLabels: Map<String, String> = emptyMap(),
    val customIconPresets: Map<String, String> = emptyMap(),
    val recentPackages: List<String> = emptyList(),
    val folders: List<FolderRecord> = emptyList(),
    val watchlist: List<WatchlistRecord> = emptyList(),
    val activeWallpaperId: String = "builtin_shri_ram_sita",
    val rotationHours: Long = 24L,
    val rotationCollections: Set<WallpaperCollection> = WallpaperCollection.entries.toSet(),
    val lastRotationCategoryIndex: Int = 0,
    val lastRotatedAtEpochMs: Long = 0L,
    val wallpaperBlurDp: Float = 0f,
    val wallpaperDimAlpha: Float = 0.14f,
    val depthEnabled: Boolean = true,
    val depthIntensity: Float = 0.65f,
    val screensaverTimeoutSec: Int = 180,
    val showMusicWidget: Boolean = true,
    val showAppLabels: Boolean = true,
    val appLabelMode: String = "ALWAYS",
    val iconShapeStyle: String = "TVOS_SQUIRCLE", // TVOS_SQUIRCLE (Photo 3 & 4 3D Frosted Glass Squircle), TVOS_WIDE, CLASSIC_GLASS
    val tvOsGlossSheen: Boolean = true,
    val iconSizeDp: Int = 78,
    val drawerColumns: Int = 6,
    val drawerSort: String = "ALPHABETICAL",
    val clock: DynamicClockConfig = DynamicClockConfig(),
    val micOffMode: Boolean = false,
    val voiceLanguage: String = "MULTILINGUAL",
    val voiceSpeechRate: Float = 1.0f,
    val confirmVoiceActions: Boolean = true,
    val saveSearchHistory: Boolean = false,
    val searchHistory: List<String> = emptyList(),
    // ---- Phase 2: iPhone "liquid glass" Home ----
    /** Home / All Apps icon size in dp (Small 52, Medium 64, Large 80; any value 40..104). */
    val homeIconDp: Int = 60,
    /** Icons per row in All Apps and how many dock icons show before the dock scrolls. */
    val appsPerRow: Int = 7,
    /** Thickness of the glass dock's outline in dp (0 = no outline). */
    val dockOutlineDp: Float = 1f,
    /** Thin colored line under each dock icon. */
    val showIconUnderline: Boolean = true,
    /** Label under icons: FOCUSED (only the selected app), ALWAYS, NEVER. */
    val homeLabelMode: String = "FOCUSED",
    /** ZOOM, FADE, SLIDE_UP, NONE */
    val openAnimation: String = "ZOOM",
    /** Package of an ADW/Nova-compatible icon pack; empty = apps' own icons. */
    val iconPackPackage: String = "",
    val miniPlayerVisible: Boolean = true,
    /** SMALL, MEDIUM, LARGE */
    val miniPlayerSize: String = "SMALL",
    /** LEFT, RIGHT */
    val miniPlayerPosition: String = "RIGHT",
    /** DARK, LIGHT */
    val themeMode: String = "DARK",
    val statusBarVisible: Boolean = true,
    /** 0.8 small, 1.0 medium, 1.25 large */
    val statusBarScale: Float = 1.0f,
    // ---- Phase 3: tvOS-launcher look ----
    /** TVOS (app icon on its own colour, 5:3 tile) or BANNER (the app's TV banner). */
    val tileStyle: String = "TVOS",
    /** Tile width in dp; height is always 3/5 of it (5:3 like the reference). */
    val tileWidthDp: Int = 154,
    /** Extra vertical space between rows in dp. */
    val rowGapDp: Int = 14,
    /** 0 Square, 1 Small, 2 Default, 3 Large, 4 Round */
    val tileCornerIndex: Int = 2,
    /** White outline around the dock glass. */
    val dockOutline: Boolean = true,
    /** 0 Thin, 1 Default, 2 Thick */
    val outlineWidthIndex: Int = 0,
    /** LIQUID (crisp blurred wallpaper + rim) or FROSTED (soft milky blur). */
    val glassStyle: String = "LIQUID",
    /** FULL (folder opens full screen) or WINDOW (a glass window over Home). */
    val folderStyle: String = "WINDOW",
    /** FAST, NORMAL, SLOW */
    val openSpeed: String = "NORMAL",
    /** Show app grid rows under the dock on Home (all apps, like the reference). */
    val homeShowAllApps: Boolean = true,
    // status bar
    val statusStyle: String = "FULL",
    val statusShowWifi: Boolean = true,
    val statusShowBluetooth: Boolean = false,
    val statusShowSettings: Boolean = true,
    val statusShowWeather: Boolean = true,
    val statusShowAvatar: Boolean = true,
    // weather (Open-Meteo, only after the user picks a place)
    val weatherPlace: String = "",
    val weatherLat: Double = 0.0,
    val weatherLon: Double = 0.0,
    val weatherFahrenheit: Boolean = false,
    // widgets above the dock
    val showWidgets: Boolean = true,
    /** Ordered widget ids: WEATHER, SUN_TIMES, NOW_PLAYING */
    val widgets: List<String> = listOf("WEATHER", "SUN_TIMES"),
    // appearance
    /** DARK, LIGHT, AUTO (light from sunrise to sunset, needs a weather place) */
    val settingsBackground: String = "GLASS",
    val interfaceSounds: Boolean = false,
    /** Emoji shown as the profile picture. */
    val avatarEmoji: String = "",
    // standby / idle
    /** WALLPAPER (wallpaper only), STANDBY (clock), AERIAL (Apple aerial video) */
    val idleMode: String = "WALLPAPER",
    /** DIGITAL, BIG, ANALOG */
    val standbyStyle: String = "DIGITAL",
    val standbyColor: Long = 0xFFFFFFFFL,
    val standbyShowWeather: Boolean = true,
    val standbyOnWallpaper: Boolean = true,
    /** Aerial category: ALL, LANDSCAPES, CITIES, SPACE, UNDERWATER */
    val aerialCategory: String = "ALL",
    val aerialShowPlace: Boolean = true,
    // recents
    /** SMALL, MEDIUM, LARGE */
    val recentCardSize: String = "MEDIUM",
    val recentShowRam: Boolean = true,
    /** Package -> time it was closed from Recent Apps (hidden until used again). */
    val recentClosed: Map<String, Long> = emptyMap(),
    // remote
    val doubleHomeRecents: Boolean = true,
    // kids mode
    val kidsMode: Boolean = false,
    val kidsPin: String = "",
    val kidsAllowed: List<String> = emptyList()
)

@Serializable
data class PersistedLauncherState(
    val activeProfileId: String = "default",
    val profiles: List<LauncherProfileConfig> = listOf(LauncherProfileConfig()),
    val wallpapers: List<LocalWallpaperEntry> = defaultBundledWallpapers(),
    /** Bumped when a release changes Home defaults that older saved settings should pick up once. */
    val homeLayoutRevision: Int = 0,
    /** First-run setup finished (Phase 3). */
    val setupDone: Boolean = false
) {
    fun activeProfile(): LauncherProfileConfig =
        profiles.firstOrNull { it.id == activeProfileId } ?: profiles.first()
}

class ProfileStore(private val context: Context) {
    private val key = stringPreferencesKey("launcher_state_json_v4")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    val stateFlow: Flow<PersistedLauncherState> = context.launcherDataStore.data.map { prefs ->
        val loaded = prefs[key]?.let { raw ->
            runCatching { json.decodeFromString<PersistedLauncherState>(raw) }.getOrNull()
        } ?: PersistedLauncherState()
        val defaults = defaultBundledWallpapers()
        val existingIds = loaded.wallpapers.map { it.id }.toSet()
        val mergedWallpapers = defaults.filter { it.id !in existingIds } + loaded.wallpapers
        migrateHomeLayout(loaded).copy(wallpapers = mergedWallpapers.ifEmpty { defaults })
    }

    /**
     * Revision 1 (Phase 1 Home): the clock becomes the compact frosted pill in the top-right
     * corner, matching the Home mockup. Applied once; later user choices are kept.
     */
    private fun migrateHomeLayout(state: PersistedLauncherState): PersistedLauncherState {
        if (state.homeLayoutRevision >= CURRENT_HOME_LAYOUT_REVISION) return state
        val wasOld = state.homeLayoutRevision < 2
        return state.copy(
            homeLayoutRevision = CURRENT_HOME_LAYOUT_REVISION,
            // People updating from 4.4 already use the launcher: don't show the welcome tour again.
            setupDone = state.setupDone || (wasOld && state.homeLayoutRevision >= 1),
            profiles = state.profiles.map { profile ->
                profile.copy(
                    clock = profile.clock.copy(
                        style = "GLASS_PILL",
                        anchor = "TOP_RIGHT",
                        borderAlpha = profile.clock.borderAlpha.coerceAtLeast(0.22f)
                    ),
                    // Phase 3: 5:3 tvOS tiles, 6 per row like the reference.
                    appsPerRow = if (wasOld) 6 else profile.appsPerRow
                )
            }
        )
    }

    private companion object {
        const val CURRENT_HOME_LAYOUT_REVISION = 2
    }

    suspend fun readSnapshot(): PersistedLauncherState = stateFlow.first()

    suspend fun save(state: PersistedLauncherState) {
        context.launcherDataStore.edit { it[key] = json.encodeToString(state) }
    }

    suspend fun updateState(transform: PersistedLauncherState.() -> PersistedLauncherState) {
        val current = readSnapshot()
        save(current.transform())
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

    suspend fun resetDefaults() {
        save(PersistedLauncherState())
    }

    /** Settings backup as JSON text (profiles, layout, wallpapers list). Stays on this TV. */
    suspend fun exportJson(): String = json.encodeToString(readSnapshot())

    /** Restores a backup made by [exportJson]. Returns false if the text is not a valid backup. */
    suspend fun importJson(raw: String): Boolean {
        val parsed = runCatching { json.decodeFromString<PersistedLauncherState>(raw) }.getOrNull()
            ?: return false
        if (parsed.profiles.isEmpty()) return false
        save(parsed)
        return true
    }
}
