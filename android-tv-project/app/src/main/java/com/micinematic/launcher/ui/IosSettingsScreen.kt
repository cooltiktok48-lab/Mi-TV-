package com.micinematic.launcher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.micinematic.launcher.data.EmojiWallpaperSpec
import com.micinematic.launcher.data.IconPackInfo
import com.micinematic.launcher.data.InstalledTvApp
import com.micinematic.launcher.data.LauncherProfileConfig
import com.micinematic.launcher.data.LocalWallpaperEntry
import com.micinematic.launcher.data.PersistedLauncherState
import com.micinematic.launcher.data.WallpaperCollection
import com.micinematic.launcher.media.ActiveMediaSnapshot
import com.micinematic.launcher.system.QuickSettingsBridge
import kotlinx.coroutines.delay

enum class SettingsPage(val label: String, val icon: ImageVector, val color: Long, val keywords: String) {
    PROFILE("Profile & Backup", Icons.Rounded.Person, 0xFF8E8E93, "profile backup restore reset family"),
    WIFI("Wi-Fi", Icons.Rounded.Wifi, 0xFF0A84FF, "wifi wireless internet network"),
    BLUETOOTH("Bluetooth", Icons.Rounded.Bluetooth, 0xFF0A84FF, "bluetooth remote speaker headphones"),
    VPN("VPN", Icons.Rounded.VpnKey, 0xFF0A60FF, "vpn"),
    GENERAL("General", Icons.Rounded.Settings, 0xFF8E8E93, "general about music notification access voice search watchlist storage animations"),
    APPEARANCE("Appearance", Icons.Rounded.Contrast, 0xFF5E5CE6, "appearance dark light theme glass accent color"),
    STANDBY("Standby Mode", Icons.Rounded.Bedtime, 0xFF32ADE6, "standby screensaver idle sleep"),
    STATUS_BAR("Status Bar & Weather", Icons.Rounded.Schedule, 0xFFFF9F0A, "status bar clock time weather size"),
    HOME_SCREEN("Home Screen", Icons.Rounded.GridView, 0xFF5856D6, "home screen icon size apps per row outline dock folders animation labels"),
    HOME_WIDGETS("Home Widgets", Icons.Rounded.Widgets, 0xFF30B0C7, "widgets mini player music"),
    RECENTS("Recent Apps", Icons.Rounded.ViewCarousel, 0xFF34C759, "recent apps usage ram memory close"),
    WALLPAPERS("Wallpapers", Icons.Rounded.Wallpaper, 0xFF32ADE6, "wallpaper background emoji photo rotation"),
    ICON_PACKS("Icon Packs", Icons.Rounded.Palette, 0xFFFF2D55, "icon packs icons theme"),
    HIDDEN_APPS("Hidden Apps", Icons.Rounded.VisibilityOff, 0xFF8E8E93, "hidden apps unhide"),
    TV_DEV("TV Settings & Developer", Icons.Rounded.DeveloperMode, 0xFF636366, "tv settings developer options display sound date apps storage"),
    DEFAULT_LAUNCHER("Default Launcher", Icons.Rounded.Home, 0xFFFF9500, "default launcher home stock patchwall")
}

/** Everything the Settings screen reads or changes. All changes are saved in DataStore. */
class SettingsDeps(
    val state: PersistedLauncherState,
    val profile: LauncherProfileConfig,
    val installedApps: List<InstalledTvApp>,
    val media: ActiveMediaSnapshot,
    val quickSettings: QuickSettingsBridge,
    val iconPacks: List<IconPackInfo>,
    val wallpaperFull: ImageBitmap?,
    val versionName: String,
    val notificationAccessOn: Boolean,
    val lowRamBlocked: Boolean,
    val olderCopyPackage: String?,
    val hasUsageAccess: Boolean,
    val hasStoragePermission: Boolean,
    val update: ((LauncherProfileConfig) -> LauncherProfileConfig) -> Unit,
    val applyWallpaper: (String) -> Unit,
    val nextWallpaper: () -> Unit,
    val addEmojiWallpaper: (EmojiWallpaperSpec) -> Unit,
    val removeWallpaper: (String) -> Unit,
    val openTvGalleryPicker: () -> Unit,
    val openSystemFilePicker: () -> Unit,
    val scheduleRotation: (Long) -> Unit,
    val startScreensaver: () -> Unit,
    val openProfiles: () -> Unit,
    val openWatchlist: () -> Unit,
    val openRecents: () -> Unit,
    val openMusicPlayer: () -> Unit,
    val openNotificationAccess: () -> Unit,
    val requestStoragePermission: () -> Unit,
    val requestMicPermission: () -> Unit,
    val createFolder: () -> Unit,
    val deleteFolder: (String) -> Unit,
    val backup: () -> Unit,
    val restore: () -> Unit,
    val reset: () -> Unit,
    val message: (String) -> Unit
)

