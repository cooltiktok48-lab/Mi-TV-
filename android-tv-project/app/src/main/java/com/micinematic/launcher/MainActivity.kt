package com.micinematic.launcher

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.lifecycleScope
import com.micinematic.launcher.data.*
import com.micinematic.launcher.media.LocalAudioPlayer
import com.micinematic.launcher.media.TvMediaSessionBridge
import com.micinematic.launcher.system.QuickSettingsBridge
import com.micinematic.launcher.ui.LauncherRootScreen
import com.micinematic.launcher.ui.VoiceLogEntry
import com.micinematic.launcher.voice.TvVoiceController
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var profileStore: ProfileStore
    private lateinit var appRepo: AppDiscoveryRepository
    private lateinit var iconRepo: IconRepository
    private lateinit var wallpaperRepo: WallpaperRepository
    private lateinit var mediaScanner: LocalMediaScanner
    private lateinit var mediaBridge: TvMediaSessionBridge
    private lateinit var localAudioPlayer: LocalAudioPlayer
    private lateinit var quickSettings: QuickSettingsBridge
    private lateinit var voiceController: TvVoiceController

    private val lastInteractionMs = mutableLongStateOf(System.currentTimeMillis())
    private val screensaverActive = mutableStateOf(false)
    private val appRefreshTick = mutableIntStateOf(0)
    private val resumeTick = mutableIntStateOf(0)
    private val mediaPermissionTick = mutableIntStateOf(0)
    private val homePressTick = mutableIntStateOf(0)
    private val permissionTick = mutableIntStateOf(0)

    private val locationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            permissionTick.intValue++
        }

    private val voiceListening = mutableStateOf(false)
    private val voicePartial = mutableStateOf("")
    private val voiceError = mutableStateOf<String?>(null)
    private val voiceHistory = mutableStateOf<List<VoiceLogEntry>>(emptyList())
    private val pendingSpokenCommand = mutableStateOf<Pair<Long, String>?>(null)

    private var packagesDirty = false
    private val packageReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: android.content.Context?, intent: Intent?) {
            if (lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) appRefreshTick.intValue++
            else packagesDirty = true
        }
    }

    private var pendingIconPackage: String? = null
    private var pendingWallpaperCollection: WallpaperCollection = WallpaperCollection.CUSTOM
    private var hasActiveOverlay = false
    private var closeActiveOverlay: (() -> Unit)? = null

    private val storagePermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            mediaPermissionTick.intValue++
        }

    private val micPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (!granted) {
                voiceError.value = "Microphone permission was denied on this TV."
            } else {
                voiceError.value = null
            }
        }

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
                            wallpapers = listOf(entry) + state.wallpapers,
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
                iconRepo.clearMemory()
                appRefreshTick.intValue++
            }
            pendingIconPackage = null
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        profileStore = ProfileStore(this)
        appRepo = AppDiscoveryRepository(this)
        iconRepo = IconRepository(applicationContext)
        wallpaperRepo = WallpaperRepository(this)
        mediaScanner = LocalMediaScanner(this)
        mediaBridge = TvMediaSessionBridge(this)
        localAudioPlayer = LocalAudioPlayer(this)
        quickSettings = QuickSettingsBridge(this)
        runCatching {
            registerReceiver(packageReceiver, android.content.IntentFilter().apply {
                addAction(Intent.ACTION_PACKAGE_ADDED)
                addAction(Intent.ACTION_PACKAGE_REMOVED)
                addAction(Intent.ACTION_PACKAGE_CHANGED)
                addAction(Intent.ACTION_PACKAGE_REPLACED)
                addDataScheme("package")
            })
        }

        voiceController = TvVoiceController(
            context = this,
            onPartialResult = { partial -> voicePartial.value = partial },
            onFinalResult = { spoken ->
                voicePartial.value = spoken
                pendingSpokenCommand.value = System.currentTimeMillis() to spoken
            },
            onStateChanged = { listening, err ->
                voiceListening.value = listening
                voiceError.value = err
            }
        )

        // Predictable TV remote Back button handling (prevents accidental exit from Home launcher)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (screensaverActive.value) {
                    screensaverActive.value = false
                    lastInteractionMs.longValue = System.currentTimeMillis()
                    return
                }
                if (hasActiveOverlay) {
                    closeActiveOverlay?.invoke()
                }
            }
        })

        // Schedule balanced daily wallpaper rotation by default
        lifecycleScope.launch {
            val active = profileStore.readSnapshot().activeProfile()
            wallpaperRepo.scheduleAutomaticRotation(active.rotationHours)
            voiceController.setMicOffMode(active.micOffMode)
        }

        setContent {
            LauncherRootScreen(
                profileStore = profileStore,
                appRepo = appRepo,
                iconRepo = iconRepo,
                wallpaperRepo = wallpaperRepo,
                mediaScanner = mediaScanner,
                mediaBridge = mediaBridge,
                localAudioPlayer = localAudioPlayer,
                quickSettings = quickSettings,
                versionName = runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull() ?: "",
                // A lambda, so a key press doesn't recompose the whole launcher.
                lastInteraction = { lastInteractionMs.longValue },
                screensaverActive = screensaverActive.value,
                appRefreshTick = appRefreshTick.intValue,
                resumeTick = resumeTick.intValue,
                mediaPermissionTick = mediaPermissionTick.intValue,
                voiceListening = voiceListening.value,
                voicePartial = voicePartial.value,
                voiceError = voiceError.value,
                voiceHistory = voiceHistory.value,
                pendingSpokenCommand = pendingSpokenCommand.value,
                hasMicPermission = voiceController.hasMicPermission(),
                onConsumeSpokenCommand = { pendingSpokenCommand.value = null },
                onSyncMicPrivacy = { micOff ->
                    voiceController.setMicOffMode(micOff)
                },
                onSyncVoiceLanguage = { lang ->
                    voiceController.setLanguageMode(lang)
                },
                onEnterScreensaver = { screensaverActive.value = true },
                onExitScreensaver = {
                    screensaverActive.value = false
                    lastInteractionMs.longValue = System.currentTimeMillis()
                },
                onRequestStoragePermission = {
                    storagePermissionLauncher.launch(
                        arrayOf(
                            mediaScanner.requiredImagePermission(),
                            mediaScanner.requiredAudioPermission()
                        )
                    )
                },
                onRequestMicPermission = {
                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                },
                onOpenSafWallpaperPicker = { collection ->
                    pendingWallpaperCollection = collection
                    runCatching { pickWallpaperLauncher.launch(arrayOf("image/*")) }
                        .onFailure {
                            voiceError.value = "System file picker not available on this TV; use the built-in Local TV Gallery instead."
                        }
                },
                onOpenSafIconPicker = { pkg ->
                    pendingIconPackage = pkg
                    runCatching { pickCustomIconLauncher.launch(arrayOf("image/*")) }
                },
                onStartVoice = { voiceController.startListening() },
                onStopVoice = { voiceController.stopListening() },
                onRecordVoiceExchange = { spoken, reply, speechRate ->
                    appendVoiceLog(spoken, reply)
                    voiceController.speak(reply, speechRate)
                },
                onClearVoiceHistory = { voiceHistory.value = emptyList() },
                onIconsMutated = { appRefreshTick.intValue++ },
                onOverlayStateChanged = { active, closeFn ->
                    hasActiveOverlay = active
                    closeActiveOverlay = closeFn
                },
                homePressTick = homePressTick.intValue,
                permissionTick = permissionTick.intValue,
                onRequestLocationPermission = {
                    val perms = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                    if (android.os.Build.VERSION.SDK_INT >= 31) {
                        perms += "android.permission.BLUETOOTH_SCAN"
                        perms += "android.permission.BLUETOOTH_CONNECT"
                    }
                    runCatching { locationPermissionLauncher.launch(perms.toTypedArray()) }
                },
                onRestartLauncher = {
                    val again = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    finish()
                    startActivity(again)
                    overridePendingTransition(0, 0)
                }
            )
        }
    }

    /** The Home button while the launcher is already open (or another app is in front). */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            lastInteractionMs.longValue = System.currentTimeMillis()
            homePressTick.intValue++
        }
    }

    private fun appendVoiceLog(spoken: String, reply: String) {
        voiceHistory.value = (listOf(VoiceLogEntry(spoken, reply)) + voiceHistory.value).take(12)
    }

    override fun onResume() {
        super.onResume()
        // Re-checks Notification Access (and asks Android to re-bind the listener) every time
        // the user comes back, e.g. from the Notification Access screen.
        mediaBridge.startObserving()
        resumeTick.intValue++
        // Apps are rescanned only when a package is added/removed/changed (see packageReceiver),
        // not on every return to Home; a missed broadcast while paused is caught here.
        if (packagesDirty) { packagesDirty = false; appRefreshTick.intValue++ }
        lastInteractionMs.longValue = System.currentTimeMillis()
    }

    override fun onPause() {
        super.onPause()
        mediaBridge.stopObserving()
    }

    override fun onDestroy() {
        super.onDestroy()
        runCatching { unregisterReceiver(packageReceiver) }
        localAudioPlayer.release()
        voiceController.release()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            lastInteractionMs.longValue = System.currentTimeMillis()
            if (screensaverActive.value) {
                screensaverActive.value = false
                com.micinematic.launcher.ui.RemoteKeys.bump()
                return true
            }
        }
        // Drop throttled D-pad repeats and key-ups left over from a layer that just closed.
        if (com.micinematic.launcher.ui.RemoteKeys.filter(event)) return true
        // Home (when nothing is open over it) gets the remote directly.
        if (com.micinematic.launcher.ui.RemoteKeys.routeToHome(event)) return true
        return super.dispatchKeyEvent(event)
    }
}
