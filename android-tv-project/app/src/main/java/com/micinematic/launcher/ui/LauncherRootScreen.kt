package com.micinematic.launcher.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocationOn
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.micinematic.launcher.data.*
import com.micinematic.launcher.media.LocalAudioPlayer
import com.micinematic.launcher.media.TvMediaSessionBridge
import com.micinematic.launcher.system.QuickSettingsBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class TvScreen { HOME, ALL_APPS, SETTINGS, RECENTS, WATCHLIST }

@Composable
fun LauncherRootScreen(
    profileStore: ProfileStore,
    appRepo: AppDiscoveryRepository,
    iconRepo: IconRepository,
    wallpaperRepo: WallpaperRepository,
    mediaScanner: LocalMediaScanner,
    mediaBridge: TvMediaSessionBridge,
    localAudioPlayer: LocalAudioPlayer,
    quickSettings: QuickSettingsBridge,
    versionName: String,
    lastInteraction: () -> Long,
    screensaverActive: Boolean,
    appRefreshTick: Int,
    resumeTick: Int,
    mediaPermissionTick: Int,
    voiceListening: Boolean,
    voicePartial: String,
    voiceError: String?,
    voiceHistory: List<VoiceLogEntry>,
    pendingSpokenCommand: Pair<Long, String>?,
    hasMicPermission: Boolean,
    onConsumeSpokenCommand: () -> Unit,
    onSyncMicPrivacy: (Boolean) -> Unit,
    onSyncVoiceLanguage: (String) -> Unit,
    onEnterScreensaver: () -> Unit,
    onExitScreensaver: () -> Unit,
    onRequestStoragePermission: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onOpenSafWallpaperPicker: (WallpaperCollection) -> Unit,
    onOpenSafIconPicker: (String) -> Unit,
    onStartVoice: () -> Unit,
    onStopVoice: () -> Unit,
    onRecordVoiceExchange: (spoken: String, reply: String, speechRate: Float) -> Unit,
    onClearVoiceHistory: () -> Unit,
    onIconsMutated: () -> Unit,
    onOverlayStateChanged: (hasOverlay: Boolean, closeOverlay: () -> Unit) -> Unit,
    homePressTick: Int = 0,
    permissionTick: Int = 0,
    onRequestLocationPermission: () -> Unit = {},
    onRestartLauncher: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val persistedState by profileStore.stateFlow.collectAsState(initial = null)
    val state = persistedState ?: PersistedLauncherState()
    val loaded = persistedState != null
    val profile = state.activeProfile()
    val mediaState by mediaBridge.snapshot.collectAsState()
    val localAudioState by localAudioPlayer.state.collectAsState()

    var screen by remember { mutableStateOf(TvScreen.HOME) }
    var settingsPage by remember { mutableStateOf(SettingsPage.HOME_SCREEN) }
    var showControlCenter by remember { mutableStateOf(false) }
    var showMusicPlayer by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var showVoice by remember { mutableStateOf(false) }
    var showProfiles by remember { mutableStateOf(false) }
    var customizeApp by remember { mutableStateOf<InstalledTvApp?>(null) }
    var renamingApp by remember { mutableStateOf<InstalledTvApp?>(null) }
    var namingFolder by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var toast by remember { mutableStateOf<String?>(null) }
    var clock by remember { mutableStateOf(format12HourTime()) }
    var homeFocusTrigger by remember { mutableIntStateOf(0) }
    var wifiConnected by remember { mutableStateOf(true) }
    var btOn by remember { mutableStateOf(false) }
    val radio = remember { com.micinematic.launcher.system.RadioBridge(context) }
    val weatherRepo = remember { com.micinematic.launcher.system.WeatherRepository(context) }
    var weather by remember { mutableStateOf<com.micinematic.launcher.system.WeatherNow?>(null) }
    var weatherRefresh by remember { mutableIntStateOf(0) }
    var homeFolder by remember { mutableStateOf<FolderRecord?>(null) }
    var pinFor by remember { mutableStateOf<(() -> Unit)?>(null) }
    var editingName by remember { mutableStateOf(false) }
    var lastHomePressMs by remember { mutableLongStateOf(0L) }

    // Phase 4: Home cursor, app menu, weather card, place search, folder naming
    val homeNav = remember { HomeNav() }
    var menuFor by remember { mutableStateOf<Pair<HomeCell, androidx.compose.ui.geometry.Rect?>?>(null) }
    var menuFromHome by remember { mutableStateOf(true) }
    var showWeather by remember { mutableStateOf(false) }
    var askingPlace by remember { mutableStateOf(false) }
    var placeResults by remember { mutableStateOf<List<com.micinematic.launcher.system.PlaceResult>?>(null) }
    var newFolderFor by remember { mutableStateOf<String?>(null) }
    var renamingFolder by remember { mutableStateOf<FolderRecord?>(null) }
    var wallpaperBusy by remember { mutableStateOf(false) }

    var localPickerMode by remember { mutableStateOf<String?>(null) }
    var scannedImages by remember { mutableStateOf<List<DeviceImageItem>>(emptyList()) }
    var pendingVoiceConfirm by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }

    // ------------------------------------------------------------------ apps (background thread)
    var installedApps by remember { mutableStateOf(AppDiscoveryRepository.lastDiscovered) }
    LaunchedEffect(appRefreshTick, profile.customLabels) {
        installedApps = withContext(Dispatchers.IO) { appRepo.discoverInstalledApps(profile.customLabels) }
    }
    val launchable = remember(installedApps) { installedApps.map { it.packageName }.toSet() }

    val kidsActive = profile.kidsMode && profile.kidsPin.length == 4
    val dockApps = remember(installedApps, profile.favoritePackages, profile.hiddenPackages, kidsActive, profile.kidsAllowed) {
        val map = installedApps.associateBy { it.packageName }
        if (kidsActive) profile.kidsAllowed.mapNotNull { map[it] }
        else profile.favoritePackages.mapNotNull { map[it] }.filter { it.packageName !in profile.hiddenPackages }
            .ifEmpty { installedApps.filter { it.packageName !in profile.hiddenPackages }.take(6) }
    }
    val cols = profile.appsPerRow.coerceIn(4, 8)
    val recentApps = remember(installedApps, profile.recentPackages, profile.recentClosed, profile.hiddenPackages, profile.showRecentsRow, kidsActive) {
        if (kidsActive || !profile.showRecentsRow) emptyList() else {
            val map = installedApps.associateBy { it.packageName }
            profile.recentPackages.filter { it !in profile.recentClosed && it !in profile.hiddenPackages }.mapNotNull { map[it] }.take(12)
        }
    }
    /** Home cells under the dock (Launcher Settings, folders, apps), in the user's order. */
    val homeCells = remember(installedApps, dockApps, profile.hiddenPackages, profile.folders, kidsActive, profile.drawerSort, profile.recentPackages, profile.homeOrder) {
        if (kidsActive) emptyList() else {
            val map = installedApps.associateBy { it.packageName }
            val dockSet = dockApps.map { it.packageName }.toSet()
            val inFolders = profile.folders.flatMap { it.packages }.toSet()
            val folders = profile.folders.map { f -> HomeCell.Folder(f, f.packages.mapNotNull { map[it] }) }
            var loose = installedApps.filter { it.packageName !in dockSet && it.packageName !in profile.hiddenPackages && it.packageName !in inFolders }
            if (profile.drawerSort == "RECENT") {
                val order = profile.recentPackages.withIndex().associate { it.value to it.index }
                loose = loose.sortedWith(compareBy({ order[it.packageName] ?: Int.MAX_VALUE }, { it.displayLabel.lowercase() }))
            }
            val cells: List<HomeCell> = listOf<HomeCell>(HomeCell.Settings) + folders + loose.map { HomeCell.App(it) }
            if (profile.homeOrder.isEmpty()) cells else {
                val idx = profile.homeOrder.withIndex().associate { it.value to it.index }
                cells.withIndex().sortedWith(compareBy({ idx[it.value.key] ?: (100000 + it.index) })).map { it.value }
            }
        }
    }
    val homeRows = remember(dockApps, recentApps, homeCells, cols, profile.homeShowAllApps, kidsActive) {
        buildList {
            add(HomeRow(HomeRowKind.DOCK, dockApps.map { HomeCell.App(it) }.ifEmpty { listOf(HomeCell.AllApps) }))
            if (recentApps.isNotEmpty()) add(HomeRow(HomeRowKind.RECENT, recentApps.take(cols).map { HomeCell.App(it) }, "Recent Apps"))
            if (profile.homeShowAllApps || kidsActive) {
                homeCells.chunked(cols).forEachIndexed { i, chunk -> add(HomeRow(HomeRowKind.APPS, chunk, if (i == 0) "All Apps" else null)) }
            } else add(HomeRow(HomeRowKind.APPS, listOf(HomeCell.Settings, HomeCell.AllApps), "More"))
        }
    }
    val islandApps = remember(installedApps, profile.islandPackages, profile.recentPackages, dockApps) {
        val map = installedApps.associateBy { it.packageName }
        profile.islandPackages.mapNotNull { map[it] }.ifEmpty {
            profile.recentPackages.mapNotNull { map[it] }.ifEmpty { dockApps }
        }.take(3)
    }
    // Warm the icon cache for the dock first, then everything else, off the main thread.
    LaunchedEffect(installedApps, profile.iconPackPackage, profile.tileStyle) {
        withContext(Dispatchers.IO) {
            dockApps.forEach { iconRepo.loadTile(it, profile.iconPackPackage, profile.tileStyle) }
            // Only what fits the memory cache, so warming never evicts the dock's tiles.
            installedApps.take(30).forEach { iconRepo.loadTile(it, profile.iconPackPackage, profile.tileStyle) }
        }
    }
    var iconPacks by remember { mutableStateOf<List<IconPackInfo>>(emptyList()) }
    LaunchedEffect(resumeTick, screen) {
        if (screen == TvScreen.SETTINGS) iconPacks = withContext(Dispatchers.IO) { iconRepo.installedIconPacks() }
    }

    // ------------------------------------------------------------------ wallpaper (full-res + pre-blurred)
    val activeWallpaper = state.wallpapers.firstOrNull { it.id == profile.activeWallpaperId }
        ?: state.wallpapers.firstOrNull()
    var wallFull by remember { mutableStateOf<ImageBitmap?>(null) }
    var wallBlur by remember { mutableStateOf<ImageBitmap?>(null) }
    var wallGlass by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(activeWallpaper?.uriString, loaded) {
        if (!loaded) return@LaunchedEffect
        val uri = activeWallpaper?.uriString ?: return@LaunchedEffect
        // Already decoded (e.g. switching back): show it this frame, no wait.
        val bmps = WallpaperImages.peek(uri) ?: WallpaperImages.load(context, uri)
        if (bmps != null) {
            wallFull = bmps.full.asImageBitmap()
            wallBlur = bmps.blurred.asImageBitmap()
            wallGlass = bmps.glass.asImageBitmap()
            withContext(Dispatchers.IO) { com.micinematic.launcher.standby.StandByDream.saveWallpaper(context, bmps.full) }
        } else {
            toast = "Couldn't open this wallpaper. It may have been moved or deleted."
        }
    }
    // 4.6 removed the old low-res pictures: on first start, fetch one online wallpaper (once).
    LaunchedEffect(loaded) {
        if (!loaded) return@LaunchedEffect
        val flags = context.getSharedPreferences("launcher_flags", android.content.Context.MODE_PRIVATE)
        if (flags.getBoolean("first_online_wallpaper", false)) return@LaunchedEffect
        // Recorded on the first attempt, so it never runs again (even if it fails or the app restarts).
        flags.edit().putBoolean("first_online_wallpaper", true).apply()
        fun builtInActive(s: PersistedLauncherState): Boolean {
            val id = s.activeProfile().activeWallpaperId
            return s.activeProfile().wallpaperMode == "ONLINE" && (id.startsWith("gen_") || s.wallpapers.none { it.id == id })
        }
        if (!builtInActive(state)) return@LaunchedEffect
        delay(1500)
        // Only while a built-in default is still showing: never replace a wallpaper the user chose.
        if (builtInActive(profileStore.readSnapshot())) {
            com.micinematic.launcher.data.WallpaperActions.refresh(context, profileStore)
        }
    }
    val rootSize = remember { mutableStateOf(IntSize.Zero) }
    val backdrop = remember(wallBlur, wallGlass, profile.glassStyle) { GlassBackdrop(wallBlur, rootSize, wallGlass, profile.glassStyle) }
    LaunchedEffect(profile.standbyColor, profile.standbyOnWallpaper) {
        com.micinematic.launcher.standby.StandByDream.saveSettings(context, profile.standbyColor.toInt(), profile.standbyOnWallpaper)
    }
    // Weather: only after the user picked a place; cached reading first, then every 30 minutes.
    LaunchedEffect(profile.weatherPlace, profile.weatherLat, profile.weatherLon, weatherRefresh) {
        if (profile.weatherPlace.isBlank()) { weather = null; return@LaunchedEffect }
        weatherRepo.cached(profile.weatherLat, profile.weatherLon)?.let { weather = it.copy(place = profile.weatherPlace) }
        while (true) {
            weatherRepo.fetch(profile.weatherPlace, profile.weatherLat, profile.weatherLon).onSuccess { weather = it }
            delay(30 * 60 * 1000L)
        }
    }

    val accentHex = if (profile.autoThemeFromWallpaper && activeWallpaper != null) activeWallpaper.accentHex else profile.accentHex
    val accentColor = remember(accentHex) { Color(accentHex) }
    val colors = remember(profile.themeMode, accentColor) { launcherColors(profile.themeMode, accentColor) }

    // ------------------------------------------------------------------ periodic + lifecycle
    LaunchedEffect(Unit) {
        while (true) {
            clock = format12HourTime()
            val w = withContext(Dispatchers.IO) { quickSettings.wifiStatus().let { it != "Not connected" } }
            val b = withContext(Dispatchers.IO) { radio.isBtOn() }
            wifiConnected = w; btOn = b
            delay(5000L)
        }
    }
    // Without Notification Access we can still tell if audio is playing: re-check every few seconds.
    LaunchedEffect(mediaState.permissionGranted, resumeTick) {
        mediaBridge.refresh()
        while (!mediaState.permissionGranted) {
            delay(4000L)
            mediaBridge.refresh()
        }
    }
    LaunchedEffect(toast) { if (toast != null) { delay(4500L); toast = null } }
    LaunchedEffect(mediaPermissionTick) {
        if (mediaScanner.hasAudioPermission()) {
            localAudioPlayer.setTracks(withContext(Dispatchers.IO) { mediaScanner.scanLocalAudio() })
        }
        if (mediaScanner.hasImagePermission() && localPickerMode != null) {
            scannedImages = withContext(Dispatchers.IO) { mediaScanner.scanLocalImages() }
        }
    }
    LaunchedEffect(profile.micOffMode, profile.voiceLanguage) {
        onSyncMicPrivacy(profile.micOffMode)
        onSyncVoiceLanguage(profile.voiceLanguage)
    }
    // Idle check without recomposing on every key press: polls the last key time.
    LaunchedEffect(profile.screensaverTimeoutSec, screensaverActive) {
        val timeout = profile.screensaverTimeoutSec
        if (timeout <= 0 || screensaverActive) return@LaunchedEffect
        while (true) {
            delay(5000L)
            if (System.currentTimeMillis() - lastInteraction() >= timeout * 1000L) { onEnterScreensaver(); break }
        }
    }

    // ------------------------------------------------------------------ app opening animation
    val openAnim = remember { Animatable(0f) }
    LaunchedEffect(resumeTick) { openAnim.snapTo(0f); homeFocusTrigger++ }

    fun launch(app: InstalledTvApp) {
        if (kidsActive && app.packageName !in profile.kidsAllowed) { toast = "Not allowed in Kids Mode"; return }
        // Start the app first (no waiting for an animation), then play the zoom while it comes up.
        val started = appRepo.launchApp(app.packageName)
        scope.launch {
            started.onSuccess {
                if (profile.openAnimation != "NONE" && profile.animationsEnabled) {
                    scope.launch {
                        openAnim.snapTo(0f)
                        openAnim.animateTo(1f, tween(when (profile.openSpeed) { "FAST" -> 160; "SLOW" -> 380; else -> 240 }))
                    }
                }
                profileStore.updateActiveProfile {
                    copy(
                        recentPackages = (listOf(app.packageName) + recentPackages.filter { it != app.packageName }).take(16),
                        recentClosed = recentClosed - app.packageName
                    )
                }
            }.onFailure {
                openAnim.snapTo(0f)
                toast = it.message ?: "Couldn't open ${app.displayLabel}"
            }
            delay(1200)
            openAnim.snapTo(0f)
        }
    }

    fun update(transform: (LauncherProfileConfig) -> LauncherProfileConfig) {
        scope.launch { profileStore.updateActiveProfile { transform(this) } }
    }

    /** One press = a new wallpaper from the chosen type (online source + topic, emoji, gradient, saved). */
    fun newWallpaper() {
        if (wallpaperBusy) return
        wallpaperBusy = true
        if (profile.wallpaperMode == "ONLINE") toast = "Finding a new wallpaper…"
        scope.launch {
            com.micinematic.launcher.data.WallpaperActions.refresh(context, profileStore)
                .onSuccess { toast = it }
                .onFailure { toast = it.message ?: "Couldn't change the wallpaper" }
            wallpaperBusy = false
        }
    }

    fun rotateWallpaper(direction: Int) {
        val pool = state.wallpapers.filter { it.collection in profile.rotationCollections }.ifEmpty { state.wallpapers }
        if (pool.isEmpty()) return
        val idx = pool.indexOfFirst { it.id == profile.activeWallpaperId }
        val next = pool[(if (idx == -1) 0 else idx + direction + pool.size) % pool.size]
        update { it.copy(activeWallpaperId = next.id, lastRotatedAtEpochMs = System.currentTimeMillis()) }
    }

    fun openAccess() {
        mediaBridge.openNotificationAccessSettings()
            .onSuccess { toast = it }
            .onFailure { toast = it.message }
    }

    fun transport(local: () -> Unit, remote: () -> Unit) {
        if (resolveNowPlaying(mediaState, localAudioState)?.isLocal == true) local() else remote()
    }

    /** In Kids Mode, grown-up screens ask for the parent PIN first. */
    fun guarded(action: () -> Unit) {
        if (kidsActive) pinFor = action else action()
    }

    // Home button: one press returns to Home, two quick presses open Recent Apps.
    LaunchedEffect(homePressTick) {
        if (homePressTick == 0) return@LaunchedEffect
        val now = System.currentTimeMillis()
        val double = now - lastHomePressMs < 550L && profile.doubleHomeRecents
        lastHomePressMs = now
        if (screensaverActive) onExitScreensaver()
        showControlCenter = false; showSearch = false; showVoice = false; showMusicPlayer = false; homeFolder = null
        menuFor = null; showWeather = false; placeResults = null; askingPlace = false
        if (!double) { homeNav.row = 0; homeNav.col = 0; homeNav.rowStart.clear(); homeNav.moving = null }
        screen = if (double) TvScreen.RECENTS else TvScreen.HOME
        if (!double) homeFocusTrigger++
    }

    // ------------------------------------------------------------------ voice commands (unchanged behaviour)
    fun executeVoiceCommand(raw: String) {
        val cmd = raw.lowercase()
        val reply = when {
            "screensaver" in cmd || "standby" in cmd -> { showVoice = false; onEnterScreensaver(); "Starting standby." }
            "next wallpaper" in cmd || "change wallpaper" in cmd -> { rotateWallpaper(1); "Switched to the next wallpaper." }
            "previous wallpaper" in cmd -> { rotateWallpaper(-1); "Switched to the previous wallpaper." }
            "recent" in cmd -> { showVoice = false; screen = TvScreen.RECENTS; "Opening recent apps." }
            "pause" in cmd || "play" in cmd || "resume" in cmd -> {
                transport({ localAudioPlayer.togglePlayPause() }, { mediaBridge.togglePlayPause() }); "Toggled music playback."
            }
            "music" in cmd -> { showVoice = false; showMusicPlayer = true; "Opening the music player." }
            "wifi" in cmd || "wi-fi" in cmd -> { showVoice = false; quickSettings.openWifiSettings(); "Opening Wi-Fi settings." }
            "bluetooth" in cmd -> { showVoice = false; quickSettings.openBluetoothSettings(); "Opening Bluetooth settings." }
            "settings" in cmd -> { showVoice = false; screen = TvScreen.SETTINGS; "Opening launcher settings." }
            "watchlist" in cmd -> { showVoice = false; screen = TvScreen.WATCHLIST; "Opening your watchlist." }
            "apps" in cmd -> { showVoice = false; screen = TvScreen.ALL_APPS; "Opening all apps." }
            "home" in cmd -> { showVoice = false; screen = TvScreen.HOME; "Back to Home." }
            "reset" in cmd -> {
                pendingVoiceConfirm = "Reset all launcher settings" to { scope.launch { profileStore.resetDefaults() } }
                "Please confirm resetting all launcher settings on screen."
            }
            else -> {
                val match = installedApps.firstOrNull { cmd.contains(it.displayLabel.lowercase()) }
                if (match != null) { showVoice = false; launch(match); "Opening ${match.displayLabel}." }
                else "Heard \"$raw\". Try: open settings, next wallpaper, play music, or an app name."
            }
        }
        onRecordVoiceExchange(raw, reply, profile.voiceSpeechRate)
    }
    LaunchedEffect(pendingSpokenCommand) {
        val item = pendingSpokenCommand ?: return@LaunchedEffect
        executeVoiceCommand(item.second)
        onConsumeSpokenCommand()
    }

    // ------------------------------------------------------------------ Back for overlays without their own handler
    val simpleOverlay = showSearch || showVoice || showProfiles || localPickerMode != null ||
        customizeApp != null || renamingApp != null || namingFolder || showMusicPlayer || homeFolder != null || pinFor != null || editingName
    LaunchedEffect(simpleOverlay, showSearch, showVoice, showProfiles, localPickerMode, customizeApp, renamingApp, namingFolder, showMusicPlayer, homeFolder, pinFor, editingName) {
        onOverlayStateChanged(simpleOverlay) {
            when {
                pinFor != null -> pinFor = null
                editingName -> editingName = false
                homeFolder != null -> homeFolder = null
                localPickerMode != null -> localPickerMode = null
                renamingApp != null -> renamingApp = null
                namingFolder -> namingFolder = false
                customizeApp != null -> customizeApp = null
                showVoice -> { onStopVoice(); showVoice = false }
                showSearch -> showSearch = false
                showProfiles -> showProfiles = false
                showMusicPlayer -> showMusicPlayer = false
            }
        }
    }
    // Home takes the remote only while nothing is open over it; then focus goes back to the
    // item the cursor was on (the cursor itself is kept in homeNav).
    val setupShowing = loaded && !state.setupDone && screen == TvScreen.HOME
    val homeInteractive = screen == TvScreen.HOME && !screensaverActive && !setupShowing &&
        !showControlCenter && !showMusicPlayer && !showSearch && !showVoice && !showProfiles &&
        menuFor == null && !showWeather && !askingPlace && placeResults == null && homeFolder == null &&
        customizeApp == null && renamingApp == null && !namingFolder && renamingFolder == null &&
        localPickerMode == null && pinFor == null && !editingName && pendingVoiceConfirm == null

    // Any change of the top layer tells the key filter to drop key-ups from the previous layer.
    KeyLayer(homeInteractive, screen, showControlCenter, showMusicPlayer, showSearch, showVoice, menuFor == null, showWeather, simpleOverlay)

    fun activateCell(cell: HomeCell) {
        when (cell) {
            is HomeCell.App -> launch(cell.app)
            is HomeCell.Folder -> homeFolder = cell.folder
            HomeCell.Settings -> guarded { settingsPage = SettingsPage.HOME_SCREEN; screen = TvScreen.SETTINGS }
            HomeCell.AllApps -> if (!kidsActive) screen = TvScreen.ALL_APPS
        }
    }

    fun moveCell(kind: HomeRowKind, key: String, delta: Int) {
        if (kind == HomeRowKind.DOCK) {
            update { p ->
                val list = (if (p.favoritePackages.isEmpty()) dockApps.map { it.packageName } else p.favoritePackages).toMutableList()
                val i = list.indexOf(key); val t = i + delta
                if (i >= 0 && t in list.indices) { val tmp = list[t]; list[t] = list[i]; list[i] = tmp }
                p.copy(favoritePackages = list)
            }
        } else if (kind == HomeRowKind.APPS) {
            val keys = homeCells.map { it.key }.toMutableList()
            val i = keys.indexOf(key); val t = i + delta
            if (i >= 0 && t in keys.indices) { val tmp = keys[t]; keys[t] = keys[i]; keys[i] = tmp }
            update { it.copy(homeOrder = keys) }
        }
    }

    fun onMenuPick(id: String, cell: HomeCell) {
        menuFor = null
        when (cell) {
            is HomeCell.App -> {
                val app = cell.app
                val pkg = app.packageName
                when {
                    id == "open" -> launch(app)
                    id == "move" -> homeNav.moving = cell.key
                    id == "fav" -> {
                        val wasFav = pkg in (if (profile.favoritePackages.isEmpty()) dockApps.map { it.packageName } else profile.favoritePackages)
                        toast = if (wasFav) "Removed ${app.displayLabel} from Favourites" else "Added ${app.displayLabel} to Favourites"
                        val dockNow = dockApps.map { it.packageName }
                        update { p ->
                            val base = if (p.favoritePackages.isEmpty()) dockNow else p.favoritePackages
                            p.copy(favoritePackages = if (pkg in base) base - pkg else base + pkg)
                        }
                    }
                    id.startsWith("folder:") -> {
                        val i = id.removePrefix("folder:").toIntOrNull() ?: return
                        update { p ->
                            p.copy(folders = p.folders.mapIndexed { j, f ->
                                if (j != i) f.copy(packages = f.packages - pkg)
                                else f.copy(packages = if (pkg in f.packages) f.packages - pkg else f.packages + pkg)
                            })
                        }
                    }
                    id == "newfolder" -> { newFolderFor = pkg; namingFolder = true }
                    id == "icon" -> {
                        localPickerMode = "ICON:$pkg"
                        if (mediaScanner.hasImagePermission()) scope.launch { scannedImages = withContext(Dispatchers.IO) { mediaScanner.scanLocalImages() } }
                    }
                    id == "reseticon" -> {
                        appRepo.restoreOriginalIcon(pkg); iconRepo.clearMemory(); onIconsMutated()
                        update { p -> p.copy(customIconPresets = p.customIconPresets - pkg) }
                    }
                    id == "rename" -> renamingApp = app
                    id == "info" -> quickSettings.openAppDetails(pkg).onFailure { toast = it.message }
                    id == "hide" -> {
                        update { p -> p.copy(hiddenPackages = p.hiddenPackages + pkg, favoritePackages = p.favoritePackages - pkg) }
                        toast = "${app.displayLabel} is hidden. Bring it back in Settings › Hidden Apps."
                    }
                    id == "disable" -> quickSettings.openAppDetails(pkg)
                        .onSuccess { toast = "Choose Disable on this screen" }
                        .onFailure { toast = it.message }
                    id == "uninstall" -> quickSettings.uninstall(pkg).onFailure { toast = it.message }
                }
            }
            is HomeCell.Folder -> when (id) {
                "open" -> homeFolder = cell.folder
                "move" -> homeNav.moving = cell.key
                "renamefolder" -> renamingFolder = cell.folder
                "deletefolder" -> update { p -> p.copy(folders = p.folders.filterNot { it.id == cell.folder.id }) }
            }
            else -> activateCell(cell)
        }
    }

    val nowPlaying = resolveNowPlaying(mediaState, localAudioState)

    CompositionLocalProvider(
        LocalLauncherColors provides colors,
        LocalGlassBackdrop provides backdrop,
        LocalIconRepository provides iconRepo,
        LocalIconPack provides profile.iconPackPackage,
        LocalTileStyle provides profile.tileStyle
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF05070C))
                .onSizeChanged { rootSize.value = it }
                .clickable(enabled = screensaverActive) { onExitScreensaver() }
        ) {
            // LAYER 1: wallpaper at full resolution, high-quality filtering, cropped to fill.
            Crossfade(targetState = wallFull, animationSpec = tween(450), label = "wallpaper") { bmp ->
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = activeWallpaper?.title,
                        contentScale = ContentScale.Crop,
                        // Decoded at exactly the screen size, so it's drawn 1:1 (cheap filtering is enough).
                        filterQuality = FilterQuality.Low,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            if (screensaverActive) {
                IdleOverlay(profile, weather)
            }

            if (!screensaverActive) {
                // Soft bottom shade so the dock reads well on bright wallpapers.
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            0f to Color(0x33000000), 0.25f to Color.Transparent, 0.7f to Color.Transparent, 1f to Color(0x80000000)
                        )
                    )
                )

                // LAYER 2: Home (fades/zooms away while an app opens)
                val homeVisible = screen == TvScreen.HOME && !showMusicPlayer
                if (homeVisible) {
                    Box(
                        modifier = Modifier.fillMaxSize().graphicsLayer {
                            val t = openAnim.value
                            when (profile.openAnimation) {
                                "ZOOM" -> { scaleX = 1f + 0.18f * t; scaleY = 1f + 0.18f * t; alpha = 1f - t }
                                "REVEAL" -> { scaleX = 1f + 0.05f * t; scaleY = 1f + 0.05f * t; alpha = 1f - 0.85f * t }
                                "FADE" -> alpha = 1f - t
                                "RISE", "SLIDE_UP" -> { translationY = -size.height * 0.25f * t; alpha = 1f - t }
                                "POP" -> { val k = 1f - 0.1f * t; scaleX = k; scaleY = k; alpha = 1f - t }
                                else -> Unit
                            }
                        }
                    ) {
                        HomeScreen(
                            profile = profile,
                            rows = homeRows,
                            islandApps = islandApps,
                            nav = homeNav,
                            interactive = homeInteractive,
                            focusTick = homeFocusTrigger,
                            wifiConnected = wifiConnected,
                            btOn = btOn,
                            weather = weather,
                            nowPlaying = nowPlaying,
                            toast = null,
                            kidsMode = kidsActive,
                            onActivate = { activateCell(it) },
                            onCellMenu = { cell, rect -> if (cell !is HomeCell.Settings && cell !is HomeCell.AllApps) { menuFromHome = true; menuFor = cell to rect } },
                            onMoveCell = { kind, key, delta -> moveCell(kind, key, delta) },
                            onLaunchShortcut = { launch(it) },
                            onOpenControlCenter = { guarded { showControlCenter = true } },
                            onOpenWeather = { showWeather = true; if (weather == null && profile.weatherPlace.isNotBlank()) weatherRefresh++ },
                            onNewWallpaper = { newWallpaper() },
                            onOpenSearch = { if (!kidsActive) showSearch = true },
                            onOpenPlayer = { showMusicPlayer = true }
                        )
                    }
                }

                if (homeVisible && profile.openAnimation == "REVEAL" && openAnim.value > 0f) {
                    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                        val r = kotlin.math.hypot(size.width, size.height) / 2f
                        drawCircle(Color.Black, radius = r * openAnim.value)
                    }
                }

                // LAYER 3: full screens
                when (screen) {
                    TvScreen.ALL_APPS -> AllAppsScreen(
                        profile = profile,
                        installedApps = installedApps,
                        onLaunch = { launch(it) },
                        onAppOptions = { menuFromHome = false; menuFor = HomeCell.App(it) to null },
                        onOpenSearch = { showSearch = true },
                        onClose = { screen = TvScreen.HOME }
                    )
                    TvScreen.RECENTS -> Box(Modifier.fillMaxSize()) {
                        RecentAppsScreen(
                            installedApps = installedApps,
                            launcherRecents = profile.recentPackages,
                            closedAt = profile.recentClosed,
                            cardSize = profile.recentCardSize,
                            showRam = profile.recentShowRam,
                            quickSettings = quickSettings,
                            resumeTick = resumeTick,
                            onOpenApp = { launch(it) },
                            onClosed = { pkg ->
                                val now = System.currentTimeMillis()
                                update { p ->
                                    val names = if (pkg != null) listOf(pkg) else (p.recentPackages + installedApps.map { it.packageName })
                                    p.copy(recentClosed = p.recentClosed + names.associateWith { now })
                                }
                            },
                            onMessage = { toast = it },
                            onClose = { screen = TvScreen.HOME }
                        )
                        toast?.let { msg ->
                            Text(
                                msg, color = Color.White, fontSize = 12.sp,
                                modifier = Modifier.align(Alignment.TopCenter).padding(top = 90.dp)
                                    .liquidGlass(RoundedCornerShape(14.dp), strong = true).padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                    TvScreen.WATCHLIST -> Box(Modifier.fillMaxSize()) {
                        BlurredWallpaperLayer()
                        BackHandler { screen = TvScreen.SETTINGS }
                        Box(Modifier.fillMaxSize().padding(horizontal = 40.dp, vertical = 24.dp)) {
                            WatchlistScreen(
                                profile = profile,
                                installedApps = installedApps,
                                accentColor = accentColor,
                                onAddWatchlistItem = { title, app, avail ->
                                    update {
                                        it.copy(watchlist = listOf(WatchlistRecord("wl_${System.currentTimeMillis()}", title, app.packageName, app.displayLabel, avail)) + it.watchlist)
                                    }
                                },
                                onToggleWatchedItem = { id -> update { p -> p.copy(watchlist = p.watchlist.map { if (it.id == id) it.copy(watched = !it.watched) else it }) } },
                                onRemoveWatchlistItem = { id -> update { p -> p.copy(watchlist = p.watchlist.filterNot { it.id == id }) } },
                                onOpenApp = { pkg -> appRepo.launchApp(pkg).onFailure { toast = it.message } }
                            )
                        }
                    }
                    TvScreen.SETTINGS -> {
                        val deps = SettingsDeps(
                            state = state,
                            profile = profile,
                            installedApps = installedApps,
                            media = mediaState,
                            quickSettings = quickSettings,
                            radio = radio,
                            weather = weather,
                            iconPacks = iconPacks,
                            wallpaperFull = wallFull,
                            versionName = versionName,
                            notificationAccessOn = mediaBridge.isNotificationListenerEnabled(),
                            lowRamBlocked = mediaBridge.isLowRamBlocked(),
                            olderCopyPackage = remember(resumeTick) { mediaBridge.olderCopyInstalled() },
                            hasUsageAccess = remember(resumeTick) { quickSettings.hasUsageAccess() },
                            hasStoragePermission = remember(resumeTick, mediaPermissionTick) { mediaScanner.hasImagePermission() },
                            update = { t -> update(t) },
                            applyWallpaper = { id -> update { it.copy(activeWallpaperId = id, lastRotatedAtEpochMs = System.currentTimeMillis()) } },
                            nextWallpaper = { rotateWallpaper(1) },
                            addEmojiWallpaper = { spec ->
                                scope.launch { com.micinematic.launcher.data.WallpaperActions.addAndApply(profileStore, com.micinematic.launcher.data.WallpaperActions.emojiEntry(spec)) }
                            },
                            newWallpaper = { newWallpaper() },
                            wallpaperBusy = wallpaperBusy,
                            clearOnlineWallpapers = {
                                scope.launch {
                                    withContext(Dispatchers.IO) { com.micinematic.launcher.data.OnlineWallpaperRepository(context).clearAll() }
                                    profileStore.updateState {
                                        val left = wallpapers.filterNot { it.collection == WallpaperCollection.ONLINE }
                                        copy(wallpapers = left, profiles = profiles.map { pr -> if (left.none { it.id == pr.activeWallpaperId }) pr.copy(activeWallpaperId = left.first().id) else pr })
                                    }
                                    toast = "Downloaded wallpapers cleared"
                                }
                            },
                            removeWallpaper = { id ->
                                scope.launch {
                                    profileStore.updateState {
                                        copy(
                                            wallpapers = wallpapers.filterNot { it.id == id },
                                            profiles = profiles.map { if (it.activeWallpaperId == id) it.copy(activeWallpaperId = "gen_aurora") else it }
                                        )
                                    }
                                }
                            },
                            openTvGalleryPicker = {
                                localPickerMode = "WALLPAPER"
                                if (mediaScanner.hasImagePermission()) scope.launch {
                                    scannedImages = withContext(Dispatchers.IO) { mediaScanner.scanLocalImages() }
                                }
                            },
                            openSystemFilePicker = { onOpenSafWallpaperPicker(WallpaperCollection.CUSTOM) },
                            scheduleRotation = { wallpaperRepo.scheduleAutomaticRotation(it) },
                            startScreensaver = onEnterScreensaver,
                            openProfiles = { showProfiles = true },
                            openWatchlist = { screen = TvScreen.WATCHLIST },
                            openRecents = { screen = TvScreen.RECENTS },
                            openMusicPlayer = { showMusicPlayer = true },
                            openNotificationAccess = { openAccess() },
                            requestStoragePermission = onRequestStoragePermission,
                            requestMicPermission = onRequestMicPermission,
                            requestLocationPermission = onRequestLocationPermission,
                            searchPlaces = { q -> weatherRepo.searchPlaces(q) },
                            refreshWeather = { weatherRefresh++ },
                            runSetup = { scope.launch { profileStore.updateState { copy(setupDone = false) } } },
                            restartLauncher = onRestartLauncher,
                            clearIconCache = {
                                scope.launch(Dispatchers.IO) { iconRepo.clearAll() }
                                onIconsMutated()
                            },
                            createFolder = { namingFolder = true },
                            deleteFolder = { id -> update { p -> p.copy(folders = p.folders.filterNot { it.id == id }) } },
                            backup = {
                                scope.launch {
                                    val res = runCatching {
                                        val dir = context.getExternalFilesDir(null) ?: context.filesDir
                                        val f = File(dir, BACKUP_FILE)
                                        f.writeText(profileStore.exportJson())
                                        f
                                    }
                                    toast = res.fold({ "Backed up to ${it.absolutePath}" }, { "Backup failed: ${it.message}" })
                                }
                            },
                            restore = {
                                scope.launch {
                                    val dir = context.getExternalFilesDir(null) ?: context.filesDir
                                    val f = File(dir, BACKUP_FILE)
                                    toast = if (!f.exists()) "No backup found yet. Use \"Back up settings now\" first."
                                    else if (profileStore.importJson(f.readText())) "Settings restored from backup."
                                    else "That backup file couldn't be read."
                                }
                            },
                            reset = {
                                if (confirmReset) {
                                    confirmReset = false
                                    scope.launch { profileStore.resetDefaults() }
                                    toast = "Launcher settings reset to defaults."
                                } else {
                                    confirmReset = true
                                    toast = "Press OK again to reset all launcher settings."
                                    scope.launch { delay(5000); confirmReset = false }
                                }
                            },
                            message = { toast = it }
                        )
                        // permissionTick is read so the page re-checks Location right after it's granted.
                        if (permissionTick >= 0) IosSettingsScreen(deps = deps, initialPage = settingsPage, onClose = { screen = TvScreen.HOME })
                        toast?.let { msg ->
                            Box(Modifier.fillMaxSize().padding(bottom = 18.dp), contentAlignment = Alignment.BottomCenter) {
                                Text(
                                    msg, color = colors.text, fontSize = 12.sp,
                                    modifier = Modifier.widthIn(max = 640.dp)
                                        .liquidGlass(RoundedCornerShape(14.dp), strong = true)
                                        .padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                    TvScreen.HOME -> Unit
                }

                // Control center: dims + blurs Home, panel slides in from the right.
                AnimatedVisibility(visible = showControlCenter, enter = fadeIn(tween(200)), exit = fadeOut(tween(200))) {
                    BlurredWallpaperLayer(dim = Color(0x55000000))
                }
                AnimatedVisibility(
                    visible = showControlCenter,
                    enter = slideInHorizontally(tween(260)) { it } + fadeIn(tween(200)),
                    exit = slideOutHorizontally(tween(220)) { it } + fadeOut(tween(180)),
                    modifier = Modifier.align(Alignment.TopEnd)
                ) {
                    ControlCenterPanel(
                        profile = profile,
                        time = clock,
                        quickSettings = quickSettings,
                        radio = radio,
                        onOpenLauncherSettings = { showControlCenter = false; settingsPage = SettingsPage.HOME_SCREEN; screen = TvScreen.SETTINGS },
                        onOpenWifiPage = { showControlCenter = false; settingsPage = SettingsPage.WIFI; screen = TvScreen.SETTINGS },
                        onOpenBluetoothPage = { showControlCenter = false; settingsPage = SettingsPage.BLUETOOTH; screen = TvScreen.SETTINGS },
                        onNewWallpaper = { newWallpaper() },
                        onOpenRecents = { showControlCenter = false; screen = TvScreen.RECENTS },
                        onStartStandby = { showControlCenter = false; onEnterScreensaver() },
                        onOpenWeather = { showControlCenter = false; showWeather = true },
                        onOpenSearch = { showControlCenter = false; showSearch = true },
                        onToggleDark = { update { it.copy(themeMode = if (it.themeMode == "LIGHT") "DARK" else "LIGHT") } },
                        onSaveTiles = { t -> update { it.copy(ccTiles = t) } },
                        onMessage = { toast = it },
                        onClose = { showControlCenter = false },
                        modifier = Modifier.padding(top = 22.dp, end = 30.dp)
                    )
                }
            }

            // ------------------------------------------------------------------ dialogs & overlays
            if (!screensaverActive) {
                homeFolder?.let { folder ->
                    val live = profile.folders.firstOrNull { it.id == folder.id } ?: folder
                    val map = installedApps.associateBy { it.packageName }
                    Box(Modifier.fillMaxSize().focusTrap()) {
                        FolderOverlay(
                            folder = live,
                            apps = live.packages.mapNotNull { map[it] },
                            profile = profile,
                            onLaunch = { homeFolder = null; launch(it) },
                            onAppOptions = { menuFromHome = false; menuFor = HomeCell.App(it) to null },
                            onClose = { homeFolder = null }
                        )
                    }
                }

                if (loaded && !state.setupDone && screen == TvScreen.HOME) {
                    Box(Modifier.fillMaxSize().focusTrap()) {
                        SetupFlow(
                            profile = profile,
                            isDefaultLauncher = remember(resumeTick) { quickSettings.isDefaultLauncher() },
                            hasUsageAccess = remember(resumeTick) { quickSettings.hasUsageAccess() },
                            notificationAccessOn = remember(resumeTick) { mediaBridge.isNotificationListenerEnabled() },
                            hasLocation = remember(resumeTick, permissionTick) { radio.hasLocationPermission() },
                            onEditName = { editingName = true },
                            update = { t -> update(t) },
                            openUsageAccess = { quickSettings.openUsageAccessSettings().onFailure { toast = it.message } },
                            openNotificationAccess = { openAccess() },
                            requestLocation = onRequestLocationPermission,
                            openDefaultHome = { quickSettings.openDefaultHomeSelector().onFailure { toast = it.message } },
                            onFinish = { scope.launch { profileStore.updateState { copy(setupDone = true) } }; homeFocusTrigger++ }
                        )
                    }
                }

                if (editingName) {
                    Box(Modifier.fillMaxSize().focusTrap()) {
                        TvKeyboardDialog(
                            title = "Your name",
                            initialValue = profile.name,
                            onDismiss = { editingName = false },
                            onConfirm = { v -> editingName = false; if (v.isNotBlank()) update { it.copy(name = v.trim()) } }
                        )
                    }
                }

                pinFor?.let { action ->
                    Box(Modifier.fillMaxSize().focusTrap()) {
                        PinDialog("Enter your 4-digit PIN", "Kids Mode is on", onDismiss = { pinFor = null }) { pin ->
                            if (pin == profile.kidsPin) { pinFor = null; action() } else toast = "Wrong PIN, try again"
                        }
                    }
                }

                customizeApp?.let { target ->
                    val app = installedApps.firstOrNull { it.packageName == target.packageName } ?: target
                    TvAppCustomizationDialog(
                        app = app,
                        appRepo = appRepo,
                        iconSizeDp = 64,
                        iconShapeStyle = profile.iconShapeStyle,
                        tvOsGlossSheen = profile.tvOsGlossSheen,
                        currentPreset = profile.customIconPresets[app.packageName],
                        isFavorite = app.packageName in profile.favoritePackages,
                        isHidden = app.packageName in profile.hiddenPackages,
                        folders = profile.folders,
                        accentColor = accentColor,
                        onLaunchApp = { customizeApp = null; launch(app) },
                        onToggleFavorite = {
                            update { p ->
                                val base = if (p.favoritePackages.isEmpty()) dockApps.map { it.packageName } else p.favoritePackages
                                p.copy(favoritePackages = if (app.packageName in base) base - app.packageName else base + app.packageName)
                            }
                        },
                        onMoveFavorite = { dir ->
                            update { p ->
                                val list = p.favoritePackages.toMutableList()
                                val i = list.indexOf(app.packageName); val t = i + dir
                                if (i >= 0 && t in list.indices) { val tmp = list[t]; list[t] = list[i]; list[i] = tmp }
                                p.copy(favoritePackages = list)
                            }
                        },
                        onPickLocalCustomIcon = {
                            localPickerMode = "ICON:${app.packageName}"
                            if (mediaScanner.hasImagePermission()) scope.launch {
                                scannedImages = withContext(Dispatchers.IO) { mediaScanner.scanLocalImages() }
                            }
                            customizeApp = null
                        },
                        onOpenSystemIconPicker = { onOpenSafIconPicker(app.packageName); customizeApp = null },
                        onSelectIconPreset = { },
                        onRestoreDefaultIcon = {
                            appRepo.restoreOriginalIcon(app.packageName)
                            iconRepo.clearMemory()
                            onIconsMutated()
                            update { p -> p.copy(customIconPresets = p.customIconPresets - app.packageName) }
                        },
                        onRenameApp = { renamingApp = app; customizeApp = null },
                        onToggleHidden = {
                            update { p -> p.copy(hiddenPackages = if (app.packageName in p.hiddenPackages) p.hiddenPackages - app.packageName else p.hiddenPackages + app.packageName) }
                            customizeApp = null
                        },
                        onToggleFolder = { folderId ->
                            update { p ->
                                p.copy(folders = p.folders.map { f ->
                                    if (f.id != folderId) f
                                    else f.copy(packages = if (app.packageName in f.packages) f.packages - app.packageName else f.packages + app.packageName)
                                })
                            }
                        },
                        onDismiss = { customizeApp = null }
                    )
                }

                renamingApp?.let { app ->
                    Box(Modifier.fillMaxSize().focusTrap()) {
                        TvOnScreenKeyboardDialog(
                            title = "Rename ${app.label}",
                            initialValue = app.displayLabel,
                            placeholder = app.label,
                            accentColor = accentColor,
                            onDismiss = { renamingApp = null },
                            onConfirm = { newLabel ->
                                update { p ->
                                    val next = p.customLabels.toMutableMap()
                                    if (newLabel.isBlank()) next.remove(app.packageName) else next[app.packageName] = newLabel
                                    p.copy(customLabels = next)
                                }
                                renamingApp = null
                            }
                        )
                    }
                }

                if (namingFolder) {
                    Box(Modifier.fillMaxSize().focusTrap()) {
                        TvOnScreenKeyboardDialog(
                            title = "New folder name",
                            initialValue = "",
                            placeholder = "e.g. Movies",
                            accentColor = accentColor,
                            onDismiss = { namingFolder = false; newFolderFor = null },
                            onConfirm = { name ->
                                val first = newFolderFor
                                if (name.isNotBlank()) update { p ->
                                    p.copy(folders = p.folders.map { f -> if (first != null) f.copy(packages = f.packages - first) else f } +
                                        FolderRecord("fld_${System.currentTimeMillis()}", name.trim(), listOfNotNull(first)))
                                }
                                newFolderFor = null
                                namingFolder = false
                            }
                        )
                    }
                }

                menuFor?.let { (cell, rect) ->
                    val title = cellLabel(cell)
                    val entries = when (cell) {
                        is HomeCell.App -> appMenuEntries(
                            isFavourite = cell.app.packageName in (if (profile.favoritePackages.isEmpty()) dockApps.map { it.packageName } else profile.favoritePackages),
                            canMove = menuFromHome && screen == TvScreen.HOME,
                            folders = profile.folders.map { it.name to (cell.app.packageName in it.packages) },
                            hasCustomIcon = cell.app.customIconFilePath != null
                        )
                        is HomeCell.Folder -> folderMenuEntries()
                        else -> emptyList()
                    }
                    GlassMenu(title = title, entries = entries, anchor = rect, onPick = { onMenuPick(it, cell) }, onDismiss = { menuFor = null })
                }

                if (showWeather) {
                    WeatherCard(
                        weather = weather,
                        place = profile.weatherPlace,
                        fahrenheit = profile.weatherFahrenheit,
                        onChangePlace = { askingPlace = true },
                        onRefresh = { weatherRefresh++; toast = "Updating the weather…" },
                        onToggleUnit = { update { it.copy(weatherFahrenheit = !it.weatherFahrenheit) } },
                        onClose = { showWeather = false },
                        active = !askingPlace && placeResults == null
                    )
                }

                if (askingPlace) {
                    FocusTrapBox(Modifier.fillMaxSize()) {
                        TvKeyboardDialog(
                            title = "City, town or area",
                            initialValue = "",
                            onDismiss = { askingPlace = false },
                            onConfirm = { q ->
                                askingPlace = false
                                if (q.isNotBlank()) scope.launch {
                                    weatherRepo.searchPlaces(q)
                                        .onSuccess { list -> if (list.isEmpty()) toast = "Couldn't find $q. Check the spelling or try a nearby city." else placeResults = list }
                                        .onFailure { toast = "Couldn't reach the weather service" }
                                }
                            }
                        )
                    }
                }

                placeResults?.let { list ->
                    GlassMenu(
                        title = "Choose your city",
                        entries = list.mapIndexed { i, r -> MenuEntry("p$i", if (r.detail.isBlank()) r.name else "${r.name}, ${r.detail}", Icons.Rounded.LocationOn) },
                        anchor = null,
                        onPick = { id ->
                            val r = list.getOrNull(id.removePrefix("p").toIntOrNull() ?: -1)
                            placeResults = null
                            if (r != null) {
                                update { it.copy(weatherPlace = r.name, weatherLat = r.lat, weatherLon = r.lon) }
                                scope.launch { delay(300); weatherRefresh++ }
                            }
                        },
                        onDismiss = { placeResults = null }
                    )
                }

                renamingFolder?.let { folder ->
                    FocusTrapBox(Modifier.fillMaxSize()) {
                        TvKeyboardDialog(
                            title = "Folder name",
                            initialValue = folder.name,
                            onDismiss = { renamingFolder = null },
                            onConfirm = { v ->
                                renamingFolder = null
                                if (v.isNotBlank()) update { p -> p.copy(folders = p.folders.map { if (it.id == folder.id) it.copy(name = v.trim()) else it }) }
                            }
                        )
                    }
                }

                if (showMusicPlayer) {
                    BackHandler { showMusicPlayer = false }
                    Box(Modifier.fillMaxSize().focusTrap()) {
                        MusicPlayerScreen(
                            mediaState = mediaState,
                            localAudioState = localAudioState,
                            hasAudioPermission = mediaScanner.hasAudioPermission(),
                            mediaBridge = mediaBridge,
                            localAudioPlayer = localAudioPlayer,
                            accentColor = accentColor,
                            onRequestAudioPermission = onRequestStoragePermission,
                            onScanLocalAudio = { localAudioPlayer.setTracks(mediaScanner.scanLocalAudio()) },
                            onOpenAllApps = { screen = TvScreen.ALL_APPS },
                            onClose = { showMusicPlayer = false }
                        )
                    }
                }

                if (showSearch) {
                    BackHandler(enabled = !showVoice) { showSearch = false }
                    Box(Modifier.fillMaxSize().focusTrap()) {
                        SearchOverlay(
                            profile = profile,
                            installedApps = installedApps,
                            wallpapers = state.wallpapers,
                            appRepo = appRepo,
                            accentColor = accentColor,
                            onLaunchApp = { launch(it) },
                            onOpenWatchlistPackage = { pkg -> appRepo.launchApp(pkg) },
                            onApplyWallpaper = { id -> update { it.copy(activeWallpaperId = id) } },
                            onSaveHistory = { term ->
                                if (profile.saveSearchHistory) update { p -> p.copy(searchHistory = (listOf(term) + p.searchHistory.filter { it != term }).take(8)) }
                            },
                            onClearHistory = { update { it.copy(searchHistory = emptyList()) } },
                            onOpenVoice = { showVoice = true },
                            onClose = { showSearch = false }
                        )
                    }
                }

                if (showVoice) {
                    BackHandler { onStopVoice(); showVoice = false }
                    Box(Modifier.fillMaxSize().focusTrap()) {
                        VoiceOverlay(
                            micOffMode = profile.micOffMode,
                            hasMicPermission = hasMicPermission,
                            listening = voiceListening,
                            partialTranscript = voicePartial,
                            voiceError = voiceError,
                            history = voiceHistory,
                            pendingConfirmLabel = pendingVoiceConfirm?.first,
                            accentColor = accentColor,
                            onToggleMicOff = { update { it.copy(micOffMode = !it.micOffMode) } },
                            onRequestMicPermission = onRequestMicPermission,
                            onStartListening = onStartVoice,
                            onStopListening = onStopVoice,
                            onRunQuickCommand = { executeVoiceCommand(it) },
                            onConfirmPending = { pendingVoiceConfirm?.second?.invoke(); pendingVoiceConfirm = null },
                            onCancelPending = { pendingVoiceConfirm = null },
                            onClearHistory = onClearVoiceHistory,
                            onClose = { onStopVoice(); showVoice = false }
                        )
                    }
                }

                if (showProfiles) {
                    BackHandler { showProfiles = false }
                    Box(Modifier.fillMaxSize().focusTrap()) {
                        ProfileSwitcherOverlay(
                            profiles = state.profiles,
                            activeProfileId = state.activeProfileId,
                            accentColor = accentColor,
                            onSelectProfile = { id -> scope.launch { profileStore.updateState { copy(activeProfileId = id) } } },
                            onCreateProfile = { name ->
                                scope.launch {
                                    val newProf = LauncherProfileConfig(id = "prof_${System.currentTimeMillis()}", name = name, activeWallpaperId = profile.activeWallpaperId)
                                    profileStore.updateState { copy(activeProfileId = newProf.id, profiles = profiles + newProf) }
                                }
                            },
                            onRenameProfile = { id, newName ->
                                scope.launch { profileStore.updateState { copy(profiles = profiles.map { if (it.id == id) it.copy(name = newName) else it }) } }
                            },
                            onDeleteProfile = { id ->
                                scope.launch {
                                    profileStore.updateState {
                                        if (profiles.size <= 1) this else {
                                            val rem = profiles.filterNot { it.id == id }
                                            copy(profiles = rem, activeProfileId = if (activeProfileId == id) rem.first().id else activeProfileId)
                                        }
                                    }
                                }
                            },
                            onClose = { showProfiles = false }
                        )
                    }
                }

                if (localPickerMode != null) {
                    val mode = localPickerMode!!
                    val isWallpaper = mode == "WALLPAPER"
                    val targetPkg = mode.removePrefix("ICON:")
                    Box(Modifier.fillMaxSize().focusTrap()) {
                        LocalImagePickerDialog(
                            title = if (isWallpaper) "Choose a wallpaper from this TV" else "Choose a custom app icon",
                            hasPermission = mediaScanner.hasImagePermission(),
                            images = scannedImages,
                            accentColor = accentColor,
                            onRequestPermission = onRequestStoragePermission,
                            onRefreshScan = { scope.launch { scannedImages = withContext(Dispatchers.IO) { mediaScanner.scanLocalImages() } } },
                            onOpenSystemPicker = {
                                if (isWallpaper) onOpenSafWallpaperPicker(WallpaperCollection.CUSTOM) else onOpenSafIconPicker(targetPkg)
                                localPickerMode = null
                            },
                            onSelectImage = { img ->
                                if (isWallpaper) {
                                    scope.launch {
                                        val entry = LocalWallpaperEntry(
                                            id = "local_${img.id}_${System.currentTimeMillis()}",
                                            uriString = img.uri.toString(),
                                            title = img.displayName,
                                            collection = WallpaperCollection.CUSTOM
                                        )
                                        profileStore.updateState {
                                            copy(
                                                wallpapers = listOf(entry) + wallpapers,
                                                profiles = profiles.map { if (it.id == activeProfileId) it.copy(activeWallpaperId = entry.id) else it }
                                            )
                                        }
                                    }
                                } else {
                                    appRepo.saveCustomIconFromUri(targetPkg, img.uri)
                                    iconRepo.clearMemory()
                                    onIconsMutated()
                                }
                                localPickerMode = null
                            },
                            onDismiss = { localPickerMode = null }
                        )
                    }
                }
            }
            if (screen == TvScreen.HOME && !screensaverActive) GlobalToast(toast)
        }
    }
}

@Composable
private fun BoxScope.GlobalToast(msg: String?) {
    if (msg == null) return
    Text(
        msg, color = Color.White, fontSize = 12.sp,
        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 28.dp).widthIn(max = 640.dp)
            .liquidGlass(RoundedCornerShape(14.dp), strong = true)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    )
}

private const val BACKUP_FILE = "mi-cinematic-launcher-backup.json"

private fun format12HourTime(): String = SimpleDateFormat("h:mm a", Locale.US).format(Date())
