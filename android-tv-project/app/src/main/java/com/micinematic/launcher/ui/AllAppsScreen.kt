package com.micinematic.launcher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.micinematic.launcher.data.FolderRecord
import com.micinematic.launcher.data.InstalledTvApp
import com.micinematic.launcher.data.LauncherProfileConfig
import kotlinx.coroutines.delay

/**
 * All Apps: every app as a 5:3 tile in a grid using the Home settings (Icons Per Row, size,
 * corner radius). Folders come first; apps inside a folder aren't repeated.
 */
@Composable
fun AllAppsScreen(
    profile: LauncherProfileConfig,
    installedApps: List<InstalledTvApp>,
    onLaunch: (InstalledTvApp) -> Unit,
    onAppOptions: (InstalledTvApp) -> Unit,
    onOpenSearch: () -> Unit,
    onClose: () -> Unit
) {
    var openFolder by remember { mutableStateOf<FolderRecord?>(null) }
    BackHandler(enabled = openFolder == null, onBack = onClose)
    val visibleApps = remember(installedApps, profile.hiddenPackages) {
        installedApps.filter { it.packageName !in profile.hiddenPackages }
    }
    val inFolders = remember(profile.folders) { profile.folders.flatMap { it.packages }.toSet() }
    val loose = remember(visibleApps, inFolders, profile.drawerSort, profile.recentPackages) {
        val base = visibleApps.filter { it.packageName !in inFolders }
        if (profile.drawerSort == "RECENT") {
            val order = profile.recentPackages.withIndex().associate { it.value to it.index }
            base.sortedWith(compareBy({ order[it.packageName] ?: Int.MAX_VALUE }, { it.displayLabel.lowercase() }))
        } else base
    }
    val byPkg = remember(visibleApps) { visibleApps.associateBy { it.packageName } }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(150); runCatching { first.requestFocus() } }
    val cols = profile.appsPerRow.coerceIn(3, 10)

    Box(modifier = Modifier.fillMaxSize()) {
        BlurredWallpaperLayer(dim = Color(0x73000000))
        BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 45.dp, vertical = 24.dp)) {
            val gap = 18.dp
            val tileW: Dp = minOf(profile.tileWidthDp.coerceIn(100, 240).dp, (maxWidth - gap * (cols - 1) - 24.dp) / cols)
            val corner = tileCorner(profile.tileCornerIndex, tileW)
            Column(Modifier.fillMaxSize()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("All Apps", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .liquidGlass(RoundedCornerShape(50))
                            .tvFocusable(shape = RoundedCornerShape(50), onClick = onOpenSearch)
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Icon(Icons.Rounded.Search, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Text("Search", color = Color.White, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(10.dp))
                LazyVerticalGrid(
                    columns = GridCells.Fixed(cols),
                    verticalArrangement = Arrangement.spacedBy(profile.rowGapDp.coerceIn(0, 60).dp),
                    horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
                    contentPadding = PaddingValues(top = 14.dp, bottom = 40.dp, start = 12.dp, end = 12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(profile.folders, key = { "folder_" + it.id }) { folder ->
                        val idx = profile.folders.indexOf(folder)
                        Box(contentAlignment = Alignment.TopCenter) {
                            TvFolderTile(
                                name = folder.name,
                                apps = folder.packages.mapNotNull { byPkg[it] },
                                width = tileW, corner = corner, labelMode = "ALWAYS",
                                animations = profile.animationsEnabled,
                                modifier = if (idx == 0) Modifier.focusRequester(first) else Modifier,
                                onClick = { openFolder = folder }
                            )
                        }
                    }
                    items(loose, key = { it.packageName }) { app ->
                        val isFirst = profile.folders.isEmpty() && loose.firstOrNull() == app
                        Box(contentAlignment = Alignment.TopCenter) {
                            TvAppTile(
                                app = app, width = tileW, corner = corner,
                                labelMode = if (profile.homeLabelMode == "NEVER") "NEVER" else "ALWAYS",
                                showUnderline = false, animations = profile.animationsEnabled,
                                modifier = if (isFirst) Modifier.focusRequester(first) else Modifier,
                                onLongClick = { onAppOptions(app) },
                                onClick = { onLaunch(app) }
                            )
                        }
                    }
                    if (loose.isEmpty() && profile.folders.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Text("No apps to show.", color = Color(0xB3FFFFFF), fontSize = 14.sp, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }
        Text(
            "Hold OK or press Menu on an app for options (add to dock, rename, hide, folders)",
            color = Color(0x99FFFFFF), fontSize = 11.sp,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp)
        )
        openFolder?.let { folder ->
            val live = profile.folders.firstOrNull { it.id == folder.id } ?: folder
            FolderOverlay(
                folder = live,
                apps = live.packages.mapNotNull { byPkg[it] },
                profile = profile,
                onLaunch = onLaunch,
                onAppOptions = onAppOptions,
                onClose = { openFolder = null }
            )
        }
    }
}

/** A folder opened as a glass window over the screen (WINDOW) or full screen (FULL). */
@Composable
fun FolderOverlay(
    folder: FolderRecord,
    apps: List<InstalledTvApp>,
    profile: LauncherProfileConfig,
    onLaunch: (InstalledTvApp) -> Unit,
    onAppOptions: (InstalledTvApp) -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(100); runCatching { first.requestFocus() } }
    val full = profile.folderStyle == "FULL"
    val cols = if (full) profile.appsPerRow.coerceIn(3, 8) else minOf(profile.appsPerRow, 4).coerceAtLeast(3)
    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().background(Color(0x99000000))) {
        if (full) BlurredWallpaperLayer(dim = Color(0x8C000000))
        BoxWithConstraints(
            modifier = (if (full) Modifier.fillMaxSize().padding(horizontal = 45.dp, vertical = 30.dp)
            else Modifier.widthIn(max = 820.dp).liquidGlass(RoundedCornerShape(34.dp), strong = true).padding(24.dp))
        ) {
            val gap = 18.dp
            val tileW = minOf(profile.tileWidthDp.coerceIn(100, 220).dp, (maxWidth - gap * (cols - 1) - 24.dp) / cols)
            val corner = tileCorner(profile.tileCornerIndex, tileW)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(folder.name, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(14.dp))
                if (apps.isEmpty()) {
                    Text(
                        "This folder is empty. Hold OK on an app and choose this folder.",
                        color = Color(0xB3FFFFFF), fontSize = 13.sp,
                        modifier = Modifier.focusRequester(first).tvFocusable(onClick = onClose).padding(8.dp)
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(cols),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
                        contentPadding = PaddingValues(12.dp),
                        modifier = Modifier.heightIn(max = if (full) 900.dp else 380.dp)
                    ) {
                        items(apps, key = { it.packageName }) { app ->
                            Box(contentAlignment = Alignment.TopCenter) {
                                TvAppTile(
                                    app = app, width = tileW, corner = corner, labelMode = "ALWAYS",
                                    showUnderline = false, animations = profile.animationsEnabled,
                                    modifier = if (app == apps.first()) Modifier.focusRequester(first) else Modifier,
                                    onLongClick = { onAppOptions(app) }, onClick = { onLaunch(app) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
