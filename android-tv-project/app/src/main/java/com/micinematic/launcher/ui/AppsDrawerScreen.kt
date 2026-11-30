package com.micinematic.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.micinematic.launcher.data.AppDiscoveryRepository
import com.micinematic.launcher.data.FolderRecord
import com.micinematic.launcher.data.InstalledTvApp
import com.micinematic.launcher.data.LauncherProfileConfig

private enum class DrawerFilter { ALL, FAVORITES, RECENT, FOLDERS, HIDDEN }

@Composable
private fun TvDrawerWidgetCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .height(64.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.linearGradient(
                    colors = if (focused) {
                        listOf(tint.copy(alpha = 0.38f), Color(0xD9161E31))
                    } else {
                        listOf(Color(0xBF12192A), Color(0xCC0A0E18))
                    }
                )
            )
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) Color.White else Color.White.copy(alpha = 0.18f),
                shape = RoundedCornerShape(18.dp)
            )
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(tint.copy(alpha = 0.24f))
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = Color(0xFFB6C2D9),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun AppsDrawerScreen(
    profile: LauncherProfileConfig,
    installedApps: List<InstalledTvApp>,
    appRepo: AppDiscoveryRepository,
    accentColor: Color,
    nowPlayingTitle: String = "",
    nowPlayingArtist: String = "",
    activeWallpaperTitle: String = "",
    mediaPermissionGranted: Boolean = false,
    onOpenMusicPlayer: () -> Unit = {},
    onCycleWallpaper: () -> Unit = {},
    onOpenNotificationAccess: () -> Unit = {},
    onLaunchApp: (InstalledTvApp) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onMoveFavorite: (String, Int) -> Unit,
    onToggleHidden: (String) -> Unit,
    onRenameApp: (String, String) -> Unit,
    onPickCustomIcon: (String) -> Unit,
    onOpenSystemIconPicker: (String) -> Unit,
    onSetIconPreset: (String, String?) -> Unit,
    onRestoreIcon: (String) -> Unit,
    onCycleIconShapeStyle: () -> Unit,
    onCreateFolder: (String) -> Unit,
    onRenameFolder: (String, String) -> Unit,
    onDeleteFolder: (String) -> Unit,
    onToggleAppInFolder: (String, String) -> Unit,
    onChangeSort: (String) -> Unit,
    onOpenSearch: () -> Unit
) {
    var filter by remember { mutableStateOf(DrawerFilter.ALL) }
    var selectedFolderId by remember { mutableStateOf<String?>(null) }
    var customizeMode by remember { mutableStateOf(false) }
    var editingApp by remember { mutableStateOf<InstalledTvApp?>(null) }
    var showNewFolderKeyboard by remember { mutableStateOf(false) }
    var renamingFolder by remember { mutableStateOf<FolderRecord?>(null) }
    var renamingApp by remember { mutableStateOf<InstalledTvApp?>(null) }

    val displayedApps = remember(installedApps, profile, filter, selectedFolderId) {
        val base = when (filter) {
            DrawerFilter.HIDDEN -> installedApps.filter { it.packageName in profile.hiddenPackages }
            DrawerFilter.FAVORITES -> installedApps.filter {
                it.packageName in profile.favoritePackages && it.packageName !in profile.hiddenPackages
            }
            DrawerFilter.RECENT -> {
                val map = installedApps.associateBy { it.packageName }
                profile.recentPackages.mapNotNull { map[it] }.filter { it.packageName !in profile.hiddenPackages }
            }
            DrawerFilter.FOLDERS -> {
                val folder = profile.folders.firstOrNull { it.id == selectedFolderId }
                if (folder == null) installedApps.filter { it.packageName !in profile.hiddenPackages }
                else installedApps.filter { it.packageName in folder.packages && it.packageName !in profile.hiddenPackages }
            }
            DrawerFilter.ALL -> installedApps.filter { it.packageName !in profile.hiddenPackages }
        }
        when (profile.drawerSort) {
            "RECENT" -> {
                val recIdx = profile.recentPackages.withIndex().associate { it.value to it.index }
                base.sortedBy { recIdx[it.packageName] ?: 999 }
            }
            else -> base.sortedBy { it.displayLabel.lowercase() }
        }
    }

    val shapeLabel = when (profile.iconShapeStyle) {
        "TVOS_WIDE" -> "tvOS Wide"
        "TVOS_SQUIRCLE" -> "tvOS Squircle"
        else -> "Glass Card"
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 60.dp)
        ) {
            // Organized Widgets Strip (Slide-Right All Apps & Widgets Page)
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                TvDrawerWidgetCard(
                    icon = Icons.Rounded.MusicNote,
                    title = nowPlayingTitle.ifBlank { "Nothing playing" },
                    subtitle = when {
                        nowPlayingTitle.isBlank() -> "Open music player"
                        nowPlayingArtist.isBlank() -> "Open music player"
                        else -> "$nowPlayingArtist · Open player"
                    },
                    tint = Color(0xFFF5B841),
                    modifier = Modifier.weight(1f),
                    onClick = onOpenMusicPlayer
                )
                TvDrawerWidgetCard(
                    icon = Icons.Rounded.Wallpaper,
                    title = activeWallpaperTitle,
                    subtitle = "Tap to cycle depth wallpaper",
                    tint = Color(0xFF38BDF8),
                    modifier = Modifier.weight(1f),
                    onClick = onCycleWallpaper
                )
                TvDrawerWidgetCard(
                    icon = if (mediaPermissionGranted) Icons.Rounded.AutoAwesome else Icons.Rounded.NotificationsActive,
                    title = if (mediaPermissionGranted) "tvOS Icon Studio" else "Music Notification Access",
                    subtitle = if (mediaPermissionGranted) "Style: $shapeLabel · Customize icons" else "Grant access for Spotify & YT Music",
                    tint = if (mediaPermissionGranted) Color(0xFFA78BFA) else Color(0xFFFBBF24),
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (mediaPermissionGranted) customizeMode = !customizeMode
                        else onOpenNotificationAccess()
                    }
                )
            }

            // Clean Filter & Action Toolbar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TvGlassButton("All (${installedApps.count { it.packageName !in profile.hiddenPackages }})", selected = filter == DrawerFilter.ALL, accentColor = accentColor) {
                        filter = DrawerFilter.ALL; selectedFolderId = null
                    }
                    TvGlassButton("Favorites", selected = filter == DrawerFilter.FAVORITES, accentColor = accentColor) {
                        filter = DrawerFilter.FAVORITES; selectedFolderId = null
                    }
                    TvGlassButton("Recent", selected = filter == DrawerFilter.RECENT, accentColor = accentColor) {
                        filter = DrawerFilter.RECENT; selectedFolderId = null
                    }
                    TvGlassButton("Folders (${profile.folders.size})", selected = filter == DrawerFilter.FOLDERS, accentColor = accentColor) {
                        filter = DrawerFilter.FOLDERS
                    }
                    TvGlassButton("Hidden (${profile.hiddenPackages.size})", selected = filter == DrawerFilter.HIDDEN, accentColor = accentColor) {
                        filter = DrawerFilter.HIDDEN; selectedFolderId = null
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TvGlassButton(
                        label = if (customizeMode) "Icon Studio: ON" else "Customize Icons",
                        selected = customizeMode,
                        accentColor = accentColor
                    ) { customizeMode = !customizeMode }
                    TvGlassButton(
                        label = "Style: $shapeLabel",
                        accentColor = accentColor,
                        onClick = onCycleIconShapeStyle
                    )
                    TvGlassButton(
                        label = "Sort: ${if (profile.drawerSort == "RECENT") "Recent" else "A–Z"}",
                        accentColor = accentColor
                    ) {
                        onChangeSort(if (profile.drawerSort == "RECENT") "ALPHABETICAL" else "RECENT")
                    }
                    TvGlassButton(label = "+ Folder", accentColor = accentColor) {
                        showNewFolderKeyboard = true
                    }
                    TvGlassButton(label = "Search", accentColor = accentColor, onClick = onOpenSearch)
                }
            }

            if (customizeMode) {
                Text(
                    text = "tvOS Icon Studio Active — Select any app below (or long-press OK on any app) to change its tvOS glass theme, upload a custom icon, rename, or pin to Favorites.",
                    color = Color(0xFF93C5FD),
                    fontSize = 13.sp
                )
            }

            // Folders Strip
            if (filter == DrawerFilter.FOLDERS) {
                if (profile.folders.isEmpty()) {
                    Text(
                        text = "No folders yet. Select '+ Folder' above to organize your TV apps.",
                        color = Color(0xB3CBD5E1),
                        fontSize = 14.sp
                    )
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(profile.folders, key = { it.id }) { folder ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                TvGlassButton(
                                    label = "${folder.name} (${folder.packages.size})",
                                    selected = selectedFolderId == folder.id,
                                    accentColor = accentColor
                                ) {
                                    selectedFolderId = if (selectedFolderId == folder.id) null else folder.id
                                }
                                if (customizeMode) {
                                    TvGlassButton("Rename", accentColor = accentColor) {
                                        renamingFolder = folder
                                    }
                                    TvGlassButton("Delete", danger = true) {
                                        if (selectedFolderId == folder.id) selectedFolderId = null
                                        onDeleteFolder(folder.id)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Frosted-Glass App Grid Container
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFF070B14).copy(alpha = profile.glassAlpha.coerceIn(0.35f, 0.88f)))
                    .border(1.dp, Color.White.copy(alpha = profile.borderAlpha), RoundedCornerShape(24.dp))
                    .padding(18.dp)
            ) {
                if (displayedApps.isEmpty()) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Text(
                            text = "No applications in this category.",
                            color = Color(0xB3CBD5E1),
                            fontSize = 15.sp
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(profile.drawerColumns.coerceIn(4, 6)),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(displayedApps, key = { it.packageName }) { app ->
                            AppTileCard(
                                app = app,
                                appRepo = appRepo,
                                iconSizeDp = profile.iconSizeDp,
                                showLabel = profile.showAppLabels,
                                selectedOnlyLabels = false,
                                iconShapeStyle = profile.iconShapeStyle,
                                tvOsGlossSheen = profile.tvOsGlossSheen,
                                customPreset = profile.customIconPresets[app.packageName],
                                accentColor = accentColor,
                                isFavorite = app.packageName in profile.favoritePackages,
                                onLongClick = { editingApp = app },
                                onClick = {
                                    if (customizeMode || filter == DrawerFilter.HIDDEN) {
                                        editingApp = app
                                    } else {
                                        onLaunchApp(app)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        // Per-App Apple tvOS Icon & Tile Customization Studio
        editingApp?.let { currentEditing ->
            val freshApp = installedApps.firstOrNull { it.packageName == currentEditing.packageName } ?: currentEditing
            TvAppCustomizationDialog(
                app = freshApp,
                appRepo = appRepo,
                iconSizeDp = profile.iconSizeDp,
                iconShapeStyle = profile.iconShapeStyle,
                tvOsGlossSheen = profile.tvOsGlossSheen,
                currentPreset = profile.customIconPresets[freshApp.packageName],
                isFavorite = freshApp.packageName in profile.favoritePackages,
                isHidden = freshApp.packageName in profile.hiddenPackages,
                folders = profile.folders,
                accentColor = accentColor,
                onLaunchApp = {
                    onLaunchApp(freshApp)
                    editingApp = null
                },
                onToggleFavorite = { onToggleFavorite(freshApp.packageName) },
                onMoveFavorite = { dir -> onMoveFavorite(freshApp.packageName, dir) },
                onPickLocalCustomIcon = {
                    onPickCustomIcon(freshApp.packageName)
                    editingApp = null
                },
                onOpenSystemIconPicker = {
                    onOpenSystemIconPicker(freshApp.packageName)
                    editingApp = null
                },
                onSelectIconPreset = { preset ->
                    onSetIconPreset(freshApp.packageName, preset)
                },
                onRestoreDefaultIcon = {
                    onRestoreIcon(freshApp.packageName)
                    onSetIconPreset(freshApp.packageName, null)
                },
                onRenameApp = {
                    renamingApp = freshApp
                    editingApp = null
                },
                onToggleHidden = {
                    onToggleHidden(freshApp.packageName)
                    editingApp = null
                },
                onToggleFolder = { folderId ->
                    onToggleAppInFolder(folderId, freshApp.packageName)
                },
                onDismiss = { editingApp = null }
            )
        }

        if (showNewFolderKeyboard) {
            TvOnScreenKeyboardDialog(
                title = "Create App Folder",
                initialValue = "",
                placeholder = "e.g. Cinema, Kids, Music",
                accentColor = accentColor,
                onDismiss = { showNewFolderKeyboard = false },
                onConfirm = { name ->
                    if (name.isNotBlank()) onCreateFolder(name)
                    showNewFolderKeyboard = false
                }
            )
        }

        renamingFolder?.let { folder ->
            TvOnScreenKeyboardDialog(
                title = "Rename Folder",
                initialValue = folder.name,
                placeholder = "Folder name",
                accentColor = accentColor,
                onDismiss = { renamingFolder = null },
                onConfirm = { name ->
                    if (name.isNotBlank()) onRenameFolder(folder.id, name)
                    renamingFolder = null
                }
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
                    onRenameApp(app.packageName, newLabel)
                    renamingApp = null
                }
            )
        }
    }
}
