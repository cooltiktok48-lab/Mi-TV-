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

private val Context.launcherDataStore by preferencesDataStore(name = "mi_cinematic_profiles_v2")

fun defaultBundledWallpapers(): List<LocalWallpaperEntry> = listOf(
    LocalWallpaperEntry(
        id = "builtin_ramayana_epic",
        uriString = "file:///android_asset/wallpapers/wallpaper_ramayana_epic.jpg",
        title = "Ramayana Sunrise Crest",
        collection = WallpaperCollection.CINEMA,
        favorite = true,
        accentHex = 0xFFD97706L, // Warm Golden Amber
        clockAnchor = "DEPTH_CENTER"
    ),
    LocalWallpaperEntry(
        id = "builtin_doomsday_epic",
        uriString = "file:///android_asset/wallpapers/wallpaper_doomsday_epic.jpg",
        title = "Doomsday Cosmic Horizon",
        collection = WallpaperCollection.CINEMA,
        favorite = true,
        accentHex = 0xFF10B981L, // Cosmic Emerald
        clockAnchor = "DEPTH_CENTER"
    ),
    LocalWallpaperEntry(
        id = "builtin_cinema_noir",
        uriString = "file:///android_asset/wallpapers/wallpaper_cinema_noir.jpg",
        title = "Midnight Fjord Pavilion",
        collection = WallpaperCollection.CINEMA,
        favorite = true,
        accentHex = 0xFF3B82F6L, // Sapphire Blue
        clockAnchor = "TOP_RIGHT"
    ),
    LocalWallpaperEntry(
        id = "builtin_alpine_dusk",
        uriString = "file:///android_asset/wallpapers/wallpaper_alpine_dusk.jpg",
        title = "Obsidian Alpine Reflection",
        collection = WallpaperCollection.CINEMA,
        favorite = true,
        accentHex = 0xFF0EA5E9L, // Ice Blue
        clockAnchor = "DEPTH_CENTER"
    ),
    LocalWallpaperEntry(
        id = "builtin_festival_lanterns",
        uriString = "file:///android_asset/wallpapers/wallpaper_festival_lanterns.jpg",
        title = "Heritage Courtyard Lanterns",
        collection = WallpaperCollection.FESTIVAL,
        favorite = false,
        accentHex = 0xFFF59E0BL, // Festival Gold
        clockAnchor = "TOP_LEFT"
    ),
    LocalWallpaperEntry(
        id = "builtin_music_vinyl",
        uriString = "file:///android_asset/wallpapers/wallpaper_music_vinyl.jpg",
        title = "Sapphire Vinyl Studio",
        collection = WallpaperCollection.MUSIC,
        favorite = true,
        accentHex = 0xFF6366F1L, // Studio Indigo
        clockAnchor = "TOP_RIGHT"
    ),
    LocalWallpaperEntry(
        id = "builtin_family_golden",
        uriString = "file:///android_asset/wallpapers/wallpaper_family_golden.jpg",
        title = "Twilight Shoreline Walk",
        collection = WallpaperCollection.FAMILY,
        favorite = false,
        accentHex = 0xFFEC4899L, // Warm Sunset Rose
        clockAnchor = "DEPTH_CENTER"
    )
)

@Serializable
data class DynamicClockConfig(
    val visible: Boolean = true,
    val style: String = "IPHONE_DEPTH", // IPHONE_DEPTH (Thin subject-behind clock) or GLASS_PILL
    val sizeScale: Float = 1.0f,
    val anchor: String = "AUTO", // AUTO (uses wallpaper subject anchor), DEPTH_CENTER, TOP_RIGHT, TOP_LEFT, TOP_CENTER, MIDDLE_RIGHT
    val glassAlpha: Float = 0.34f,
    val borderAlpha: Float = 0.0f, // Choice A: No border by default
    val cornerRadiusDp: Float = 28f,
    val glowAlpha: Float = 0.32f,
    val fontWeightStyle: String = "LIGHT", // ULTRA_THIN, LIGHT, MEDIUM, BOLD
    val animationStyle: String = "CROSSFADE", // CROSSFADE, SLIDE, CRISP
    val depthCoupled: Boolean = true
)

