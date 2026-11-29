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
