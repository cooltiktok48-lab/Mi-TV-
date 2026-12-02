package com.micinematic.launcher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.micinematic.launcher.data.FolderRecord
import com.micinematic.launcher.data.InstalledTvApp
import com.micinematic.launcher.data.LauncherProfileConfig
import com.micinematic.launcher.media.ActiveMediaSnapshot
import com.micinematic.launcher.system.WeatherNow
import kotlinx.coroutines.delay

/** One cell of the Home grid under the dock. */
sealed class HomeCell {
    data class App(val app: InstalledTvApp) : HomeCell()
    data class Folder(val folder: FolderRecord, val apps: List<InstalledTvApp>) : HomeCell()
}

/**
 * tvOS-style Home: wallpaper, a status capsule at the top right (12-hour time, weather,
 * Wi-Fi, Bluetooth, Settings, profile picture), widgets above the dock, the favourites on a
 * Liquid Glass shelf, and the rest of the apps in rows of 5:3 tiles below it (D-pad down
 * scrolls them up; rows fade out near the top).
 */
@Composable
fun HomeScreen(
    profile: LauncherProfileConfig,
    dockApps: List<InstalledTvApp>,
    gridCells: List<HomeCell>,
    time: String,
    wifiConnected: Boolean,
    btOn: Boolean,
    weather: WeatherNow?,
    nowPlaying: NowPlaying?,
    media: ActiveMediaSnapshot,
    focusTrigger: Int,
    toast: String?,
    kidsMode: Boolean,
    onLaunch: (InstalledTvApp) -> Unit,
    onAppOptions: (InstalledTvApp) -> Unit,
    onOpenFolder: (FolderRecord) -> Unit,
    onOpenAllApps: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenControlCenter: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPlayer: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onOpenAccess: () -> Unit
) {
    val firstDock = remember { FocusRequester() }
    val listState = rememberLazyListState()
    LaunchedEffect(focusTrigger) {
        delay(140)
        runCatching { listState.scrollToItem(0) }
        runCatching { firstDock.requestFocus() }
    }
    val anim = profile.animationsEnabled
    val cols = profile.appsPerRow.coerceIn(3, 10)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val sidePad = 33.dp
        val hGap = 18.dp
        val shelfPadH = 16.dp
        val usable = maxWidth - sidePad * 2 - shelfPadH * 2
        val tileW: Dp = minOf(profile.tileWidthDp.coerceIn(100, 240).dp, (usable - hGap * (cols - 1)) / cols)
        val corner = tileCorner(profile.tileCornerIndex, tileW)
        val tileH = tileW * 0.6f
        val labelBlock = if (profile.homeLabelMode == "NEVER") 0.dp else 24.dp
        val underlineBlock = if (profile.showIconUnderline) 11.dp else 0.dp
        val shelfPadV = 12.dp
        val dockH = shelfPadV * 2 + 10.dp * 2 + tileH + underlineBlock + labelBlock
        val widgetsShown = profile.showWidgets && !kidsMode && hasAnyWidget(profile, weather, nowPlaying)
        val widgetsH = if (widgetsShown) 104.dp else 0.dp
        val topPad = (maxHeight - dockH - widgetsH - 34.dp).coerceAtLeast(80.dp)
        val fadePx = with(LocalDensity.current) { 120.dp.toPx() }
        val gridRows = remember(gridCells, cols) { gridCells.chunked(cols) }
        val blockW = tileW * cols + hGap * (cols - 1)

        LazyColumn(
            state = listState,
            horizontalAlignment = Alignment.CenterHorizontally,
            contentPadding = PaddingValues(top = topPad, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(profile.rowGapDp.coerceIn(0, 60).dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (widgetsShown) item(key = "widgets") {
                WidgetRow(profile, weather, nowPlaying, Modifier.width(blockW + shelfPadH * 2).topFade(listState, "widgets", fadePx))
            }
            item(key = "dock") {
                Box(
                    modifier = Modifier
                        .topFade(listState, "dock", fadePx)
                        .glassShadow(22.dp)
                        .liquidGlass(
                            RoundedCornerShape(corner + 12.dp),
                            outline = if (profile.dockOutline) listOf(1.2.dp, 1.6.dp, 2.4.dp)[profile.outlineWidthIndex.coerceIn(0, 2)] else 0.dp
                        )
                        .padding(horizontal = shelfPadH - 10.dp, vertical = shelfPadV)
                ) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(hGap),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier.widthIn(max = blockW + 20.dp)
                    ) {
                        itemsIndexed(dockApps, key = { _, a -> "dock_" + a.packageName }) { idx, app ->
                            TvAppTile(
                                app = app, width = tileW, corner = corner,
                                labelMode = profile.homeLabelMode,
                                showUnderline = profile.showIconUnderline,
                                animations = anim,
                                modifier = if (idx == 0) Modifier.focusRequester(firstDock) else Modifier,
                                onLongClick = if (kidsMode) null else ({ onAppOptions(app) }),
                                onClick = { onLaunch(app) }
                            )
                        }
                        if (!kidsMode && (!profile.homeShowAllApps || dockApps.isEmpty())) item(key = "__all_apps") {
                            TvAllAppsTile(
                                width = tileW, corner = corner, labelMode = profile.homeLabelMode,
                                showUnderline = profile.showIconUnderline, animations = anim,
                                modifier = if (dockApps.isEmpty()) Modifier.focusRequester(firstDock) else Modifier,
                                onClick = onOpenAllApps
                            )
                        }
                    }
                }
            }
            if (profile.homeShowAllApps || kidsMode) {
                if (gridRows.isNotEmpty()) item(key = "chevron") {
                    Canvas(Modifier.size(26.dp, 6.dp).topFade(listState, "chevron", fadePx)) {
                        val s = size.width / 26f
                        drawLine(Color(0xCCFFFFFF), Offset(1.5f * s, 5f * s), Offset(13f * s, 1.2f * s), 1.7f * s, StrokeCap.Round)
                        drawLine(Color(0xCCFFFFFF), Offset(13f * s, 1.2f * s), Offset(24.5f * s, 5f * s), 1.7f * s, StrokeCap.Round)
                    }
                }
                gridRows.forEachIndexed { r, row ->
                    item(key = "row_$r") {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(hGap),
                            modifier = Modifier.width(blockW).topFade(listState, "row_$r", fadePx)
                        ) {
                            row.forEach { cell ->
                                when (cell) {
                                    is HomeCell.App -> TvAppTile(
                                        app = cell.app, width = tileW, corner = corner,
                                        labelMode = profile.homeLabelMode, showUnderline = false, animations = anim,
                                        onLongClick = if (kidsMode) null else ({ onAppOptions(cell.app) }),
                                        onClick = { onLaunch(cell.app) }
                                    )
                                    is HomeCell.Folder -> TvFolderTile(
                                        name = cell.folder.name, apps = cell.apps, width = tileW, corner = corner,
                                        labelMode = profile.homeLabelMode, animations = anim,
                                        onClick = { onOpenFolder(cell.folder) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // ---------------------------------------------------------------- status bar
        if (profile.statusBarVisible) {
            StatusBar(
                profile = profile,
                time = time,
                wifiConnected = wifiConnected,
                btOn = btOn,
                weather = weather,
                kidsMode = kidsMode,
                onOpenSearch = onOpenSearch,
                onOpenAllApps = onOpenAllApps,
                onOpenControlCenter = onOpenControlCenter,
                onOpenSettings = onOpenSettings
            )
        }

        // ---------------------------------------------------------------- mini player (Dynamic Island)
        if (profile.miniPlayerVisible && !kidsMode) {
            MiniPlayer(
                nowPlaying = nowPlaying,
                media = media,
                size = profile.miniPlayerSize,
                modifier = Modifier
                    .align(if (profile.miniPlayerPosition == "LEFT") Alignment.TopStart else Alignment.TopEnd)
                    .padding(top = 70.dp, start = 45.dp, end = 26.dp),
                onOpen = onOpenPlayer,
                onPrevious = onPrevious,
                onPlayPause = onPlayPause,
                onNext = onNext,
                onOpenAccess = onOpenAccess
            )
        }

        toast?.let {
            Text(
                it, color = Color.White, fontSize = 12.sp, textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 70.dp).widthIn(max = 640.dp)
                    .liquidGlass(RoundedCornerShape(14.dp), strong = true)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }
    }
}

/** Fades an item out as it scrolls up into the status-bar area (like the reference's HomeGrid). */
private fun Modifier.topFade(state: LazyListState, key: Any, fadePx: Float): Modifier = this.graphicsLayer {
    val info = state.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }
    alpha = if (info == null) 1f else {
        val centre = info.offset + info.size / 2f
        (centre / fadePx).coerceIn(0f, 1f)
    }
}

private fun hasAnyWidget(p: LauncherProfileConfig, weather: WeatherNow?, nowPlaying: NowPlaying?): Boolean =
    p.widgets.any { (it == "WEATHER" || it == "SUN_TIMES") && weather != null || it == "NOW_PLAYING" && nowPlaying != null }

@Composable
private fun WidgetRow(p: LauncherProfileConfig, weather: WeatherNow?, nowPlaying: NowPlaying?, modifier: Modifier) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.Start), modifier = modifier.height(92.dp)) {
        p.widgets.take(5).forEach { id ->
            when (id) {
                "WEATHER" -> weather?.let { w ->
                    WidgetCard {
                        Text(w.place.ifBlank { "Weather" }, color = Color(0xE6FFFFFF), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(weatherIcon(w.code, w.isDay), null, tint = Color.White, modifier = Modifier.size(24.dp))
                            Text(w.temp(p.weatherFahrenheit), color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Light)
                        }
                        Text("${w.summary} · H ${w.high(p.weatherFahrenheit)} L ${w.low(p.weatherFahrenheit)}", color = Color(0xB3FFFFFF), fontSize = 10.sp, maxLines = 1)
                    }
                }
                "SUN_TIMES" -> weather?.let { w ->
                    WidgetCard {
                        Text("Sun Times", color = Color(0xE6FFFFFF), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.WbTwilight, null, tint = Color(0xFFFFD60A), modifier = Modifier.size(18.dp))
                            Text("Sunrise ${w.sunrise12()}", color = Color.White, fontSize = 13.sp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.NightsStay, null, tint = Color(0xFFFF9F0A), modifier = Modifier.size(18.dp))
                            Text("Sunset ${w.sunset12()}", color = Color.White, fontSize = 13.sp)
                        }
                    }
                }
                "NOW_PLAYING" -> nowPlaying?.let { np ->
                    WidgetCard(width = 230.dp) {
                        Text(if (np.isPlaying) "Now Playing" else "Paused", color = Color(0xE6FFFFFF), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TrackArtwork(np.artwork, 40.dp, 8.dp)
                            Column {
                                Text(np.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(np.artist.ifBlank { np.sourceLabel }, color = Color(0xB3FFFFFF), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetCard(width: Dp = 168.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier.width(width).fillMaxHeight()
            .glassShadow(20.dp)
            .liquidGlass(RoundedCornerShape(20.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        content = content
    )
}

fun weatherIcon(code: Int, isDay: Boolean): ImageVector = when (code) {
    0, 1 -> if (isDay) Icons.Rounded.WbSunny else Icons.Rounded.NightsStay
    2 -> Icons.Rounded.WbCloudy
    3, 45, 48 -> Icons.Rounded.Cloud
    51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> Icons.Rounded.WaterDrop
    71, 73, 75, 77, 85, 86 -> Icons.Rounded.AcUnit
    95, 96, 99 -> Icons.Rounded.Thunderstorm
    else -> Icons.Rounded.Cloud
}

@Composable
private fun BoxWithConstraintsScope.StatusBar(
    profile: LauncherProfileConfig,
    time: String,
    wifiConnected: Boolean,
    btOn: Boolean,
    weather: WeatherNow?,
    kidsMode: Boolean,
    onOpenSearch: () -> Unit,
    onOpenAllApps: () -> Unit,
    onOpenControlCenter: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val s = profile.statusBarScale.coerceIn(0.7f, 1.4f)
    val minimal = profile.statusStyle == "MINIMAL"
    if (!kidsMode) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy((4 * s).dp),
            modifier = Modifier.align(Alignment.TopStart).padding(top = 24.dp, start = 45.dp)
                .height((32 * s).dp)
                .liquidGlass(RoundedCornerShape(50))
                .padding(horizontal = (4 * s).dp)
        ) {
            PillButton(Icons.Rounded.Search, "Search", s, onOpenSearch)
            PillButton(Icons.Rounded.Apps, "All Apps", s, onOpenAllApps)
        }
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy((8 * s).dp),
        modifier = Modifier.align(Alignment.TopEnd).padding(top = 24.dp, end = 26.dp)
            .height((32 * s).dp)
            .then(if (minimal) Modifier else Modifier.liquidGlass(RoundedCornerShape(50)))
            .tvFocusable(shape = RoundedCornerShape(50), focusScale = 1.06f, onClick = onOpenControlCenter)
            .padding(horizontal = (12 * s).dp)
    ) {
        if (profile.clock.visible) {
            Text(time, color = Color.White, fontSize = (13 * s).sp, fontWeight = FontWeight.SemiBold)
        }
        if (profile.statusShowWeather && weather != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy((4 * s).dp)) {
                Icon(weatherIcon(weather.code, weather.isDay), null, tint = Color.White, modifier = Modifier.size((16 * s).dp))
                Text(weather.temp(profile.weatherFahrenheit), color = Color(0xE6FFFFFF), fontSize = (13 * s).sp)
            }
        }
        if (profile.statusShowWifi) {
            Icon(if (wifiConnected) Icons.Rounded.Wifi else Icons.Rounded.WifiOff, null, tint = Color.White, modifier = Modifier.size((15 * s).dp))
        }
        if (profile.statusShowBluetooth && btOn) {
            Icon(Icons.Rounded.Bluetooth, null, tint = Color.White, modifier = Modifier.size((15 * s).dp))
        }
        if (profile.statusShowSettings && !kidsMode) {
            Icon(Icons.Rounded.Settings, "Control Center", tint = Color.White, modifier = Modifier.size((15 * s).dp))
        }
        if (profile.statusShowAvatar) {
            Avatar(profile, (22 * s).dp)
        }
    }
}

@Composable
fun Avatar(profile: LauncherProfileConfig, size: Dp) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(size).clip(CircleShape)
            .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFF64D2FF), Color(0xFF0A84FF))))
    ) {
        if (profile.avatarEmoji.isNotBlank()) Text(profile.avatarEmoji, fontSize = (size.value * 0.55f).sp)
        else Text(profile.name.take(1).uppercase(), color = Color.White, fontSize = (size.value * 0.48f).sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun PillButton(icon: ImageVector, description: String, scale: Float, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size((28 * scale).dp).tvFocusable(shape = CircleShape, focusScale = 1.12f, onClick = onClick)
    ) { Icon(icon, description, tint = Color.White, modifier = Modifier.size((16 * scale).dp)) }
}