@Serializable
data class WatchlistRecord(
    val id: String,
    val title: String,
    val packageName: String,
    val appName: String = "",
    val availability: String = "UNKNOWN", // INCLUDED, RENT, BUY, UNKNOWN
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
    val accentHex: Long = 0xFFD97706L,
    val autoThemeFromWallpaper: Boolean = true, // Dynamic wallpaper color theme matching
    val glassAlpha: Float = 0.56f,
    val borderAlpha: Float = 0.18f,
    val animationsEnabled: Boolean = true,
    val favoritePackages: List<String> = emptyList(),
    val hiddenPackages: Set<String> = emptySet(),
    val customLabels: Map<String, String> = emptyMap(),
    val customIconPresets: Map<String, String> = emptyMap(), // packageName -> "<THEME>:<FIT>" e.g. "CRIMSON:EMBLEM"
    val recentPackages: List<String> = emptyList(),
    val folders: List<FolderRecord> = emptyList(),
    val watchlist: List<WatchlistRecord> = emptyList(),
    val activeWallpaperId: String = "builtin_ramayana_epic",
    val rotationHours: Long = 24L,
    val rotationCollections: Set<WallpaperCollection> = WallpaperCollection.entries.toSet(),
    val lastRotationCategoryIndex: Int = 0,
    val lastRotatedAtEpochMs: Long = 0L,
    val wallpaperBlurDp: Float = 0f,
    val wallpaperDimAlpha: Float = 0.16f,
    val depthEnabled: Boolean = true,
    val depthIntensity: Float = 0.65f,
    val screensaverTimeoutSec: Int = 180,
    val showMusicWidget: Boolean = true,
    val showAppLabels: Boolean = true,
    val appLabelMode: String = "SELECTED_ONLY", // SELECTED_ONLY (Option B) or ALWAYS
    val iconShapeStyle: String = "TVOS_WIDE", // TVOS_WIDE (Apple TV 16:10 Card), TVOS_SQUIRCLE (Apple Squircle), CLASSIC_GLASS
    val tvOsGlossSheen: Boolean = true, // Apple tvOS specular glass reflection & 3D depth rim
    val iconSizeDp: Int = 68,
    val drawerColumns: Int = 5,
    val drawerSort: String = "ALPHABETICAL", // ALPHABETICAL, RECENT, CUSTOM
    val clock: DynamicClockConfig = DynamicClockConfig(),
    val micOffMode: Boolean = false,
    val voiceLanguage: String = "MULTILINGUAL", // MULTILINGUAL (English, Hindi, Kannada, Gujarati), EN, HI, KN, GU
    val voiceSpeechRate: Float = 1.0f,
    val confirmVoiceActions: Boolean = true,
    val saveSearchHistory: Boolean = false, // Option A: No search history by default
    val searchHistory: List<String> = emptyList()
)

@Serializable
data class PersistedLauncherState(
    val activeProfileId: String = "default",
    val profiles: List<LauncherProfileConfig> = listOf(LauncherProfileConfig()),
    val wallpapers: List<LocalWallpaperEntry> = defaultBundledWallpapers()
) {
    fun activeProfile(): LauncherProfileConfig =
        profiles.firstOrNull { it.id == activeProfileId } ?: profiles.first()
}

class ProfileStore(private val context: Context) {
    private val key = stringPreferencesKey("launcher_state_json_v3")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    val stateFlow: Flow<PersistedLauncherState> = context.launcherDataStore.data.map { prefs ->
        val loaded = prefs[key]?.let { raw ->
            runCatching { json.decodeFromString<PersistedLauncherState>(raw) }.getOrNull()
        } ?: PersistedLauncherState()
        val defaults = defaultBundledWallpapers()
        val existingIds = loaded.wallpapers.map { it.id }.toSet()
        val mergedWallpapers = loaded.wallpapers + defaults.filter { it.id !in existingIds }
        loaded.copy(wallpapers = mergedWallpapers.ifEmpty { defaults })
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
}