@Composable
fun IosSettingsScreen(
    deps: SettingsDeps,
    initialPage: SettingsPage,
    onClose: () -> Unit
) {
    val colors = LocalLauncherColors.current
    var page by remember { mutableStateOf(initialPage) }
    var query by remember { mutableStateOf("") }
    var showKeyboard by remember { mutableStateOf(false) }
    var paneHasFocus by remember { mutableStateOf(false) }
    val sidebarRequesters = remember { SettingsPage.entries.associateWith { FocusRequester() } }

    BackHandler(enabled = !showKeyboard) {
        if (paneHasFocus) runCatching { sidebarRequesters.getValue(page).requestFocus() } else onClose()
    }
    LaunchedEffect(Unit) { delay(150); runCatching { sidebarRequesters.getValue(page).requestFocus() } }

    val pages = remember(query) {
        val q = query.trim().lowercase()
        SettingsPage.entries.filter { it != SettingsPage.PROFILE }.filter {
            q.isEmpty() || it.label.lowercase().contains(q) || it.keywords.contains(q)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BlurredWallpaperLayer()
        Row(
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier.fillMaxSize().padding(horizontal = 36.dp, vertical = 24.dp)
        ) {
            // ------------------------------------------------------------ sidebar
            Column(
                modifier = Modifier.width(290.dp).fillMaxHeight()
                    .liquidGlass(RoundedCornerShape(26.dp), strong = true)
                    .padding(12.dp)
            ) {
                Text("Settings", color = colors.text, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp, bottom = 8.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    item {
                        val shape = RoundedCornerShape(12.dp)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                                .tvFocusable(shape = shape, focusScale = 1f) { showKeyboard = true }
                                .clip(shape).background(colors.divider)
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Rounded.Search, null, tint = colors.subtext, modifier = Modifier.size(16.dp))
                            Text(query.ifEmpty { "Search" }, color = if (query.isEmpty()) colors.subtext else colors.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            if (query.isNotEmpty()) Icon(Icons.Rounded.Close, null, tint = colors.subtext, modifier = Modifier.size(14.dp))
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    item {
                        SidebarItem(
                            title = deps.profile.name,
                            subtitle = "Profile & Backup",
                            selected = page == SettingsPage.PROFILE,
                            requester = sidebarRequesters.getValue(SettingsPage.PROFILE),
                            leading = {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(38.dp).clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(Color(0xFF8E8E93), Color(0xFF48484A))))) {
                                    Text(deps.profile.name.take(1).uppercase(), color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                }
                            },
                            onFocus = { page = SettingsPage.PROFILE }
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    items(pages, key = { it.name }) { p ->
                        SidebarItem(
                            title = p.label,
                            subtitle = null,
                            selected = page == p,
                            requester = sidebarRequesters.getValue(p),
                            leading = { SettingsIconBadge(p.icon, Color(p.color)) },
                            onFocus = { page = p }
                        )
                    }
                    if (pages.isEmpty()) {
                        item { Text("No settings match \"$query\".", color = colors.subtext, fontSize = 12.sp, modifier = Modifier.padding(10.dp)) }
                    }
                }
            }

            // ------------------------------------------------------------ right pane
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight()
                    .onFocusChanged { paneHasFocus = it.hasFocus }
            ) {
                Text(page.label, color = colors.text, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 6.dp, bottom = 10.dp))
                val listState = rememberLazyListState()
                LaunchedEffect(page) { listState.scrollToItem(0) }
                LazyColumn(
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    contentPadding = PaddingValues(bottom = 40.dp, start = 4.dp, end = 4.dp, top = 4.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    settingsPageContent(page, deps)
                    item {
                        Text(
                            "◀ ▶ change a value · OK selects · Back returns to the menu",
                            color = colors.subtext, fontSize = 10.sp, modifier = Modifier.padding(start = 12.dp)
                        )
                    }
                }
            }
        }

        if (showKeyboard) {
            TvOnScreenKeyboardDialog(
                title = "Search Settings",
                initialValue = query,
                placeholder = "e.g. icon size",
                accentColor = colors.accent,
                onDismiss = { showKeyboard = false },
                onConfirm = { query = it; showKeyboard = false }
            )
        }
    }
}

@Composable
private fun SidebarItem(
    title: String,
    subtitle: String?,
    selected: Boolean,
    requester: FocusRequester,
    leading: @Composable () -> Unit,
    onFocus: () -> Unit
) {
    val colors = LocalLauncherColors.current
    val shape = RoundedCornerShape(12.dp)
    var focused by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
            .focusRequester(requester)
            .onFocusChanged { focused = it.isFocused; if (it.isFocused) onFocus() }
            .tvFocusable(shape = shape, focusScale = 1f, ring = true) { onFocus() }
            .clip(shape)
            .background(
                when {
                    focused -> colors.accent.copy(alpha = 0.85f)
                    selected -> colors.rowFocus
                    else -> Color.Transparent
                }
            )
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        leading()
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = if (focused) Color.White else colors.text, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, color = if (focused) Color(0xDDFFFFFF) else colors.subtext, fontSize = 11.sp)
        }
    }
}

