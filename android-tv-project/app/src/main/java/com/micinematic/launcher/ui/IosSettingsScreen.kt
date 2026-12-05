package com.micinematic.launcher.ui

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
import com.micinematic.launcher.system.BtDevice
import com.micinematic.launcher.system.PlaceResult
import com.micinematic.launcher.system.QuickSettingsBridge
import com.micinematic.launcher.system.RadioBridge
import com.micinematic.launcher.system.WeatherNow
import com.micinematic.launcher.system.WifiNetwork
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Sidebar pages, in the reference's order and grouping. */
enum class SettingsPage(val label: String, val icon: ImageVector, val color: Long, val group: Int, val keywords: String) {
    PROFILE("Profile & Backup", Icons.Rounded.Person, 0xFF8E8E93, 0, "profile user users avatar name backup restore reset setup"),
    WIFI("Wi-Fi", Icons.Rounded.Wifi, 0xFF0A84FF, 1, "wifi wi-fi wireless internet network password join"),
    BLUETOOTH("Bluetooth", Icons.Rounded.Bluetooth, 0xFF0A84FF, 1, "bluetooth remote speaker headphones pair devices"),
    VPN("VPN", Icons.Rounded.VpnKey, 0xFF0A60FF, 1, "vpn private"),
    GENERAL("General", Icons.Rounded.Settings, 0xFF8E8E93, 2, "general music notification access permissions voice search watchlist restart language date time"),
    APPEARANCE("Appearance", Icons.Rounded.Contrast, 0xFF5E5CE6, 2, "appearance dark light theme glass liquid frosted accent background"),
    STANDBY("StandBy Mode", Icons.Rounded.Bedtime, 0xFFFF9F0A, 2, "standby screensaver screen saver idle clock aerial sleep"),
    STATUS_BAR("Status Bar & Weather", Icons.Rounded.Schedule, 0xFF0A84FF, 2, "status bar clock time weather temperature place city size wifi icon"),
    HOME_SCREEN("Home Screen", Icons.Rounded.GridView, 0xFF5856D6, 2, "home screen icon size apps per row rows spacing corner radius outline dock folders animation labels names"),
    WIDGETS("Widgets", Icons.Rounded.Widgets, 0xFF30B0C7, 2, "widgets weather sun times sunrise sunset now playing"),
    DYNAMIC_ISLAND("Dynamic Island", Icons.Rounded.MusicNote, 0xFFFF2D55, 2, "dynamic island mini player music now playing notification access"),
    RECENTS("Recent Apps", Icons.Rounded.ViewCarousel, 0xFF34C759, 2, "recent apps usage ram memory close card size"),
    WALLPAPERS("Wallpaper", Icons.Rounded.Wallpaper, 0xFF32ADE6, 2, "wallpaper background emoji photo rotation"),
    ICON_PACKS("Icon Packs", Icons.Rounded.Palette, 0xFFFF2D55, 2, "icon packs icons theme"),
    REMOTE("Button Remap", Icons.Rounded.SettingsRemote, 0xFF636366, 2, "button remap remote home double press menu"),
    DEFAULT_LAUNCHER("Default Launcher", Icons.Rounded.Home, 0xFFFF9500, 2, "default launcher home stock patchwall"),
    SOUND("Sound", Icons.Rounded.VolumeUp, 0xFFFF375F, 2, "sound interface sounds click volume"),
    HIDDEN_APPS("Hidden Apps", Icons.Rounded.VisibilityOff, 0xFF8E8E93, 3, "hidden apps unhide"),
    KIDS("Kids Mode", Icons.Rounded.ChildCare, 0xFFFFCC00, 3, "kids mode children pin parent allowed apps"),
    CLEAN("Free Up Your TV", Icons.Rounded.CleaningServices, 0xFF34C759, 3, "free up clean memory ram storage cache"),
    TV_SETTINGS("System Settings", Icons.Rounded.Tv, 0xFF636366, 4, "tv system settings developer options display sound date apps storage"),
    ABOUT("About", Icons.Rounded.Info, 0xFF8E8E93, 4, "about version device model android ip")
}

/** Everything the Settings screen reads or changes. All changes are saved in DataStore. */
class SettingsDeps(
    val state: PersistedLauncherState,
    val profile: LauncherProfileConfig,
    val installedApps: List<InstalledTvApp>,
    val media: ActiveMediaSnapshot,
    val quickSettings: QuickSettingsBridge,
    val radio: RadioBridge,
    val weather: WeatherNow?,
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
    val requestLocationPermission: () -> Unit,
    val searchPlaces: suspend (String) -> Result<List<PlaceResult>>,
    val refreshWeather: () -> Unit,
    val createFolder: () -> Unit,
    val deleteFolder: (String) -> Unit,
    val backup: () -> Unit,
    val restore: () -> Unit,
    val reset: () -> Unit,
    val runSetup: () -> Unit,
    val restartLauncher: () -> Unit,
    val clearIconCache: () -> Unit,
    val message: (String) -> Unit,
    val newWallpaper: () -> Unit = {},
    val wallpaperBusy: Boolean = false,
    val clearOnlineWallpapers: () -> Unit = {}
)

/** Lets a row open another Settings page (e.g. General > Default Launcher). */
private val LocalGoToPage = staticCompositionLocalOf<(SettingsPage) -> Unit> { {} }

/** What the right pane is showing besides a normal page. */
private sealed class Pane {
    object Page : Pane()
    data class Keyboard(val title: String, val initial: String, val password: Boolean, val emoji: Boolean = false, val onDone: (String) -> Unit) : Pane()
    data class Pin(val title: String, val subtitle: String, val onDone: (String) -> Unit) : Pane()
}

private class PaneHost(val show: (Pane) -> Unit)

private val LocalPaneHost = staticCompositionLocalOf { PaneHost {} }

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun IosSettingsScreen(
    deps: SettingsDeps,
    initialPage: SettingsPage,
    onClose: () -> Unit
) {
    var page by remember { mutableStateOf(initialPage) }
    var query by remember { mutableStateOf("") }
    var overlay by remember { mutableStateOf<Pane>(Pane.Page) }
    var paneHasFocus by remember { mutableStateOf(false) }
    val sidebarRequesters = remember { SettingsPage.entries.associateWith { FocusRequester() } }
    val searchRequester = remember { FocusRequester() }
    val paneRequester = remember { FocusRequester() }
    var returnToPane by remember { mutableStateOf(false) }
    val sidebarGroup = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    val goTo: (SettingsPage) -> Unit = { pg ->
        page = pg
        scope.launch { delay(120); runCatching { paneRequester.requestFocus() } }
    }

    BackHandler(enabled = overlay == Pane.Page) {
        when {
            paneHasFocus -> runCatching { sidebarRequesters.getValue(page).requestFocus() }
            query.isNotEmpty() -> query = ""
            else -> onClose()
        }
    }
    LaunchedEffect(Unit) { delay(150); runCatching { sidebarRequesters.getValue(page).requestFocus() } }

    val visiblePages = remember(query) {
        val q = query.trim().lowercase()
        SettingsPage.entries.filter { it != SettingsPage.PROFILE }.filter {
            q.isEmpty() || it.label.lowercase().contains(q) || it.keywords.contains(q)
        }
    }
    val p = deps.profile

    CompositionLocalProvider(
        LocalUiSounds provides p.interfaceSounds,
        LocalPaneHost provides PaneHost {
            returnToPane = paneHasFocus
            if (paneHasFocus) runCatching { paneRequester.saveFocusedChild() }
            overlay = it
        },
        LocalGoToPage provides goTo
    ) {
        Box(modifier = Modifier.fillMaxSize().focusTrap()) {
            when (p.settingsBackground) {
                "DARK" -> Box(Modifier.fillMaxSize().background(Color(0xFF0B0B0F)))
                "NAVY" -> Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF1B2333), Color(0xFF0C111C)))))
                else -> BlurredWallpaperLayer(dim = Color(0xA6000000))
            }
            Row(modifier = Modifier.fillMaxSize()) {
                // ------------------------------------------------------------ sidebar
                // Sidebar: Right always goes into the page on the right; it never jumps elsewhere.
                Column(
                    modifier = Modifier.width(300.dp).fillMaxHeight()
                        .background(Color(0x33000000))
                        .focusRequester(sidebarGroup)
                        .focusProperties {
                            exit = { dir -> if (dir == FocusDirection.Right) paneRequester else trapExit(dir) }
                        }
                        .focusGroup()
                        .padding(start = 18.dp, end = 12.dp, top = 22.dp)
                ) {
                    SearchPill(query, Modifier.focusRequester(searchRequester)) {
                        overlay = Pane.Keyboard("Search settings", query, false) { q -> query = q.trim(); overlay = Pane.Page }
                    }
                    Spacer(Modifier.height(10.dp))
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        contentPadding = PaddingValues(bottom = 30.dp)
                    ) {
                        item {
                            SidebarItem(
                                title = p.name,
                                subtitle = "Profile & Backup",
                                value = null,
                                selected = page == SettingsPage.PROFILE,
                                requester = sidebarRequesters.getValue(SettingsPage.PROFILE),
                                tall = true,
                                leading = { Avatar(p, 44.dp) },
                                onFocus = { page = SettingsPage.PROFILE }
                            )
                        }
                        var lastGroup = 0
                        visiblePages.forEach { pg ->
                            if (pg.group != lastGroup) {
                                lastGroup = pg.group
                                item(key = "gap_${pg.name}") { Spacer(Modifier.height(10.dp)) }
                            }
                            item(key = pg.name) {
                                SidebarItem(
                                    title = pg.label,
                                    subtitle = null,
                                    value = sidebarValue(pg, deps),
                                    selected = page == pg,
                                    requester = sidebarRequesters.getValue(pg),
                                    tall = false,
                                    leading = { SettingsIconBadge(pg.icon, Color(pg.color), 24) },
                                    onFocus = { page = pg }
                                )
                            }
                        }
                        if (visiblePages.isEmpty()) {
                            item { Text("No settings match “$query”", color = RowSub, fontSize = 12.sp, modifier = Modifier.padding(10.dp)) }
                        }
                    }
                }

                // ------------------------------------------------------------ right pane
                // Page: Left goes back to the current sidebar item; Up/Down stop at the ends.
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight()
                        .onFocusChanged { paneHasFocus = it.hasFocus }
                        .focusRequester(paneRequester)
                        .focusProperties {
                            exit = { dir -> if (dir == FocusDirection.Left) sidebarRequesters.getValue(page) else trapExit(dir) }
                        }
                        .focusGroup()
                        .padding(start = 28.dp, end = 40.dp, top = 24.dp)
                ) {
                    Text(page.label, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp, bottom = 14.dp))
                    val scroll = rememberScrollState()
                    LaunchedEffect(page) { scroll.scrollTo(0) }
                    Column(
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                        modifier = Modifier.fillMaxSize().verticalScroll(scroll).padding(bottom = 48.dp)
                    ) {
                        SettingsPageContent(page, deps)
                        Text(
                            "◀ ▶ change a value · OK selects · Back returns to the list",
                            color = Color(0x66FFFFFF), fontSize = 10.sp, modifier = Modifier.padding(start = 12.dp)
                        )
                    }
                }
            }

            when (val o = overlay) {
                is Pane.Keyboard -> FocusTrapBox(Modifier.fillMaxSize()) {
                    TvKeyboardDialog(
                        title = o.title, initialValue = o.initial, password = o.password, emojiFirst = o.emoji,
                        onDismiss = { overlay = Pane.Page },
                        onConfirm = { v -> overlay = Pane.Page; o.onDone(v) }
                    )
                }
                is Pane.Pin -> FocusTrapBox(Modifier.fillMaxSize()) {
                    PinDialog(o.title, o.subtitle, onDismiss = { overlay = Pane.Page }) { v -> overlay = Pane.Page; o.onDone(v) }
                }
                else -> Unit
            }
            // When a keyboard closes, put focus back in the page.
            LaunchedEffect(overlay) {
                if (overlay == Pane.Page) {
                    delay(80)
                    runCatching {
                        // Back to the exact row that opened the keyboard, else the page's first item.
                        if (returnToPane) { if (!paneRequester.restoreFocusedChild()) paneRequester.requestFocus() }
                        else if (!paneHasFocus) sidebarRequesters.getValue(page).requestFocus()
                    }
                    returnToPane = false
                }
            }
        }
    }
}

