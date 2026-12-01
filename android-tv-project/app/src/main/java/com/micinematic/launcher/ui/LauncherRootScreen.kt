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
    lastInteractionMs: Long,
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
    onOverlayStateChanged: (hasOverlay: Boolean, closeOverlay: () -> Unit) -> Unit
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

    var localPickerMode by remember { mutableStateOf<String?>(null) }
    var scannedImages by remember { mutableStateOf<List<DeviceImageItem>>(emptyList()) }
    var pendingVoiceConfirm by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }

    // ------------------------------------------------------------------ apps (background thread)
    var installedApps by remember { mutableStateOf(AppDiscoveryRepository.lastDiscovered) }
    LaunchedEffect(appRefreshTick, profile.customLabels) {
        installedApps = withContext(Dispatchers.IO) { appRepo.discoverInstalledApps(profile.customLabels) }
    }
    val launchable = remember(installedApps) { installedApps.map { it.packageName }.toSet() }

    val dockApps = remember(installedApps, profile.favoritePackages, profile.hiddenPackages) {
        val map = installedApps.associateBy { it.packageName }
        profile.favoritePackages.mapNotNull { map[it] }.filter { it.packageName !in profile.hiddenPackages }
            .ifEmpty { installedApps.filter { it.packageName !in profile.hiddenPackages }.take(6) }
    }
    // Warm the icon cache for the dock first, then everything else, off the main thread.
    LaunchedEffect(installedApps, profile.iconPackPackage) {
        withContext(Dispatchers.IO) {
            dockApps.forEach { iconRepo.load(it, profile.iconPackPackage) }
            installedApps.forEach { iconRepo.load(it, profile.iconPackPackage) }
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
    LaunchedEffect(activeWallpaper?.uriString, loaded) {
        if (!loaded) return@LaunchedEffect
        val uri = activeWallpaper?.uriString ?: return@LaunchedEffect
        val bmps = WallpaperImages.load(context, uri)
        if (bmps != null) {
            wallFull = bmps.full.asImageBitmap()
            wallBlur = bmps.blurred.asImageBitmap()
        } else {
            toast = "Couldn't open this wallpaper. It may have been moved or deleted."
        }
    }
    val rootSize = remember { mutableStateOf(IntSize.Zero) }
    val backdrop = remember(wallBlur) { GlassBackdrop(wallBlur, rootSize) }

    val accentHex = if (profile.autoThemeFromWallpaper && activeWallpaper != null) activeWallpaper.accentHex else profile.accentHex
    val accentColor = remember(accentHex) { Color(accentHex) }
    val colors = remember(profile.themeMode, accentColor) { launcherColors(profile.themeMode, accentColor) }

    // ------------------------------------------------------------------ periodic + lifecycle
    LaunchedEffect(Unit) {
        while (true) {
            clock = format12HourTime()
            wifiConnected = quickSettings.wifiStatus().let { it != "Not connected" }
            delay(1000L)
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
    LaunchedEffect(lastInteractionMs, profile.screensaverTimeoutSec, screensaverActive) {
        val timeout = profile.screensaverTimeoutSec
        if (timeout > 0 && !screensaverActive) {
            delay(timeout * 1000L)
            if (System.currentTimeMillis() - lastInteractionMs >= timeout * 1000L) onEnterScreensaver()
        }
    }

    // ------------------------------------------------------------------ app opening animation
    val openAnim = remember { Animatable(0f) }
    LaunchedEffect(resumeTick) { openAnim.snapTo(0f); homeFocusTrigger++ }

    fun launch(app: InstalledTvApp) {
        scope.launch {
            if (profile.openAnimation != "NONE" && profile.animationsEnabled) {
                openAnim.snapTo(0f)
                openAnim.animateTo(1f, tween(230))
            }
            appRepo.launchApp(app.packageName).onSuccess {
                profileStore.updateActiveProfile {
                    copy(recentPackages = (listOf(app.packageName) + recentPackages.filter { it != app.packageName }).take(16))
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
        customizeApp != null || renamingApp != null || namingFolder || showMusicPlayer
    LaunchedEffect(simpleOverlay, showSearch, showVoice, showProfiles, localPickerMode, customizeApp, renamingApp, namingFolder, showMusicPlayer) {
        onOverlayStateChanged(simpleOverlay) {
            when {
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
    // Back to Home re-focuses the dock.
    LaunchedEffect(screen, showControlCenter, showMusicPlayer, showSearch) {
        if (screen == TvScreen.HOME && !showControlCenter && !showMusicPlayer && !showSearch) homeFocusTrigger++
    }

    val nowPlaying = resolveNowPlaying(mediaState, localAudioState)

    CompositionLocalProvider(
        LocalLauncherColors provides colors,
        LocalGlassBackdrop provides backdrop,
        LocalIconRepository provides iconRepo,
        LocalIconPack provides profile.iconPackPackage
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
                        filterQuality = FilterQuality.High,
                        modifier = Modifier.fillMaxSize()
                    )
                }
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
                                "FADE" -> alpha = 1f - t
                                "SLIDE_UP" -> { translationY = -size.height * 0.25f * t; alpha = 1f - t }
                                else -> Unit
                            }
                        }
                    ) {
                        HomeScreen(
                            profile = profile,
                            dockApps = dockApps,
                            time = clock,
                            wifiConnected = wifiConnected,
                            nowPlaying = nowPlaying,
                            media = mediaState,
                            focusTrigger = homeFocusTrigger,
                            toast = toast,
                            onLaunch = { launch(it) },
                            onAppOptions = { customizeApp = it },
                            onOpenAllApps = { screen = TvScreen.ALL_APPS },
                            onOpenSearch = { showSearch = true },
                            onOpenControlCenter = { showControlCenter = true },
                            onOpenPlayer = { showMusicPlayer = true },
                            onPrevious = { transport({ localAudioPlayer.skipPrevious() }, { mediaBridge.skipPrevious() }) },
                            onPlayPause = { transport({ localAudioPlayer.togglePlayPause() }, { mediaBridge.togglePlayPause() }) },
                            onNext = { transport({ localAudioPlayer.skipNext() }, { mediaBridge.skipNext() }) },
                            onOpenAccess = { openAccess() }
                        )
                    }
                }

                // LAYER 3: full screens
                when (screen) {
                    TvScreen.ALL_APPS -> AllAppsScreen(
                        profile = profile,
                        installedApps = installedApps,
                        onLaunch = { launch(it) },
                        onAppOptions = { customizeApp = it },
                        onOpenSearch = { showSearch = true },
                        onClose = { screen = TvScreen.HOME }
                    )
                    TvScreen.RECENTS -> RecentAppsScreen(
                        installedApps = installedApps,
                        quickSettings = quickSettings,
                        resumeTick = resumeTick,
                        onOpenApp = { launch(it) },
                        onMessage = { toast = it },
                        onClose = { screen = TvScreen.HOME }
                    )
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
                                scope.launch {
                                    profileStore.updateState {
                                        val id = "emoji_" + spec.toUri().hashCode().toUInt().toString(16)
                                        val list = if (wallpapers.any { it.id == id }) wallpapers else wallpapers + LocalWallpaperEntry(
                                            id = id, uriString = spec.toUri(), title = "Emoji ${spec.emoji}",
                                            collection = WallpaperCollection.EMOJI, accentHex = spec.bottomArgb
                                        )
                                        copy(wallpapers = list, profiles = profiles.map { if (it.id == activeProfileId) it.copy(activeWallpaperId = id) else it })
                                    }
                                }
                            },
                            removeWallpaper = { id ->
                                scope.launch {
                                    profileStore.updateState {
                                        copy(
                                            wallpapers = wallpapers.filterNot { it.id == id },
                                            profiles = profiles.map { if (it.activeWallpaperId == id) it.copy(activeWallpaperId = "builtin_shri_ram_sita") else it }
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
                        IosSettingsScreen(deps = deps, initialPage = settingsPage, onClose = { screen = TvScreen.HOME })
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
                    modifier = Modifier.align(Alignment.CenterEnd)
                ) {
                    ControlCenterPanel(
                        time = clock,
                        quickSettings = quickSettings,
                        onOpenLauncherSettings = { showControlCenter = false; settingsPage = SettingsPage.HOME_SCREEN; screen = TvScreen.SETTINGS },
                        onOpenWallpapers = { showControlCenter = false; settingsPage = SettingsPage.WALLPAPERS; screen = TvScreen.SETTINGS },
                        onNextWallpaper = { rotateWallpaper(1) },
                        onOpenRecents = { showControlCenter = false; screen = TvScreen.RECENTS },
                        onMessage = { toast = it },
                        onClose = { showControlCenter = false },
                        modifier = Modifier.padding(vertical = 20.dp, horizontal = 24.dp)
                    )
                }
            }

            // ------------------------------------------------------------------ dialogs & overlays
            if (!screensaverActive) {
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

                if (namingFolder) {
                    TvOnScreenKeyboardDialog(
                        title = "New folder name",
                        initialValue = "",
                        placeholder = "e.g. Movies",
                        accentColor = accentColor,
                        onDismiss = { namingFolder = false },
                        onConfirm = { name ->
                            if (name.isNotBlank()) update { p -> p.copy(folders = p.folders + FolderRecord("fld_${System.currentTimeMillis()}", name)) }
                            namingFolder = false
                        }
                    )
                }

                if (showMusicPlayer) {
                    BackHandler { showMusicPlayer = false }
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

                if (showSearch) {
                    BackHandler(enabled = !showVoice) { showSearch = false }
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

                if (showVoice) {
                    BackHandler { onStopVoice(); showVoice = false }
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

                if (showProfiles) {
                    BackHandler { showProfiles = false }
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

                if (localPickerMode != null) {
                    val mode = localPickerMode!!
                    val isWallpaper = mode == "WALLPAPER"
                    val targetPkg = mode.removePrefix("ICON:")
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
    }
}

private const val BACKUP_FILE = "mi-cinematic-launcher-backup.json"

private fun format12HourTime(): String = SimpleDateFormat("h:mm a", Locale.US).format(Date())
