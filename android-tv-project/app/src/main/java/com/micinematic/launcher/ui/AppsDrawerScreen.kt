package com.micinematic.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.micinematic.launcher.data.AppDiscoveryRepository
import com.micinematic.launcher.data.FolderRecord
import com.micinematic.launcher.data.InstalledTvApp
import com.micinematic.launcher.data.LauncherProfileConfig

private enum class DrawerFilter { ALL, FAVORITES, RECENT, FOLDERS, HIDDEN }

@Composable
fun AppsDrawerScreen(
    profile: LauncherProfileConfig,
    installedApps: List<InstalledTvApp>,
    appRepo: AppDiscoveryRepository,
    accentColor: Color,
    onLaunchApp: (InstalledTvApp) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onMoveFavorite: (String, Int) -> Unit,
    onToggleHidden: (String) -> Unit,
    onRenameApp: (String, String) -> Unit,
    onPickCustomIcon: (String) -> Unit,
    onRestoreIcon: (String) -> Unit,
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

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 64.dp)
        ) {
            // Filter & Action Toolbar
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
                        label = if (customizeMode) "Customize: ON" else "Customize Apps",
                        selected = customizeMode,
                        accentColor = accentColor
                    ) { customizeMode = !customizeMode }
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
                    text = "Customize Mode Active — Select any app below to pin to Favorites, change its icon from TV storage, rename it, hide it, or assign folders.",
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
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(displayedApps, key = { it.packageName }) { app ->
                            AppTileCard(
                                app = app,
                                appRepo = appRepo,
                                iconSizeDp = profile.iconSizeDp,
                                showLabel = profile.showAppLabels,
                                accentColor = accentColor,
                                isFavorite = app.packageName in profile.favoritePackages,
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

        // Per-App Customization Dialog
        editingApp?.let { app ->
            val isFav = app.packageName in profile.favoritePackages
            val isHidden = app.packageName in profile.hiddenPackages
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xD905070C))
                    .padding(32.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color(0xF50B101B))
                        .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(24.dp))
                        .padding(24.dp)
                ) {
                    Text(
                        text = "Customize ${app.displayLabel}",
                        color = Color.White,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(text = app.packageName, color = Color(0x99CBD5E1), fontSize = 12.sp)

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TvGlassButton("Launch App", selected = true, accentColor = accentColor) {
                            onLaunchApp(app); editingApp = null
                        }
                        TvGlassButton(if (isFav) "Remove Favorite" else "Pin to Favorites", accentColor = accentColor) {
                            onToggleFavorite(app.packageName)
                        }
                        if (isFav) {
                            TvGlassButton("Move Left", accentColor = accentColor) { onMoveFavorite(app.packageName, -1) }
                            TvGlassButton("Move Right", accentColor = accentColor) { onMoveFavorite(app.packageName, 1) }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TvGlassButton("Change Icon (Local Image)", accentColor = accentColor) {
                            onPickCustomIcon(app.packageName); editingApp = null
                        }
                        if (app.customIconFilePath != null) {
                            TvGlassButton("Restore Original Icon", accentColor = accentColor) {
                                onRestoreIcon(app.packageName); editingApp = null
                            }
                        }
                        TvGlassButton("Rename Label", accentColor = accentColor) {
                            renamingApp = app; editingApp = null
                        }
                        TvGlassButton(if (isHidden) "Unhide App" else "Hide App", danger = !isHidden, accentColor = accentColor) {
                            onToggleHidden(app.packageName); editingApp = null
                        }
                    }

                    if (profile.folders.isNotEmpty()) {
                        Text("Assign to Folders:", color = Color(0xCCFFFFFF), fontSize = 13.sp)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(profile.folders, key = { it.id }) { folder ->
                                val inFolder = app.packageName in folder.packages
                                TvGlassButton(
                                    label = "${if (inFolder) "✓ " else "+ "}${folder.name}",
                                    selected = inFolder,
                                    accentColor = accentColor
                                ) {
                                    onToggleAppInFolder(folder.id, app.packageName)
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        TvGlassButton("Done", selected = true, accentColor = accentColor) { editingApp = null }
                    }
                }
            }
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