private const val OPENS_TV = "Opens TV settings"

private fun androidx.compose.foundation.lazy.LazyListScope.settingsPageContent(page: SettingsPage, d: SettingsDeps) {
    val p = d.profile
    fun res(r: Result<Unit>) { r.onFailure { d.message(it.message ?: "Not available on this TV") } }
    when (page) {
        SettingsPage.PROFILE -> {
            item {
                SettingsGroup(header = "Profile", footer = "Each profile keeps its own dock, wallpaper, icon size and other settings.") {
                    NavRow("Current profile", value = p.name, icon = Icons.Rounded.Person, iconColor = Color(0xFF8E8E93), onClick = d.openProfiles)
                    SettingsDivider()
                    NavRow("Profiles", value = "${d.state.profiles.size}", subtitle = "Switch, add, rename or delete", onClick = d.openProfiles)
                }
            }
            item {
                SettingsGroup(header = "Backup", footer = "The backup file is stored on this TV in the launcher's own folder (Android/data/com.micinematic.tv.launcher/files). It's removed if the launcher is uninstalled.") {
                    NavRow("Back up settings now", icon = Icons.Rounded.Backup, iconColor = Color(0xFF34C759), onClick = d.backup)
                    SettingsDivider()
                    NavRow("Restore from backup", icon = Icons.Rounded.Restore, iconColor = Color(0xFF0A84FF), onClick = d.restore)
                    SettingsDivider()
                    NavRow("Reset all launcher settings", icon = Icons.Rounded.Delete, iconColor = Color(0xFFFF3B30), subtitle = "Press OK twice to confirm", titleColor = Color(0xFFFF453A), chevron = false, onClick = d.reset)
                }
            }
        }
        SettingsPage.WIFI -> item {
            SettingsGroup(footer = "Android 9/10 doesn't let a launcher switch Wi-Fi on or off or join networks. These rows open the TV's own settings.") {
                NavRow("Wi-Fi", value = d.quickSettings.wifiStatus(), icon = Icons.Rounded.Wifi, iconColor = Color(0xFF0A84FF), subtitle = OPENS_TV) { res(d.quickSettings.openWifiSettings()) }
                SettingsDivider()
                NavRow("Network & Internet", subtitle = OPENS_TV) { res(d.quickSettings.openWifiSettings()) }
            }
        }
        SettingsPage.BLUETOOTH -> item {
            SettingsGroup(footer = "Pair remotes, speakers and headphones in the TV's Bluetooth / Remotes & Accessories screen.") {
                NavRow("Bluetooth", value = d.quickSettings.bluetoothStatus(), icon = Icons.Rounded.Bluetooth, iconColor = Color(0xFF0A84FF), subtitle = OPENS_TV) { res(d.quickSettings.openBluetoothSettings()) }
            }
        }
        SettingsPage.VPN -> item {
            SettingsGroup(footer = "VPN apps manage their own connection. This opens the TV's VPN screen if the firmware has one.") {
                NavRow("VPN", value = if (d.quickSettings.vpnActive()) "Connected" else "Not connected", icon = Icons.Rounded.VpnKey, iconColor = Color(0xFF0A60FF), subtitle = OPENS_TV) { res(d.quickSettings.openVpnSettings()) }
            }
        }
        SettingsPage.GENERAL -> {
            item {
                val musicValue = when {
                    d.notificationAccessOn -> "On"
                    d.lowRamBlocked -> "Not supported"
                    else -> "Off"
                }
                val musicFooter = when {
                    d.olderCopyPackage != null -> "An older copy of this launcher (${d.olderCopyPackage}) is also installed and has the same name in Android Settings. Uninstall it, then allow access for MI CINEMATIC LAUNCHER again."
                    d.lowRamBlocked -> "This TV is marked as a low-memory device by its maker. On such TVs Android 9/10 never keeps Notification Access on for any app (the switch turns back OFF by itself), so song titles can't be read. Play / pause / next still work through the mini-player."
                    d.notificationAccessOn -> "The launcher can show the song playing in your music apps."
                    else -> "Needed to show what's playing in YouTube Music, Spotify and other apps. Nothing else is read or stored."
                }
                SettingsGroup(header = "Music", footer = musicFooter) {
                    NavRow("Notification access", value = musicValue, icon = Icons.Rounded.MusicNote, iconColor = Color(0xFFFF2D55), subtitle = OPENS_TV, onClick = d.openNotificationAccess)
                    SettingsDivider()
                    NavRow("Open full music player", onClick = d.openMusicPlayer)
                }
            }
            item {
                SettingsGroup(header = "Permissions") {
                    NavRow("Storage (photos & music on this TV)", value = if (d.hasStoragePermission) "Allowed" else "Not allowed", icon = Icons.Rounded.Storage, iconColor = Color(0xFF34C759), onClick = d.requestStoragePermission)
                    SettingsDivider()
                    NavRow("Usage access (Recent Apps)", value = if (d.hasUsageAccess) "On" else "Off", icon = Icons.Rounded.ViewCarousel, iconColor = Color(0xFF34C759), subtitle = OPENS_TV) { res(d.quickSettings.openUsageAccessSettings()) }
                    SettingsDivider()
                    NavRow("Microphone (voice)", icon = Icons.Rounded.Mic, iconColor = Color(0xFFFF9500), onClick = d.requestMicPermission)
                }
            }
            item {
                SettingsGroup(header = "Launcher") {
                    ToggleRow("Animations", p.animationsEnabled, subtitle = "Focus zoom and screen fades") { v -> d.update { it.copy(animationsEnabled = v) } }
                    SettingsDivider()
                    ToggleRow("Microphone off (privacy)", p.micOffMode) { v -> d.update { it.copy(micOffMode = v) } }
                    SettingsDivider()
                    ToggleRow("Save search history", p.saveSearchHistory) { v -> d.update { it.copy(saveSearchHistory = v) } }
                    SettingsDivider()
                    NavRow("Watchlist", value = "${p.watchlist.size}", icon = Icons.Rounded.Bookmarks, iconColor = Color(0xFFFF9500), onClick = d.openWatchlist)
                    SettingsDivider()
                    NavRow("About", value = d.versionName, icon = Icons.Rounded.Info, iconColor = Color(0xFF8E8E93), chevron = false) {}
                }
            }
        }
        SettingsPage.APPEARANCE -> item {
            SettingsGroup(header = "Theme", footer = "Light makes the glass panels bright with dark text; Dark is the cinematic default.") {
                ChoiceRow("Appearance", listOf("DARK" to "Dark", "LIGHT" to "Light"), p.themeMode, icon = Icons.Rounded.Contrast, iconColor = Color(0xFF5E5CE6)) { v -> d.update { it.copy(themeMode = v) } }
                SettingsDivider()
                ToggleRow("Accent color from wallpaper", p.autoThemeFromWallpaper) { v -> d.update { it.copy(autoThemeFromWallpaper = v) } }
            }
        }
        SettingsPage.STANDBY -> item {
            SettingsGroup(footer = "After this much time without a remote press, menus and icons hide and only the wallpaper shows. Any button brings Home back.") {
                ChoiceRow(
                    "Start standby after",
                    listOf(0 to "Never", 60 to "1 min", 180 to "3 min", 300 to "5 min", 600 to "10 min", 1800 to "30 min"),
                    p.screensaverTimeoutSec, icon = Icons.Rounded.Bedtime, iconColor = Color(0xFF32ADE6)
                ) { v -> d.update { it.copy(screensaverTimeoutSec = v) } }
                SettingsDivider()
                NavRow("Start standby now", onClick = d.startScreensaver)
            }
        }
        SettingsPage.STATUS_BAR -> {
            item {
                SettingsGroup(header = "Status bar", footer = "The glass pills at the top of Home. Press OK on the time pill to open Control Center.") {
                    ToggleRow("Show status bar", p.statusBarVisible) { v -> d.update { it.copy(statusBarVisible = v) } }
                    SettingsDivider()
                    ChoiceRow("Size", listOf(0.8f to "Small", 1.0f to "Medium", 1.25f to "Large"), p.statusBarScale) { v -> d.update { it.copy(statusBarScale = v) } }
                    SettingsDivider()
                    ToggleRow("Show time (12-hour)", p.clock.visible) { v -> d.update { it.copy(clock = it.clock.copy(visible = v)) } }
                }
            }
            item {
                SettingsGroup(header = "Weather", footer = "Weather isn't shown yet: the launcher has no weather source on this TV, and it won't show made-up numbers.") {
                    NavRow("Weather", value = "Not available", icon = Icons.Rounded.WbSunny, iconColor = Color(0xFFFF9F0A), chevron = false) {}
                }
            }
        }
        SettingsPage.HOME_SCREEN -> {
            item { HomePreview(d) }
            item {
                SettingsGroup(header = "Icons") {
                    ChoiceRow(
                        "Icon size",
                        (40..104 step 4).map { v -> v to sizeName(v) },
                        p.homeIconDp.coerceIn(40, 104).let { it - (it - 40) % 4 },
                        icon = Icons.Rounded.ZoomIn, iconColor = Color(0xFF5856D6)
                    ) { v -> d.update { it.copy(homeIconDp = v) } }
                    SettingsDivider()
                    ChoiceRow("Apps per row", (4..10).map { it to "$it" }, p.appsPerRow.coerceIn(4, 10), icon = Icons.Rounded.GridView, iconColor = Color(0xFF5856D6)) { v -> d.update { it.copy(appsPerRow = v) } }
                    SettingsDivider()
                    ChoiceRow("App names", listOf("FOCUSED" to "Selected only", "ALWAYS" to "Always", "NEVER" to "Hidden"), p.homeLabelMode) { v -> d.update { it.copy(homeLabelMode = v) } }
                }
            }
            item {
                SettingsGroup(header = "Dock") {
                    ChoiceRow("Outline thickness", listOf(0f to "None", 0.5f to "Hairline", 1f to "Thin", 1.5f to "Medium", 2f to "Thick", 3f to "Bold"), p.dockOutlineDp) { v -> d.update { it.copy(dockOutlineDp = v) } }
                    SettingsDivider()
                    ToggleRow("Colored line under icons", p.showIconUnderline) { v -> d.update { it.copy(showIconUnderline = v) } }
                    SettingsDivider()
                    ChoiceRow("App opening animation", listOf("ZOOM" to "Zoom", "FADE" to "Fade", "SLIDE_UP" to "Slide up", "NONE" to "None"), p.openAnimation) { v -> d.update { it.copy(openAnimation = v) } }
                    SettingsDivider()
                    ChoiceRow("All Apps order", listOf("ALPHABETICAL" to "A–Z", "RECENT" to "Recently used"), p.drawerSort) { v -> d.update { it.copy(drawerSort = v) } }
                }
            }
            item {
                SettingsGroup(header = "Folders", footer = "Folders show first in All Apps. Add apps to a folder by holding OK on an app.") {
                    NavRow("New folder", icon = Icons.Rounded.CreateNewFolder, iconColor = Color(0xFF0A84FF), onClick = d.createFolder)
                    p.folders.forEach { f ->
                        SettingsDivider()
                        NavRow(f.name, value = "${f.packages.size} apps · OK deletes", chevron = false, icon = Icons.Rounded.Folder, iconColor = Color(0xFF0A84FF)) { d.deleteFolder(f.id) }
                    }
                }
            }
        }
        SettingsPage.HOME_WIDGETS -> item {
            SettingsGroup(header = "Mini player", footer = "Shows only real music from your apps (or files on this TV). When nothing is playing it hides. Widgets from other apps aren't supported in this launcher yet.") {
                ToggleRow("Show mini player", p.miniPlayerVisible, icon = Icons.Rounded.MusicNote, iconColor = Color(0xFFFF2D55)) { v -> d.update { it.copy(miniPlayerVisible = v) } }
                SettingsDivider()
                ChoiceRow("Size", listOf("SMALL" to "Small", "MEDIUM" to "Medium", "LARGE" to "Large"), p.miniPlayerSize) { v -> d.update { it.copy(miniPlayerSize = v) } }
                SettingsDivider()
                ChoiceRow("Position", listOf("LEFT" to "Left", "RIGHT" to "Right"), p.miniPlayerPosition) { v -> d.update { it.copy(miniPlayerPosition = v) } }
                SettingsDivider()
                NavRow("Reset widgets", chevron = false) { d.update { it.copy(miniPlayerVisible = true, miniPlayerSize = "SMALL", miniPlayerPosition = "RIGHT") } }
            }
        }
        SettingsPage.RECENTS -> item {
            SettingsGroup(footer = "Recent Apps uses Android's Usage Access. \"Close\" frees an app's background memory; Android doesn't let a launcher force-stop apps.") {
                NavRow("Usage access", value = if (d.hasUsageAccess) "On" else "Off", subtitle = OPENS_TV, icon = Icons.Rounded.ViewCarousel, iconColor = Color(0xFF34C759)) { res(d.quickSettings.openUsageAccessSettings()) }
                SettingsDivider()
                NavRow("Open Recent Apps", onClick = d.openRecents)
            }
        }
        SettingsPage.WALLPAPERS -> {
            item {
                SettingsGroup(header = "Add wallpaper") {
                    NavRow("Photos on this TV", subtitle = "Pictures, Download, DCIM or a USB drive", icon = Icons.Rounded.Image, iconColor = Color(0xFF34C759), onClick = d.openTvGalleryPicker)
                    SettingsDivider()
                    NavRow("Android file picker", icon = Icons.Rounded.Folder, iconColor = Color(0xFF0A84FF), onClick = d.openSystemFilePicker)
                    SettingsDivider()
                    NavRow("Next wallpaper", icon = Icons.Rounded.SkipNext, iconColor = Color(0xFFFF9F0A), chevron = false, onClick = d.nextWallpaper)
                }
            }
            item {
                SettingsGroup(header = "Emoji wallpapers", footer = "Made on the TV: one emoji on a color gradient.") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(12.dp)) {
                        items(EmojiWallpaperSpec.PRESETS, key = { it.toUri() }) { spec ->
                            val selected = d.state.wallpapers.firstOrNull { it.id == p.activeWallpaperId }?.uriString == spec.toUri()
                            EmojiThumb(spec, selected) { d.addEmojiWallpaper(spec) }
                        }
                    }
                }
            }
            item {
                SettingsGroup(header = "Your wallpapers (${d.state.wallpapers.size})", footer = "OK applies. Wallpapers load at the TV's full resolution.") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(12.dp)) {
                        items(d.state.wallpapers, key = { it.id }) { wp ->
                            WallpaperThumb(wp, wp.id == p.activeWallpaperId) { d.applyWallpaper(wp.id) }
                        }
                    }
                }
            }
            item {
                SettingsGroup(header = "Rotation") {
                    ChoiceRow("Change automatically", listOf(0L to "Off", 6L to "Every 6 h", 12L to "Every 12 h", 24L to "Daily", 48L to "Every 2 days"), p.rotationHours) { v ->
                        d.update { it.copy(rotationHours = v) }; d.scheduleRotation(v)
                    }
                    WallpaperCollection.entries.forEach { col ->
                        SettingsDivider()
                        ToggleRow("Include ${col.name.lowercase().replaceFirstChar { it.uppercase() }}", col in p.rotationCollections) { v ->
                            d.update { it.copy(rotationCollections = if (v) it.rotationCollections + col else it.rotationCollections - col) }
                        }
                    }
                }
            }
            val removable = d.state.wallpapers.filter { !it.id.startsWith("builtin_") }
            if (removable.isNotEmpty()) item {
                SettingsGroup(header = "Remove") {
                    removable.forEachIndexed { i, wp ->
                        if (i > 0) SettingsDivider()
                        NavRow(wp.title, value = "OK removes", chevron = false) { d.removeWallpaper(wp.id) }
                    }
                }
            }
        }
        SettingsPage.ICON_PACKS -> item {
            SettingsGroup(
                footer = if (d.iconPacks.isEmpty()) "No icon packs are installed. Install any ADW / Nova-compatible icon pack app and it will appear here. Apps a pack doesn't cover keep their own icon."
                else "Apps a pack doesn't cover keep their own icon. Your own custom icons always win."
            ) {
                CheckRow("App icons (default)", p.iconPackPackage.isBlank()) { d.update { it.copy(iconPackPackage = "") } }
                d.iconPacks.forEach { pack ->
                    SettingsDivider()
                    CheckRow(pack.label, p.iconPackPackage == pack.packageName, subtitle = pack.packageName) { d.update { it.copy(iconPackPackage = pack.packageName) } }
                }
            }
        }
        SettingsPage.HIDDEN_APPS -> item {
            val hidden = d.installedApps.filter { it.packageName in p.hiddenPackages }
            SettingsGroup(footer = "Hide an app by holding OK on it (or pressing Menu) in All Apps.") {
                if (hidden.isEmpty()) {
                    NavRow("No hidden apps", chevron = false) {}
                } else hidden.forEachIndexed { i, app ->
                    if (i > 0) SettingsDivider()
                    NavRow(app.displayLabel, value = "Unhide", chevron = false) {
                        d.update { it.copy(hiddenPackages = it.hiddenPackages - app.packageName) }
                    }
                }
            }
        }
        SettingsPage.TV_DEV -> item {
            SettingsGroup(footer = "These open the TV's own settings screens.") {
                NavRow("TV Settings", subtitle = OPENS_TV, icon = Icons.Rounded.Tv, iconColor = Color(0xFF636366)) { res(d.quickSettings.openAndroidSystemSettings()) }
                SettingsDivider()
                NavRow("Display", subtitle = OPENS_TV, icon = Icons.Rounded.Tv, iconColor = Color(0xFF0A84FF)) { res(d.quickSettings.openDisplaySettings()) }
                SettingsDivider()
                NavRow("Sound", subtitle = OPENS_TV, icon = Icons.Rounded.VolumeUp, iconColor = Color(0xFFFF2D55)) { res(d.quickSettings.openSoundSettings()) }
                SettingsDivider()
                NavRow("Date & time", subtitle = OPENS_TV, icon = Icons.Rounded.AccessTime, iconColor = Color(0xFF8E8E93)) { res(d.quickSettings.openDateSettings()) }
                SettingsDivider()
                NavRow("Apps", subtitle = OPENS_TV, icon = Icons.Rounded.Apps, iconColor = Color(0xFF34C759)) { res(d.quickSettings.openAppsSettings()) }
                SettingsDivider()
                NavRow("Storage", subtitle = OPENS_TV, icon = Icons.Rounded.Storage, iconColor = Color(0xFF8E8E93)) { res(d.quickSettings.openStorageSettings()) }
                SettingsDivider()
                NavRow("Developer options", subtitle = OPENS_TV, icon = Icons.Rounded.DeveloperMode, iconColor = Color(0xFF636366)) { res(d.quickSettings.openDeveloperOptions()) }
            }
        }
        SettingsPage.DEFAULT_LAUNCHER -> item {
            SettingsGroup(footer = "On some Mi TVs (PatchWall) the Home choice is hidden; then use ADB as described in the README. The stock launcher stays installed as a fallback.") {
                NavRow("Default Home app", value = if (d.quickSettings.isDefaultLauncher()) "This launcher" else "Another app", subtitle = OPENS_TV, icon = Icons.Rounded.Home, iconColor = Color(0xFFFF9500)) { res(d.quickSettings.openDefaultHomeSelector()) }
                SettingsDivider()
                NavRow("Open the stock TV launcher") { res(d.quickSettings.launchStockTvLauncherRecovery()) }
            }
        }
    }
}