private fun sidebarValue(pg: SettingsPage, d: SettingsDeps): String? = when (pg) {
    SettingsPage.WIFI -> if (!d.radio.isWifiOn()) "Off" else d.radio.connectedSsid() ?: d.quickSettings.wifiStatus()
    SettingsPage.BLUETOOTH -> if (d.radio.isBtOn()) "On" else "Off"
    SettingsPage.VPN -> if (d.quickSettings.vpnActive()) "Connected" else null
    SettingsPage.KIDS -> if (d.profile.kidsMode) "On" else null
    else -> null
}

@Composable
private fun SearchPill(query: String, modifier: Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth().height(38.dp)
            .onFocusChanged { focused = it.isFocused }
            .clip(RoundedCornerShape(50))
            .background(if (focused) RowFocusBg else Color(0x26FFFFFF))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp)
    ) {
        val c = if (focused) RowFocusSub else RowSub
        Icon(Icons.Rounded.Search, null, tint = c, modifier = Modifier.size(16.dp))
        Text(query.ifEmpty { "Search" }, color = if (query.isEmpty()) c else if (focused) RowFocusText else Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f), maxLines = 1)
        Icon(if (query.isEmpty()) Icons.Rounded.Mic else Icons.Rounded.Close, null, tint = c, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun SidebarItem(
    title: String,
    subtitle: String?,
    value: String?,
    selected: Boolean,
    requester: FocusRequester,
    tall: Boolean,
    leading: @Composable () -> Unit,
    onFocus: () -> Unit
) {
    val shape = RoundedCornerShape(13.dp)
    var focused by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
            .heightIn(min = if (tall) 62.dp else 42.dp)
            .focusRequester(requester)
            .onFocusChanged { focused = it.isFocused; if (it.isFocused) onFocus() }
            .clip(shape)
            .background(
                when {
                    focused -> RowFocusBg
                    selected -> Color(0x33FFFFFF)
                    else -> Color.Transparent
                }
            )
            .clickable { onFocus() }
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        leading()
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = if (focused) RowFocusText else Color.White, fontSize = if (tall) 16.sp else 15.sp, fontWeight = if (tall) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, color = if (focused) RowFocusSub else RowSub, fontSize = 12.sp)
        }
        if (value != null) {
            if (value != "Off") Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFF34C759)))
            Text(value, color = if (focused) RowFocusSub else Color(0x73FFFFFF), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 96.dp))
        }
    }
}

private const val OPENS_TV = "Opens the TV's own settings"

