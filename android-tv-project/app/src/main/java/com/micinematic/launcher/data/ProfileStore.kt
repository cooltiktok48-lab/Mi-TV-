package com.micinematic.launcher.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.launcherDataStore by preferencesDataStore(name = "mi_cinematic_profiles_v4")

/**
 * Built-in wallpapers are made on the TV at its full screen resolution (no low-res pictures
 * are bundled). Online wallpapers (Settings > Wallpaper) are downloaded at 1920x1080 or more.
 */
fun defaultBundledWallpapers(): List<LocalWallpaperEntry> = listOf(
    LocalWallpaperEntry("gen_aurora", "gradient:FF0B1026|FF1E3A8A|FF7C3AED", "Aurora", WallpaperCollection.GRADIENT, accentHex = 0xFF7C3AEDL, clockAnchor = "AUTO"),
    LocalWallpaperEntry("gen_dusk", "gradient:FF1F1147|FFB4236B|FFF59E0B", "Dusk", WallpaperCollection.GRADIENT, accentHex = 0xFFF59E0BL, clockAnchor = "AUTO"),
    LocalWallpaperEntry("gen_ocean", "gradient:FF031A2F|FF075985|FF22D3EE", "Ocean", WallpaperCollection.GRADIENT, accentHex = 0xFF22D3EEL, clockAnchor = "AUTO"),
    LocalWallpaperEntry("gen_forest", "gradient:FF06140E|FF14532D|FF65A30D", "Forest", WallpaperCollection.GRADIENT, accentHex = 0xFF65A30DL, clockAnchor = "AUTO"),
    LocalWallpaperEntry("gen_graphite", "gradient:FF050505|FF1F2937|FF4B5563", "Graphite", WallpaperCollection.GRADIENT, accentHex = 0xFF9CA3AFL, clockAnchor = "AUTO"),
    LocalWallpaperEntry("gen_hearts", "emoji:❤️|ff8ed1fc|ff5aa9e6", "Hearts", WallpaperCollection.EMOJI, accentHex = 0xFFEF4444L, clockAnchor = "AUTO")
)

/** One Control Center tile: [id] from CcTiles, [size] SMALL (round), MEDIUM (pill), LARGE (square). */
@Serializable
data class CcTileConfig(val id: String, val size: String = "MEDIUM")

fun defaultCcTiles(): List<CcTileConfig> = listOf(
    CcTileConfig("WIFI"), CcTileConfig("BLUETOOTH"),
    CcTileConfig("SETTINGS"), CcTileConfig("WALLPAPER"),
    CcTileConfig("RECENTS"), CcTileConfig("CAST"),
    CcTileConfig("VOLUME", "WIDE"),
    CcTileConfig("STANDBY", "SMALL"), CcTileConfig("DARK_MODE", "SMALL"), CcTileConfig("MUTE", "SMALL"), CcTileConfig("CLEAN", "SMALL")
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
    val activeWallpaperId: String = "gen_aurora",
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
    val showIconUnderline: Boolean = false,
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
    val kidsAllowed: List<String> = emptyList(),
    // ---- Phase 4 ----
    /** ONLINE (new pictures from [wallpaperSource]), EMOJI, GRADIENT or SAVED (rotate saved ones). */
    val wallpaperMode: String = "ONLINE",
    /** OnlineSource name. */
    val wallpaperSource: String = "WALLHAVEN",
    /** Custom topic for online wallpapers, e.g. "doomsday". Blank = the source's best pictures. */
    val wallpaperTopic: String = "",
    /** 4K (prefer 3840 wide when the source has it) or HD (1920x1080 minimum). */
    val wallpaperQuality: String = "HD",
    /** Control Center tiles, in order, with their size. */
    val ccTiles: List<CcTileConfig> = defaultCcTiles(),
    /** Dynamic island at the top left (weather, new wallpaper, app shortcuts). */
    val islandVisible: Boolean = true,
    /** Apps on the island; empty = the three most recent apps. */
    val islandPackages: List<String> = emptyList(),
    val islandShowWeather: Boolean = true,
    /** Row of recently opened apps under the dock. */
    val showRecentsRow: Boolean = true,
    /** Order of apps in the Home rows under the dock (packages); others follow A-Z. */
    val homeOrder: List<String> = emptyList()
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

    /** Decoded off the main thread; only emits when the saved JSON really changed. */
    val stateFlow: Flow<PersistedLauncherState> = context.launcherDataStore.data
        .map { prefs -> prefs[key] ?: "" }
        .distinctUntilChanged()
        .map { raw -> decode(raw) }
        .flowOn(Dispatchers.Default)

    private fun decode(raw: String): PersistedLauncherState {
        val loaded = raw.takeIf { it.isNotEmpty() }?.let {
            runCatching { json.decodeFromString<PersistedLauncherState>(it) }.getOrNull()
        } ?: PersistedLauncherState()
        val defaults = defaultBundledWallpapers()
        // The old 1376x768 pictures bundled before 4.6 are gone: drop them from saved lists.
        val kept = loaded.wallpapers.filterNot { it.uriString.startsWith("file:///android_asset/wallpapers/") }
        val existingIds = kept.map { it.id }.toSet()
        val merged = (defaults.filter { it.id !in existingIds } + kept).ifEmpty { defaults }
        val ids = merged.map { it.id }.toSet()
        val migrated = migrateHomeLayout(loaded)
        return migrated.copy(
            wallpapers = merged,
            profiles = migrated.profiles.map { if (it.activeWallpaperId in ids) it else it.copy(activeWallpaperId = merged.first().id) }
        )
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
                    appsPerRow = if (wasOld) 6 else profile.appsPerRow,
                    // Phase 4: all apps live under the dock again; online wallpapers by default.
                    homeShowAllApps = true,
                    wallpaperMode = if (state.homeLayoutRevision < 3) "ONLINE" else profile.wallpaperMode
                )
            }
        )
    }

    private companion object {
        const val CURRENT_HOME_LAYOUT_REVISION = 3
    }

    suspend fun readSnapshot(): PersistedLauncherState = stateFlow.first()

    suspend fun save(state: PersistedLauncherState) {
        context.launcherDataStore.edit { it[key] = json.encodeToString(state) }
    }

    /** Atomic read-change-write (DataStore runs edits one at a time), so two quick changes never overwrite each other. */
    suspend fun updateState(transform: PersistedLauncherState.() -> PersistedLauncherState) {
        context.launcherDataStore.edit { prefs ->
            val current = decode(prefs[key] ?: "")
            prefs[key] = json.encodeToString(current.transform())
        }
    }

    suspend fun updateActiveProfile(transform: LauncherProfileConfig.() -> LauncherProfileConfig) {
        updateState {
            copy(profiles = profiles.map { if (it.id == activeProfileId) it.transform() else it })
        }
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