private fun sizeName(v: Int): String = when {
    v <= 48 -> "Extra small · $v"
    v <= 56 -> "Small · $v"
    v <= 68 -> "Medium · $v"
    v <= 84 -> "Large · $v"
    else -> "Extra large · $v"
}

@Composable
private fun HomePreview(d: SettingsDeps) {
    val p = d.profile
    val colors = LocalLauncherColors.current
    val scale = 0.36f
    val favorites = remember(d.installedApps, p.favoritePackages, p.hiddenPackages) {
        val map = d.installedApps.associateBy { it.packageName }
        p.favoritePackages.mapNotNull { map[it] }.filter { it.packageName !in p.hiddenPackages }
            .ifEmpty { d.installedApps.filter { it.packageName !in p.hiddenPackages }.take(6) }
    }
    val dockIcons = favorites.take(p.appsPerRow)
    Box(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier.width(380.dp).height(214.dp).clip(RoundedCornerShape(16.dp))
                .border(1.dp, colors.glassEdge, RoundedCornerShape(16.dp))
        ) {
            d.wallpaperFull?.let {
                Image(it, null, contentScale = ContentScale.Crop, filterQuality = FilterQuality.Medium, modifier = Modifier.fillMaxSize())
            } ?: Box(Modifier.fillMaxSize().background(Color(0xFF1F2937)))
            if (p.statusBarVisible) {
                Box(
                    Modifier.align(Alignment.TopEnd).padding(8.dp)
                        .size(width = (40 * p.statusBarScale).dp, height = (12 * p.statusBarScale).dp)
                        .liquidGlass(RoundedCornerShape(50), outline = 0.5.dp)
                )
            }
            if (p.miniPlayerVisible) {
                val w = when (p.miniPlayerSize) { "LARGE" -> 108.dp; "MEDIUM" -> 90.dp; else -> 76.dp }
                val h = when (p.miniPlayerSize) { "LARGE" -> 44.dp; "MEDIUM" -> 36.dp; else -> 22.dp }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.align(if (p.miniPlayerPosition == "LEFT") Alignment.CenterStart else Alignment.CenterEnd)
                        .padding(horizontal = 10.dp).size(w, h).liquidGlass(RoundedCornerShape(8.dp), outline = 0.5.dp)
                ) { Icon(Icons.Rounded.MusicNote, null, tint = colors.text, modifier = Modifier.size(10.dp)) }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp)
                    .liquidGlass(RoundedCornerShape(12.dp), outline = (p.dockOutlineDp * 0.6f).dp)
                    .padding(horizontal = 7.dp, vertical = 6.dp)
            ) {
                val s = (p.homeIconDp * scale).dp
                dockIcons.forEach { app ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        AppIconArt(app, s)
                        if (p.showIconUnderline) {
                            val icon = rememberAppIcon(app)
                            Spacer(Modifier.height(2.dp))
                            Box(Modifier.width(s * 0.6f).height(1.5.dp).clip(RoundedCornerShape(1.dp))
                                .background(icon?.let { Color(it.accentArgb) } ?: Color(app.dominantColorHex)))
                        }
                    }
                }
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(s).clip(squircleShape(s)).background(Color(0x66FFFFFF))) {
                    Icon(Icons.Rounded.Apps, null, tint = Color.White, modifier = Modifier.size(s * 0.6f))
                }
            }
        }
    }
}