@Composable
private fun SettingsPageContent(page: SettingsPage, d: SettingsDeps) {
    val p = d.profile
    val host = LocalPaneHost.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    fun res(r: Result<Unit>) { r.onFailure { d.message(it.message ?: "Not available on this TV") } }
    fun openIntent(action: String) {
        runCatching { context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { res(d.quickSettings.openAndroidSystemSettings()) }
    }

    when (page) {
        SettingsPage.PROFILE -> {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(start = 8.dp)) {
                Avatar(p, 72.dp)
                Column {
                    Text(p.name, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("${d.state.profiles.size} user${if (d.state.profiles.size == 1) "" else "s"} on this TV", color = RowSub, fontSize = 12.sp)
                }
            }
            SettingsGroup(header = "Profile") {
                NavRow("Name", value = p.name, icon = Icons.Rounded.Badge, iconColor = Color(0xFF0A84FF)) {
                    host.show(Pane.Keyboard("Your name", p.name, false) { v -> if (v.isNotBlank()) d.update { it.copy(name = v.trim()) } })
                }
            }
            SettingsGroup(header = "Profile picture") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(10.dp)) {
                    items(AVATARS) { e ->
                        EmojiChoice(e, selected = p.avatarEmoji == e) { d.update { it.copy(avatarEmoji = e) } }
                    }
                }
            }
            SettingsGroup(header = "Users", footer = "Each user has their own dock, folders, hidden apps, wallpaper and settings.") {
                d.state.profiles.forEachIndexed { i, prof ->
                    if (i > 0) SettingsDivider()
                    CheckRow(prof.name, selected = prof.id == d.state.activeProfileId, icon = Icons.Rounded.Person, iconColor = Color(0xFF8E8E93), onClick = d.openProfiles)
                }
                SettingsDivider()
                NavRow("Add, switch or delete users", icon = Icons.Rounded.GroupAdd, iconColor = Color(0xFF34C759), onClick = d.openProfiles)
            }
            SettingsGroup(header = "Backup", footer = "The backup stays on this TV in the launcher's own folder (Android/data/com.micinematic.tv.launcher/files).") {
                NavRow("Back Up Settings", icon = Icons.Rounded.Backup, iconColor = Color(0xFF34C759), chevron = false, onClick = d.backup)
                SettingsDivider()
                NavRow("Restore Settings", icon = Icons.Rounded.Restore, iconColor = Color(0xFF0A84FF), chevron = false, onClick = d.restore)
                SettingsDivider()
                NavRow("Run Setup Again", icon = Icons.Rounded.AutoAwesome, iconColor = Color(0xFFFF9F0A), onClick = d.runSetup)
                SettingsDivider()
                NavRow("Reset all launcher settings", icon = Icons.Rounded.Delete, iconColor = Color(0xFFFF3B30), subtitle = "Press OK twice to confirm", titleColor = Color(0xFFFF453A), chevron = false, onClick = d.reset)
            }
        }

        SettingsPage.WIFI -> WifiPage(d)
        SettingsPage.BLUETOOTH -> BluetoothPage(d)

        SettingsPage.VPN -> SettingsGroup(footer = "VPN apps manage their own connection. Install a VPN app from the store, then turn it on there. This row opens the TV's VPN screen if the firmware has one.") {
            InfoRow("Status", if (d.quickSettings.vpnActive()) "Connected" else "Not connected")
            SettingsDivider()
            NavRow("TV's VPN Screen", icon = Icons.Rounded.VpnKey, iconColor = Color(0xFF0A60FF), subtitle = OPENS_TV) { res(d.quickSettings.openVpnSettings()) }
        }

        SettingsPage.GENERAL -> {
            val musicValue = when {
                d.notificationAccessOn -> "On"
                d.lowRamBlocked -> "Not supported"
                else -> "Off"
            }
            SettingsGroup(header = "Permissions", footer = "Notification Access lets the launcher show the song playing in YouTube Music, Spotify and other apps. Location is only used to list nearby Wi-Fi networks and Bluetooth devices.") {
                NavRow("Notification Access", value = musicValue, icon = Icons.Rounded.MusicNote, iconColor = Color(0xFFFF2D55), subtitle = OPENS_TV, onClick = d.openNotificationAccess)
                SettingsDivider()
                NavRow("Usage Access (Recent Apps)", value = if (d.hasUsageAccess) "On" else "Off", icon = Icons.Rounded.ViewCarousel, iconColor = Color(0xFF34C759), subtitle = OPENS_TV) { res(d.quickSettings.openUsageAccessSettings()) }
                SettingsDivider()
                NavRow("Location (Wi-Fi & Bluetooth lists)", value = if (d.radio.hasLocationPermission()) "Allowed" else "Not allowed", icon = Icons.Rounded.LocationOn, iconColor = Color(0xFF0A84FF), onClick = d.requestLocationPermission)
                SettingsDivider()
                NavRow("Photos & music on this TV", value = if (d.hasStoragePermission) "Allowed" else "Not allowed", icon = Icons.Rounded.Storage, iconColor = Color(0xFF34C759), onClick = d.requestStoragePermission)
                SettingsDivider()
                NavRow("Microphone (voice)", icon = Icons.Rounded.Mic, iconColor = Color(0xFFFF9500), onClick = d.requestMicPermission)
            }
            SettingsGroup(header = "Launcher") {
                ToggleRow("Animations", p.animationsEnabled, subtitle = "Focus zoom, light sweep and screen fades") { v -> d.update { it.copy(animationsEnabled = v) } }
                SettingsDivider()
                ToggleRow("Microphone off (privacy)", p.micOffMode) { v -> d.update { it.copy(micOffMode = v) } }
                SettingsDivider()
                ToggleRow("Save search history", p.saveSearchHistory) { v -> d.update { it.copy(saveSearchHistory = v) } }
                SettingsDivider()
                NavRow("Watchlist", value = "${p.watchlist.size}", icon = Icons.Rounded.Bookmarks, iconColor = Color(0xFFFF9500), onClick = d.openWatchlist)
                SettingsDivider()
                NavRow("Restart Launcher", subtitle = "Closes the launcher and opens it again", icon = Icons.Rounded.RestartAlt, iconColor = Color(0xFF8E8E93), chevron = false, onClick = d.restartLauncher)
            }
            val goTo = LocalGoToPage.current
            SettingsGroup(header = "Shortcuts") {
                NavRow("Default Launcher", value = if (d.quickSettings.isDefaultLauncher()) "On" else "Off", icon = Icons.Rounded.Home, iconColor = Color(0xFFFF9500)) { goTo(SettingsPage.DEFAULT_LAUNCHER) }
                SettingsDivider()
                NavRow("Recent Apps", icon = Icons.Rounded.ViewCarousel, iconColor = Color(0xFF34C759)) { goTo(SettingsPage.RECENTS) }
                SettingsDivider()
                NavRow("All TV Settings", icon = Icons.Rounded.Tv, iconColor = Color(0xFF636366)) { goTo(SettingsPage.TV_SETTINGS) }
            }
            SettingsGroup(header = "On the TV") {
                NavRow("Storage", subtitle = OPENS_TV, icon = Icons.Rounded.Storage, iconColor = Color(0xFF8E8E93)) { res(d.quickSettings.openStorageSettings()) }
                SettingsDivider()
                NavRow("Date & Time", subtitle = OPENS_TV, icon = Icons.Rounded.AccessTime, iconColor = Color(0xFF8E8E93)) { res(d.quickSettings.openDateSettings()) }
                SettingsDivider()
                NavRow("Developer Options", subtitle = OPENS_TV, icon = Icons.Rounded.DeveloperMode, iconColor = Color(0xFF636366)) { res(d.quickSettings.openDeveloperOptions()) }
                SettingsDivider()
                NavRow("Language", subtitle = OPENS_TV, icon = Icons.Rounded.Language, iconColor = Color(0xFF0A84FF)) { openIntent(Settings.ACTION_LOCALE_SETTINGS) }
            }
        }

        SettingsPage.APPEARANCE -> {
            SettingsGroup(header = "Look", footer = "Liquid Glass shows the wallpaper behind the dock, lightly blurred with a bright rim. Frosted Glass is a softer, milkier blur.") {
                ChoiceRow("Theme", listOf("DARK" to "Dark", "LIGHT" to "Light"), p.themeMode, icon = Icons.Rounded.Contrast, iconColor = Color(0xFF5E5CE6)) { v -> d.update { it.copy(themeMode = v) } }
                SettingsDivider()
                ChoiceRow("Glass Style", listOf("LIQUID" to "Liquid Glass", "FROSTED" to "Frosted Glass"), p.glassStyle, icon = Icons.Rounded.BlurOn, iconColor = Color(0xFF64D2FF)) { v -> d.update { it.copy(glassStyle = v) } }
                SettingsDivider()
                ChoiceRow("Settings Background", listOf("GLASS" to "Glass", "NAVY" to "Navy", "DARK" to "Black"), p.settingsBackground, icon = Icons.Rounded.Gradient, iconColor = Color(0xFF8E8E93)) { v -> d.update { it.copy(settingsBackground = v) } }
                SettingsDivider()
                ToggleRow("Accent colour from wallpaper", p.autoThemeFromWallpaper) { v -> d.update { it.copy(autoThemeFromWallpaper = v) } }
            }
        }

        SettingsPage.STANDBY -> {
            SettingsGroup(header = "When the TV is idle", footer = "Wallpaper only hides every menu and shows just your wallpaper. StandBy shows a large 12-hour clock. Aerial streams Apple's free aerial videos (needs the internet; the wallpaper shows if it can't play). Any remote button returns to Home.") {
                ChoiceRow("Show", listOf("WALLPAPER" to "Wallpaper only", "STANDBY" to "StandBy clock", "AERIAL" to "Aerial video"), p.idleMode, icon = Icons.Rounded.Bedtime, iconColor = Color(0xFFFF9F0A)) { v -> d.update { it.copy(idleMode = v) } }
                SettingsDivider()
                ChoiceRow(
                    "Start After",
                    listOf(0 to "Never", 60 to "1 min", 180 to "3 min", 300 to "5 min", 600 to "10 min", 1800 to "30 min"),
                    p.screensaverTimeoutSec
                ) { v -> d.update { it.copy(screensaverTimeoutSec = v) } }
                SettingsDivider()
                NavRow("Preview Now", icon = Icons.Rounded.PlayArrow, iconColor = Color(0xFF34C759), chevron = false, onClick = d.startScreensaver)
            }
            SettingsGroup(header = "StandBy clock") {
                ChoiceRow("Clock Style", listOf("DIGITAL" to "Digital", "BIG" to "Big Digital", "ANALOG" to "Analog"), p.standbyStyle) { v -> d.update { it.copy(standbyStyle = v) } }
                SettingsDivider()
                ChoiceRow(
                    "Clock Colour",
                    listOf(0xFFFFFFFFL to "White", 0xFFFFD60AL to "Gold", 0xFF64D2FFL to "Ice", 0xFFFF453AL to "Red", 0xFF30D158L to "Green", 0xFFBF5AF2L to "Purple"),
                    p.standbyColor
                ) { v -> d.update { it.copy(standbyColor = v) } }
                SettingsDivider()
                ToggleRow("Wallpaper behind the clock", p.standbyOnWallpaper, subtitle = "Off shows the clock on black") { v -> d.update { it.copy(standbyOnWallpaper = v) } }
                SettingsDivider()
                ToggleRow("Weather beside the clock", p.standbyShowWeather) { v -> d.update { it.copy(standbyShowWeather = v) } }
            }
            SettingsGroup(header = "Aerial video") {
                ChoiceRow("Videos", listOf("ALL" to "All", "LANDSCAPES" to "Landscapes", "CITIES" to "Cities", "SPACE" to "Space", "UNDERWATER" to "Underwater"), p.aerialCategory) { v -> d.update { it.copy(aerialCategory = v) } }
                SettingsDivider()
                ToggleRow("Show the place name", p.aerialShowPlace) { v -> d.update { it.copy(aerialShowPlace = v) } }
            }
            SettingsGroup(header = "TV screen saver", footer = "The launcher also adds \"Mi Cinematic StandBy\" to Android's screen savers, so the clock can show even when another app is open. Choose it in the TV's Screen saver settings.") {
                NavRow("Screen Saver Settings", subtitle = OPENS_TV, icon = Icons.Rounded.Tv, iconColor = Color(0xFF636366)) { openIntent(Settings.ACTION_DREAM_SETTINGS) }
            }
        }

        SettingsPage.STATUS_BAR -> {
            SettingsGroup(header = "Status Bar Customization", footer = "The capsule at the top right of Home. OK on it opens Control Center. The clock is always 12-hour, with no date.") {
                ToggleRow("Show Status Bar", p.statusBarVisible) { v -> d.update { it.copy(statusBarVisible = v) } }
                SettingsDivider()
                ChoiceRow("Status Bar Style", listOf("FULL" to "Full", "MINIMAL" to "Minimal"), p.statusStyle) { v -> d.update { it.copy(statusStyle = v) } }
                SettingsDivider()
                ChoiceRow("Size", listOf(0.85f to "Small", 1.0f to "Medium", 1.2f to "Large"), p.statusBarScale) { v -> d.update { it.copy(statusBarScale = v) } }
                SettingsDivider()
                ToggleRow("Clock", p.clock.visible) { v -> d.update { it.copy(clock = it.clock.copy(visible = v)) } }
                SettingsDivider()
                ToggleRow("Wi-Fi Icon", p.statusShowWifi) { v -> d.update { it.copy(statusShowWifi = v) } }
                SettingsDivider()
                ToggleRow("Bluetooth Icon", p.statusShowBluetooth, subtitle = "Shows while Bluetooth is on") { v -> d.update { it.copy(statusShowBluetooth = v) } }
                SettingsDivider()
                ToggleRow("Settings Icon", p.statusShowSettings) { v -> d.update { it.copy(statusShowSettings = v) } }
                SettingsDivider()
                ToggleRow("Profile Picture", p.statusShowAvatar) { v -> d.update { it.copy(statusShowAvatar = v) } }
            }
            WeatherGroup(d)
        }

        SettingsPage.HOME_SCREEN -> {
            HomePreview(d)
            SettingsGroup(header = "Icons") {
                ChoiceRow("Icons", listOf("TVOS" to "Apple TV style", "BANNER" to "Original (app banners)"), p.tileStyle, icon = Icons.Rounded.Apps, iconColor = Color(0xFF5856D6)) { v -> d.update { it.copy(tileStyle = v) } }
                SettingsDivider()
                ChoiceRow("App Icon Size", listOf(132 to "Small", 154 to "Default", 176 to "Large", 198 to "Extra Large"), nearest(p.tileWidthDp, listOf(132, 154, 176, 198))) { v -> d.update { it.copy(tileWidthDp = v) } }
                SettingsDivider()
                ChoiceRow("Icons Per Row", (4..8).map { it to "$it" }, p.appsPerRow.coerceIn(4, 8)) { v -> d.update { it.copy(appsPerRow = v) } }
                SettingsDivider()
                ChoiceRow("Row Spacing", listOf(6 to "Compact", 14 to "Default", 24 to "Comfortable", 36 to "Wide"), nearest(p.rowGapDp, listOf(6, 14, 24, 36))) { v -> d.update { it.copy(rowGapDp = v) } }
                SettingsDivider()
                ChoiceRow("Icon Corner Radius", listOf(0 to "Square", 1 to "Small", 2 to "Default", 3 to "Large", 4 to "Round"), p.tileCornerIndex) { v -> d.update { it.copy(tileCornerIndex = v) } }
                SettingsDivider()
                ChoiceRow("App Names", listOf("FOCUSED" to "Selected app", "ALWAYS" to "Always", "NEVER" to "Hidden"), p.homeLabelMode) { v -> d.update { it.copy(homeLabelMode = v) } }
                SettingsDivider()
            }
            SettingsGroup(header = "Dock", footer = "Your favourites sit on the glass dock; every other app is in the rows below it (press Down).") {
                ToggleRow("Focus Outline", p.dockOutline, subtitle = "Bright rim around the dock glass") { v -> d.update { it.copy(dockOutline = v) } }
                SettingsDivider()
                ChoiceRow("Outline Thickness", listOf(0 to "Thin", 1 to "Default", 2 to "Thick"), p.outlineWidthIndex) { v -> d.update { it.copy(outlineWidthIndex = v) } }
                SettingsDivider()
                ToggleRow("Recent Apps row", p.showRecentsRow, subtitle = "Apps you opened lately, under the dock") { v -> d.update { it.copy(showRecentsRow = v) } }
                SettingsDivider()
                ToggleRow("All apps under the dock", p.homeShowAllApps, subtitle = "Off shows only the dock and an All Apps tile") { v -> d.update { it.copy(homeShowAllApps = v) } }
                SettingsDivider()
                NavRow("Reset app order", subtitle = "Back to A–Z (hold OK on an app and choose Move to reorder)", chevron = false) { d.update { it.copy(homeOrder = emptyList()) }; d.message("App order reset") }
            }
            SettingsGroup(header = "Opening apps") {
                ChoiceRow("App Opening Animation", listOf("ZOOM" to "Zoom from icon", "REVEAL" to "Reveal from icon", "FADE" to "Fade", "RISE" to "Rise", "POP" to "Pop", "NONE" to "None"), p.openAnimation) { v -> d.update { it.copy(openAnimation = v) } }
                SettingsDivider()
                ChoiceRow("Opening Speed", listOf("FAST" to "Fast", "NORMAL" to "Normal", "SLOW" to "Slow"), p.openSpeed) { v -> d.update { it.copy(openSpeed = v) } }
                SettingsDivider()
                ChoiceRow("All Apps order", listOf("ALPHABETICAL" to "A–Z", "RECENT" to "Recently used"), p.drawerSort) { v -> d.update { it.copy(drawerSort = v) } }
            }
            SettingsGroup(header = "Folders", footer = "Hold OK (or press Menu) on an app: New Folder…, or Move to a folder.") {
                ChoiceRow("Folders open", listOf("WINDOW" to "Window", "FULL" to "Full screen"), p.folderStyle, icon = Icons.Rounded.Folder, iconColor = Color(0xFF0A84FF)) { v -> d.update { it.copy(folderStyle = v) } }
                SettingsDivider()
                NavRow("New Folder…", icon = Icons.Rounded.CreateNewFolder, iconColor = Color(0xFF0A84FF), onClick = d.createFolder)
                p.folders.forEach { f ->
                    SettingsDivider()
                    NavRow(f.name, value = "${f.packages.size} apps · OK deletes", chevron = false, icon = Icons.Rounded.Folder, iconColor = Color(0xFF8E8E93)) { d.deleteFolder(f.id) }
                }
            }
        }

        SettingsPage.WIDGETS -> {
            SettingsGroup(footer = "Widgets show above the dock. Weather and Sun Times use free data from Open-Meteo once you choose a place in Status Bar & Weather.") {
                ToggleRow("Show Widgets", p.showWidgets, icon = Icons.Rounded.Widgets, iconColor = Color(0xFF30B0C7)) { v -> d.update { it.copy(showWidgets = v) } }
            }
            SettingsGroup(header = "Your Widgets") {
                WIDGETS.forEachIndexed { i, (id, label) ->
                    if (i > 0) SettingsDivider()
                    val on = id in p.widgets
                    val needsPlace = (id == "WEATHER" || id == "SUN_TIMES") && p.weatherPlace.isBlank()
                    ToggleRow(label, on, subtitle = if (needsPlace) "Set a place in Status Bar & Weather" else null) { v ->
                        d.update { it.copy(widgets = if (v) it.widgets + id else it.widgets - id) }
                    }
                }
                SettingsDivider()
                NavRow("Reset to Default Widgets", icon = Icons.Rounded.Restore, iconColor = Color(0xFF8E8E93), chevron = false) {
                    d.update { it.copy(widgets = listOf("WEATHER", "SUN_TIMES"), showWidgets = true) }
                }
            }
        }

        SettingsPage.DYNAMIC_ISLAND -> {
            SettingsGroup(header = "Dynamic Island", footer = "The glass pill at the top left of Home. Press Up from the dock to reach it: weather opens the full forecast, the picture button gets a new wallpaper, and the app icons open your shortcuts.") {
                ToggleRow("Show Dynamic Island", p.islandVisible, icon = Icons.Rounded.Crop169, iconColor = Color(0xFFFF2D55)) { v -> d.update { it.copy(islandVisible = v) } }
                SettingsDivider()
                ToggleRow("Weather", p.islandShowWeather, subtitle = if (p.weatherPlace.isBlank()) "Choose a city in Status Bar & Weather" else p.weatherPlace) { v -> d.update { it.copy(islandShowWeather = v) } }
            }
            SettingsGroup(header = "App shortcuts (${p.islandPackages.size} of 3)", footer = "With none chosen, the island shows your three most recent apps.") {
                d.installedApps.filter { it.packageName !in p.hiddenPackages }.forEachIndexed { i, app ->
                    if (i > 0) SettingsDivider()
                    CheckRow(app.displayLabel, selected = app.packageName in p.islandPackages) {
                        d.update {
                            val cur = it.islandPackages
                            it.copy(islandPackages = if (app.packageName in cur) cur - app.packageName else (cur + app.packageName).takeLast(3))
                        }
                    }
                }
            }
            SettingsGroup(header = "Now playing", footer = "Shows on the island only while a music app is really playing. Song names need Notification Access.") {
                ToggleRow("Show Now Playing", p.miniPlayerVisible, icon = Icons.Rounded.MusicNote, iconColor = Color(0xFFFF2D55)) { v -> d.update { it.copy(miniPlayerVisible = v) } }
                SettingsDivider()
                NavRow("Notification Access", value = if (d.notificationAccessOn) "On" else "Off", subtitle = OPENS_TV, onClick = d.openNotificationAccess)
                SettingsDivider()
                NavRow("Open full-screen player", onClick = d.openMusicPlayer)
            }
        }

        SettingsPage.RECENTS -> {
            SettingsGroup(footer = "Recent Apps lists apps you opened (from Android's Usage Access, plus apps opened from this launcher). Closing an app frees its background memory; Android doesn't let a launcher force-stop apps.") {
                ChoiceRow("Card Size", listOf("SMALL" to "Small", "MEDIUM" to "Medium", "LARGE" to "Large"), p.recentCardSize, icon = Icons.Rounded.ViewCarousel, iconColor = Color(0xFF34C759)) { v -> d.update { it.copy(recentCardSize = v) } }
                SettingsDivider()
                ToggleRow("RAM Usage", p.recentShowRam) { v -> d.update { it.copy(recentShowRam = v) } }
                SettingsDivider()
                ToggleRow("Double-press Home for Recent Apps", p.doubleHomeRecents, subtitle = "Works while the launcher is on screen") { v -> d.update { it.copy(doubleHomeRecents = v) } }
                SettingsDivider()
                NavRow("Usage Access", value = if (d.hasUsageAccess) "On" else "Off", subtitle = OPENS_TV) { res(d.quickSettings.openUsageAccessSettings()) }
                SettingsDivider()
                NavRow("Open Recent Apps", onClick = d.openRecents)
            }
        }

        SettingsPage.WALLPAPERS -> WallpaperPage(d)

        SettingsPage.ICON_PACKS -> SettingsGroup(
            footer = if (d.iconPacks.isEmpty()) "No icon packs are installed. Install any ADW / Nova-compatible icon pack app and it will appear here. Apps a pack doesn't cover keep their own icon."
            else "Pack icons are placed on 5:3 tiles. Apps a pack doesn't cover keep their own icon. Your own custom icons always win."
        ) {
            CheckRow("App icons (default)", p.iconPackPackage.isBlank()) { d.update { it.copy(iconPackPackage = "") } }
            d.iconPacks.forEach { pack ->
                SettingsDivider()
                CheckRow(pack.label, p.iconPackPackage == pack.packageName, subtitle = pack.packageName) { d.update { it.copy(iconPackPackage = pack.packageName) } }
            }
        }

        SettingsPage.REMOTE -> SettingsGroup(
            header = "Remote buttons",
            footer = "A launcher only sees the remote while it is on screen. Remapping buttons inside other apps needs an accessibility service, which this launcher doesn't use."
        ) {
            ToggleRow("Double-press Home: Recent Apps", p.doubleHomeRecents) { v -> d.update { it.copy(doubleHomeRecents = v) } }
            SettingsDivider()
            InfoRow("Home (single press)", "Home screen")
            SettingsDivider()
            InfoRow("Menu or hold OK on an app", "App options")
            SettingsDivider()
            InfoRow("Up on a Recent Apps card", "Close the app")
        }

        SettingsPage.DEFAULT_LAUNCHER -> {
            val isDefault = remember(d.state) { d.quickSettings.isDefaultLauncher() }
            SettingsGroup(footer = "Android shows its Home app chooser here. Pick MI CINEMATIC LAUNCHER and choose Always. The stock launcher stays installed as a fallback.") {
                InfoRow("Status", if (isDefault) "This launcher is your Home app" else "Not your Home app yet")
                SettingsDivider()
                NavRow("Choose Default Home App", subtitle = OPENS_TV, icon = Icons.Rounded.Home, iconColor = Color(0xFFFF9500)) { res(d.quickSettings.openDefaultHomeSelector()) }
                SettingsDivider()
                NavRow("Open the stock TV launcher", icon = Icons.Rounded.Tv, iconColor = Color(0xFF636366)) { res(d.quickSettings.launchStockTvLauncherRecovery()) }
            }
            SettingsGroup(
                header = "Mi TV (PatchWall) with a computer",
                footer = "Mi TVs often hide the Home chooser. Turn on Developer options and USB / network debugging, connect with ADB from a computer, and run the first command. The second stops PatchWall from taking Home back; the third undoes it. Nothing here runs on its own."
            ) {
                AdbLine("adb shell cmd package set-home-activity com.micinematic.tv.launcher/com.micinematic.launcher.MainActivity")
                SettingsDivider()
                AdbLine("adb shell pm disable-user --user 0 com.mitv.tvhome")
                SettingsDivider()
                AdbLine("adb shell pm enable com.mitv.tvhome")
            }
        }

        SettingsPage.SOUND -> SettingsGroup(footer = "Interface Sounds plays the TV's own click when you move or select in the launcher's settings.") {
            ToggleRow("Interface Sounds", p.interfaceSounds, icon = Icons.Rounded.VolumeUp, iconColor = Color(0xFFFF375F)) { v -> d.update { it.copy(interfaceSounds = v) } }
            SettingsDivider()
            NavRow("Sound Settings", subtitle = OPENS_TV, icon = Icons.Rounded.Speaker, iconColor = Color(0xFF8E8E93)) { res(d.quickSettings.openSoundSettings()) }
        }

        SettingsPage.HIDDEN_APPS -> {
            val hidden = d.installedApps.filter { it.packageName in p.hiddenPackages }
            SettingsGroup(footer = "Apps you have hidden from the home screen, ready to bring back. Hide an app by holding OK on it.") {
                if (hidden.isEmpty()) {
                    InfoRow("No apps are hidden", "")
                } else hidden.forEachIndexed { i, app ->
                    if (i > 0) SettingsDivider()
                    NavRow(app.displayLabel, value = "Show", chevron = false) {
                        d.update { it.copy(hiddenPackages = it.hiddenPackages - app.packageName) }
                    }
                }
            }
        }

        SettingsPage.KIDS -> KidsPage(d)

        SettingsPage.CLEAN -> {
            var info by remember { mutableStateOf(d.radio.deviceInfo()) }
            var ram by remember { mutableStateOf(d.quickSettings.ramInfo()) }
            SettingsGroup(header = "Memory and storage") {
                InfoRow("RAM", ram.label())
                SettingsDivider()
                InfoRow("Storage free", "${info.storageFree} of ${info.storageTotal}")
            }
            SettingsGroup(header = "Quick clean-up", footer = "Clean Up Memory frees the background memory of downloaded apps (Android doesn't let a launcher force-stop apps or switch off apps the TV came with).") {
                NavRow("Clean Up Memory", icon = Icons.Rounded.CleaningServices, iconColor = Color(0xFF34C759), chevron = false) {
                    scope.launch {
                        val freed = withContext(Dispatchers.IO) { d.radio.cleanMemory() }
                        ram = d.quickSettings.ramInfo()
                        d.message(if (freed > 8L * 1024 * 1024) "Freed ${RadioBridge.mb(freed)}" else "Memory is already tidy")
                    }
                }
                SettingsDivider()
                NavRow("Clear launcher icon cache", subtitle = "Icons are made again from the apps", icon = Icons.Rounded.DeleteSweep, iconColor = Color(0xFFFF9F0A), chevron = false) {
                    d.clearIconCache(); info = d.radio.deviceInfo(); d.message("Icon cache cleared")
                }
                SettingsDivider()
                NavRow("Storage Settings", subtitle = OPENS_TV, icon = Icons.Rounded.Storage, iconColor = Color(0xFF8E8E93)) { res(d.quickSettings.openStorageSettings()) }
                SettingsDivider()
                NavRow("Apps (uninstall or clear data)", subtitle = OPENS_TV, icon = Icons.Rounded.Apps, iconColor = Color(0xFF0A84FF)) { res(d.quickSettings.openAppsSettings()) }
            }
        }

        SettingsPage.TV_SETTINGS -> {
            val goTo = LocalGoToPage.current
            SettingsGroup(header = "TV settings", footer = "These open the TV's own settings screens. If one isn't available on this TV, you'll see a message.") {
                NavRow("All Settings", subtitle = OPENS_TV, icon = Icons.Rounded.Tv, iconColor = Color(0xFF636366)) { res(d.quickSettings.openAndroidSystemSettings()) }
                SettingsDivider()
                NavRow("Network & Internet", subtitle = OPENS_TV, icon = Icons.Rounded.Wifi, iconColor = Color(0xFF0A84FF)) { res(d.quickSettings.openWifiSettings()) }
                SettingsDivider()
                NavRow("Bluetooth & Remotes", subtitle = OPENS_TV, icon = Icons.Rounded.Bluetooth, iconColor = Color(0xFF0A84FF)) { res(d.quickSettings.openBluetoothSettings()) }
                SettingsDivider()
                NavRow("Display", subtitle = OPENS_TV, icon = Icons.Rounded.DisplaySettings, iconColor = Color(0xFF0A84FF)) { res(d.quickSettings.openDisplaySettings()) }
                SettingsDivider()
                NavRow("Sound", subtitle = OPENS_TV, icon = Icons.Rounded.VolumeUp, iconColor = Color(0xFFFF2D55)) { res(d.quickSettings.openSoundSettings()) }
                SettingsDivider()
                NavRow("Apps", subtitle = OPENS_TV, icon = Icons.Rounded.Apps, iconColor = Color(0xFF34C759)) { res(d.quickSettings.openAppsSettings()) }
                SettingsDivider()
                NavRow("Storage", subtitle = OPENS_TV, icon = Icons.Rounded.Storage, iconColor = Color(0xFF8E8E93)) { res(d.quickSettings.openStorageSettings()) }
                SettingsDivider()
                NavRow("Date & Time", subtitle = OPENS_TV, icon = Icons.Rounded.AccessTime, iconColor = Color(0xFF8E8E93)) { res(d.quickSettings.openDateSettings()) }
                SettingsDivider()
                NavRow("Language & Input", subtitle = OPENS_TV, icon = Icons.Rounded.Language, iconColor = Color(0xFF0A84FF)) { openIntent(Settings.ACTION_LOCALE_SETTINGS) }
                SettingsDivider()
                NavRow("Accessibility", subtitle = OPENS_TV, icon = Icons.Rounded.Accessibility, iconColor = Color(0xFF0A84FF)) { openIntent(Settings.ACTION_ACCESSIBILITY_SETTINGS) }
                SettingsDivider()
                NavRow("Developer Options", subtitle = OPENS_TV, icon = Icons.Rounded.DeveloperMode, iconColor = Color(0xFF636366)) { res(d.quickSettings.openDeveloperOptions()) }
                SettingsDivider()
                NavRow("About this TV", subtitle = OPENS_TV, icon = Icons.Rounded.Info, iconColor = Color(0xFF8E8E93)) { openIntent(Settings.ACTION_DEVICE_INFO_SETTINGS) }
            }
            SettingsGroup(header = "Launcher") {
                NavRow("Default Launcher", icon = Icons.Rounded.Home, iconColor = Color(0xFFFF9500)) { goTo(SettingsPage.DEFAULT_LAUNCHER) }
                SettingsDivider()
                NavRow("Recent Apps", icon = Icons.Rounded.ViewCarousel, iconColor = Color(0xFF34C759)) { goTo(SettingsPage.RECENTS) }
                SettingsDivider()
                NavRow("Open Recent Apps", icon = Icons.Rounded.History, iconColor = Color(0xFF34C759), onClick = d.openRecents)
            }
        }

        SettingsPage.ABOUT -> {
            val info = remember { d.radio.deviceInfo() }
            SettingsGroup(header = "Launcher") {
                InfoRow("Name", "MI CINEMATIC LAUNCHER")
                SettingsDivider()
                InfoRow("Version", d.versionName)
            }
            SettingsGroup(header = "This TV") {
                InfoRow("Model", info.model)
                SettingsDivider()
                InfoRow("Software", info.android)
                SettingsDivider()
                InfoRow("Memory", info.ramTotal)
                SettingsDivider()
                InfoRow("Storage", "${info.storageFree} free of ${info.storageTotal}")
                SettingsDivider()
                InfoRow("IP Address", info.ip)
                SettingsDivider()
                InfoRow("Up Time", info.uptime)
            }
            SettingsGroup(header = "Make it the Home app with ADB (Mi TV / PatchWall)", footer = "Run these from a computer with ADB connected to this TV. See Settings > Default Launcher.") {
                AdbLine("adb shell cmd package set-home-activity com.micinematic.tv.launcher/com.micinematic.launcher.MainActivity")
                SettingsDivider()
                AdbLine("adb shell pm disable-user --user 0 com.mitv.tvhome")
            }
        }
    }
}

