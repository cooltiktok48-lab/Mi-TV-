package com.micinematic.launcher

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
                        id = "wp_${System.currentTimeMillis()}",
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