@Composable
private fun EmojiThumb(spec: EmojiWallpaperSpec, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(width = 112.dp, height = 63.dp)
            .tvFocusable(shape = shape, focusScale = 1.08f, onClick = onClick)
            .clip(shape)
            .background(Brush.linearGradient(listOf(Color(spec.topArgb), Color(spec.bottomArgb))))
            .then(if (selected) Modifier.border(2.dp, Color(0xFF34C759), shape) else Modifier)
    ) { Text(spec.emoji, fontSize = 26.sp) }
}

@Composable
private fun WallpaperThumb(wp: LocalWallpaperEntry, selected: Boolean, onClick: () -> Unit) {
    val colors = LocalLauncherColors.current
    val shape = RoundedCornerShape(12.dp)
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(150.dp)) {
        Box(
            modifier = Modifier.size(width = 150.dp, height = 84.dp)
                .tvFocusable(shape = shape, focusScale = 1.08f, onClick = onClick)
                .clip(shape)
                .then(if (selected) Modifier.border(2.dp, Color(0xFF34C759), shape) else Modifier)
        ) {
            val emoji = EmojiWallpaperSpec.parse(wp.uriString)
            if (emoji != null) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()
                    .background(Brush.linearGradient(listOf(Color(emoji.topArgb), Color(emoji.bottomArgb))))) {
                    Text(emoji.emoji, fontSize = 30.sp)
                }
            } else {
                AsyncImage(model = wp.uriString, contentDescription = wp.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
        }
        Text(wp.title, color = colors.subtext, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
    }
}
