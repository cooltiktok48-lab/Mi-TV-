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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import com.micinematic.launcher.media.TvMediaSessionBridge
import com.micinematic.launcher.system.QuickSettingsBridge
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class TvTab { HOME, WATCHLIST, APPS, SETTINGS }

@Composable
fun LauncherRootScreen(
    profileStore: ProfileStore,
    appRepo: AppDiscoveryRepository,
    wallpaperRepo: WallpaperRepository,
    mediaBridge: TvMediaSessionBridge,
    quickSettings: QuickSettingsBridge,
    lastInteractionMs: Long,
    screensaverActive: Boolean,
    onEnterScreensaver: () -> Unit,
    onExitScreensaver: () -> Unit,
    onPickLocalWallpaper: (WallpaperCollection) -> Unit,
    onPickCustomAppIcon: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val persistedState by profileStore.stateFlow.collectAsState(initial = PersistedLauncherState())
    val activeProfile = persistedState.activeProfile()
    val mediaState by mediaBridge.snapshot.collectAsState()
    var activeTab by remember { mutableStateOf(TvTab.HOME) }
    var showMusicPlayer by remember { mutableStateOf(false) }
    var focusedIndex by remember { mutableIntStateOf(0) }
    var formattedClock by remember { mutableStateOf(format12HourTime()) }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    val installedApps = remember(activeProfile.customLabels) {
        appRepo.discoverInstalledApps(activeProfile.customLabels)
    }

    LaunchedEffect(Unit) {
        while (true) {
            formattedClock = format12HourTime()
            delay(1000L)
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

    val activeWallpaper = persistedState.wallpapers.firstOrNull { it.id == activeProfile.activeWallpaperId }
        ?: persistedState.wallpapers.firstOrNull()

    val parallaxX by animateFloatAsState(
        targetValue = if (activeProfile.depthEnabled) (focusedIndex - 3) * -6f * activeProfile.depthIntensity else 0f,
        animationSpec = tween(durationMillis = 520),
        label = "parallaxX"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF05070C))
            .clickable(enabled = screensaverActive) { onExitScreensaver() }
    ) {
        if (activeWallpaper != null) {
            AsyncImage(
                model = activeWallpaper.uriString,
                contentDescription = activeWallpaper.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = if (activeProfile.depthEnabled) 1.06f else 1f
                        scaleY = if (activeProfile.depthEnabled) 1.06f else 1f
                        translationX = parallaxX
                    }
                    .blur(if (activeTab == TvTab.HOME) activeProfile.wallpaperBlurDp.dp else 12.dp)
            )
        }

        AnimatedVisibility(visible = !screensaverActive, enter = fadeIn(), exit = fadeOut()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0x7005070C), Color(0x1F05070C), Color(0xC805070C))
                        )
                    )
            )
        }

        AnimatedVisibility(visible = !screensaverActive && !showMusicPlayer, enter = fadeIn(tween(240)), exit = fadeOut(tween(360))) {
            Box(modifier = Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 32.dp)) {
                // Top Navigation Bar: Home · Watchlist · Apps · Settings
                Row(
                    modifier = Modifier.align(Alignment.TopStart),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TvTab.entries.forEach { tab ->
                        val selected = tab == activeTab
                        var focused by remember { mutableStateOf(false) }
                        Text(
                            text = tab.name.lowercase().replaceFirstChar { it.uppercase() },
                            color = if (selected || focused) Color.White else Color(0xB3CBD5E1),
                            fontSize = 18.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (focused) Color(0x443B82F6) else if (selected) Color(0x28FFFFFF) else Color.Transparent)
                                .border(1.dp, if (focused) Color.White else Color.Transparent, RoundedCornerShape(10.dp))
                                .onFocusChanged { focused = it.isFocused }
                                .focusable()
                                .clickable { activeTab = tab; statusBanner = null }
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }

                // Dynamic Island Frosted-Glass Clock Pill (12h AM/PM only, no date)
                if (activeProfile.clock.visible && activeTab == TvTab.HOME) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .clip(RoundedCornerShape(activeProfile.clock.cornerRadiusDp.dp))
                            .background(Color(0xFF0B101B).copy(alpha = activeProfile.clock.glassAlpha))
                            .border(1.dp, Color.White.copy(alpha = activeProfile.clock.borderAlpha), RoundedCornerShape(activeProfile.clock.cornerRadiusDp.dp))
                            .padding(horizontal = 22.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = formattedClock,
                            color = Color.White,
                            fontSize = (20f * activeProfile.clock.sizeScale).sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.6.sp
                        )
                    }
                }

                // HOME SCREEN
                if (activeTab == TvTab.HOME) {
                    Row(
                        modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        val favorites = installedApps.filter { it.packageName in activeProfile.favoritePackages }
                            .ifEmpty { installedApps.take(6) }

                        LazyRow(
                            modifier = Modifier.weight(1f, fill = false),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            itemsIndexed(favorites) { idx, app ->
                                AppTileCard(
                                    app = app,
                                    appRepo = appRepo,
                                    showLabel = activeProfile.showAppLabels,
                                    onFocused = { focusedIndex = idx },
                                    onClick = {
                                        appRepo.launchApp(app.packageName).onFailure {
                                            statusBanner = it.message
                                        }
                                    }
                                )
                            }
                        }

                        if (activeProfile.showMusicWidget) {
                            Spacer(modifier = Modifier.width(20.dp))
                            var musicFocused by remember { mutableStateOf(false) }
                            Column(
                                modifier = Modifier
                                    .width(300.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Color(0x780B101B))
                                    .border(1.dp, if (musicFocused) Color.White else Color(0x28FFFFFF), RoundedCornerShape(20.dp))
                                    .onFocusChanged { musicFocused = it.isFocused }
                                    .focusable()
                                    .clickable { showMusicPlayer = true }
                                    .padding(16.dp)
                            ) {
                                Text(
                                    text = if (mediaState.hasActiveSession) mediaState.title else "Music Player",
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (mediaState.hasActiveSession) mediaState.artist
                                    else mediaState.statusExplanation.ifBlank { "Open to configure Notification Access" },
                                    color = Color(0xB3CBD5E1),
                                    fontSize = 12.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // WATCHLIST SCREEN
                if (activeTab == TvTab.WATCHLIST) {
                    Column(modifier = Modifier.fillMaxSize().padding(top = 72.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Watchlist", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                        if (activeProfile.watchlist.isEmpty()) {
                            Text("No saved watchlist entries yet. Add supported items from installed apps.", color = Color(0xB3CBD5E1), fontSize = 14.sp)
                        } else {
                            activeProfile.watchlist.forEach { item ->
                                TvActionButton("${item.title} · ${item.availability}") {
                                    appRepo.launchApp(item.packageName).onFailure { statusBanner = it.message }
                                }
                            }
                        }
                    }
                }

                // APPS DRAWER
                if (activeTab == TvTab.APPS) {
                    Column(modifier = Modifier.fillMaxSize().padding(top = 68.dp)) {
                        Text("Installed TV Applications (${installedApps.size})", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(16.dp))
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(5),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            items(installedApps.filter { it.packageName !in activeProfile.hiddenPackages }) { app ->
                                AppTileCard(
                                    app = app,
                                    appRepo = appRepo,
                                    showLabel = true,
                                    onFocused = {},
                                    onClick = {
                                        appRepo.launchApp(app.packageName).onFailure { statusBanner = it.message }
                                    }
                                )
                            }
                        }
                    }
                }

                // SETTINGS SCREEN
                if (activeTab == TvTab.SETTINGS) {
                    Column(modifier = Modifier.fillMaxSize().padding(top = 68.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Launcher Settings · Profile: ${activeProfile.name}", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            TvActionButton("Pick Local Wallpaper") { onPickLocalWallpaper(WallpaperCollection.CUSTOM) }
                            TvActionButton("Toggle Clock (${if (activeProfile.clock.visible) "On" else "Off"})") {
                                scope.launch { profileStore.updateActiveProfile { copy(clock = clock.copy(visible = !clock.visible)) } }
                            }
                            TvActionButton("Toggle 2.5D Depth (${if (activeProfile.depthEnabled) "On" else "Off"})") {
                                scope.launch { profileStore.updateActiveProfile { copy(depthEnabled = !depthEnabled) } }
                            }
                            TvActionButton("Idle Screensaver Now") { onEnterScreensaver() }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            TvActionButton("Wi-Fi Settings") { quickSettings.openWifiSettings().onFailure { statusBanner = it.message } }
                            TvActionButton("Android Settings") { quickSettings.openAndroidSystemSettings().onFailure { statusBanner = it.message } }
                            TvActionButton("Media Notification Access") { mediaBridge.openNotificationAccessSettings().onFailure { statusBanner = it.message } }
                            TvActionButton("Stock Launcher Recovery") { quickSettings.launchStockTvLauncherRecovery().onFailure { statusBanner = it.message } }
                        }
                        if (installedApps.isNotEmpty()) {
                            TvActionButton("Customize First App Icon (${installedApps.first().displayLabel})") {
                                onPickCustomAppIcon(installedApps.first().packageName)
                            }
                        }
                        statusBanner?.let { msg ->
                            Text(msg, color = Color(0xFF93C5FD), fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
                        }
                    }
                }
            }
        }

        // FULL-SCREEN MUSIC PLAYER OVERLAY
        if (showMusicPlayer && !screensaverActive) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xEA05070C))
                    .padding(48.dp)
            ) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = if (mediaState.hasActiveSession) mediaState.title else "No Active Music Session",
                        color = Color.White,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (mediaState.hasActiveSession) mediaState.artist else mediaState.statusExplanation,
                        color = Color(0xB3CBD5E1),
                        fontSize = 15.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        if (!mediaState.permissionGranted) {
                            TvActionButton("Grant Notification Access") { mediaBridge.openNotificationAccessSettings() }
                        } else if (mediaState.hasActiveSession) {
                            TvActionButton("Previous") { mediaBridge.skipPrevious() }
                            TvActionButton(if (mediaState.isPlaying) "Pause" else "Play") { mediaBridge.togglePlayPause() }
                            TvActionButton("Next") { mediaBridge.skipNext() }
                        }
                        TvActionButton("Close Player") { showMusicPlayer = false }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppTileCard(
    app: InstalledTvApp,
    appRepo: AppDiscoveryRepository,
    showLabel: Boolean,
    onFocused: () -> Unit,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val bitmap = remember(app.packageName, app.iconDrawable) {
        app.iconDrawable?.let { runCatching { appRepo.drawableToBitmap(it).asImageBitmap() }.getOrNull() }
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(124.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (focused) Color(0x881E3A8A) else Color(0x660B101B))
            .border(if (focused) 2.dp else 1.dp, if (focused) Color.White else Color(0x28FFFFFF), RoundedCornerShape(18.dp))
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .focusable()
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        if (app.customIconFilePath != null && File(app.customIconFilePath).exists()) {
            AsyncImage(
                model = File(app.customIconFilePath),
                contentDescription = app.displayLabel,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(56.dp).clip(RoundedCornerShape(14.dp))
            )
        } else if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = app.displayLabel,
                modifier = Modifier.size(56.dp).clip(RoundedCornerShape(14.dp))
            )
        }
        if (showLabel) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = app.displayLabel,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TvActionButton(label: String, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (focused) Color(0xFF2563EB) else Color(0x33FFFFFF))
            .border(1.dp, if (focused) Color.White else Color(0x2EFFFFFF), RoundedCornerShape(12.dp))
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp)
    ) {
        Text(text = label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

private fun format12HourTime(): String =
    SimpleDateFormat("h:mm a", Locale.US).format(Date())
