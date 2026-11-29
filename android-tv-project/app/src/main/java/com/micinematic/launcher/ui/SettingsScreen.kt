package com.micinematic.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.micinematic.launcher.data.*
import com.micinematic.launcher.media.TvMediaSessionBridge
import com.micinematic.launcher.system.QuickSettingsBridge

enum class SettingsTab(val label: String) {
    APPEARANCE("Appearance"),
    HOME_CLOCK("Home & Clock"),
    WALLPAPERS("Wallpapers"),
    APPS("tvOS Icons & Apps"),
    PROFILES("Profiles"),
    MUSIC("Music & Notifications"),
    SEARCH("Search"),
    VOICE("Voice"),
    SYSTEM("System")
}

@Composable
fun SettingsScreen(
    initialTab: SettingsTab = SettingsTab.WALLPAPERS,
    state: PersistedLauncherState,
    profile: LauncherProfileConfig,
    installedApps: List<InstalledTvApp>,
    accentColor: Color,
    mediaBridge: TvMediaSessionBridge,
    quickSettings: QuickSettingsBridge,
    onUpdateProfile: (LauncherProfileConfig.() -> LauncherProfileConfig) -> Unit,
    onApplyWallpaper: (String) -> Unit,
    onNextWallpaper: () -> Unit,
    onPrevWallpaper: () -> Unit,
    onToggleWallpaperFav: (String) -> Unit,
    onOpenLocalWallpaperPicker: (WallpaperCollection) -> Unit,
    onScheduleRotation: (Long) -> Unit,
    onEnterScreensaver: () -> Unit,
    onOpenProfiles: () -> Unit,
    onOpenMusicPlayer: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onClearVoiceHistory: () -> Unit,
    onResetSettings: () -> Unit
) {
    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }
    var wallpaperFilter by remember { mutableStateOf<WallpaperCollection?>(null) }
    var uploadCollection by remember { mutableStateOf(WallpaperCollection.FAMILY) }
    var statusNotice by remember { mutableStateOf<String?>(null) }
    var confirmReset by remember { mutableStateOf(false) }

    Row(
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 64.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(Color(0xD9070B14))
            .border(1.dp, Color(0x26FFFFFF), RoundedCornerShape(26.dp))
            .padding(20.dp)
    ) {
        // Left 9-Section Settings Sidebar
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.width(210.dp).fillMaxHeight()
        ) {
            items(SettingsTab.entries) { tab ->
                TvGlassButton(
                    label = tab.label,
                    selected = activeTab == tab,
                    accentColor = accentColor,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    activeTab = tab
                    statusNotice = null
                }
            }
        }

        // Right Detail Pane
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.weight(1f).fillMaxHeight()
        ) {
            if (statusNotice != null) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(accentColor.copy(alpha = 0.22f))
                            .border(1.dp, accentColor.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                            .padding(12.dp)
                    ) {
                        Text(statusNotice!!, color = Color.White, fontSize = 13.sp)
                    }
                }
            }

            when (activeTab) {
                SettingsTab.APPEARANCE -> {
                    item {
                        Text("Appearance & Glassmorphism", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                    }
                    item {
                        TvStepperRow(
                            title = "Frosted-Glass Panel Opacity",
                            valueText = "${(profile.glassAlpha * 100).toInt()}%",
                            accentColor = accentColor,
                            onDecrease = { onUpdateProfile { copy(glassAlpha = (glassAlpha - 0.06f).coerceIn(0.24f, 0.88f)) } },
                            onIncrease = { onUpdateProfile { copy(glassAlpha = (glassAlpha + 0.06f).coerceIn(0.24f, 0.88f)) } }
                        )
                    }
                    item {
                        TvStepperRow(
                            title = "Glass Border Visibility",
                            valueText = "${(profile.borderAlpha * 100).toInt()}%",
                            accentColor = accentColor,
                            onDecrease = { onUpdateProfile { copy(borderAlpha = (borderAlpha - 0.04f).coerceIn(0.06f, 0.40f)) } },
                            onIncrease = { onUpdateProfile { copy(borderAlpha = (borderAlpha + 0.04f).coerceIn(0.06f, 0.40f)) } }
                        )
                    }
                    item {
                        TvToggleRow(
                            title = "Automatic Wallpaper Color Theme Matching",
                            subtitle = "Automatically adapt launcher accents and glow to the active wallpaper",
                            checked = profile.autoThemeFromWallpaper,
                            accentColor = accentColor
                        ) { onUpdateProfile { copy(autoThemeFromWallpaper = !autoThemeFromWallpaper) } }
                    }
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Manual Focus Accent Tone (when Auto Theme is Off)", color = Color(0xCCFFFFFF), fontSize = 14.sp)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(
                                    listOf(
                                        "Golden Amber" to 0xFFD97706L,
                                        "Cosmic Emerald" to 0xFF10B981L,
                                        "Sapphire" to 0xFF3B82F6L,
                                        "Ice Blue" to 0xFF0EA5E9L,
                                        "Cinema Silver" to 0xFF64748BL
                                    )
                                ) { (label, hex) ->
                                    TvGlassButton(label, selected = !profile.autoThemeFromWallpaper && profile.accentHex == hex, accentColor = Color(hex)) {
                                        onUpdateProfile { copy(autoThemeFromWallpaper = false, accentHex = hex) }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        TvToggleRow(
                            title = "Smooth UI Transitions",
                            subtitle = "Enable smooth focus lift and screen fades",
                            checked = profile.animationsEnabled,
                            accentColor = accentColor
                        ) { onUpdateProfile { copy(animationsEnabled = !animationsEnabled) } }
                    }
                }

                SettingsTab.HOME_CLOCK -> {
                    item {
                        Text("Home Screen & Dynamic Island Clock", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                    }
                    item {
                        TvToggleRow(
                            title = "Show Dynamic Island Clock Pill",
                            subtitle = "12-hour AM/PM frosted-glass clock only (no date or day)",
                            checked = profile.clock.visible,
                            accentColor = accentColor
                        ) { onUpdateProfile { copy(clock = clock.copy(visible = !clock.visible)) } }
                    }
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Clock Style (iPhone Lock-Screen Depth Effect vs Frosted Pill)", color = Color(0xCCFFFFFF), fontSize = 13.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                listOf(
                                    "IPHONE_DEPTH" to "iPhone Depth-Effect Numbers",
                                    "GLASS_PILL" to "Compact Frosted Glass Pill"
                                ).forEach { (id, label) ->
                                    TvGlassButton(label, selected = profile.clock.style == id, accentColor = accentColor) {
                                        onUpdateProfile { copy(clock = clock.copy(style = id)) }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Clock Position (Subject-Aware Depth Zone avoids faces/subjects)", color = Color(0xCCFFFFFF), fontSize = 13.sp)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(
                                    listOf(
                                        "AUTO" to "Auto Subject-Aware",
                                        "DEPTH_CENTER" to "Upper-Center Depth",
                                        "TOP_RIGHT" to "Top Right",
                                        "TOP_LEFT" to "Top Left",
                                        "MIDDLE_RIGHT" to "Middle Right"
                                    )
                                ) { (id, label) ->
                                    TvGlassButton(label, selected = profile.clock.anchor == id, accentColor = accentColor) {
                                        onUpdateProfile { copy(clock = clock.copy(anchor = id)) }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Clock Typography Weight", color = Color(0xCCFFFFFF), fontSize = 13.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    "ULTRA_THIN" to "Ultra-Thin iOS",
                                    "LIGHT" to "Light Cinema",
                                    "MEDIUM" to "Medium Crisp",
                                    "BOLD" to "Bold Studio"
                                ).forEach { (code, label) ->
                                    TvGlassButton(label, selected = profile.clock.fontWeightStyle == code, accentColor = accentColor) {
                                        onUpdateProfile { copy(clock = clock.copy(fontWeightStyle = code)) }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Clock Time-Change Animation Style", color = Color(0xCCFFFFFF), fontSize = 13.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    "CROSSFADE" to "Smooth Crossfade",
                                    "SLIDE" to "Vertical Flip",
                                    "CRISP" to "Crisp Instant"
                                ).forEach { (code, label) ->
                                    TvGlassButton(label, selected = profile.clock.animationStyle == code, accentColor = accentColor) {
                                        onUpdateProfile { copy(clock = clock.copy(animationStyle = code)) }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        TvStepperRow(
                            title = "Clock Size",
                            valueText = "${(profile.clock.sizeScale * 100).toInt()}%",
                            accentColor = accentColor,
                            onDecrease = { onUpdateProfile { copy(clock = clock.copy(sizeScale = (clock.sizeScale - 0.1f).coerceIn(0.75f, 1.35f))) } },
                            onIncrease = { onUpdateProfile { copy(clock = clock.copy(sizeScale = (clock.sizeScale + 0.1f).coerceIn(0.75f, 1.35f))) } }
                        )
                    }
                    item {
                        TvStepperRow(
                            title = "Clock Glass Transparency",
                            valueText = "${(profile.clock.glassAlpha * 100).toInt()}%",
                            accentColor = accentColor,
                            onDecrease = { onUpdateProfile { copy(clock = clock.copy(glassAlpha = (clock.glassAlpha - 0.08f).coerceIn(0.16f, 0.85f))) } },
                            onIncrease = { onUpdateProfile { copy(clock = clock.copy(glassAlpha = (clock.glassAlpha + 0.08f).coerceIn(0.16f, 0.85f))) } }
                        )
                    }
                    item {
                        TvStepperRow(
                            title = "Clock Border Visibility",
                            valueText = "${(profile.clock.borderAlpha * 100).toInt()}%",
                            accentColor = accentColor,
                            onDecrease = { onUpdateProfile { copy(clock = clock.copy(borderAlpha = (clock.borderAlpha - 0.05f).coerceIn(0f, 0.50f))) } },
                            onIncrease = { onUpdateProfile { copy(clock = clock.copy(borderAlpha = (clock.borderAlpha + 0.05f).coerceIn(0f, 0.50f))) } }
                        )
                    }
                    item {
                        TvStepperRow(
                            title = "Clock Ambient Glow Intensity",
                            valueText = "${(profile.clock.glowAlpha * 100).toInt()}%",
                            accentColor = accentColor,
                            onDecrease = { onUpdateProfile { copy(clock = clock.copy(glowAlpha = (clock.glowAlpha - 0.08f).coerceIn(0f, 0.80f))) } },
                            onIncrease = { onUpdateProfile { copy(clock = clock.copy(glowAlpha = (clock.glowAlpha + 0.08f).coerceIn(0f, 0.80f))) } }
                        )
                    }
                    item {
                        TvStepperRow(
                            title = "Clock Corner Roundness",
                            valueText = "${profile.clock.cornerRadiusDp.toInt()} dp",
                            accentColor = accentColor,
                            onDecrease = { onUpdateProfile { copy(clock = clock.copy(cornerRadiusDp = (clock.cornerRadiusDp - 6f).coerceIn(10f, 32f))) } },
                            onIncrease = { onUpdateProfile { copy(clock = clock.copy(cornerRadiusDp = (clock.cornerRadiusDp + 6f).coerceIn(10f, 32f))) } }
                        )
                    }
                    item {
                        TvToggleRow(
                            title = "Clock 2.5D Depth Coupling",
                            subtitle = "Subtle parallax float paired with wallpaper movement",
                            checked = profile.clock.depthCoupled,
                            accentColor = accentColor
                        ) { onUpdateProfile { copy(clock = clock.copy(depthCoupled = !clock.depthCoupled)) } }
                    }
                    item {
                        TvToggleRow(
                            title = "Show Compact Music Widget on Home",
                            subtitle = "Displays active track and direct Previous / Play-Pause / Next remote controls",
                            checked = profile.showMusicWidget,
                            accentColor = accentColor
                        ) { onUpdateProfile { copy(showMusicWidget = !showMusicWidget) } }
                    }
                }

                SettingsTab.WALLPAPERS -> {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                Text("Wallpapers, 2.5D Depth & Screensaver", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                                Text("Personal local photos stay strictly on your TV and are never uploaded.", color = Color(0xB3CBD5E1), fontSize = 12.sp)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TvGlassButton("Prev", accentColor = accentColor, onClick = onPrevWallpaper)
                                TvGlassButton("Next", accentColor = accentColor, onClick = onNextWallpaper)
                                TvGlassButton("Test Screensaver", selected = true, accentColor = accentColor, onClick = onEnterScreensaver)
                            }
                        }
                    }

                    // Local Import Controls
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            TvGlassButton(
                                label = "+ Import Local Photo (${uploadCollection.name.lowercase().replaceFirstChar { it.uppercase() }})",
                                selected = true,
                                accentColor = accentColor
                            ) { onOpenLocalWallpaperPicker(uploadCollection) }

                            TvGlassButton("Change Target Folder", accentColor = accentColor) {
                                val list = WallpaperCollection.entries
                                uploadCollection = list[(list.indexOf(uploadCollection) + 1) % list.size]
                            }
                        }
                    }

                    // Collection Filter Chips
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                TvGlassButton("All (${state.wallpapers.size})", selected = wallpaperFilter == null, accentColor = accentColor) {
                                    wallpaperFilter = null
                                }
                            }
                            items(WallpaperCollection.entries) { cat ->
                                TvGlassButton(
                                    label = cat.name.lowercase().replaceFirstChar { it.uppercase() },
                                    selected = wallpaperFilter == cat,
                                    accentColor = accentColor
                                ) { wallpaperFilter = cat }
                            }
                        }
                    }

                    // Visual Wallpaper Carousel
                    item {
                        val filtered = if (wallpaperFilter == null) state.wallpapers
                        else state.wallpapers.filter { it.collection == wallpaperFilter }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            items(filtered, key = { it.id }) { wp ->
                                val isApplied = wp.id == profile.activeWallpaperId
                                var focused by remember { mutableStateOf(false) }
                                Column(
                                    modifier = Modifier
                                        .width(220.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Color(0xFF0B101B))
                                        .border(
                                            if (focused || isApplied) 2.dp else 1.dp,
                                            if (focused) Color.White else if (isApplied) accentColor else Color(0x26FFFFFF),
                                            RoundedCornerShape(16.dp)
                                        )
                                        .onFocusChanged { focused = it.isFocused }
                                        .focusable()
                                        .clickable { onApplyWallpaper(wp.id) }
                                ) {
                                    AsyncImage(
                                        model = wp.uriString,
                                        contentDescription = wp.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxWidth().height(118.dp)
                                    )
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = if (isApplied) "✓ ${wp.title}" else wp.title,
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${wp.collection.name.lowercase().replaceFirstChar { it.uppercase() }}${if (wp.favorite) " · ★ Favorite" else ""}",
                                            color = Color(0x99CBD5E1),
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        TvGlassButton("Toggle Favorite on Current Wallpaper", accentColor = accentColor) {
                            onToggleWallpaperFav(profile.activeWallpaperId)
                        }
                    }

                    // Daily Automatic Rotation & Balanced Collections
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Automatic Wallpaper Rotation", color = Color(0xCCFFFFFF), fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(24L to "Daily (Default)", 12L to "Every 12h", 6L to "Every 6h", 0L to "Manual Only").forEach { (hrs, lbl) ->
                                    TvGlassButton(lbl, selected = profile.rotationHours == hrs, accentColor = accentColor) {
                                        onUpdateProfile { copy(rotationHours = hrs) }
                                        onScheduleRotation(hrs)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Collections in Balanced Rotation", color = Color(0xCCFFFFFF), fontSize = 13.sp)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(WallpaperCollection.entries) { cat ->
                                    val enabled = cat in profile.rotationCollections
                                    TvGlassButton(
                                        label = "${if (enabled) "✓ " else "+ "}${cat.name.lowercase().replaceFirstChar { it.uppercase() }}",
                                        selected = enabled,
                                        accentColor = accentColor
                                    ) {
                                        onUpdateProfile {
                                            val next = if (enabled && rotationCollections.size > 1) rotationCollections - cat
                                            else rotationCollections + cat
                                            copy(rotationCollections = next)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 2.5D Depth & Idle Screensaver Timeout
                    item {
                        TvToggleRow(
                            title = "Stable 2.5D Parallax Depth Effect",
                            subtitle = "Restrained layered depth motion suitable for long TV viewing",
                            checked = profile.depthEnabled,
                            accentColor = accentColor
                        ) { onUpdateProfile { copy(depthEnabled = !depthEnabled) } }
                    }
                    item {
                        TvStepperRow(
                            title = "2.5D Depth Intensity",
                            valueText = "${(profile.depthIntensity * 100).toInt()}%",
                            accentColor = accentColor,
                            onDecrease = { onUpdateProfile { copy(depthIntensity = (depthIntensity - 0.1f).coerceIn(0.1f, 1.0f)) } },
                            onIncrease = { onUpdateProfile { copy(depthIntensity = (depthIntensity + 0.1f).coerceIn(0.1f, 1.0f)) } }
                        )
                    }
                    item {
                        TvStepperRow(
                            title = "Home Wallpaper Blur",
                            valueText = "${profile.wallpaperBlurDp.toInt()} dp",
                            accentColor = accentColor,
                            onDecrease = { onUpdateProfile { copy(wallpaperBlurDp = (wallpaperBlurDp - 2f).coerceIn(0f, 18f)) } },
                            onIncrease = { onUpdateProfile { copy(wallpaperBlurDp = (wallpaperBlurDp + 2f).coerceIn(0f, 18f)) } }
                        )
                    }
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Wallpaper-Only Idle Screensaver Timeout (Hides all UI & clock)", color = Color(0xCCFFFFFF), fontSize = 13.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(0 to "Off", 15 to "15s", 60 to "1m", 180 to "3m", 300 to "5m", 600 to "10m").forEach { (sec, lbl) ->
                                    TvGlassButton(lbl, selected = profile.screensaverTimeoutSec == sec, accentColor = accentColor) {
                                        onUpdateProfile { copy(screensaverTimeoutSec = sec) }
                                    }
                                }
                            }
                        }
                    }
                }

                SettingsTab.APPS -> {
                    item {
                        Text("Apple tvOS App Icons & Drawer Preferences", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                    }
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("App Icon Shape Style (Apple TV tvOS Look)", color = Color(0xCCFFFFFF), fontSize = 13.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                listOf(
                                    "TVOS_WIDE" to "Apple tvOS Widescreen Card (16:10)",
                                    "TVOS_SQUIRCLE" to "Apple tvOS Continuous Squircle",
                                    "CLASSIC_GLASS" to "Frosted Glass Card"
                                ).forEach { (code, label) ->
                                    TvGlassButton(label, selected = profile.iconShapeStyle == code, accentColor = accentColor) {
                                        onUpdateProfile { copy(iconShapeStyle = code) }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        TvToggleRow(
                            title = "Apple tvOS Glossy Specular Glass Sheen",
                            subtitle = "Adds a top-edge glossy glass reflection and 3D depth rim to all app icons",
                            checked = profile.tvOsGlossSheen,
                            accentColor = accentColor
                        ) { onUpdateProfile { copy(tvOsGlossSheen = !tvOsGlossSheen) } }
                    }
                    item {
                        TvStepperRow(
                            title = "tvOS App Icon Card Height",
                            valueText = "${profile.iconSizeDp} dp",
                            accentColor = accentColor,
                            onDecrease = { onUpdateProfile { copy(iconSizeDp = (iconSizeDp - 6).coerceIn(52, 88)) } },
                            onIncrease = { onUpdateProfile { copy(iconSizeDp = (iconSizeDp + 6).coerceIn(52, 88)) } }
                        )
                    }
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Home App Label Display Mode", color = Color(0xCCFFFFFF), fontSize = 13.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                TvGlassButton(
                                    label = "Selected Only (Clean Uncluttered Dock)",
                                    selected = profile.showAppLabels && profile.appLabelMode == "SELECTED_ONLY",
                                    accentColor = accentColor
                                ) {
                                    onUpdateProfile { copy(showAppLabels = true, appLabelMode = "SELECTED_ONLY") }
                                }
                                TvGlassButton(
                                    label = "Always Visible",
                                    selected = profile.showAppLabels && profile.appLabelMode == "ALWAYS",
                                    accentColor = accentColor
                                ) {
                                    onUpdateProfile { copy(showAppLabels = true, appLabelMode = "ALWAYS") }
                                }
                                TvGlassButton(
                                    label = "Hidden",
                                    selected = !profile.showAppLabels,
                                    accentColor = accentColor
                                ) {
                                    onUpdateProfile { copy(showAppLabels = false) }
                                }
                            }
                        }
                    }
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Apps Drawer Grid Columns", color = Color(0xCCFFFFFF), fontSize = 13.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                listOf(4, 5, 6).forEach { cols ->
                                    TvGlassButton("$cols Columns", selected = profile.drawerColumns == cols, accentColor = accentColor) {
                                        onUpdateProfile { copy(drawerColumns = cols) }
                                    }
                                }
                            }
                        }
                    }
                    if (profile.customIconPresets.isNotEmpty()) {
                        item {
                            TvGlassButton("Reset All Custom tvOS Icon Themes (${profile.customIconPresets.size})", danger = true) {
                                onUpdateProfile { copy(customIconPresets = emptyMap()) }
                                statusNotice = "Restored automatic tvOS brand colors for all apps."
                            }
                        }
                    }
                    item {
                        val hidden = installedApps.filter { it.packageName in profile.hiddenPackages }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Hidden Applications (${hidden.size})", color = Color(0xCCFFFFFF), fontSize = 14.sp)
                            if (hidden.isEmpty()) {
                                Text("No hidden apps. Open Apps -> Customize Icons (or long-press OK on any app) to customize or hide apps.", color = Color(0x99CBD5E1), fontSize = 13.sp)
                            } else {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(hidden, key = { it.packageName }) { app ->
                                        TvGlassButton("Restore ${app.displayLabel}", accentColor = accentColor) {
                                            onUpdateProfile { copy(hiddenPackages = hiddenPackages - app.packageName) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                SettingsTab.PROFILES -> {
                    item { Text("Family Profiles", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold) }
                    item {
                        Text(
                            "Active profile: ${profile.name} (${state.profiles.size} total saved). All profile preferences persist across restarts.",
                            color = Color(0xCCCBD5E1),
                            fontSize = 14.sp
                        )
                    }
                    item {
                        TvGlassButton("Open Profile Switcher & Manager", selected = true, accentColor = accentColor, onClick = onOpenProfiles)
                    }
                }

                SettingsTab.MUSIC -> {
                    val notifGranted = mediaBridge.isNotificationListenerEnabled()
                    item { Text("Music Player & Notification Access", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold) }
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (notifGranted) Color(0x2810B981) else Color(0x38D97706))
                                .border(1.dp, if (notifGranted) Color(0xFF10B981) else Color(0xFFF59E0B), RoundedCornerShape(16.dp))
                                .padding(16.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                                Text(
                                    text = if (notifGranted) "● Notification Access is GRANTED"
                                    else "🔔 Notification Access Required for Live TV Music Player",
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Grant Notification Access to MI CINEMATIC LAUNCHER so the Home music widget and full-screen player can read live song titles, artists, album art, and control playback from Spotify, YouTube Music, or JioSaavn.",
                                    color = Color(0xFFE2E8F0),
                                    fontSize = 12.sp
                                )
                            }
                            TvGlassButton(
                                label = if (notifGranted) "Manage Access" else "Grant Notification Access",
                                selected = !notifGranted,
                                accentColor = if (notifGranted) accentColor else Color(0xFFF59E0B)
                            ) {
                                mediaBridge.openNotificationAccessSettings()
                                    .onSuccess { hint -> statusNotice = hint }
                                    .onFailure { err -> statusNotice = err.message }
                            }
                        }
                    }
                    item {
                        TvToggleRow(
                            title = "Show Music Widget on Home",
                            subtitle = "Display album art, track title, and remote controls",
                            checked = profile.showMusicWidget,
                            accentColor = accentColor
                        ) { onUpdateProfile { copy(showMusicWidget = !showMusicWidget) } }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            TvGlassButton("Open Full-Screen Music Player", selected = true, accentColor = accentColor, onClick = onOpenMusicPlayer)
                            TvGlassButton("Check / Refresh Session", accentColor = accentColor) {
                                mediaBridge.startObserving()
                                statusNotice = if (mediaBridge.isNotificationListenerEnabled()) "Notification Access is ENABLED." else "Notification Access is NOT enabled yet."
                            }
                        }
                    }
                }

                SettingsTab.SEARCH -> {
                    item { Text("Search Settings", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold) }
                    item {
                        TvToggleRow(
                            title = "Save Local Search History",
                            subtitle = "Show recent searches on the TV Search screen",
                            checked = profile.saveSearchHistory,
                            accentColor = accentColor
                        ) { onUpdateProfile { copy(saveSearchHistory = !saveSearchHistory) } }
                    }
                    item {
                        TvGlassButton("Clear Search History (${profile.searchHistory.size})", accentColor = accentColor) {
                            onUpdateProfile { copy(searchHistory = emptyList()) }
                            statusNotice = "Search history cleared."
                        }
                    }
                }

                SettingsTab.VOICE -> {
                    item { Text("Voice Assistant & Privacy", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold) }
                    item {
                        TvToggleRow(
                            title = "Microphone Off Privacy Mode",
                            subtitle = "Strictly disables microphone listening; never records silently",
                            checked = profile.micOffMode,
                            accentColor = accentColor
                        ) { onUpdateProfile { copy(micOffMode = !micOffMode) } }
                    }
                    item {
                        TvToggleRow(
                            title = "Confirm Important Voice Commands",
                            subtitle = "Requires OK confirmation before resetting or switching profiles",
                            checked = profile.confirmVoiceActions,
                            accentColor = accentColor
                        ) { onUpdateProfile { copy(confirmVoiceActions = !confirmVoiceActions) } }
                    }
                    item {
                        TvStepperRow(
                            title = "Assistant Speaking Speed",
                            valueText = String.format(java.util.Locale.US, "%.1fx", profile.voiceSpeechRate),
                            accentColor = accentColor,
                            onDecrease = { onUpdateProfile { copy(voiceSpeechRate = (voiceSpeechRate - 0.1f).coerceIn(0.7f, 1.4f)) } },
                            onIncrease = { onUpdateProfile { copy(voiceSpeechRate = (voiceSpeechRate + 0.1f).coerceIn(0.7f, 1.4f)) } }
                        )
                    }
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Voice Recognition Language Mode", color = Color(0xCCFFFFFF), fontSize = 13.sp)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(
                                    listOf(
                                        "MULTILINGUAL" to "Multilingual Smart (EN / HI / KN / GU)",
                                        "EN" to "English (India/US)",
                                        "HI" to "Hindi (हिन्दी)",
                                        "KN" to "Kannada (ಕನ್ನಡ)",
                                        "GU" to "Gujarati (ગુજરાતી)"
                                    )
                                ) { (code, label) ->
                                    TvGlassButton(label, selected = profile.voiceLanguage == code, accentColor = accentColor) {
                                        onUpdateProfile { copy(voiceLanguage = code) }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            TvGlassButton("Request Mic Permission", accentColor = accentColor, onClick = onRequestMicPermission)
                            TvGlassButton("Clear Session History", accentColor = accentColor) {
                                onClearVoiceHistory()
                                statusNotice = "Temporary voice conversation history cleared."
                            }
                        }
                    }
                }

                SettingsTab.SYSTEM -> {
                    item { Text("System, Permissions & Quick Settings", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold) }
                    item {
                        // Explicitly Wi-Fi, Notification Access, and Android System Settings (no Bluetooth shortcut)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            TvGlassButton("Wi-Fi Settings", selected = true, accentColor = accentColor) {
                                quickSettings.openWifiSettings().onFailure { statusNotice = it.message }
                            }
                            TvGlassButton("🔔 Notification Access (Music)", accentColor = Color(0xFFF59E0B)) {
                                mediaBridge.openNotificationAccessSettings()
                                    .onSuccess { hint -> statusNotice = hint }
                                    .onFailure { err -> statusNotice = err.message }
                            }
                            TvGlassButton("Android System Settings", accentColor = accentColor) {
                                quickSettings.openAndroidSystemSettings().onFailure { statusNotice = it.message }
                            }
                        }
                    }
                    item {
                        Text("Default Home & Safe Stock Launcher Recovery", color = Color(0xCCFFFFFF), fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            TvGlassButton("Set as Default Home App", accentColor = accentColor) {
                                quickSettings.openDefaultHomeSelector().onFailure { statusNotice = it.message }
                            }
                            TvGlassButton("Return to Stock TV Launcher", accentColor = accentColor) {
                                quickSettings.launchStockTvLauncherRecovery().onFailure { statusNotice = it.message }
                            }
                        }
                    }
                    item {
                        if (!confirmReset) {
                            TvGlassButton("Reset All Launcher Settings", danger = true) { confirmReset = true }
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                TvGlassButton("Confirm Reset to Defaults", danger = true) {
                                    onResetSettings()
                                    confirmReset = false
                                    statusNotice = "All profiles and launcher settings restored to defaults."
                                }
                                TvGlassButton("Cancel", accentColor = accentColor) { confirmReset = false }
                            }
                        }
                    }
                }
            }
        }
    }
}
