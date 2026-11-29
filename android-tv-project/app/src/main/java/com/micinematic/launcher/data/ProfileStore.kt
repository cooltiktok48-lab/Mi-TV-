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
        id = "builtin_cinema_noir",
        uriString = "file:///android_asset/wallpapers/wallpaper_cinema_noir.jpg",
        title = "Midnight Fjord Pavilion",
        collection = WallpaperCollection.CINEMA,
        favorite = true
    ),
    LocalWallpaperEntry(
        id = "builtin_alpine_dusk",
        uriString = "file:///android_asset/wallpapers/wallpaper_alpine_dusk.jpg",
        title = "Obsidian Alpine Reflection",
        collection = WallpaperCollection.CINEMA,
        favorite = true
    ),
    LocalWallpaperEntry(
        id = "builtin_festival_lanterns",
        uriString = "file:///android_asset/wallpapers/wallpaper_festival_lanterns.jpg",
        title = "Heritage Courtyard Lanterns",
        collection = WallpaperCollection.FESTIVAL,
        favorite = false
    ),
    LocalWallpaperEntry(
        id = "builtin_music_vinyl",
        uriString = "file:///android_asset/wallpapers/wallpaper_music_vinyl.jpg",
        title = "Sapphire Vinyl Studio",
        collection = WallpaperCollection.MUSIC,
        favorite = true
    ),
    LocalWallpaperEntry(
        id = "builtin_family_golden",
        uriString = "file:///android_asset/wallpapers/wallpaper_family_golden.jpg",
        title = "Twilight Shoreline Walk",
        collection = WallpaperCollection.FAMILY,
        favorite = false
    )
)

@Serializable
data class DynamicClockConfig(
    val visible: Boolean = true,
    val sizeScale: Float = 1.0f,
    val anchor: String = "AUTO", // AUTO, TOP_RIGHT, TOP_LEFT, TOP_CENTER, MIDDLE_RIGHT
    val glassAlpha: Float = 0.42f,
    val borderAlpha: Float = 0.22f,
    val cornerRadiusDp: Float = 28f,
    val glowAlpha: Float = 0.28f,
    val depthCoupled: Boolean = true
)

@Serializable
data class WatchlistRecord(
    val id: String,
    val title: String,
    val packageName: String,
    val appName: String = "",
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
    val accentHex: Long = 0xFF3B82F6,
    val glassAlpha: Float = 0.56f,
    val borderAlpha: Float = 0.18f,
    val animationsEnabled: Boolean = true,
    val favoritePackages: List<String> = emptyList(),
    val hiddenPackages: Set<String> = emptySet(),
    val customLabels: Map<String, String> = emptyMap(),
    val recentPackages: List<String> = emptyList(),
    val folders: List<FolderRecord> = emptyList(),
    val watchlist: List<WatchlistRecord> = emptyList(),
    val activeWallpaperId: String = "builtin_cinema_noir",
    val rotationHours: Long = 24L,
    val rotationCollections: Set<WallpaperCollection> = WallpaperCollection.entries.toSet(),
    val lastRotationCategoryIndex: Int = 0,
    val lastRotatedAtEpochMs: Long = 0L,
    val wallpaperBlurDp: Float = 0f,
    val wallpaperDimAlpha: Float = 0.16f,
    val depthEnabled: Boolean = true,
    val depthIntensity: Float = 0.55f,
    val screensaverTimeoutSec: Int = 180,
    val showMusicWidget: Boolean = true,
    val showAppLabels: Boolean = true,
    val iconSizeDp: Int = 64,
    val drawerColumns: Int = 5,
    val drawerSort: String = "ALPHABETICAL", // ALPHABETICAL, RECENT, CUSTOM
    val clock: DynamicClockConfig = DynamicClockConfig(),
    val micOffMode: Boolean = false,
    val voiceSpeechRate: Float = 1.0f,
    val confirmVoiceActions: Boolean = true,
    val saveSearchHistory: Boolean = true,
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
    private val key = stringPreferencesKey("launcher_state_json")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    val stateFlow: Flow<PersistedLauncherState> = context.launcherDataStore.data.map { prefs ->
        val loaded = prefs[key]?.let { raw ->
            runCatching { json.decodeFromString<PersistedLauncherState>(raw) }.getOrNull()
        } ?: PersistedLauncherState()
        // Guarantee bundled cinematic wallpapers are always available
        if (loaded.wallpapers.isEmpty()) {
            loaded.copy(wallpapers = defaultBundledWallpapers())
        } else {
            loaded
        }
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
