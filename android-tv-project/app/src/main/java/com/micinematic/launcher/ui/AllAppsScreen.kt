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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.micinematic.launcher.data.FolderRecord
import com.micinematic.launcher.data.InstalledTvApp
import com.micinematic.launcher.data.LauncherProfileConfig
import kotlinx.coroutines.delay

/**
 * iPhone-style All Apps: a lazy grid of squircle icons using the same icon size and
 * apps-per-row settings as Home. Folders come first; apps inside a folder aren't repeated.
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
    val colors = LocalLauncherColors.current
    val iconSize = profile.homeIconDp.dp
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

    Box(modifier = Modifier.fillMaxSize()) {
        BlurredWallpaperLayer()
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 26.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("All Apps", color = colors.text, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .liquidGlass(RoundedCornerShape(50))
                        .tvFocusable(shape = RoundedCornerShape(50), onClick = onOpenSearch)
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Icon(Icons.Rounded.Search, null, tint = colors.text, modifier = Modifier.size(16.dp))
                    Text("Search", color = colors.text, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(14.dp))
            LazyVerticalGrid(
                columns = GridCells.Fixed(profile.appsPerRow.coerceIn(3, 12)),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                contentPadding = PaddingValues(top = 10.dp, bottom = 30.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(profile.folders, key = { "folder_" + it.id }) { folder ->
                    val idx = profile.folders.indexOf(folder)
                    FolderTile(
                        folder = folder,
                        apps = folder.packages.mapNotNull { byPkg[it] },
                        size = iconSize,
                        modifier = if (idx == 0) Modifier.focusRequester(first) else Modifier,
                        onOpen = { openFolder = folder }
                    )
                }
                items(loose, key = { it.packageName }) { app ->
                    val isFirst = profile.folders.isEmpty() && loose.firstOrNull() == app
                    Box(contentAlignment = Alignment.Center, modifier = if (isFirst) Modifier.focusRequester(first) else Modifier) {
                        IosAppIcon(
                            app = app,
                            size = iconSize,
                            labelMode = if (profile.homeLabelMode == "NEVER") "NEVER" else "ALWAYS",
                            showUnderline = false,
                            onLongClick = { onAppOptions(app) },
                            onClick = { onLaunch(app) }
                        )
                    }
                }
                if (loose.isEmpty() && profile.folders.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text("No apps to show.", color = colors.subtext, fontSize = 14.sp, textAlign = TextAlign.Center)
                    }
                }
            }
        }
        Text(
            "Hold OK or press Menu on an app for options (pin to dock, rename, hide, folders)",
            color = colors.subtext, fontSize = 11.sp,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp)
        )

        openFolder?.let { folder ->
            val live = profile.folders.firstOrNull { it.id == folder.id } ?: folder
            FolderOverlay(
                folder = live,
                apps = live.packages.mapNotNull { byPkg[it] },
                iconSize = iconSize,
                appsPerRow = profile.appsPerRow,
                onLaunch = onLaunch,
                onAppOptions = onAppOptions,
                onClose = { openFolder = null }
            )
        }
    }
}

@Composable
private fun FolderTile(
    folder: FolderRecord,
    apps: List<InstalledTvApp>,
    size: Dp,
    modifier: Modifier,
    onOpen: () -> Unit
) {
    val colors = LocalLauncherColors.current
    val shape = squircleShape(size)
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier.width(size + 16.dp)) {
        Box(
            modifier = Modifier.size(size)
                .tvFocusable(shape = shape, focusScale = 1.14f, onClick = onOpen)
                .liquidGlass(shape, strong = true)
                .padding(size * 0.12f)
        ) {
            val mini = (size * 0.76f - 4.dp) / 2
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                apps.take(4).chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        row.forEach { AppIconArt(it, mini) }
                    }
                }
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(folder.name, color = colors.text, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun FolderOverlay(
    folder: FolderRecord,
    apps: List<InstalledTvApp>,
    iconSize: Dp,
    appsPerRow: Int,
    onLaunch: (InstalledTvApp) -> Unit,
    onAppOptions: (InstalledTvApp) -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val colors = LocalLauncherColors.current
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(100); runCatching { first.requestFocus() } }
    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().background(Color(0x55000000))) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.widthIn(max = 720.dp).liquidGlass(RoundedCornerShape(34.dp), strong = true).padding(24.dp)
        ) {
            Text(folder.name, color = colors.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(14.dp))
            if (apps.isEmpty()) {
                Text(
                    "This folder is empty. Hold OK on an app in All Apps and choose this folder.",
                    color = colors.subtext, fontSize = 13.sp,
                    modifier = Modifier.focusRequester(first).tvFocusable(onClick = onClose).padding(8.dp)
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(minOf(appsPerRow, 5).coerceAtLeast(3)),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.heightIn(max = 360.dp)
                ) {
                    items(apps, key = { it.packageName }) { app ->
                        Box(modifier = if (app == apps.first()) Modifier.focusRequester(first) else Modifier) {
                            IosAppIcon(
                                app = app, size = iconSize, labelMode = "ALWAYS", showUnderline = false,
                                onLongClick = { onAppOptions(app) }, onClick = { onLaunch(app) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Suppress("unused")
private val keepClip = Modifier.clip(RoundedCornerShape(1.dp))
