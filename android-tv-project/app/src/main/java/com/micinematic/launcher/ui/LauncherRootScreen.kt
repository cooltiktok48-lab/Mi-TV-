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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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

enum class TvTab { HOME, APPS, WATCHLIST, SETTINGS }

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
    var homeCustomizeApp by remember { mutableStateOf<InstalledTvApp?>(null) }
    var homeRenamingApp by remember { mutableStateOf<InstalledTvApp?>(null) }
    var focusedFavIndex by remember { mutableIntStateOf(0) }
    var formattedClock by remember { mutableStateOf(format12HourTime()) }
    var homeToast by remember { mutableStateOf<String?>(null) }
    var musicLiked by remember { mutableStateOf(false) }
    var musicShuffle by remember { mutableStateOf(false) }
    var musicRepeat by remember { mutableStateOf(false) }

    var localPickerMode by remember { mutableStateOf<String?>(null) }
    var localPickerCollection by remember { mutableStateOf(WallpaperCollection.CUSTOM) }
    var scannedImages by remember { mutableStateOf<List<DeviceImageItem>>(emptyList()) }
    var pendingVoiceConfirm by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }

    val activeWallpaper = persistedState.wallpapers.firstOrNull { it.id == activeProfile.activeWallpaperId }
        ?: persistedState.wallpapers.firstOrNull()

    // Automatic Subject Depth & Foreground Cutout Analysis (Places iPhone Lock-Screen Clock BEHIND Lord Ram & Sita or any wallpaper subject!)
    var depthAnalysis by remember { mutableStateOf<WallpaperDepthAnalysis?>(null) }
    LaunchedEffect(activeWallpaper?.id, activeWallpaper?.uriString) {
        val wp = activeWallpaper ?: return@LaunchedEffect
        depthAnalysis = SubjectDepthEngine.analyzeWallpaper(context, wp.id, wp.uriString)
    }

    val effectiveAccentHex = if (activeProfile.autoThemeFromWallpaper && activeWallpaper != null) {
        activeWallpaper.accentHex
    } else {
        activeProfile.accentHex
    }
    val accentColor = remember(effectiveAccentHex) { Color(effectiveAccentHex) }

    val installedApps = remember(activeProfile.customLabels, appRefreshTick) {
        appRepo.discoverInstalledApps(activeProfile.customLabels)
    }

    LaunchedEffect(mediaPermissionTick) {
        if (mediaScanner.hasAudioPermission()) {
            localAudioPlayer.setTracks(mediaScanner.scanLocalAudio())
        }
        if (mediaScanner.hasImagePermission() && localPickerMode != null) {
            scannedImages = mediaScanner.scanLocalImages()
        }
    }

    LaunchedEffect(activeProfile.micOffMode, activeProfile.voiceLanguage) {
        onSyncMicPrivacy(activeProfile.micOffMode)
        onSyncVoiceLanguage(activeProfile.voiceLanguage)
    }

    val anyOverlay = showMusicPlayer || showSearch || showVoice || showProfiles ||
        localPickerMode != null || homeCustomizeApp != null || homeRenamingApp != null || activeTab != TvTab.HOME
    LaunchedEffect(
        anyOverlay,
        showMusicPlayer,
        showSearch,
        showVoice,
        showProfiles,
        localPickerMode,
        homeCustomizeApp,
        homeRenamingApp,
        activeTab
    ) {
        onOverlayStateChanged(anyOverlay) {
            when {
                localPickerMode != null -> localPickerMode = null
                homeRenamingApp != null -> homeRenamingApp = null
                homeCustomizeApp != null -> homeCustomizeApp = null
                showMusicPlayer -> showMusicPlayer = false
                showSearch -> showSearch = false
                showVoice -> { onStopVoice(); showVoice = false }
                showProfiles -> showProfiles = false
                activeTab != TvTab.HOME -> activeTab = TvTab.HOME
            }
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            formattedClock = format12HourTime()
            delay(1000L)
        }
    }

    LaunchedEffect(homeToast) {
        if (homeToast != null) {
            delay(3800L)
            homeToast = null
        }
    }

    LaunchedEffect(lastInteractionMs, activeProfile.screensaverTimeoutSec, screensaverActive) {
        val timeout = activeProfile.screensaverTimeoutSec
        if (timeout > 0 && !screensaverActive) {
            delay(timeout * 1000L)
            if (System.currentTimeMillis() - lastInteractionMs >= timeout * 1000L) {
                onEnterScreensaver()
            }
        }
    }

    val parallaxX by animateFloatAsState(
        targetValue = if (activeProfile.depthEnabled) (focusedFavIndex - 3) * -8f * activeProfile.depthIntensity else 0f,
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

    fun cycleTvOsIconShape() {
        val order = listOf("TVOS_SQUIRCLE", "TVOS_WIDE", "CLASSIC_GLASS")
        val next = order[(order.indexOf(activeProfile.iconShapeStyle) + 1) % order.size]
        scope.launch {
            profileStore.updateActiveProfile { copy(iconShapeStyle = next) }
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
            "notification" in cmd -> {
                showVoice = false
                mediaBridge.openNotificationAccessSettings()
                "Opening Notification Access settings for the music player."
            }
            "play music" in cmd || "resume" in cmd -> {
                if (mediaState.hasActiveSession || localAudioState.tracks.isEmpty()) mediaBridge.togglePlayPause()
                else localAudioPlayer.togglePlayPause()
                "Toggled music playback."
            }
            "pause" in cmd -> {
                if (mediaState.hasActiveSession || localAudioState.tracks.isEmpty()) mediaBridge.togglePlayPause()
                else localAudioPlayer.togglePlayPause()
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
        // =========================================================================
        // LAYER 1 (BACK): FULL-SCREEN CINEMATIC WALLPAPER
        // =========================================================================
        if (activeWallpaper != null) {
            AsyncImage(
                model = activeWallpaper.uriString,
                contentDescription = activeWallpaper.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val s = if (activeProfile.depthEnabled) 1.04f + (activeProfile.depthIntensity * 0.02f) else 1f
                        scaleX = s
                        scaleY = s
                        translationX = parallaxX
                    }
                    .blur(if (activeTab == TvTab.HOME && !screensaverActive) activeProfile.wallpaperBlurDp.dp else if (screensaverActive) 0.dp else 12.dp)
            )
        }

        // =========================================================================
        // LAYER 2 (MIDDLE DEPTH PLANE): IPHONE LOCK-SCREEN CLOCK + DYNAMIC ISLAND
        // Automatically positioned BEHIND the main subjects (Lord Ram & Sita or any hero!)
        // =========================================================================
        if (activeTab == TvTab.HOME && !screensaverActive && !showMusicPlayer && activeProfile.clock.visible) {
            val subjectCenterX = depthAnalysis?.subjectCenterXFraction ?: 0.395f
            val horizontalBias = ((subjectCenterX - 0.5f) * 2f).coerceIn(-0.65f, 0.65f)
            val resolvedAlignment = when (activeProfile.clock.anchor) {
                "TOP_LEFT" -> Alignment.TopStart
                "TOP_RIGHT" -> Alignment.TopEnd
                "TOP_CENTER" -> Alignment.TopCenter
                "MIDDLE_RIGHT" -> Alignment.CenterEnd
                else -> BiasAlignment(horizontalBias = horizontalBias, verticalBias = -1f)
            }

            DynamicIslandClockPill(
                formattedTime = formattedClock,
                config = activeProfile.clock,
                accentColor = accentColor,
                parallaxX = parallaxX,
                mediaPlaying = mediaState.isPlaying || localAudioState.isPlaying,
                mediaTitle = if (mediaState.hasActiveSession) mediaState.title else localAudioState.currentTrack?.title.orEmpty(),
                modifier = Modifier
                    .align(resolvedAlignment)
                    .padding(top = 26.dp)
            ) {
                settingsInitialTab = SettingsTab.HOME_CLOCK
                activeTab = TvTab.SETTINGS
            }
        }

        // =========================================================================
        // LAYER 3 (FOREGROUND SUBJECT CUTOUT): LORD RAM & SITA / MAIN SUBJECTS
        // Drawn directly ON TOP OF the lower part of the iPhone clock digits!
        // =========================================================================
        val cutoutBmp = depthAnalysis?.foregroundCutout
        if (activeTab == TvTab.HOME && !screensaverActive && !showMusicPlayer &&
            activeProfile.clock.visible && activeProfile.clock.style == "IPHONE_DEPTH" &&
            cutoutBmp != null && activeProfile.wallpaperBlurDp < 1f
        ) {
            Image(
                bitmap = cutoutBmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val s = if (activeProfile.depthEnabled) 1.04f + (activeProfile.depthIntensity * 0.02f) else 1f
                        scaleX = s
                        scaleY = s
                        translationX = parallaxX
                    }
            )
        }

        // Bottom Vignette Scrim so the 3D Frosted Glass Dock & Slider Dots pop cleanly (Photo 4)
        AnimatedVisibility(visible = !screensaverActive, enter = fadeIn(tween(260)), exit = fadeOut(tween(420))) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0x4205070C),
                                Color.Transparent,
                                Color(0x2205070C),
                                Color(0xCC04060B)
                            )
                        )
                    )
            )
        }

        // =========================================================================
        // LAYER 4: PHOTO 4 CINEMATIC HOME UI & PAGES
        // =========================================================================
        AnimatedVisibility(
            visible = !screensaverActive && !showMusicPlayer,
            enter = fadeIn(tween(240)),
            exit = fadeOut(tween(380))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 36.dp, vertical = 22.dp)
            ) {
                // TOP BAR (Exact match to Photo 4: Left "MI" logo, Right Search | Settings | Wi-Fi | Time)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth().align(Alignment.TopStart)
                ) {
                    // Left: Geometric "MI" Logo + Optional Back to Home pill when on another page
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        var miLogoFocused by remember { mutableStateOf(false) }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (miLogoFocused) Color(0x33FFFFFF) else Color.Transparent)
                                .onFocusChanged { miLogoFocused = it.isFocused }
                                .focusable()
                                .clickable {
                                    if (activeTab != TvTab.HOME) activeTab = TvTab.HOME
                                    else rotateWallpaper(1)
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "MI",
                                color = Color.White,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.sp
                            )
                        }

                        if (activeTab != TvTab.HOME) {
                            TvIconButton(
                                icon = Icons.Rounded.Home,
                                contentDescription = "Back to Home",
                                sizeDp = 36.dp,
                                iconSizeDp = 18.dp
                            ) { activeTab = TvTab.HOME }
                        }
                    }

                    // Right: Clean Icon-Only Controls (Search | Settings | Wi-Fi | Voice | Time) — Photo 4
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TvIconButton(
                            icon = Icons.Rounded.Search,
                            contentDescription = "Search",
                            sizeDp = 38.dp,
                            iconSizeDp = 20.dp,
                            containerColor = Color.Transparent
                        ) { showSearch = true }

                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(18.dp)
                                .background(Color.White.copy(alpha = 0.28f))
                        )

                        TvIconButton(
                            icon = Icons.Rounded.Settings,
                            contentDescription = "Settings",
                            sizeDp = 38.dp,
                            iconSizeDp = 20.dp,
                            containerColor = Color.Transparent,
                            selected = activeTab == TvTab.SETTINGS
                        ) {
                            activeTab = if (activeTab == TvTab.SETTINGS) TvTab.HOME else TvTab.SETTINGS
                        }

                        TvIconButton(
                            icon = Icons.Rounded.Wifi,
                            contentDescription = "Wi-Fi Settings",
                            sizeDp = 38.dp,
                            iconSizeDp = 20.dp,
                            containerColor = Color.Transparent
                        ) {
                            quickSettings.openWifiSettings().onFailure { homeToast = it.message }
                        }

                        TvIconButton(
                            icon = Icons.Rounded.Mic,
                            contentDescription = "Voice Assistant",
                            sizeDp = 38.dp,
                            iconSizeDp = 19.dp,
                            containerColor = Color.Transparent
                        ) { showVoice = true }

                        // Top-Right Compact Time Readout (8:45 PM) from Photo 4
                        Column(
                            horizontalAlignment = Alignment.End,
                            modifier = Modifier
                                .padding(start = 6.dp)
                                .clickable { showProfiles = true }
                        ) {
                            Text(
                                text = formattedClock,
                                color = Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // =====================================================================
                // HOME SCREEN CONTENT (Exact match to Photo 4:
                // - Right-Side Frosted Glass Music Card + "Up Next" Card
                // - Bottom 3D Frosted Glass Squircle App Dock + "All Apps" 9-Dots Tile
                // - Bottom-Center [ ━━━ • • • ] Slider Dots
                // - Bottom-Right "Press ▶ to play / pause" Capsule)
                // =====================================================================
                if (activeTab == TvTab.HOME) {
                    // RIGHT-SIDE FROSTED GLASS MUSIC PLAYER CARD + "UP NEXT" CARD (Photo 4)
                    if (activeProfile.showMusicWidget) {
                        val usingExternal = mediaState.hasActiveSession
                        val isPlayingNow = if (usingExternal) mediaState.isPlaying else localAudioState.isPlaying
                        val widgetTitle = when {
                            usingExternal && mediaState.title.isNotBlank() -> mediaState.title
                            localAudioState.currentTrack != null -> localAudioState.currentTrack!!.title
                            else -> "Satranga"
                        }
                        val widgetArtist = when {
                            usingExternal && mediaState.artist.isNotBlank() -> mediaState.artist
                            localAudioState.currentTrack != null -> localAudioState.currentTrack!!.artist
                            else -> "Arijit Singh"
                        }
                        val posMs = if (usingExternal && mediaState.durationMs > 0L) mediaState.positionMs
                        else if (localAudioState.durationMs > 0L) localAudioState.positionMs
                        else 84_000L
                        val durMs = if (usingExternal && mediaState.durationMs > 0L) mediaState.durationMs
                        else if (localAudioState.durationMs > 0L) localAudioState.durationMs
                        else 232_000L
                        val progress = if (durMs > 0L) (posMs.toFloat() / durMs.toFloat()).coerceIn(0f, 1f) else 0.36f

                        val nextTrackTitle = if (localAudioState.tracks.size > 1) {
                            localAudioState.tracks[(localAudioState.currentIndex + 1) % localAudioState.tracks.size].title
                        } else "Kesariya"
                        val nextTrackArtist = if (localAudioState.tracks.size > 1) {
                            localAudioState.tracks[(localAudioState.currentIndex + 1) % localAudioState.tracks.size].artist
                        } else "Arijit Singh"

                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 62.dp)
                                .width(366.dp)
                        ) {
                            // 1. Main Frosted-Glass Music Player Card (Photo 4)
                            Column(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(
                                        Brush.linearGradient(
                                            colors = listOf(
                                                Color(0xCC161F33),
                                                Color(0xD90E1422),
                                                Color(0xE60B0F1A)
                                            )
                                        )
                                    )
                                    .border(
                                        1.dp,
                                        Brush.linearGradient(
                                            listOf(
                                                Color.White.copy(alpha = 0.32f),
                                                Color.White.copy(alpha = 0.10f)
                                            )
                                        ),
                                        RoundedCornerShape(24.dp)
                                    )
                                    .padding(18.dp)
                            ) {
                                // Top Row: Album Cover + Title/Artist + Heart & Notification Bell Icons
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(72.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(Color(0xFF0E1525))
                                            .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(14.dp))
                                            .clickable { showMusicPlayer = true }
                                    ) {
                                        if (usingExternal && mediaState.artwork != null) {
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

                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { showMusicPlayer = true }
                                    ) {
                                        Text(
                                            text = widgetTitle,
                                            color = Color.White,
                                            fontSize = 19.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = widgetArtist,
                                            color = Color(0xFFB6C2D9),
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (!mediaState.permissionGranted) {
                                            TvIconButton(
                                                icon = Icons.Rounded.NotificationsActive,
                                                contentDescription = "Grant Notification Access for Music",
                                                sizeDp = 32.dp,
                                                iconSizeDp = 16.dp,
                                                containerColor = Color(0x44F59E0B),
                                                iconTint = Color(0xFFFDE68A)
                                            ) {
                                                mediaBridge.openNotificationAccessSettings()
                                                    .onSuccess { hint -> homeToast = hint }
                                                    .onFailure { err -> homeToast = err.message }
                                            }
                                        }
                                        TvIconButton(
                                            icon = if (musicLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                            contentDescription = "Like Song",
                                            sizeDp = 32.dp,
                                            iconSizeDp = 17.dp,
                                            containerColor = Color.Transparent,
                                            iconTint = if (musicLiked) Color(0xFFF43F5E) else Color(0xFFCBD5E1)
                                        ) { musicLiked = !musicLiked }
                                    }
                                }

                                // Middle Seek Bar with Glowing White Circular Thumb Knob + Timestamps (01:24 / 03:52)
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Box(
                                        contentAlignment = Alignment.CenterStart,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(3.dp)
                                                .clip(RoundedCornerShape(99.dp))
                                                .background(Color.White.copy(alpha = 0.22f))
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(progress)
                                                .height(3.dp)
                                                .clip(RoundedCornerShape(99.dp))
                                                .background(Color.White)
                                        )
                                        Box(
                                            modifier = Modifier.fillMaxWidth(progress.coerceAtLeast(0.03f))
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.CenterEnd)
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.White)
                                            )
                                        }
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = formatHomeMs(posMs),
                                            color = Color(0xFFB6C2D9),
                                            fontSize = 11.sp
                                        )
                                        Text(
                                            text = formatHomeMs(durMs),
                                            color = Color(0xFFB6C2D9),
                                            fontSize = 11.sp
                                        )
                                    }
                                }

                                // Bottom 5-Icon Transport Row (Shuffle | Prev | White Circle Play/Pause | Next | Repeat) — Exact match to Photo 4
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    TvIconButton(
                                        icon = Icons.Rounded.Shuffle,
                                        contentDescription = "Shuffle",
                                        sizeDp = 34.dp,
                                        iconSizeDp = 18.dp,
                                        containerColor = Color.Transparent,
                                        selected = musicShuffle
                                    ) { musicShuffle = !musicShuffle }

                                    TvIconButton(
                                        icon = Icons.Rounded.SkipPrevious,
                                        contentDescription = "Previous",
                                        sizeDp = 38.dp,
                                        iconSizeDp = 22.dp,
                                        containerColor = Color.Transparent
                                    ) {
                                        if (usingExternal || localAudioState.tracks.isEmpty()) mediaBridge.skipPrevious()
                                        else localAudioPlayer.skipPrevious()
                                    }

                                    // Solid White Glowing Circular Play/Pause Button (Photo 4)
                                    TvIconButton(
                                        icon = if (isPlayingNow) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (isPlayingNow) "Pause" else "Play",
                                        sizeDp = 48.dp,
                                        iconSizeDp = 26.dp,
                                        containerColor = Color.White,
                                        focusedContainerColor = Color(0xFF7DD3FC),
                                        iconTint = Color(0xFF090D16),
                                        focusedIconTint = Color(0xFF090D16)
                                    ) {
                                        if (usingExternal || localAudioState.tracks.isEmpty()) mediaBridge.togglePlayPause()
                                        else localAudioPlayer.togglePlayPause()
                                    }

                                    TvIconButton(
                                        icon = Icons.Rounded.SkipNext,
                                        contentDescription = "Next",
                                        sizeDp = 38.dp,
                                        iconSizeDp = 22.dp,
                                        containerColor = Color.Transparent
                                    ) {
                                        if (usingExternal || localAudioState.tracks.isEmpty()) mediaBridge.skipNext()
                                        else localAudioPlayer.skipNext()
                                    }

                                    TvIconButton(
                                        icon = Icons.Rounded.Repeat,
                                        contentDescription = "Repeat",
                                        sizeDp = 34.dp,
                                        iconSizeDp = 18.dp,
                                        containerColor = Color.Transparent,
                                        selected = musicRepeat
                                    ) { musicRepeat = !musicRepeat }
                                }
                            }

                            // 2. "Up Next" Frosted-Glass Mini Card directly below Music Card (Exact match to Photo 4)
                            var upNextFocused by remember { mutableStateOf(false) }
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(
                                        if (upNextFocused) Color(0xD91E293B) else Color(0xBF101624)
                                    )
                                    .border(
                                        width = if (upNextFocused) 2.dp else 1.dp,
                                        color = if (upNextFocused) Color.White else Color.White.copy(alpha = 0.18f),
                                        shape = RoundedCornerShape(20.dp)
                                    )
                                    .onFocusChanged { upNextFocused = it.isFocused }
                                    .focusable()
                                    .clickable { showMusicPlayer = true }
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Up Next",
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "See All →",
                                        color = Color(0xFFCBD5E1),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    AsyncImage(
                                        model = "file:///android_asset/wallpapers/wallpaper_ramayana_epic.jpg",
                                        contentDescription = nextTrackTitle,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(width = 52.dp, height = 36.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = nextTrackTitle,
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = nextTrackArtist,
                                            color = Color(0xFFB6C2D9),
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Play Up Next",
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }

                    // BOTTOM SECTION: 3D FROSTED GLASS APP DOCK + ALL APPS 9-DOTS TILE + [ ━━━ • • • ] SLIDER DOTS + "Press ▶ to play / pause"
                    Column(
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                    ) {
                        homeToast?.let { toast ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xD90B101B))
                                    .border(1.dp, accentColor.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Text(toast, color = Color(0xFF93C5FD), fontSize = 12.sp)
                            }
                        }

                        val favMap = installedApps.associateBy { it.packageName }
                        val favorites = activeProfile.favoritePackages
                            .mapNotNull { favMap[it] }
                            .filter { it.packageName !in activeProfile.hiddenPackages }
                            .ifEmpty { installedApps.filter { it.packageName !in activeProfile.hiddenPackages }.take(7) }

                        // Single Horizontal Row of 3D Frosted-Glass Squircle App Tiles + "All Apps" 9-Dots Tile (Photo 4)
                        LazyRow(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            itemsIndexed(favorites, key = { _, a -> a.packageName }) { idx, app ->
                                AppTileCard(
                                    app = app,
                                    appRepo = appRepo,
                                    iconSizeDp = activeProfile.iconSizeDp,
                                    showLabel = activeProfile.showAppLabels,
                                    selectedOnlyLabels = false,
                                    iconShapeStyle = activeProfile.iconShapeStyle,
                                    tvOsGlossSheen = activeProfile.tvOsGlossSheen,
                                    customPreset = activeProfile.customIconPresets[app.packageName],
                                    accentColor = accentColor,
                                    onFocused = { focusedFavIndex = idx },
                                    onLongClick = { homeCustomizeApp = app }
                                ) {
                                    launchInstalledApp(app)
                                }
                            }

                            // Dedicated 8th Tile: 9-Dots "All Apps" Squircle Card at the right end of the dock (Photo 4)
                            item {
                                AllAppsDockTile(
                                    iconSizeDp = activeProfile.iconSizeDp,
                                    onFocused = { focusedFavIndex = favorites.size }
                                ) {
                                    activeTab = TvTab.APPS
                                }
                            }
                        }

                        // Below the Dock: Center-Bottom [ ━━━ • • • ] Slider Dots + Bottom-Right "Press ▶ to play / pause" Capsule (Photo 4)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp)
                        ) {
                            BottomPageSliderDots(
                                activeIndex = 0,
                                pageCount = 4,
                                onSelectPage = { pageIdx ->
                                    activeTab = when (pageIdx) {
                                        1 -> TvTab.APPS
                                        2 -> TvTab.WATCHLIST
                                        3 -> TvTab.SETTINGS
                                        else -> TvTab.HOME
                                    }
                                },
                                modifier = Modifier.align(Alignment.Center)
                            )

                            // Bottom-Right "Press ▶ to play / pause" Pill (Photo 4)
                            var playHintFocused by remember { mutableStateOf(false) }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (playHintFocused) Color(0x44FFFFFF) else Color(0x880B0F19))
                                    .border(
                                        1.dp,
                                        if (playHintFocused) Color.White else Color.White.copy(alpha = 0.16f),
                                        RoundedCornerShape(999.dp)
                                    )
                                    .onFocusChanged { playHintFocused = it.isFocused }
                                    .focusable()
                                    .clickable {
                                        if (mediaState.hasActiveSession || localAudioState.tracks.isEmpty()) {
                                            mediaBridge.togglePlayPause()
                                        } else {
                                            localAudioPlayer.togglePlayPause()
                                        }
                                    }
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                            ) {
                                Text("Press", color = Color(0xFFCBD5E1), fontSize = 11.sp)
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text("to play / pause", color = Color(0xFFCBD5E1), fontSize = 11.sp)
                            }
                        }
                    }
                }

                // WATCHLIST SCREEN
                if (activeTab == TvTab.WATCHLIST) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Box(modifier = Modifier.weight(1f)) {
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
                                onToggleWatchedItem = { id ->
                                    scope.launch {
                                        profileStore.updateActiveProfile {
                                            copy(
                                                watchlist = watchlist.map {
                                                    if (it.id == id) it.copy(watched = !it.watched) else it
                                                }
                                            )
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
                        BottomPageSliderDots(
                            activeIndex = 2,
                            pageCount = 4,
                            onSelectPage = { idx ->
                                activeTab = when (idx) {
                                    1 -> TvTab.APPS
                                    2 -> TvTab.WATCHLIST
                                    3 -> TvTab.SETTINGS
                                    else -> TvTab.HOME
                                }
                            },
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        )
                    }
                }

                // APPS DRAWER SCREEN (Slide right from Home dock / Slider Page 2)
                if (activeTab == TvTab.APPS) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Box(modifier = Modifier.weight(1f)) {
                            AppsDrawerScreen(
                                profile = activeProfile,
                                installedApps = installedApps,
                                appRepo = appRepo,
                                accentColor = accentColor,
                                nowPlayingTitle = if (mediaState.hasActiveSession && mediaState.title.isNotBlank()) mediaState.title else localAudioState.currentTrack?.title ?: "Satranga",
                                nowPlayingArtist = if (mediaState.hasActiveSession && mediaState.artist.isNotBlank()) mediaState.artist else localAudioState.currentTrack?.artist ?: "Arijit Singh",
                                activeWallpaperTitle = activeWallpaper?.title ?: "Shri Ram & Sita",
                                mediaPermissionGranted = mediaState.permissionGranted,
                                onOpenMusicPlayer = { showMusicPlayer = true },
                                onCycleWallpaper = { rotateWallpaper(1) },
                                onOpenNotificationAccess = {
                                    mediaBridge.openNotificationAccessSettings()
                                        .onSuccess { hint -> homeToast = hint }
                                        .onFailure { err -> homeToast = err.message }
                                },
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
                                onOpenSystemIconPicker = { pkg ->
                                    onOpenSafIconPicker(pkg)
                                },
                                onSetIconPreset = { pkg, preset ->
                                    scope.launch {
                                        profileStore.updateActiveProfile {
                                            val next = customIconPresets.toMutableMap()
                                            if (preset == null) next.remove(pkg) else next[pkg] = preset
                                            copy(customIconPresets = next)
                                        }
                                    }
                                },
                                onRestoreIcon = { pkg ->
                                    appRepo.restoreOriginalIcon(pkg)
                                    onIconsMutated()
                                },
                                onCycleIconShapeStyle = { cycleTvOsIconShape() },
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
                        BottomPageSliderDots(
                            activeIndex = 1,
                            pageCount = 4,
                            onSelectPage = { idx ->
                                activeTab = when (idx) {
                                    1 -> TvTab.APPS
                                    2 -> TvTab.WATCHLIST
                                    3 -> TvTab.SETTINGS
                                    else -> TvTab.HOME
                                }
                            },
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        )
                    }
                }

                // 9-SECTION SETTINGS SCREEN
                if (activeTab == TvTab.SETTINGS) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Box(modifier = Modifier.weight(1f)) {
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
                        BottomPageSliderDots(
                            activeIndex = 3,
                            pageCount = 4,
                            onSelectPage = { idx ->
                                activeTab = when (idx) {
                                    1 -> TvTab.APPS
                                    2 -> TvTab.WATCHLIST
                                    3 -> TvTab.SETTINGS
                                    else -> TvTab.HOME
                                }
                            },
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        )
                    }
                }
            }
        }

        // HOME DIRECT 3D GLASS ICON STUDIO DIALOG (On Long-Press OK)
        homeCustomizeApp?.let { target ->
            val freshApp = installedApps.firstOrNull { it.packageName == target.packageName } ?: target
            TvAppCustomizationDialog(
                app = freshApp,
                appRepo = appRepo,
                iconSizeDp = activeProfile.iconSizeDp,
                iconShapeStyle = activeProfile.iconShapeStyle,
                tvOsGlossSheen = activeProfile.tvOsGlossSheen,
                currentPreset = activeProfile.customIconPresets[freshApp.packageName],
                isFavorite = freshApp.packageName in activeProfile.favoritePackages,
                isHidden = freshApp.packageName in activeProfile.hiddenPackages,
                folders = activeProfile.folders,
                accentColor = accentColor,
                onLaunchApp = {
                    launchInstalledApp(freshApp)
                    homeCustomizeApp = null
                },
                onToggleFavorite = {
                    scope.launch {
                        profileStore.updateActiveProfile {
                            val next = if (freshApp.packageName in favoritePackages) favoritePackages - freshApp.packageName
                            else favoritePackages + freshApp.packageName
                            copy(favoritePackages = next)
                        }
                    }
                },
                onMoveFavorite = { dir ->
                    scope.launch {
                        profileStore.updateActiveProfile {
                            val list = favoritePackages.toMutableList()
                            val i = list.indexOf(freshApp.packageName)
                            val targetIdx = i + dir
                            if (i >= 0 && targetIdx in list.indices) {
                                val tmp = list[targetIdx]; list[targetIdx] = list[i]; list[i] = tmp
                            }
                            copy(favoritePackages = list)
                        }
                    }
                },
                onPickLocalCustomIcon = {
                    localPickerMode = "ICON:${freshApp.packageName}"
                    if (mediaScanner.hasImagePermission()) {
                        scannedImages = mediaScanner.scanLocalImages()
                    }
                    homeCustomizeApp = null
                },
                onOpenSystemIconPicker = {
                    onOpenSafIconPicker(freshApp.packageName)
                    homeCustomizeApp = null
                },
                onSelectIconPreset = { preset ->
                    scope.launch {
                        profileStore.updateActiveProfile {
                            val next = customIconPresets.toMutableMap()
                            next[freshApp.packageName] = preset
                            copy(customIconPresets = next)
                        }
                    }
                },
                onRestoreDefaultIcon = {
                    appRepo.restoreOriginalIcon(freshApp.packageName)
                    onIconsMutated()
                    scope.launch {
                        profileStore.updateActiveProfile {
                            val next = customIconPresets.toMutableMap()
                            next.remove(freshApp.packageName)
                            copy(customIconPresets = next)
                        }
                    }
                },
                onRenameApp = {
                    homeRenamingApp = freshApp
                    homeCustomizeApp = null
                },
                onToggleHidden = {
                    scope.launch {
                        profileStore.updateActiveProfile {
                            val next = if (freshApp.packageName in hiddenPackages) hiddenPackages - freshApp.packageName
                            else hiddenPackages + freshApp.packageName
                            copy(hiddenPackages = next)
                        }
                    }
                    homeCustomizeApp = null
                },
                onToggleFolder = { folderId ->
                    scope.launch {
                        profileStore.updateActiveProfile {
                            copy(
                                folders = folders.map { f ->
                                    if (f.id != folderId) f
                                    else f.copy(
                                        packages = if (freshApp.packageName in f.packages) f.packages - freshApp.packageName
                                        else f.packages + freshApp.packageName
                                    )
                                }
                            )
                        }
                    }
                },
                onDismiss = { homeCustomizeApp = null }
            )
        }

        homeRenamingApp?.let { app ->
            TvOnScreenKeyboardDialog(
                title = "Rename ${app.label}",
                initialValue = app.displayLabel,
                placeholder = app.label,
                accentColor = accentColor,
                onDismiss = { homeRenamingApp = null },
                onConfirm = { newLabel ->
                    scope.launch {
                        profileStore.updateActiveProfile {
                            val next = customLabels.toMutableMap()
                            if (newLabel.isBlank()) next.remove(app.packageName) else next[app.packageName] = newLabel
                            copy(customLabels = next)
                        }
                    }
                    homeRenamingApp = null
                }
            )
        }

        // FULL-SCREEN GOLDEN/YELLOW MUSIC PLAYER (Photo 1)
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
                onOpenAllApps = { activeTab = TvTab.APPS },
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
                            "builtin_shri_ram_sita"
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

        // IN-APP LOCAL TV STORAGE IMAGE PICKER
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

private fun formatHomeMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "${min.toString().padStart(2, '0')}:${sec.toString().padStart(2, '0')}"
}
