package com.micinematic.launcher.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.micinematic.launcher.data.*
import com.micinematic.launcher.media.LocalAudioPlayer
import com.micinematic.launcher.media.TvMediaSessionBridge
import com.micinematic.launcher.system.QuickSettingsBridge
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class TvTab { HOME, WATCHLIST, APPS, SETTINGS }

@Composable
fun LauncherRootScreen(
    profileStore: ProfileStore,
    appRepo: AppDiscoveryRepository,
    wallpaperRepo: WallpaperRepository,
    mediaScanner: LocalMediaScanner,
    mediaBridge: TvMediaSessionBridge,
    localAudioPlayer: LocalAudioPlayer,
    quickSettings: QuickSettingsBridge,
    lastInteractionMs: Long,
    screensaverActive: Boolean,
    appRefreshTick: Int,
    mediaPermissionTick: Int,
    voiceListening: Boolean,
    voicePartial: String,
    voiceError: String?,
    voiceHistory: List<VoiceLogEntry>,
    pendingSpokenCommand: Pair<Long, String>?,
    hasMicPermission: Boolean,
    onConsumeSpokenCommand: () -> Unit,
    onSyncMicPrivacy: (Boolean) -> Unit,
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
    val scope = rememberCoroutineScope()
    val persistedState by profileStore.stateFlow.collectAsState(initial = PersistedLauncherState())
    val activeProfile = persistedState.activeProfile()
    val mediaState by mediaBridge.snapshot.collectAsState()
    val localAudioState by localAudioPlayer.state.collectAsState()

    var activeTab by remember { mutableStateOf(TvTab.HOME) }
    var settingsInitialTab by remember { mutableStateOf(SettingsTab.WALLPAPERS) }
    var showMusicPlayer by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var showVoice by remember { mutableStateOf(false) }
    var showProfiles by remember { mutableStateOf(false) }
    var reorderHomeMode by remember { mutableStateOf(false) }
    var focusedFavIndex by remember { mutableIntStateOf(0) }
    var formattedClock by remember { mutableStateOf(format12HourTime()) }
    var homeToast by remember { mutableStateOf<String?>(null) }

    // Local Image Gallery Picker (works reliably on Mi TV Android 9 even without DocumentsUI)
    var localPickerMode by remember { mutableStateOf<String?>(null) } // "WALLPAPER" or "ICON:<pkg>"
    var localPickerCollection by remember { mutableStateOf(WallpaperCollection.CUSTOM) }
    var scannedImages by remember { mutableStateOf<List<DeviceImageItem>>(emptyList()) }
    var pendingVoiceConfirm by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }

    val accentColor = remember(activeProfile.accentHex) { Color(activeProfile.accentHex) }

    val installedApps = remember(activeProfile.customLabels, appRefreshTick) {
        appRepo.discoverInstalledApps(activeProfile.customLabels)
    }

    // Keep local audio list refreshed when storage permission granted
    LaunchedEffect(mediaPermissionTick) {
        if (mediaScanner.hasAudioPermission()) {
            localAudioPlayer.setTracks(mediaScanner.scanLocalAudio())
        }
        if (mediaScanner.hasImagePermission() && localPickerMode != null) {
            scannedImages = mediaScanner.scanLocalImages()
        }
    }

    // Sync microphone privacy mode strictly to TvVoiceController
    LaunchedEffect(activeProfile.micOffMode) {
        onSyncMicPrivacy(activeProfile.micOffMode)
    }

    // Register back-button handler cleanly with MainActivity
    val anyOverlay = showMusicPlayer || showSearch || showVoice || showProfiles || localPickerMode != null || activeTab != TvTab.HOME
    LaunchedEffect(anyOverlay, showMusicPlayer, showSearch, showVoice, showProfiles, localPickerMode, activeTab) {
        onOverlayStateChanged(anyOverlay) {
            when {
                localPickerMode != null -> localPickerMode = null
                showMusicPlayer -> showMusicPlayer = false
                showSearch -> showSearch = false
                showVoice -> { onStopVoice(); showVoice = false }
                showProfiles -> showProfiles = false
                activeTab != TvTab.HOME -> activeTab = TvTab.HOME
            }
        }
    }

    // Live 12-hour AM/PM clock ticker (no date, no day)
    LaunchedEffect(Unit) {
        while (true) {
            formattedClock = format12HourTime()
            delay(1000L)
        }
    }

    // Auto-clear brief toast messages
    LaunchedEffect(homeToast) {
        if (homeToast != null) {
            delay(3500L)
            homeToast = null
        }
    }

    // Idle wallpaper-only screensaver watcher
    LaunchedEffect(lastInteractionMs, activeProfile.screensaverTimeoutSec, screensaverActive) {
        val timeout = activeProfile.screensaverTimeoutSec
        if (timeout > 0 && !screensaverActive) {
            delay(timeout * 1000L)
            if (System.currentTimeMillis() - lastInteractionMs >= timeout * 1000L) {
                onEnterScreensaver()
            }
        }
    }

    val activeWallpaper = persistedState.wallpapers.firstOrNull { it.id == activeProfile.activeWallpaperId }
        ?: persistedState.wallpapers.firstOrNull()

    // Stable 2.5D parallax motion tied smoothly to D-pad focus (restrained, never shaking)
    val parallaxX by animateFloatAsState(
        targetValue = if (activeProfile.depthEnabled) (focusedFavIndex - 2) * -10f * activeProfile.depthIntensity else 0f,
        animationSpec = tween(durationMillis = 560),
        label = "parallaxX"
    )

    fun launchInstalledApp(app: InstalledTvApp) {
        appRepo.launchApp(app.packageName).onSuccess {
            scope.launch {
                profileStore.updateActiveProfile {
                    val nextRecent = (listOf(app.packageName) + recentPackages.filter { it != app.packageName }).take(16)
                    copy(recentPackages = nextRecent)
                }
            }
        }.onFailure { err ->
            homeToast = err.message ?: "Unable to launch ${app.displayLabel}"
        }
    }

    fun rotateWallpaper(direction: Int) {
        val pool = persistedState.wallpapers.filter { it.collection in activeProfile.rotationCollections }
            .ifEmpty { persistedState.wallpapers }
        if (pool.isEmpty()) return
        val idx = pool.indexOfFirst { it.id == activeProfile.activeWallpaperId }
        val next = pool[(if (idx == -1) 0 else idx + direction + pool.size) % pool.size]
        scope.launch {
            profileStore.updateActiveProfile {
                copy(activeWallpaperId = next.id, lastRotatedAtEpochMs = System.currentTimeMillis())
            }
        }
    }

    fun executeVoiceCommand(raw: String) {
        val cmd = raw.lowercase()
        val reply = when {
            "screensaver" in cmd || "idle" in cmd -> {
                showVoice = false
                onEnterScreensaver()
                "Starting wallpaper screensaver."
            }
            "next wallpaper" in cmd || "change wallpaper" in cmd -> {
                rotateWallpaper(1)
                "Switched to the next wallpaper."
            }
            "previous wallpaper" in cmd -> {
                rotateWallpaper(-1)
                "Switched to the previous wallpaper."
            }
            "play music" in cmd || "resume" in cmd -> {
                if (mediaState.hasActiveSession) mediaBridge.togglePlayPause() else localAudioPlayer.togglePlayPause()
                "Toggled music playback."
            }
            "pause" in cmd -> {
                if (mediaState.hasActiveSession) mediaBridge.togglePlayPause() else localAudioPlayer.togglePlayPause()
                "Paused music playback."
            }
            "music" in cmd -> {
                showVoice = false
                showMusicPlayer = true
                "Opening full-screen music player."
            }
            "wifi" in cmd -> {
                showVoice = false
                quickSettings.openWifiSettings()
                "Opening TV Wi-Fi settings."
            }
            "settings" in cmd -> {
                showVoice = false
                activeTab = TvTab.SETTINGS
                "Opening launcher settings."
            }
            "watchlist" in cmd -> {
                showVoice = false
                activeTab = TvTab.WATCHLIST
                "Opening your watchlist."
            }
            "apps" in cmd -> {
                showVoice = false
                activeTab = TvTab.APPS
                "Opening installed apps."
            }
            "home" in cmd -> {
                showVoice = false
                activeTab = TvTab.HOME
                "Returning to home screen."
            }
            "reset" in cmd -> {
                if (activeProfile.confirmVoiceActions) {
                    pendingVoiceConfirm = "Reset all launcher settings" to {
                        scope.launch { profileStore.resetDefaults() }
                    }
                    "Please confirm resetting all launcher settings on screen."
                } else {
                    scope.launch { profileStore.resetDefaults() }
                    "Launcher settings restored to defaults."
                }
            }
            else -> {
                val match = installedApps.firstOrNull { cmd.contains(it.displayLabel.lowercase()) }
                if (match != null) {
                    showVoice = false
                    launchInstalledApp(match)
                    "Opening ${match.displayLabel}."
                } else {
                    "Heard \"$raw\". Try saying open settings, next wallpaper, play music, or an installed app name."
                }
            }
        }
        onRecordVoiceExchange(raw, reply, activeProfile.voiceSpeechRate)
    }

    // Execute real SpeechRecognizer final transcripts when received
    LaunchedEffect(pendingSpokenCommand) {
        val item = pendingSpokenCommand ?: return@LaunchedEffect
        executeVoiceCommand(item.second)
        onConsumeSpokenCommand()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF05070C))
            .clickable(enabled = screensaverActive) { onExitScreensaver() }
    ) {
        // FULL-SCREEN CINEMATIC WALLPAPER + STABLE 2.5D DEPTH ENGINE
        if (activeWallpaper != null) {
            AsyncImage(
                model = activeWallpaper.uriString,
                contentDescription = activeWallpaper.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val s = if (activeProfile.depthEnabled) 1.05f + (activeProfile.depthIntensity * 0.03f) else 1f
                        scaleX = s
                        scaleY = s
                        translationX = parallaxX
                    }
                    .blur(if (activeTab == TvTab.HOME && !screensaverActive) activeProfile.wallpaperBlurDp.dp else if (screensaverActive) 0.dp else 10.dp)
            )
        }

        // Foreground atmospheric depth vignette plane
        if (activeProfile.depthEnabled) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { translationX = parallaxX * -0.35f }
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color.Transparent, Color(0x5205070C))
                        )
                    )
            )
        }

        // Measured readability scrim (completely removed during Wallpaper-Only Idle Screensaver)
        AnimatedVisibility(visible = !screensaverActive, enter = fadeIn(tween(260)), exit = fadeOut(tween(420))) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0x8805070C),
                                Color(0x1405070C),
                                Color(0xD905070C)
                            )
                        )
                    )
            )
        }

        // MAIN LAUNCHER UI (100% HIDDEN DURING WALLPAPER-ONLY IDLE SCREENSAVER)
        AnimatedVisibility(
            visible = !screensaverActive && !showMusicPlayer,
            enter = fadeIn(tween(240)),
            exit = fadeOut(tween(380))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 40.dp, vertical = 26.dp)
            ) {
                // TOP NAVIGATION BAR
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth().align(Alignment.TopStart)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TvTab.entries.forEach { tab ->
                            val selected = tab == activeTab
                            TvGlassButton(
                                label = tab.name.lowercase().replaceFirstChar { it.uppercase() },
                                selected = selected,
                                accentColor = accentColor
                            ) {
                                activeTab = tab
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TvGlassButton("Search", accentColor = accentColor) { showSearch = true }
                        TvGlassButton("Voice", accentColor = accentColor) { showVoice = true }
                        TvGlassButton("Idle Art", accentColor = accentColor) { onEnterScreensaver() }
                        TvGlassButton(activeProfile.name, selected = true, accentColor = accentColor) {
                            showProfiles = true
                        }
                    }
                }

                // DYNAMIC ISLAND 12-HOUR AM/PM CLOCK PILL (Home Only, Adaptive Safe Zone)
                if (activeTab == TvTab.HOME && activeProfile.clock.visible) {
                    val clockAlign = when (activeProfile.clock.anchor) {
                        "TOP_LEFT" -> Alignment.TopStart
                        "TOP_CENTER" -> Alignment.TopCenter
                        "MIDDLE_RIGHT" -> Alignment.CenterEnd
                        else -> Alignment.TopEnd // AUTO & TOP_RIGHT keep faces/subjects unobstructed
                    }
                    DynamicIslandClockPill(
                        formattedTime = formattedClock,
                        config = activeProfile.clock,
                        parallaxX = parallaxX,
                        modifier = Modifier
                            .align(clockAlign)
                            .padding(
                                top = if (clockAlign == Alignment.CenterEnd) 0.dp else 72.dp
                            )
                    ) {
                        settingsInitialTab = SettingsTab.HOME_CLOCK
                        activeTab = TvTab.SETTINGS
                    }
                }

                // HOME SCREEN CONTENT (Clean wallpaper showcase + Favorites Dock + Compact Music Widget)
                if (activeTab == TvTab.HOME) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth()
                    ) {
                        homeToast?.let { toast ->
                            Text(toast, color = Color(0xFF93C5FD), fontSize = 13.sp)
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Favorites", color = Color(0xCCFFFFFF), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            TvGlassButton(
                                label = if (reorderHomeMode) "Done Reordering" else "Reorder",
                                selected = reorderHomeMode,
                                accentColor = accentColor
                            ) { reorderHomeMode = !reorderHomeMode }
                            TvGlassButton("Change Wallpaper", accentColor = accentColor) {
                                rotateWallpaper(1)
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            val favMap = installedApps.associateBy { it.packageName }
                            val favorites = activeProfile.favoritePackages
                                .mapNotNull { favMap[it] }
                                .filter { it.packageName !in activeProfile.hiddenPackages }
                                .ifEmpty { installedApps.filter { it.packageName !in activeProfile.hiddenPackages }.take(6) }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(Color(0xFF070B14).copy(alpha = activeProfile.glassAlpha.coerceIn(0.32f, 0.85f)))
                                    .border(1.dp, Color.White.copy(alpha = activeProfile.borderAlpha), RoundedCornerShape(24.dp))
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                            ) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    itemsIndexed(favorites, key = { _, a -> a.packageName }) { idx, app ->
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            AppTileCard(
                                                app = app,
                                                appRepo = appRepo,
                                                iconSizeDp = activeProfile.iconSizeDp,
                                                showLabel = activeProfile.showAppLabels,
                                                accentColor = accentColor,
                                                onFocused = { focusedFavIndex = idx }
                                            ) {
                                                if (!reorderHomeMode) launchInstalledApp(app)
                                            }
                                            if (reorderHomeMode) {
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    TvGlassButton("<", accentColor = accentColor) {
                                                        scope.launch {
                                                            profileStore.updateActiveProfile {
                                                                val base = favoritePackages.ifEmpty { favorites.map { it.packageName } }.toMutableList()
                                                                val i = base.indexOf(app.packageName)
                                                                if (i > 0) {
                                                                    val tmp = base[i - 1]; base[i - 1] = base[i]; base[i] = tmp
                                                                }
                                                                copy(favoritePackages = base)
                                                            }
                                                        }
                                                    }
                                                    TvGlassButton(">", accentColor = accentColor) {
                                                        scope.launch {
                                                            profileStore.updateActiveProfile {
                                                                val base = favoritePackages.ifEmpty { favorites.map { it.packageName } }.toMutableList()
                                                                val i = base.indexOf(app.packageName)
                                                                if (i >= 0 && i < base.lastIndex) {
                                                                    val tmp = base[i + 1]; base[i + 1] = base[i]; base[i] = tmp
                                                                }
                                                                copy(favoritePackages = base)
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (activeProfile.showMusicWidget) {
                                Spacer(modifier = Modifier.width(18.dp))
                                var musicFocused by remember { mutableStateOf(false) }
                                val widgetTitle = when {
                                    mediaState.hasActiveSession -> mediaState.title
                                    localAudioState.currentTrack != null -> localAudioState.currentTrack!!.title
                                    else -> "Music Player"
                                }
                                val widgetSub = when {
                                    mediaState.hasActiveSession -> "${mediaState.artist} · ${if (mediaState.isPlaying) "Playing" else "Paused"}"
                                    localAudioState.currentTrack != null -> "${localAudioState.currentTrack!!.artist} · ${if (localAudioState.isPlaying) "Playing" else "Paused"}"
                                    else -> "Open Full Player & Media Access"
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier
                                        .width(305.dp)
                                        .clip(RoundedCornerShape(22.dp))
                                        .background(Color(0xFF080D1A).copy(alpha = (activeProfile.glassAlpha + 0.16f).coerceIn(0.45f, 0.9f)))
                                        .border(if (musicFocused) 2.dp else 1.dp, if (musicFocused) Color.White else Color(0x28FFFFFF), RoundedCornerShape(22.dp))
                                        .onFocusChanged { musicFocused = it.isFocused }
                                        .focusable()
                                        .clickable { showMusicPlayer = true }
                                        .padding(14.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(54.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color(0xFF0E1525))
                                    ) {
                                        if (mediaState.hasActiveSession && mediaState.artwork != null) {
                                            Image(
                                                bitmap = mediaState.artwork!!.asImageBitmap(),
                                                contentDescription = widgetTitle,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            AsyncImage(
                                                model = "file:///android_asset/wallpapers/album_cover_nocturne.jpg",
                                                contentDescription = widgetTitle,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = widgetTitle,
                                            color = Color.White,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = widgetSub,
                                            color = Color(0xB3CBD5E1),
                                            fontSize = 11.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // WATCHLIST SCREEN
                if (activeTab == TvTab.WATCHLIST) {
                    WatchlistScreen(
                        profile = activeProfile,
                        installedApps = installedApps,
                        accentColor = accentColor,
                        onAddWatchlistItem = { title, app, avail ->
                            scope.launch {
                                profileStore.updateActiveProfile {
                                    val rec = WatchlistRecord(
                                        id = "wl_${System.currentTimeMillis()}",
                                        title = title,
                                        packageName = app.packageName,
                                        appName = app.displayLabel,
                                        availability = avail
                                    )
                                    copy(watchlist = listOf(rec) + watchlist)
                                }
                            }
                        },
                        onRemoveWatchlistItem = { id ->
                            scope.launch {
                                profileStore.updateActiveProfile {
                                    copy(watchlist = watchlist.filterNot { it.id == id })
                                }
                            }
                        },
                        onOpenApp = { pkg ->
                            appRepo.launchApp(pkg).onFailure { homeToast = it.message }
                        }
                    )
                }

                // APPS DRAWER SCREEN
                if (activeTab == TvTab.APPS) {
                    AppsDrawerScreen(
                        profile = activeProfile,
                        installedApps = installedApps,
                        appRepo = appRepo,
                        accentColor = accentColor,
                        onLaunchApp = { launchInstalledApp(it) },
                        onToggleFavorite = { pkg ->
                            scope.launch {
                                profileStore.updateActiveProfile {
                                    val next = if (pkg in favoritePackages) favoritePackages - pkg else favoritePackages + pkg
                                    copy(favoritePackages = next)
                                }
                            }
                        },
                        onMoveFavorite = { pkg, dir ->
                            scope.launch {
                                profileStore.updateActiveProfile {
                                    val list = favoritePackages.toMutableList()
                                    val i = list.indexOf(pkg)
                                    val target = i + dir
                                    if (i >= 0 && target in list.indices) {
                                        val tmp = list[target]; list[target] = list[i]; list[i] = tmp
                                    }
                                    copy(favoritePackages = list)
                                }
                            }
                        },
                        onToggleHidden = { pkg ->
                            scope.launch {
                                profileStore.updateActiveProfile {
                                    val next = if (pkg in hiddenPackages) hiddenPackages - pkg else hiddenPackages + pkg
                                    copy(hiddenPackages = next)
                                }
                            }
                        },
                        onRenameApp = { pkg, newLabel ->
                            scope.launch {
                                profileStore.updateActiveProfile {
                                    val next = customLabels.toMutableMap()
                                    if (newLabel.isBlank()) next.remove(pkg) else next[pkg] = newLabel
                                    copy(customLabels = next)
                                }
                            }
                        },
                        onPickCustomIcon = { pkg ->
                            localPickerMode = "ICON:$pkg"
                            if (mediaScanner.hasImagePermission()) {
                                scannedImages = mediaScanner.scanLocalImages()
                            }
                        },
                        onRestoreIcon = { pkg ->
                            appRepo.restoreOriginalIcon(pkg)
                            onIconsMutated()
                        },
                        onCreateFolder = { name ->
                            scope.launch {
                                profileStore.updateActiveProfile {
                                    copy(folders = folders + FolderRecord("fld_${System.currentTimeMillis()}", name))
                                }
                            }
                        },
                        onRenameFolder = { id, name ->
                            scope.launch {
                                profileStore.updateActiveProfile {
                                    copy(folders = folders.map { if (it.id == id) it.copy(name = name) else it })
                                }
                            }
                        },
                        onDeleteFolder = { id ->
                            scope.launch {
                                profileStore.updateActiveProfile {
                                    copy(folders = folders.filterNot { it.id == id })
                                }
                            }
                        },
                        onToggleAppInFolder = { folderId, pkg ->
                            scope.launch {
                                profileStore.updateActiveProfile {
                                    copy(
                                        folders = folders.map { f ->
                                            if (f.id != folderId) f
                                            else f.copy(packages = if (pkg in f.packages) f.packages - pkg else f.packages + pkg)
                                        }
                                    )
                                }
                            }
                        },
                        onChangeSort = { sort ->
                            scope.launch { profileStore.updateActiveProfile { copy(drawerSort = sort) } }
                        },
                        onOpenSearch = { showSearch = true }
                    )
                }

                // 9-SECTION SETTINGS SCREEN
                if (activeTab == TvTab.SETTINGS) {
                    SettingsScreen(
                        initialTab = settingsInitialTab,
                        state = persistedState,
                        profile = activeProfile,
                        installedApps = installedApps,
                        accentColor = accentColor,
                        mediaBridge = mediaBridge,
                        quickSettings = quickSettings,
                        onUpdateProfile = { transform ->
                            scope.launch { profileStore.updateActiveProfile(transform) }
                        },
                        onApplyWallpaper = { id ->
                            scope.launch {
                                profileStore.updateActiveProfile {
                                    copy(activeWallpaperId = id, lastRotatedAtEpochMs = System.currentTimeMillis())
                                }
                            }
                        },
                        onNextWallpaper = { rotateWallpaper(1) },
                        onPrevWallpaper = { rotateWallpaper(-1) },
                        onToggleWallpaperFav = { id ->
                            scope.launch {
                                profileStore.updateState {
                                    copy(wallpapers = wallpapers.map { if (it.id == id) it.copy(favorite = !it.favorite) else it })
                                }
                            }
                        },
                        onOpenLocalWallpaperPicker = { col ->
                            localPickerCollection = col
                            localPickerMode = "WALLPAPER"
                            if (mediaScanner.hasImagePermission()) {
                                scannedImages = mediaScanner.scanLocalImages()
                            }
                        },
                        onScheduleRotation = { hrs -> wallpaperRepo.scheduleAutomaticRotation(hrs) },
                        onEnterScreensaver = onEnterScreensaver,
                        onOpenProfiles = { showProfiles = true },
                        onOpenMusicPlayer = { showMusicPlayer = true },
                        onRequestMicPermission = onRequestMicPermission,
                        onClearVoiceHistory = onClearVoiceHistory,
                        onResetSettings = { scope.launch { profileStore.resetDefaults() } }
                    )
                }
            }
        }

        // FULL-SCREEN MUSIC PLAYER
        if (showMusicPlayer && !screensaverActive) {
            MusicPlayerScreen(
                mediaState = mediaState,
                localAudioState = localAudioState,
                hasAudioPermission = mediaScanner.hasAudioPermission(),
                mediaBridge = mediaBridge,
                localAudioPlayer = localAudioPlayer,
                accentColor = accentColor,
                onRequestAudioPermission = onRequestStoragePermission,
                onScanLocalAudio = { localAudioPlayer.setTracks(mediaScanner.scanLocalAudio()) },
                onClose = { showMusicPlayer = false }
            )
        }

        // SEARCH OVERLAY
        if (showSearch && !screensaverActive) {
            SearchOverlay(
                profile = activeProfile,
                installedApps = installedApps,
                wallpapers = persistedState.wallpapers,
                appRepo = appRepo,
                accentColor = accentColor,
                onLaunchApp = { launchInstalledApp(it) },
                onOpenWatchlistPackage = { pkg -> appRepo.launchApp(pkg) },
                onApplyWallpaper = { id ->
                    scope.launch { profileStore.updateActiveProfile { copy(activeWallpaperId = id) } }
                },
                onSaveHistory = { term ->
                    if (activeProfile.saveSearchHistory) {
                        scope.launch {
                            profileStore.updateActiveProfile {
                                copy(searchHistory = (listOf(term) + searchHistory.filter { it != term }).take(8))
                            }
                        }
                    }
                },
                onClearHistory = {
                    scope.launch { profileStore.updateActiveProfile { copy(searchHistory = emptyList()) } }
                },
                onOpenVoice = { showVoice = true },
                onClose = { showSearch = false }
            )
        }

        // VOICE ASSISTANT OVERLAY
        if (showVoice && !screensaverActive) {
            VoiceOverlay(
                micOffMode = activeProfile.micOffMode,
                hasMicPermission = hasMicPermission,
                listening = voiceListening,
                partialTranscript = voicePartial,
                voiceError = voiceError,
                history = voiceHistory,
                pendingConfirmLabel = pendingVoiceConfirm?.first,
                accentColor = accentColor,
                onToggleMicOff = {
                    scope.launch { profileStore.updateActiveProfile { copy(micOffMode = !micOffMode) } }
                },
                onRequestMicPermission = onRequestMicPermission,
                onStartListening = onStartVoice,
                onStopListening = onStopVoice,
                onRunQuickCommand = { executeVoiceCommand(it) },
                onConfirmPending = {
                    pendingVoiceConfirm?.second?.invoke()
                    pendingVoiceConfirm = null
                },
                onCancelPending = { pendingVoiceConfirm = null },
                onClearHistory = onClearVoiceHistory,
                onClose = { onStopVoice(); showVoice = false }
            )
        }

        // FAMILY PROFILES OVERLAY
        if (showProfiles && !screensaverActive) {
            ProfileSwitcherOverlay(
                profiles = persistedState.profiles,
                activeProfileId = persistedState.activeProfileId,
                accentColor = accentColor,
                onSelectProfile = { id ->
                    scope.launch { profileStore.updateState { copy(activeProfileId = id) } }
                },
                onCreateProfile = { name ->
                    scope.launch {
                        val wpId = if (persistedState.wallpapers.isNotEmpty()) {
                            persistedState.wallpapers[persistedState.profiles.size % persistedState.wallpapers.size].id
                        } else {
                            "builtin_cinema_noir"
                        }
                        val newProf = LauncherProfileConfig(
                            id = "prof_${System.currentTimeMillis()}",
                            name = name,
                            activeWallpaperId = wpId
                        )
                        profileStore.updateState {
                            copy(activeProfileId = newProf.id, profiles = profiles + newProf)
                        }
                    }
                },
                onRenameProfile = { id, newName ->
                    scope.launch {
                        profileStore.updateState {
                            copy(profiles = profiles.map { if (it.id == id) it.copy(name = newName) else it })
                        }
                    }
                },
                onDeleteProfile = { id ->
                    scope.launch {
                        profileStore.updateState {
                            if (profiles.size <= 1) this
                            else {
                                val rem = profiles.filterNot { it.id == id }
                                copy(
                                    profiles = rem,
                                    activeProfileId = if (activeProfileId == id) rem.first().id else activeProfileId
                                )
                            }
                        }
                    }
                },
                onClose = { showProfiles = false }
            )
        }

        // IN-APP LOCAL TV STORAGE IMAGE PICKER (Wallpapers & Custom App Icons)
        if (localPickerMode != null && !screensaverActive) {
            val mode = localPickerMode!!
            val isWallpaper = mode == "WALLPAPER"
            val targetPkg = mode.removePrefix("ICON:")
            LocalImagePickerDialog(
                title = if (isWallpaper) "Select Local TV Wallpaper" else "Select Local Custom App Icon",
                hasPermission = mediaScanner.hasImagePermission(),
                images = scannedImages,
                accentColor = accentColor,
                onRequestPermission = onRequestStoragePermission,
                onRefreshScan = { scannedImages = mediaScanner.scanLocalImages() },
                onOpenSystemPicker = {
                    if (isWallpaper) onOpenSafWallpaperPicker(localPickerCollection)
                    else onOpenSafIconPicker(targetPkg)
                    localPickerMode = null
                },
                onSelectImage = { img ->
                    if (isWallpaper) {
                        scope.launch {
                            val entry = LocalWallpaperEntry(
                                id = "local_${img.id}_${System.currentTimeMillis()}",
                                uriString = img.uri.toString(),
                                title = img.displayName,
                                collection = localPickerCollection
                            )
                            profileStore.updateState {
                                copy(
                                    wallpapers = listOf(entry) + wallpapers,
                                    profiles = profiles.map {
                                        if (it.id == activeProfileId) it.copy(activeWallpaperId = entry.id) else it
                                    }
                                )
                            }
                        }
                    } else {
                        appRepo.saveCustomIconFromUri(targetPkg, img.uri)
                        onIconsMutated()
                    }
                    localPickerMode = null
                },
                onDismiss = { localPickerMode = null }
            )
        }
    }
}

private fun format12HourTime(): String =
    SimpleDateFormat("h:mm a", Locale.US).format(Date())
