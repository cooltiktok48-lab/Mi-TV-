package com.micinematic.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import com.micinematic.launcher.data.InstalledTvApp
import com.micinematic.launcher.data.LauncherProfileConfig
import com.micinematic.launcher.data.LocalWallpaperEntry

data class VoiceLogEntry(
    val spoken: String,
    val reply: String
)

@Composable
fun SearchOverlay(
    profile: LauncherProfileConfig,
    installedApps: List<InstalledTvApp>,
    wallpapers: List<LocalWallpaperEntry>,
    appRepo: AppDiscoveryRepository,
    accentColor: Color,
    onLaunchApp: (InstalledTvApp) -> Unit,
    onOpenWatchlistPackage: (String) -> Unit,
    onApplyWallpaper: (String) -> Unit,
    onSaveHistory: (String) -> Unit,
    onClearHistory: () -> Unit,
    onOpenVoice: () -> Unit,
    onClose: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val keys = remember {
        listOf(
            "A", "B", "C", "D", "E", "F", "G", "H", "I", "J", "K", "L",
            "M", "N", "O", "P", "Q", "R", "S", "T", "U", "V", "W", "X",
            "Y", "Z", "0", "1", "2", "3", "4", "5", "6", "7", "8", "9"
        )
    }

    val q = query.trim().lowercase()
    val matchedApps = remember(installedApps, profile.hiddenPackages, q) {
        installedApps.filter {
            it.packageName !in profile.hiddenPackages &&
                (q.isEmpty() || it.displayLabel.lowercase().contains(q) || it.packageName.lowercase().contains(q))
        }.take(10)
    }
    val matchedWatchlist = remember(profile.watchlist, q) {
        if (q.isEmpty()) profile.watchlist.take(4)
        else profile.watchlist.filter { it.title.lowercase().contains(q) || it.appName.lowercase().contains(q) }
    }
    val matchedWallpapers = remember(wallpapers, q) {
        if (q.isEmpty()) emptyList()
        else wallpapers.filter { it.title.lowercase().contains(q) || it.collection.name.lowercase().contains(q) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xEB05070C))
            .padding(horizontal = 42.dp, vertical = 28.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxSize()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF0B101B))
                        .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(16.dp))
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                ) {
                    Text(
                        text = query.ifEmpty { "Search installed TV apps, watchlist, or wallpapers..." },
                        color = if (query.isEmpty()) Color(0x80CBD5E1) else Color.White,
                        fontSize = 16.sp
                    )
                }
                TvGlassButton("Voice", accentColor = accentColor) {
                    onClose(); onOpenVoice()
                }
                TvGlassButton("Clear", accentColor = accentColor) { query = "" }
                TvGlassButton("Close", selected = true, accentColor = accentColor, onClick = onClose)
            }

            if (profile.searchHistory.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Recent:", color = Color(0x99CBD5E1), fontSize = 12.sp)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        items(profile.searchHistory) { term ->
                            TvGlassButton(term, accentColor = accentColor) { query = term }
                        }
                    }
                    TvGlassButton("Clear History", accentColor = accentColor, onClick = onClearHistory)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(20.dp), modifier = Modifier.weight(1f)) {
                // Left: Remote On-Screen Keyboard
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .weight(0.46f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0x700B101B))
                        .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(20.dp))
                        .padding(14.dp)
                ) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(6),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(keys) { ch ->
                            TvGlassButton(ch, accentColor = accentColor) { query += ch.lowercase() }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        TvGlassButton("Space", accentColor = accentColor, modifier = Modifier.weight(1f)) { query += " " }
                        TvGlassButton("Backspace", accentColor = accentColor) {
                            if (query.isNotEmpty()) query = query.dropLast(1)
                        }
                    }
                }

                // Right: Live Results (Featured Hero Result + Adaptive Streaming / App Matches)
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(0.54f)
                ) {
                    val featuredApp = matchedApps.firstOrNull()
                    if (featuredApp != null && q.isNotEmpty()) {
                        item {
                            Text("Featured Best Match", color = accentColor, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        item {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(accentColor.copy(alpha = 0.20f))
                                    .border(1.dp, accentColor.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
                                    .padding(16.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(featuredApp.displayLabel, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                    Text("Installed TV App · Press OK for direct launch", color = Color(0xCCCBD5E1), fontSize = 12.sp)
                                }
                                TvGlassButton("Open Now", selected = true, accentColor = accentColor) {
                                    onSaveHistory(query.trim())
                                    onLaunchApp(featuredApp)
                                    onClose()
                                }
                            }
                        }
                    }

                    item {
                        Text("Applications (${matchedApps.size})", color = Color(0xCCFFFFFF), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(matchedApps, key = { it.packageName }) { app ->
                                AppTileCard(
                                    app = app,
                                    appRepo = appRepo,
                                    iconSizeDp = 56,
                                    showLabel = true,
                                    selectedOnlyLabels = false,
                                    iconShapeStyle = profile.iconShapeStyle,
                                    tvOsGlossSheen = profile.tvOsGlossSheen,
                                    customPreset = profile.customIconPresets[app.packageName],
                                    accentColor = accentColor
                                ) {
                                    if (query.isNotBlank()) onSaveHistory(query.trim())
                                    onLaunchApp(app)
                                    onClose()
                                }
                            }
                        }
                    }

                    if (matchedWatchlist.isNotEmpty()) {
                        item {
                            Text("Watchlist & Streaming Availability (${matchedWatchlist.size})", color = Color(0xCCFFFFFF), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                        items(matchedWatchlist, key = { it.id }) { item ->
                            TvGlassButton(
                                label = "★ ${item.title} · ${item.appName} [Availability: ${item.availability}]",
                                accentColor = accentColor,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (query.isNotBlank()) onSaveHistory(query.trim())
                                onOpenWatchlistPackage(item.packageName)
                                onClose()
                            }
                        }
                    }

                    if (matchedWallpapers.isNotEmpty()) {
                        item {
                            Text("Wallpapers (${matchedWallpapers.size})", color = Color(0xCCFFFFFF), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                        items(matchedWallpapers, key = { it.id }) { wp ->
                            TvGlassButton(
                                label = "Apply Wallpaper: ${wp.title}",
                                accentColor = accentColor,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                onApplyWallpaper(wp.id)
                                onClose()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VoiceOverlay(
    micOffMode: Boolean,
    hasMicPermission: Boolean,
    listening: Boolean,
    partialTranscript: String,
    voiceError: String?,
    history: List<VoiceLogEntry>,
    pendingConfirmLabel: String?,
    accentColor: Color,
    onToggleMicOff: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onStartListening: () -> Unit,
    onStopListening: () -> Unit,
    onRunQuickCommand: (String) -> Unit,
    onConfirmPending: () -> Unit,
    onCancelPending: () -> Unit,
    onClearHistory: () -> Unit,
    onClose: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xDE05070C))
            .padding(36.dp)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .widthIn(max = 780.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(Color(0xF50B101B))
                .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(26.dp))
                .padding(24.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Cinematic Glowing Glass Assistant Orb
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                if (micOffMode) Color(0x44EF4444)
                                else if (listening) accentColor
                                else accentColor.copy(alpha = 0.28f)
                            )
                            .border(
                                width = 2.dp,
                                color = if (listening) Color.White else accentColor.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(999.dp)
                            )
                    ) {
                        Text(
                            text = if (micOffMode) "✕" else if (listening) "◉" else "◎",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column {
                        Text("Cinematic Glass Voice Assistant", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = when {
                                micOffMode -> "Privacy Mode: Microphone Strictly OFF"
                                listening -> "Glowing Orb ACTIVE — Listening (EN / HI / KN / GU)..."
                                !hasMicPermission -> "Microphone Permission Not Granted"
                                else -> "Ready · Multilingual Smart Mode · Session-only history"
                            },
                            color = if (micOffMode) Color(0xFFFCA5A5) else if (listening) Color(0xFF93C5FD) else Color(0xB3CBD5E1),
                            fontSize = 12.sp
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TvGlassButton(
                        label = if (micOffMode) "Mic Off: ON" else "Turn Mic Off",
                        danger = micOffMode,
                        accentColor = accentColor,
                        onClick = onToggleMicOff
                    )
                    TvGlassButton("Close", accentColor = accentColor, onClick = onClose)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!hasMicPermission && !micOffMode) {
                    TvGlassButton("Grant Mic Permission", selected = true, accentColor = accentColor, onClick = onRequestMicPermission)
                } else if (!micOffMode) {
                    TvGlassButton(
                        label = if (listening) "Stop Listening" else "Speak Command",
                        selected = true,
                        danger = listening,
                        accentColor = accentColor,
                        onClick = if (listening) onStopListening else onStartListening
                    )
                }
                TvGlassButton("Next Wallpaper", accentColor = accentColor) { onRunQuickCommand("next wallpaper") }
                TvGlassButton("Play Music", accentColor = accentColor) { onRunQuickCommand("play music") }
                TvGlassButton("Wi-Fi", accentColor = accentColor) { onRunQuickCommand("wifi") }
                TvGlassButton("Screensaver", accentColor = accentColor) { onRunQuickCommand("screensaver") }
            }

            if (partialTranscript.isNotBlank()) {
                Text("\"$partialTranscript\"", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Medium)
            }
            if (!voiceError.isNullOrBlank()) {
                Text(voiceError, color = Color(0xFFFDE68A), fontSize = 13.sp)
            }

            if (pendingConfirmLabel != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x38F59E0B))
                        .padding(14.dp)
                ) {
                    Text("Confirm: $pendingConfirmLabel", color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TvGlassButton("Cancel", accentColor = accentColor, onClick = onCancelPending)
                        TvGlassButton("Confirm", selected = true, accentColor = accentColor, onClick = onConfirmPending)
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Session Conversation (${history.size})", color = Color(0x99CBD5E1), fontSize = 12.sp)
                if (history.isNotEmpty()) {
                    TvGlassButton("Clear History", accentColor = accentColor, onClick = onClearHistory)
                }
            }

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.heightIn(max = 160.dp)
            ) {
                items(history) { entry ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0x4005070C))
                            .padding(10.dp)
                    ) {
                        Text(entry.spoken, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Text(entry.reply, color = Color(0xB3CBD5E1), fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileSwitcherOverlay(
    profiles: List<LauncherProfileConfig>,
    activeProfileId: String,
    accentColor: Color,
    onSelectProfile: (String) -> Unit,
    onCreateProfile: (String) -> Unit,
    onRenameProfile: (String, String) -> Unit,
    onDeleteProfile: (String) -> Unit,
    onClose: () -> Unit
) {
    var showCreateKeyboard by remember { mutableStateOf(false) }
    var renamingProfile by remember { mutableStateOf<LauncherProfileConfig?>(null) }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xDE05070C))
            .padding(36.dp)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(Color(0xF50B101B))
                .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(26.dp))
                .padding(24.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Text("Family Profiles", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Each profile keeps its own favorites, wallpaper, clock, folders, and watchlist.",
                        color = Color(0xB3CBD5E1),
                        fontSize = 12.sp
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TvGlassButton("+ New Profile", selected = true, accentColor = accentColor) {
                        showCreateKeyboard = true
                    }
                    TvGlassButton("Close", accentColor = accentColor, onClick = onClose)
                }
            }

            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.heightIn(max = 320.dp)) {
                items(profiles, key = { it.id }) { prof ->
                    val active = prof.id == activeProfileId
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (active) accentColor.copy(alpha = 0.24f) else Color(0x4505070C))
                            .border(1.dp, if (active) accentColor else Color(0x22FFFFFF), RoundedCornerShape(16.dp))
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Column {
                            Text(prof.name, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${prof.favoritePackages.size} favorites · ${prof.watchlist.size} watchlist",
                                color = Color(0x99CBD5E1),
                                fontSize = 12.sp
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TvGlassButton(if (active) "Active" else "Switch", selected = active, accentColor = accentColor) {
                                onSelectProfile(prof.id)
                                onClose()
                            }
                            TvGlassButton("Rename", accentColor = accentColor) { renamingProfile = prof }
                            if (profiles.size > 1) {
                                TvGlassButton("Delete", danger = true) { onDeleteProfile(prof.id) }
                            }
                        }
                    }
                }
            }
        }

        if (showCreateKeyboard) {
            TvOnScreenKeyboardDialog(
                title = "Create Family Profile",
                initialValue = "",
                placeholder = "e.g. Kids, Cinema Room, Guest",
                accentColor = accentColor,
                onDismiss = { showCreateKeyboard = false },
                onConfirm = { name ->
                    if (name.isNotBlank()) onCreateProfile(name)
                    showCreateKeyboard = false
                }
            )
        }

        renamingProfile?.let { prof ->
            TvOnScreenKeyboardDialog(
                title = "Rename Profile",
                initialValue = prof.name,
                placeholder = prof.name,
                accentColor = accentColor,
                onDismiss = { renamingProfile = null },
                onConfirm = { newName ->
                    if (newName.isNotBlank()) onRenameProfile(prof.id, newName)
                    renamingProfile = null
                }
            )
        }
    }
}
