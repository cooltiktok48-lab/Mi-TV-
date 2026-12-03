package com.micinematic.launcher.data

import android.content.Context

/**
 * "New wallpaper" in one place, used by the island's wallpaper button, Control Center, Settings
 * and the automatic-change job: it follows the profile's wallpaper type (online, emoji,
 * gradient or saved pictures).
 */
object WallpaperActions {

    private const val KEEP_ONLINE = 12

    suspend fun refresh(context: Context, store: ProfileStore): Result<String> {
        val state = store.readSnapshot()
        val p = state.activeProfile()
        return when (p.wallpaperMode) {
            "ONLINE" -> {
                val source = OnlineSource.of(p.wallpaperSource)
                val repo = OnlineWallpaperRepository(context)
                repo.fetchNext(source, p.wallpaperTopic, p.wallpaperQuality == "4K").map { entry ->
                    addAndApply(store, entry)
                    val now = store.readSnapshot()
                    repo.prune(now.wallpapers.filter { it.collection == WallpaperCollection.ONLINE }.map { it.uriString }.toSet())
                    "New wallpaper from ${source.label}"
                }
            }
            "EMOJI" -> {
                val current = state.wallpapers.firstOrNull { it.id == p.activeWallpaperId }?.uriString
                val presets = EmojiWallpaperSpec.PRESETS
                val idx = presets.indexOfFirst { it.toUri() == current }
                val next = presets[(idx + 1).mod(presets.size)]
                addAndApply(store, emojiEntry(next))
                Result.success("${next.name.ifBlank { next.emoji }} wallpaper")
            }
            "GRADIENT" -> {
                val pool = state.wallpapers.filter { it.collection == WallpaperCollection.GRADIENT }
                rotate(store, pool, p.activeWallpaperId)
            }
            else -> {
                val pool = state.wallpapers.filter { it.collection != WallpaperCollection.ONLINE }
                    .filter { it.collection in p.rotationCollections }.ifEmpty { state.wallpapers }
                rotate(store, pool, p.activeWallpaperId)
            }
        }
    }

    fun emojiEntry(spec: EmojiWallpaperSpec): LocalWallpaperEntry = LocalWallpaperEntry(
        id = "emoji_" + spec.toUri().hashCode().toUInt().toString(16),
        uriString = spec.toUri(),
        title = (spec.name.ifBlank { "Emoji" }) + " " + spec.emoji,
        collection = WallpaperCollection.EMOJI,
        accentHex = spec.bottomArgb,
        clockAnchor = "AUTO"
    )

    private suspend fun rotate(store: ProfileStore, pool: List<LocalWallpaperEntry>, currentId: String): Result<String> {
        if (pool.isEmpty()) return Result.failure(IllegalStateException("No saved wallpapers yet"))
        val idx = pool.indexOfFirst { it.id == currentId }
        val next = pool[(idx + 1).mod(pool.size)]
        store.updateState {
            copy(profiles = profiles.map { if (it.id == activeProfileId) it.copy(activeWallpaperId = next.id, lastRotatedAtEpochMs = System.currentTimeMillis()) else it })
        }
        return Result.success(next.title)
    }

    /** Adds [entry] (or reuses the same one) and makes it the wallpaper; keeps the 12 newest online pictures. */
    suspend fun addAndApply(store: ProfileStore, entry: LocalWallpaperEntry) {
        store.updateState {
            val others = wallpapers.filterNot { it.id == entry.id }
            var list = listOf(entry) + others
            val online = list.filter { it.collection == WallpaperCollection.ONLINE }
            if (online.size > KEEP_ONLINE) {
                val drop = online.drop(KEEP_ONLINE).map { it.id }.toSet()
                list = list.filterNot { it.id in drop }
            }
            copy(
                wallpapers = list,
                profiles = profiles.map {
                    if (it.id == activeProfileId) it.copy(activeWallpaperId = entry.id, lastRotatedAtEpochMs = System.currentTimeMillis()) else it
                }
            )
        }
    }
}