private fun nearest(v: Int, options: List<Int>): Int = options.minByOrNull { kotlin.math.abs(it - v) } ?: v

private val AVATARS = listOf("", "🐯", "🐸", "🐙", "🐶", "🌸", "🐵", "🐻", "🐧", "🐝", "🦖", "🚀", "🔥", "🎮", "🦊", "❤️", "🌙", "⚽")

private val WIDGETS = listOf("WEATHER" to "Weather", "SUN_TIMES" to "Sun Times", "NOW_PLAYING" to "Now Playing")

@Composable
private fun EmojiChoice(e: String, selected: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(52.dp)
            .onFocusChanged { focused = it.isFocused }
            .clip(CircleShape)
            .background(if (focused) Color.White else if (selected) Color(0x6634C759) else Color(0x26FFFFFF))
            .border(if (selected) 2.dp else 0.dp, if (selected) Color(0xFF34C759) else Color.Transparent, CircleShape)
            .clickable(onClick = onClick)
    ) {
        if (e.isEmpty()) Text("Aa", color = if (focused) Color(0xFF111111) else Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        else Text(e, fontSize = 24.sp)
    }
}

// ------------------------------------------------------------------ Wi-Fi

@Composable
private fun WifiPage(d: SettingsDeps) {
    val host = LocalPaneHost.current
    val scope = rememberCoroutineScope()
    var on by remember { mutableStateOf(d.radio.isWifiOn()) }
    var ssid by remember { mutableStateOf(d.radio.connectedSsid()) }
    var networks by remember { mutableStateOf<List<WifiNetwork>>(emptyList()) }
    var scanning by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }
    val hasLoc = d.radio.hasLocationPermission()
    LaunchedEffect(tick, hasLoc) {
        while (true) {
            on = d.radio.isWifiOn()
            ssid = d.radio.connectedSsid()
            if (on && hasLoc) {
                if (!scanning) { scanning = true; d.radio.startWifiScan() }
                networks = withContext(Dispatchers.IO) { d.radio.scanResults() }
            }
            delay(4000)
            scanning = false
        }
    }
    fun join(net: WifiNetwork, password: String) {
        if (d.radio.connect(net, password)) {
            d.message("Joining ${net.ssid}…")
            scope.launch { delay(3000); tick++ }
        } else {
            d.message(if (!d.radio.wifiToggleAllowed) "Android 10 only lets the TV's own Wi-Fi screen join networks. Opening it…" else "Couldn't join ${net.ssid}. Opening Wi-Fi settings…")
            d.quickSettings.openWifiSettings()
        }
    }
    SettingsGroup(footer = if (d.radio.wifiToggleAllowed) null else "This TV runs Android 10 or newer, which doesn't let apps switch Wi-Fi or join networks. Those rows open the TV's own Wi-Fi screen.") {
        ToggleRow("Wi-Fi", on, icon = Icons.Rounded.Wifi, iconColor = Color(0xFF0A84FF)) { v ->
            if (d.radio.setWifiOn(v)) {
                d.message(if (v) "Turning Wi-Fi on…" else "Turning Wi-Fi off…")
                scope.launch { delay(800); tick++ }
            } else {
                d.message("This TV doesn't let apps switch Wi-Fi. Opening Wi-Fi settings…")
                d.quickSettings.openWifiSettings()
            }
        }
        if (on && ssid != null) {
            SettingsDivider()
            NavRow(ssid!!, value = "Connected", icon = Icons.Rounded.Check, iconColor = Color(0xFF34C759), subtitle = "Signal ${"●".repeat(d.radio.signalLevel().coerceAtLeast(1))}") {
                d.quickSettings.openWifiSettings()
            }
        }
    }
    if (on) {
        SettingsGroup(header = "Available Networks", footer = "OK joins a network; locked networks ask for the password.") {
            when {
                !hasLoc -> NavRow("Allow Location to see networks", subtitle = "Android needs it to list Wi-Fi networks", icon = Icons.Rounded.LocationOn, iconColor = Color(0xFF0A84FF), onClick = d.requestLocationPermission)
                !d.radio.locationServicesOn() -> InfoRow("Location is off on this TV", "Turn it on in TV settings")
                networks.isEmpty() -> InfoRow("Searching…", "")
                else -> networks.filter { it.ssid != ssid }.take(20).forEachIndexed { i, net ->
                    if (i > 0) SettingsDivider()
                    NavRow(
                        net.ssid,
                        value = if (d.radio.isSaved(net.ssid)) "Saved" else net.band,
                        icon = when (net.level) { 0, 1 -> Icons.Rounded.NetworkWifi1Bar; 2 -> Icons.Rounded.NetworkWifi2Bar; 3 -> Icons.Rounded.NetworkWifi3Bar; else -> Icons.Rounded.Wifi },
                        iconColor = Color(0xFF0A84FF),
                        subtitle = net.security,
                        chevron = false,
                        trailing = { f -> if (net.secured) Icon(Icons.Rounded.Lock, null, tint = if (f) RowFocusSub else RowSub, modifier = Modifier.size(14.dp)) }
                    ) {
                        if (!net.secured || d.radio.isSaved(net.ssid)) join(net, "")
                        else host.show(Pane.Keyboard("Password for “${net.ssid}”", "", true) { pw -> join(net, pw) })
                    }
                }
            }
        }
    }
    SettingsGroup {
        NavRow("Wi-Fi Settings", subtitle = OPENS_TV, icon = Icons.Rounded.Settings, iconColor = Color(0xFF8E8E93)) { d.quickSettings.openWifiSettings() }
    }
}

