package com.micinematic.launcher.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.micinematic.launcher.data.InstalledTvApp
import com.micinematic.launcher.data.LauncherProfileConfig
import com.micinematic.launcher.media.ActiveMediaSnapshot
import kotlinx.coroutines.delay

/**
 * iPhone "liquid glass" Home: wallpaper, two small glass pills on top (left: search / apps,
 * right: 12-hour time, OK opens Control Center), a frosted dock of squircle icons with a thin
 * colored line under each, and an optional small mini-player on the side.
 */
@Composable
fun HomeScreen(
    profile: LauncherProfileConfig,
    dockApps: List<InstalledTvApp>,
    time: String,
    wifiConnected: Boolean,
    nowPlaying: NowPlaying?,
    media: ActiveMediaSnapshot,
    focusTrigger: Int,
    toast: String?,
    onLaunch: (InstalledTvApp) -> Unit,
    onAppOptions: (InstalledTvApp) -> Unit,
    onOpenAllApps: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenControlCenter: () -> Unit,
    onOpenPlayer: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onOpenAccess: () -> Unit
) {
    val colors = LocalLauncherColors.current
    val s = profile.statusBarScale.coerceIn(0.7f, 1.4f)
    val iconSize = profile.homeIconDp.coerceIn(40, 104).dp
    val firstDock = remember { FocusRequester() }
    LaunchedEffect(focusTrigger) {
        delay(160)
        runCatching { firstDock.requestFocus() }
    }

    Box(modifier = Modifier.fillMaxSize().padding(horizontal = 40.dp, vertical = 22.dp)) {
        // ---------------------------------------------------------------- status pills
        if (profile.statusBarVisible) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy((4 * s).dp),
                modifier = Modifier.align(Alignment.TopStart)
                    .liquidGlass(RoundedCornerShape(50))
                    .padding(horizontal = (6 * s).dp, vertical = (4 * s).dp)
            ) {
                PillButton(Icons.Rounded.Search, "Search", s, onOpenSearch)
                PillButton(Icons.Rounded.Apps, "All Apps", s, onOpenAllApps)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy((8 * s).dp),
                modifier = Modifier.align(Alignment.TopEnd)
                    .liquidGlass(RoundedCornerShape(50))
                    .tvFocusable(shape = RoundedCornerShape(50), focusScale = 1.06f, onClick = onOpenControlCenter)
                    .padding(horizontal = (14 * s).dp, vertical = (7 * s).dp)
            ) {
                if (profile.clock.visible) {
                    Text(time, color = colors.text, fontSize = (14 * s).sp, fontWeight = FontWeight.SemiBold)
                }
                Icon(
                    if (wifiConnected) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                    contentDescription = null, tint = colors.text, modifier = Modifier.size((15 * s).dp)
                )
                Icon(Icons.Rounded.Tune, contentDescription = "Control Center", tint = colors.text, modifier = Modifier.size((15 * s).dp))
            }
        }

        // ---------------------------------------------------------------- mini player
        if (profile.miniPlayerVisible) {
            MiniPlayer(
                nowPlaying = nowPlaying,
                media = media,
                size = profile.miniPlayerSize,
                modifier = Modifier
                    .align(if (profile.miniPlayerPosition == "LEFT") Alignment.CenterStart else Alignment.CenterEnd)
                    .padding(bottom = 60.dp),
                onOpen = onOpenPlayer,
                onPrevious = onPrevious,
                onPlayPause = onPlayPause,
                onNext = onNext,
                onOpenAccess = onOpenAccess
            )
        }

        // ---------------------------------------------------------------- dock
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
        ) {
            toast?.let {
                Text(
                    it, color = colors.text, fontSize = 12.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 640.dp).liquidGlass(RoundedCornerShape(14.dp), strong = true)
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
            val slot = iconSize + 16.dp + 14.dp
            val maxDockWidth = slot * (profile.appsPerRow.coerceIn(3, 12) + 1) + 24.dp
            Box(
                modifier = Modifier
                    .widthIn(max = maxDockWidth)
                    .liquidGlass(RoundedCornerShape(iconSize * 0.42f + 10.dp), outline = profile.dockOutlineDp.dp)
                    .padding(horizontal = 10.dp, vertical = 10.dp)
            ) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.Top,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                ) {
                    itemsIndexed(dockApps, key = { _, a -> a.packageName }) { idx, app ->
                        IosAppIcon(
                            app = app,
                            size = iconSize,
                            labelMode = profile.homeLabelMode,
                            showUnderline = profile.showIconUnderline,
                            modifier = if (idx == 0) Modifier.focusRequester(firstDock) else Modifier,
                            onLongClick = { onAppOptions(app) },
                            onClick = { onLaunch(app) }
                        )
                    }
                    item(key = "__all_apps") {
                        AllAppsDockButton(
                            size = iconSize,
                            labelMode = profile.homeLabelMode,
                            showUnderline = profile.showIconUnderline,
                            modifier = if (dockApps.isEmpty()) Modifier.focusRequester(firstDock) else Modifier,
                            onClick = onOpenAllApps
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PillButton(icon: ImageVector, description: String, scale: Float, onClick: () -> Unit) {
    val colors = LocalLauncherColors.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size((28 * scale).dp).tvFocusable(shape = CircleShape, focusScale = 1.12f, onClick = onClick)
    ) { Icon(icon, description, tint = colors.text, modifier = Modifier.size((16 * scale).dp)) }
}

@Composable
private fun AllAppsDockButton(
    size: androidx.compose.ui.unit.Dp,
    labelMode: String,
    showUnderline: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val colors = LocalLauncherColors.current
    var focused by remember { mutableStateOf(false) }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier.width(size + 16.dp)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(size)
                .tvFocusable(shape = squircleShape(size), focusScale = 1.14f, onFocus = { focused = it }, onClick = onClick)
                .liquidGlass(squircleShape(size), tint = Color(0x40FFFFFF), outline = 0.dp)
        ) { Icon(Icons.Rounded.Apps, "All Apps", tint = Color.White, modifier = Modifier.size(size * 0.5f)) }
        if (showUnderline) {
            Spacer(Modifier.height(if (focused) 9.dp else 6.dp))
            Box(Modifier.width(size * 0.62f).height(3.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xB3FFFFFF)))
        }
        if (labelMode != "NEVER") {
            Spacer(Modifier.height(5.dp))
            Text(
                if (labelMode == "ALWAYS" || focused) "All Apps" else "",
                color = colors.text, fontSize = 11.sp, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().height(15.dp)
            )
        }
    }
}
