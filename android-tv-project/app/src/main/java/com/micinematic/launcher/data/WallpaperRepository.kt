package com.micinematic.launcher.data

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
    CINEMA, FAMILY, FESTIVAL, MUSIC, CUSTOM, EMOJI
}

@Serializable
data class LocalWallpaperEntry(
    val id: String,
    val uriString: String,
    val title: String,
    val collection: WallpaperCollection,
    val favorite: Boolean = false,
    val accentHex: Long = 0xFF3B82F6L,
    val clockAnchor: String = "DEPTH_CENTER"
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
                    id = "local_${doc.uri.toString().hashCode()}",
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