// ------------------------------------------------------------------ Bluetooth

@Composable
private fun BluetoothPage(d: SettingsDeps) {
    val scope = rememberCoroutineScope()
    var on by remember { mutableStateOf(d.radio.isBtOn()) }
    var bonded by remember { mutableStateOf<List<BtDevice>>(emptyList()) }
    var found by remember { mutableStateOf<List<BtDevice>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(tick) {
        while (true) {
            on = d.radio.isBtOn()
            bonded = withContext(Dispatchers.IO) { d.radio.bondedDevices() }
            delay(2500)
        }
    }
    DisposableEffect(searching) {
        if (!searching) return@DisposableEffect onDispose { }
        val stop = d.radio.listenForDevices(
            onFound = { dev -> if (!dev.bonded && found.none { it.address == dev.address }) found = found + dev },
            onFinished = { searching = false }
        )
        if (!d.radio.startDiscovery()) { searching = false; d.message("Couldn't search. Opening Bluetooth settings…"); d.quickSettings.openBluetoothSettings() }
        onDispose { stop(); d.radio.stopDiscovery() }
    }
    SettingsGroup {
        ToggleRow("Bluetooth", on, icon = Icons.Rounded.Bluetooth, iconColor = Color(0xFF0A84FF)) { v ->
            if (d.radio.setBtOn(v)) {
                d.message(if (v) "Turning Bluetooth on…" else "Turning Bluetooth off…")
                scope.launch { delay(1200); tick++ }
            } else {
                d.message("This TV didn't allow it. Opening Bluetooth settings…")
                d.quickSettings.openBluetoothSettings()
            }
        }
    }
    if (on) {
        SettingsGroup(header = "My Devices", footer = "OK on a device offers to forget it.") {
            if (bonded.isEmpty()) InfoRow("No paired devices", "")
            bonded.forEachIndexed { i, dev ->
                if (i > 0) SettingsDivider()
                NavRow(dev.name, value = if (dev.connected) "Connected" else "Not connected", subtitle = dev.kind, icon = btIcon(dev.kind), iconColor = Color(0xFF0A84FF), chevron = false) {
                    if (d.radio.unpair(dev.address)) { d.message("Forgot ${dev.name}"); tick++ }
                    else { d.message("Forget it in the TV's Bluetooth settings"); d.quickSettings.openBluetoothSettings() }
                }
            }
        }
        SettingsGroup(header = "Other Devices", footer = "Put the speaker, headphones or controller in pairing mode first. Android needs Location to search.") {
            if (!d.radio.hasLocationPermission()) {
                NavRow("Allow Location to search", icon = Icons.Rounded.LocationOn, iconColor = Color(0xFF0A84FF), onClick = d.requestLocationPermission)
            } else {
                NavRow(if (searching) "Searching…" else "Find Devices", icon = Icons.Rounded.Search, iconColor = Color(0xFF0A84FF), chevron = false) {
                    found = emptyList(); searching = false; scope.launch { delay(100); searching = true }
                }
                found.forEach { dev ->
                    SettingsDivider()
                    NavRow(dev.name, value = "Pair", subtitle = dev.kind, icon = btIcon(dev.kind), iconColor = Color(0xFF8E8E93), chevron = false) {
                        if (d.radio.pair(dev.address)) d.message("Pairing with ${dev.name}… confirm on the TV if asked")
                        else { d.message("Pair it in the TV's Bluetooth settings"); d.quickSettings.openBluetoothSettings() }
                    }
                }
            }
        }
    }
    SettingsGroup {
        NavRow("Bluetooth Settings", subtitle = OPENS_TV, icon = Icons.Rounded.Settings, iconColor = Color(0xFF8E8E93)) { d.quickSettings.openBluetoothSettings() }
    }
}

private fun btIcon(kind: String): ImageVector = when (kind) {
    "Audio" -> Icons.Rounded.Headphones
    "Remote / keyboard" -> Icons.Rounded.SettingsRemote
    "Phone" -> Icons.Rounded.PhoneAndroid
    "Computer" -> Icons.Rounded.Computer
    else -> Icons.Rounded.Bluetooth
}

// ------------------------------------------------------------------ weather

@Composable
private fun WeatherGroup(d: SettingsDeps) {
    val p = d.profile
    val host = LocalPaneHost.current
    val scope = rememberCoroutineScope()
    var results by remember { mutableStateOf<List<PlaceResult>?>(null) }
    var busy by remember { mutableStateOf(false) }
    SettingsGroup(header = "Weather", footer = "Free weather from Open-Meteo. Nothing is fetched until you choose a place. Updated every 30 minutes.") {
        ToggleRow("Weather in Status Bar", p.statusShowWeather, icon = Icons.Rounded.WbSunny, iconColor = Color(0xFFFF9F0A)) { v -> d.update { it.copy(statusShowWeather = v) } }
        SettingsDivider()
        NavRow("Weather Place", value = p.weatherPlace.ifBlank { "Not set" }, icon = Icons.Rounded.LocationOn, iconColor = Color(0xFF0A84FF)) {
            host.show(Pane.Keyboard("City, town or area", "", false) { q ->
                if (q.isBlank()) return@Keyboard
                busy = true
                scope.launch {
                    d.searchPlaces(q).onSuccess { results = it; if (it.isEmpty()) d.message("Couldn't find $q. Check the spelling or try a nearby city.") }
                        .onFailure { d.message("Couldn't reach the weather service") }
                    busy = false
                }
            })
        }
        if (busy) { SettingsDivider(); InfoRow("Searching…", "") }
        results?.takeIf { it.isNotEmpty() }?.forEach { r ->
            SettingsDivider()
            NavRow(r.name, subtitle = r.detail, value = "Choose", chevron = false) {
                d.update { it.copy(weatherPlace = r.name, weatherLat = r.lat, weatherLon = r.lon) }
                results = null
                scope.launch { delay(300); d.refreshWeather() }
            }
        }
        SettingsDivider()
        ChoiceRow("Temperature Unit", listOf(false to "Celsius (°C)", true to "Fahrenheit (°F)"), p.weatherFahrenheit) { v -> d.update { it.copy(weatherFahrenheit = v) } }
        d.weather?.let { w ->
            SettingsDivider()
            NavRow(
                "Now: ${w.temp(p.weatherFahrenheit)} ${w.summary}",
                subtitle = "H ${w.high(p.weatherFahrenheit)}  L ${w.low(p.weatherFahrenheit)} · Sunrise ${w.sunrise12()} · Sunset ${w.sunset12()}",
                value = "Refresh", chevron = false, onClick = d.refreshWeather
            )
        }
    }
}

// ------------------------------------------------------------------ kids mode

@Composable
private fun KidsPage(d: SettingsDeps) {
    val p = d.profile
    val host = LocalPaneHost.current
    SettingsGroup(footer = "In Kids Mode, Home shows only the apps you allow, and Settings, Control Center and app options need the parent PIN. A launcher can't stop apps that are opened another way, so keep the TV's own parental controls for that.") {
        ToggleRow("Kids Mode", p.kidsMode, icon = Icons.Rounded.ChildCare, iconColor = Color(0xFFFFCC00)) { v ->
            if (v) {
                if (p.kidsPin.length != 4) {
                    host.show(Pane.Pin("Choose a parent PIN", "4 digits") { pin -> d.update { it.copy(kidsPin = pin, kidsMode = true) } })
                } else d.update { it.copy(kidsMode = true) }
            } else d.update { it.copy(kidsMode = false) }
        }
        SettingsDivider()
        NavRow("Parent PIN", value = if (p.kidsPin.length == 4) "Set" else "Not set", icon = Icons.Rounded.Pin, iconColor = Color(0xFF8E8E93)) {
            host.show(Pane.Pin("New parent PIN", "4 digits") { pin -> d.update { it.copy(kidsPin = pin) } })
        }
    }
    SettingsGroup(header = "Allowed apps (${p.kidsAllowed.size})") {
        d.installedApps.forEachIndexed { i, app ->
            if (i > 0) SettingsDivider()
            CheckRow(app.displayLabel, selected = app.packageName in p.kidsAllowed) {
                d.update { it.copy(kidsAllowed = if (app.packageName in it.kidsAllowed) it.kidsAllowed - app.packageName else it.kidsAllowed + app.packageName) }
            }
        }
    }
}

// ------------------------------------------------------------------ wallpaper

@Composable
private fun AdbLine(cmd: String) {
    Text(
        cmd, color = Color(0xFFE5E7EB), fontSize = 11.sp, lineHeight = 15.sp,
        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
    )
}

private fun modeFor(wp: LocalWallpaperEntry): String = when (wp.collection) {
    WallpaperCollection.ONLINE -> "ONLINE"
    WallpaperCollection.EMOJI -> "EMOJI"
    WallpaperCollection.GRADIENT -> "GRADIENT"
    else -> "SAVED"
}

@Composable
private fun WallpaperPage(d: SettingsDeps) {
    val p = d.profile
    val host = LocalPaneHost.current
    var emojiColours by remember { mutableIntStateOf(0) }
    HomePreview(d)
    SettingsGroup(
        header = "Wallpaper Type",
        footer = "The wallpaper button on the Dynamic Island (and in Control Center) gets a new one of this type in one press."
    ) {
        ChoiceRow(
            "Wallpaper Type",
            listOf("ONLINE" to "Online Wallpapers", "EMOJI" to "Emoji Wallpapers", "GRADIENT" to "Gradient & Colour", "SAVED" to "My Pictures"),
            p.wallpaperMode, icon = Icons.Rounded.Wallpaper, iconColor = Color(0xFF32ADE6)
        ) { v -> d.update { it.copy(wallpaperMode = v) } }
        SettingsDivider()
        NavRow(
            if (d.wallpaperBusy) "Finding a new wallpaper…" else "New Wallpaper Now",
            icon = Icons.Rounded.Refresh, iconColor = Color(0xFF34C759), chevron = false, onClick = d.newWallpaper
        )
        SettingsDivider()
        ChoiceRow(
            "Change Automatically",
            listOf(0L to "Off", 1L to "Every hour", 3L to "Every 3 hours", 6L to "Every 6 hours", 12L to "Every 12 hours", 24L to "Daily"),
            p.rotationHours, icon = Icons.Rounded.Schedule, iconColor = Color(0xFFFF9F0A)
        ) { v -> d.update { it.copy(rotationHours = v) }; d.scheduleRotation(v) }
    }

    val source = com.micinematic.launcher.data.OnlineSource.of(p.wallpaperSource)
    SettingsGroup(
        header = "Online Wallpapers",
        footer = "Free sources that need no account. Pictures are 1920×1080 or larger and are saved on this TV (the newest 12 are kept). Pinterest and Google trending pictures have no free public way to fetch them, so they aren't offered."
    ) {
        NavRow(
            "Topic", value = p.wallpaperTopic.ifBlank { "Best pictures" },
            subtitle = if (source.usesTopic) "e.g. doomsday, mountains, anime, space" else "${source.label} doesn't use topics",
            icon = Icons.Rounded.Search, iconColor = Color(0xFF0A84FF)
        ) {
            host.show(Pane.Keyboard("Wallpaper topic", p.wallpaperTopic, false, onDone = { v ->
                d.update { it.copy(wallpaperTopic = v.trim(), wallpaperMode = "ONLINE") }
                d.message(if (v.isBlank()) "Topic cleared" else "Topic set to “${v.trim()}”. Getting a matching wallpaper…")
                d.newWallpaper()
            }))
        }
        SettingsDivider()
        ChoiceRow("Picture Quality", listOf("HD" to "Full HD (1920×1080+)", "4K" to "4K when available"), p.wallpaperQuality) { v -> d.update { it.copy(wallpaperQuality = v) } }
        com.micinematic.launcher.data.OnlineSource.entries.forEach { src ->
            SettingsDivider()
            CheckRow(src.label, selected = src == source, subtitle = src.note) {
                d.update { it.copy(wallpaperSource = src.name, wallpaperMode = "ONLINE") }
            }
        }
        SettingsDivider()
        NavRow("Clear Downloaded Wallpapers", icon = Icons.Rounded.DeleteSweep, iconColor = Color(0xFFFF453A), chevron = false, onClick = d.clearOnlineWallpapers)
    }

    SettingsGroup(header = "Emoji Wallpapers", footer = "Made on the TV at full resolution: your emoji repeated across the whole screen on a colour gradient.") {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(12.dp)) {
            items(EmojiWallpaperSpec.PRESETS, key = { it.toUri() }) { spec ->
                val selected = d.state.wallpapers.firstOrNull { it.id == p.activeWallpaperId }?.uriString == spec.toUri()
                EmojiThumb(spec, selected) { d.addEmojiWallpaper(spec); d.update { it.copy(wallpaperMode = "EMOJI") } }
            }
        }
        SettingsDivider()
        val colours = EmojiWallpaperSpec.COLOURS
        ChoiceRow("Custom Emoji Colour", colours.indices.map { it to listOf("Sky", "Sunshine", "Mint", "Blossom", "Night", "Ember", "Midnight", "Stone")[it] }, emojiColours) { emojiColours = it }
        SettingsDivider()
        NavRow("Type an Emoji", subtitle = "One or more emoji, e.g. ❤️ or 🦊🐼", icon = Icons.Rounded.EmojiEmotions, iconColor = Color(0xFFFFCC00)) {
            host.show(Pane.Keyboard("Type an emoji", "", false, emoji = true, onDone = { v ->
                val e = v.trim()
                if (e.isNotEmpty()) {
                    val (top, bottom) = colours[emojiColours]
                    d.addEmojiWallpaper(EmojiWallpaperSpec(e.take(24), top, bottom, "Custom"))
                    d.update { it.copy(wallpaperMode = "EMOJI") }
                }
            }))
        }
    }

    val gradients = d.state.wallpapers.filter { it.collection == WallpaperCollection.GRADIENT }
    if (gradients.isNotEmpty()) SettingsGroup(header = "Gradient & Colour") {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(12.dp)) {
            items(gradients, key = { it.id }) { wp ->
                WallpaperThumb(wp, wp.id == p.activeWallpaperId) { d.applyWallpaper(wp.id); d.update { it.copy(wallpaperMode = "GRADIENT") } }
            }
        }
    }

    SettingsGroup(header = "My Pictures") {
        NavRow("Photos on this TV", subtitle = "Pictures, Download, DCIM or a USB drive", icon = Icons.Rounded.Image, iconColor = Color(0xFF34C759), onClick = d.openTvGalleryPicker)
        SettingsDivider()
        NavRow("Android file picker", icon = Icons.Rounded.Folder, iconColor = Color(0xFF0A84FF), onClick = d.openSystemFilePicker)
    }
    SettingsGroup(header = "Your Wallpapers (${d.state.wallpapers.size})", footer = "OK applies. Wallpapers load at the TV's full resolution.") {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(12.dp)) {
            items(d.state.wallpapers, key = { it.id }) { wp ->
                WallpaperThumb(wp, wp.id == p.activeWallpaperId) { d.applyWallpaper(wp.id); d.update { it.copy(wallpaperMode = modeFor(wp)) } }
            }
        }
    }
    val removable = d.state.wallpapers.filter { !it.id.startsWith("gen_") }
    if (removable.isNotEmpty()) {
        SettingsGroup(header = "Remove") {
            removable.forEachIndexed { i, wp ->
                if (i > 0) SettingsDivider()
                NavRow(wp.title, value = "OK removes", chevron = false) { d.removeWallpaper(wp.id) }
            }
        }
    }
}

// ------------------------------------------------------------------ live Home preview

@Composable
private fun HomePreview(d: SettingsDeps) {
    val p = d.profile
    val favorites = remember(d.installedApps, p.favoritePackages, p.hiddenPackages) {
        val map = d.installedApps.associateBy { it.packageName }
        p.favoritePackages.mapNotNull { map[it] }.filter { it.packageName !in p.hiddenPackages }
            .ifEmpty { d.installedApps.filter { it.packageName !in p.hiddenPackages }.take(6) }
    }
    val cols = p.appsPerRow.coerceIn(4, 8)
    val dockIcons = favorites.take(cols)
    val previewW = 400.dp
    val scale = 400f / 960f
    val tileW = minOf(p.tileWidthDp.dp * scale, (previewW - 30.dp - 6.dp * (cols - 1)) / cols)
    val corner = tileCorner(p.tileCornerIndex, tileW)
    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier.width(previewW).height(225.dp).clip(RoundedCornerShape(16.dp))
                .border(1.dp, Color(0x40FFFFFF), RoundedCornerShape(16.dp))
        ) {
            d.wallpaperFull?.let {
                Image(it, null, contentScale = ContentScale.Crop, filterQuality = FilterQuality.Medium, modifier = Modifier.fillMaxSize())
            } ?: Box(Modifier.fillMaxSize().background(Color(0xFF1F2937)))
            if (p.statusBarVisible) {
                Box(
                    Modifier.align(Alignment.TopEnd).padding(8.dp)
                        .size(width = (46 * p.statusBarScale).dp, height = (13 * p.statusBarScale).dp)
                        .liquidGlass(RoundedCornerShape(50), outline = 0.6.dp)
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .liquidGlass(RoundedCornerShape(corner + 5.dp), outline = if (p.dockOutline) (0.6f + 0.4f * p.outlineWidthIndex).dp else 0.dp)
                        .padding(horizontal = 7.dp, vertical = 6.dp)
                ) {
                    dockIcons.forEach { app ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            AppTileArt(app, tileW, corner)
                            if (false) {
                                val tile = rememberAppTile(app)
                                Spacer(Modifier.height(3.dp))
                                Box(Modifier.width(tileW * 0.42f).height(2.dp).clip(RoundedCornerShape(1.dp))
                                    .background(tile?.let { Color(it.accentArgb) } ?: Color(app.dominantColorHex)))
                            }
                        }
                    }
                }
                if (p.homeShowAllApps) {
                    Spacer(Modifier.height((p.rowGapDp * scale).dp + 4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        favorites.drop(cols).take(cols).ifEmpty { d.installedApps.drop(cols).take(cols) }.forEach { AppTileArt(it, tileW, corner) }
                    }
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
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            repeat(3) { r ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(start = if (r % 2 == 1) 10.dp else 0.dp)) {
                    repeat(5) { Text(spec.emoji, fontSize = 11.sp) }
                }
            }
        }
    }
}

@Composable
private fun WallpaperThumb(wp: LocalWallpaperEntry, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(150.dp)) {
        Box(
            modifier = Modifier.size(width = 150.dp, height = 84.dp)
                .tvFocusable(shape = shape, focusScale = 1.08f, onClick = onClick)
                .clip(shape)
                .then(if (selected) Modifier.border(2.dp, Color(0xFF34C759), shape) else Modifier)
        ) {
            val emoji = EmojiWallpaperSpec.parse(wp.uriString)
            val grad = com.micinematic.launcher.data.GradientWallpaperSpec.parse(wp.uriString)
            if (emoji != null) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()
                    .background(Brush.linearGradient(listOf(Color(emoji.topArgb), Color(emoji.bottomArgb))))) {
                    Text(emoji.emoji.repeat(3), fontSize = 16.sp, maxLines = 1)
                }
            } else if (grad != null) {
                Box(Modifier.fillMaxSize().background(Brush.linearGradient(grad.colors.map { Color(it) })))
            } else {
                AsyncImage(model = wp.uriString, contentDescription = wp.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
        }
        Text(wp.title, color = RowSub, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
    }
}
