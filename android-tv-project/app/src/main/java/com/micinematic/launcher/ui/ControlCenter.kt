package com.micinematic.launcher.ui

import android.content.Context
import android.media.AudioManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.micinematic.launcher.data.CcTileConfig
import com.micinematic.launcher.data.LauncherProfileConfig
import com.micinematic.launcher.data.defaultCcTiles
import com.micinematic.launcher.system.QuickSettingsBridge
import com.micinematic.launcher.system.RadioBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Every tile Control Center can show. Sizes: SMALL (round), MEDIUM (pill), LARGE (square), WIDE (slider). */
enum class CcTile(val label: String, val icon: ImageVector, val wideOnly: Boolean = false) {
    WIFI("Wi-Fi", Icons.Rounded.Wifi),
    BLUETOOTH("Bluetooth", Icons.Rounded.Bluetooth),
    SETTINGS("Settings", Icons.Rounded.Settings),
    WALLPAPER("Wallpaper", Icons.Rounded.Wallpaper),
    RECENTS("Recents", Icons.Rounded.ViewCarousel),
    CAST("Cast", Icons.Rounded.Cast),
    VOLUME("Volume", Icons.Rounded.VolumeUp, wideOnly = true),
    STANDBY("StandBy", Icons.Rounded.Bedtime),
    DARK_MODE("Dark Mode", Icons.Rounded.DarkMode),
    MUTE("Mute", Icons.Rounded.VolumeOff),
    CLEAN("Clean Up", Icons.Rounded.CleaningServices),
    WEATHER("Weather", Icons.Rounded.WbSunny),
    SEARCH("Search", Icons.Rounded.Search),
    SYS_ALL("TV Settings", Icons.Rounded.Tv),
    SYS_BT("Bluetooth Settings", Icons.Rounded.SettingsBluetooth),
    SYS_SOUND("Sound Settings", Icons.Rounded.Speaker),
    SYS_DISPLAY("Display Settings", Icons.Rounded.DisplaySettings),
    SYS_NETWORK("Network", Icons.Rounded.NetworkCheck),
    SYS_STORAGE("Storage", Icons.Rounded.Storage),
    SYS_DATE("Date & Time", Icons.Rounded.AccessTime),
    SYS_DEV("Developer Options", Icons.Rounded.DeveloperMode),
    SYS_APPS("Apps", Icons.Rounded.Apps),
    SYS_HOME("Default Home App", Icons.Rounded.Home);

    companion object { fun of(id: String) = entries.firstOrNull { it.name == id } }
}

private data class URect(val x: Float, val y: Float, val w: Float, val h: Float) {
    val r get() = x + w
    val b get() = y + h
    val cx get() = x + w / 2
    val cy get() = y + h / 2
}

/** Next item in a direction by geometry: nearest in that direction, preferring good alignment. */
private fun <K> spatialNext(rects: Map<K, URect>, from: K, dir: Dpad): K? {
    val c = rects[from] ?: return rects.keys.firstOrNull()
    var best: K? = null
    var bestScore = Float.MAX_VALUE
    for ((k, r) in rects) {
        if (k == from) continue
        val (gap, off) = when (dir) {
            Dpad.RIGHT -> (r.x - c.r) to kotlin.math.abs(r.cy - c.cy)
            Dpad.LEFT -> (c.x - r.r) to kotlin.math.abs(r.cy - c.cy)
            Dpad.DOWN -> (r.y - c.b) to kotlin.math.abs(r.cx - c.cx)
            Dpad.UP -> (c.y - r.b) to kotlin.math.abs(r.cx - c.cx)
        }
        if (gap < -0.01f) continue
        val score = gap * 2f + off
        if (score < bestScore) { bestScore = score; best = k }
    }
    return best
}

private fun sizesFor(t: CcTile) = if (t.wideOnly) listOf("WIDE") else listOf("SMALL", "MEDIUM", "LARGE")

private fun unitSize(size: String): Pair<Int, Int> = when (size) {
    "SMALL" -> 1 to 1
    "LARGE" -> 2 to 2
    "WIDE" -> 4 to 1
    else -> 2 to 1
}

/** Packs tiles into a 4-unit-wide grid, in order, each at the first place it fits. */
private fun pack(tiles: List<CcTileConfig>): List<URect> {
    val occ = mutableListOf<BooleanArray>()
    fun free(x: Int, y: Int, w: Int, h: Int): Boolean {
        for (yy in y until y + h) {
            while (occ.size <= yy) occ += BooleanArray(4)
            for (xx in x until x + w) if (occ[yy][xx]) return false
        }
        return true
    }
    return tiles.map { t ->
        val (w, h) = unitSize(t.size)
        var y = 0
        var placed: URect? = null
        while (placed == null) {
            for (x in 0..(4 - w)) if (free(x, y, w, h)) {
                for (yy in y until y + h) for (xx in x until x + w) occ[yy][xx] = true
                placed = URect(x.toFloat(), y.toFloat(), w.toFloat(), h.toFloat()); break
            }
            y++
        }
        placed!!
    }
}

/**
 * Control Center like the reference: a glass column at the top right with a 12-hour clock,
 * then tiles in a 4-unit grid. "Edit Tiles": Size (OK changes a tile small → medium → big),
 * Remove (OK removes), hold OK to pick a tile up and move it with the D-pad, + adds tiles,
 * Reset, Done. Focus never leaves the panel; Back closes it.
 */
@Composable
fun ControlCenterPanel(
    profile: LauncherProfileConfig,
    time: String,
    quickSettings: QuickSettingsBridge,
    radio: RadioBridge,
    onOpenLauncherSettings: () -> Unit,
    onOpenWifiPage: () -> Unit,
    onOpenBluetoothPage: () -> Unit,
    onNewWallpaper: () -> Unit,
    onOpenRecents: () -> Unit,
    onStartStandby: () -> Unit,
    onOpenWeather: () -> Unit,
    onOpenSearch: () -> Unit,
    onToggleDark: () -> Unit,
    onSaveTiles: (List<CcTileConfig>) -> Unit,
    onMessage: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val audio = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVol = remember { audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var vol by remember { mutableIntStateOf(audio.getStreamVolume(AudioManager.STREAM_MUSIC)) }
    var wifiOn by remember { mutableStateOf(false) }
    var ssid by remember { mutableStateOf<String?>(null) }
    var btOn by remember { mutableStateOf(false) }
    var btDevice by remember { mutableStateOf<String?>(null) }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(tick) {
        while (true) {
            withContext(Dispatchers.IO) {
                val w = radio.isWifiOn(); val s = radio.connectedSsid(); val b = radio.isBtOn(); val d = radio.connectedDeviceName()
                withContext(Dispatchers.Main) { wifiOn = w; ssid = s; btOn = b; btDevice = d }
            }
            vol = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            delay(2000)
        }
    }

    // Tiles being edited live here until Done (saved on every change too).
    var tiles by remember { mutableStateOf(profile.ccTiles.filter { CcTile.of(it.id) != null }) }
    var editing by remember { mutableStateOf(false) }
    var editAction by remember { mutableStateOf("SIZE") }
    var moving by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    var addIndex by remember { mutableIntStateOf(0) }
    var focus by remember { mutableStateOf("tile:0") }
    fun save(t: List<CcTileConfig>) { tiles = t; onSaveTiles(t) }

    val rects = remember(tiles) { pack(tiles) }
    val gridRows = (rects.maxOfOrNull { it.b } ?: 0f)
    val barButtons = if (editing) listOf("SIZE", "REMOVE", "ADD", "RESET", "DONE") else listOf("EDIT")
    val nav: Map<String, URect> = remember(rects, barButtons) {
        buildMap {
            put("settings", URect(3f, -1.2f, 1f, 1f))
            rects.forEachIndexed { i, r -> put("tile:$i", r) }
            barButtons.forEachIndexed { i, b -> put("bar:$b", URect(i * 4f / barButtons.size, gridRows + 0.2f, 4f / barButtons.size, 0.7f)) }
        }
    }
    if (focus !in nav) focus = nav.keys.firstOrNull { it.startsWith("tile:") } ?: "bar:EDIT"

    fun go(r: Result<Unit>) { r.onFailure { onMessage(it.message ?: "Not available on this TV") } }

    fun activate(t: CcTile) {
        when (t) {
            CcTile.WIFI -> {
                if (!radio.hasWifi) { onMessage("This TV has no Wi-Fi"); return }
                if (radio.setWifiOn(!wifiOn)) { onMessage(if (wifiOn) "Turning Wi-Fi off…" else "Turning Wi-Fi on…"); scope.launch { delay(800); tick++ } }
                else { onMessage("Android 10 doesn't let apps switch Wi-Fi. Opening Wi-Fi settings…"); go(quickSettings.openWifiSettings()) }
            }
            CcTile.BLUETOOTH -> {
                if (!radio.hasBluetooth) { onMessage("This TV has no Bluetooth"); return }
                if (radio.setBtOn(!btOn)) { onMessage(if (btOn) "Turning Bluetooth off…" else "Turning Bluetooth on…"); scope.launch { delay(900); tick++ } }
                else { onMessage("This TV didn't allow it. Opening Bluetooth settings…"); go(quickSettings.openBluetoothSettings()) }
            }
            CcTile.SETTINGS -> onOpenLauncherSettings()
            CcTile.WALLPAPER -> onNewWallpaper()
            CcTile.RECENTS -> onOpenRecents()
            CcTile.CAST -> go(quickSettings.openCastSettings())
            CcTile.VOLUME -> {
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, 0)
                vol = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            }
            CcTile.STANDBY -> onStartStandby()
            CcTile.DARK_MODE -> onToggleDark()
            CcTile.MUTE -> {
                val muted = vol == 0
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, if (muted) AudioManager.ADJUST_UNMUTE else AudioManager.ADJUST_MUTE, 0)
                vol = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            }
            CcTile.CLEAN -> scope.launch {
                val freed = withContext(Dispatchers.IO) { radio.cleanMemory() }
                onMessage(if (freed > 8L * 1024 * 1024) "Freed ${RadioBridge.mb(freed)} of memory" else "Memory is already tidy")
            }
            CcTile.WEATHER -> onOpenWeather()
            CcTile.SEARCH -> onOpenSearch()
            CcTile.SYS_ALL -> go(quickSettings.openAndroidSystemSettings())
            CcTile.SYS_BT -> go(quickSettings.openBluetoothSettings())
            CcTile.SYS_SOUND -> go(quickSettings.openSoundSettings())
            CcTile.SYS_DISPLAY -> go(quickSettings.openDisplaySettings())
            CcTile.SYS_NETWORK -> go(quickSettings.openWifiSettings())
            CcTile.SYS_STORAGE -> go(quickSettings.openStorageSettings())
            CcTile.SYS_DATE -> go(quickSettings.openDateSettings())
            CcTile.SYS_DEV -> go(quickSettings.openDeveloperOptions())
            CcTile.SYS_APPS -> go(quickSettings.openAppsSettings())
            CcTile.SYS_HOME -> go(quickSettings.openDefaultHomeSelector())
        }
    }

    val addable = remember(tiles) { CcTile.entries.filter { t -> tiles.none { it.id == t.name } } }
    val ok = remember { OkPressDetector(scope) }
    val req = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(60); runCatching { req.requestFocus() } }

    fun onOk() {
        if (adding) {
            addable.getOrNull(addIndex)?.let { t ->
                save(tiles + CcTileConfig(t.name, if (t.wideOnly) "WIDE" else "MEDIUM"))
                focus = "tile:${tiles.size - 1}"
            }
            adding = false
            return
        }
        when {
            focus == "settings" -> onOpenLauncherSettings()
            focus.startsWith("bar:") -> when (focus.removePrefix("bar:")) {
                "EDIT" -> { editing = true; editAction = "SIZE"; focus = "tile:0" }
                "SIZE" -> editAction = "SIZE"
                "REMOVE" -> editAction = "REMOVE"
                "ADD" -> { if (addable.isEmpty()) onMessage("Every tile is already in Control Center") else { adding = true; addIndex = 0 } }
                "RESET" -> { save(defaultCcTiles()); focus = "tile:0"; onMessage("Tiles reset") }
                "DONE" -> { editing = false; moving = false; focus = "bar:EDIT" }
            }
            focus.startsWith("tile:") -> {
                val i = focus.removePrefix("tile:").toInt()
                val cfg = tiles.getOrNull(i) ?: return
                val t = CcTile.of(cfg.id) ?: return
                if (moving) { moving = false; return }
                if (!editing) { activate(t); return }
                if (editAction == "REMOVE") {
                    save(tiles.filterIndexed { j, _ -> j != i })
                    focus = "tile:${(i).coerceAtMost(tiles.size - 1).coerceAtLeast(0)}"
                } else {
                    val opts = sizesFor(t)
                    val next = opts[(opts.indexOf(cfg.size).coerceAtLeast(0) + 1) % opts.size]
                    save(tiles.mapIndexed { j, c -> if (j == i) c.copy(size = next) else c })
                }
            }
        }
    }

    fun onLong() {
        if (adding || !focus.startsWith("tile:")) return
        val i = focus.removePrefix("tile:").toInt()
        val t = tiles.getOrNull(i)?.let { CcTile.of(it.id) } ?: return
        when {
            editing -> moving = !moving
            t == CcTile.WIFI -> onOpenWifiPage()
            t == CcTile.BLUETOOTH -> onOpenBluetoothPage()
            else -> { editing = true; editAction = "SIZE" }
        }
    }

    fun onDpad(d: Dpad) {
        if (adding) {
            when (d) {
                Dpad.UP -> addIndex = (addIndex - 1).coerceAtLeast(0)
                Dpad.DOWN -> addIndex = (addIndex + 1).coerceAtMost((addable.size - 1).coerceAtLeast(0))
                else -> Unit
            }
            return
        }
        val cur = focus
        if (moving && cur.startsWith("tile:")) {
            val i = cur.removePrefix("tile:").toInt()
            val j = (if (d == Dpad.LEFT || d == Dpad.UP) i - 1 else i + 1).coerceIn(0, tiles.size - 1)
            if (j != i) {
                val list = tiles.toMutableList(); val x = list.removeAt(i); list.add(j, x)
                save(list); focus = "tile:$j"
            }
            return
        }
        // Volume slider: Left / Right change the volume.
        if (cur.startsWith("tile:") && (d == Dpad.LEFT || d == Dpad.RIGHT) && !editing) {
            val cfg = tiles.getOrNull(cur.removePrefix("tile:").toInt())
            if (cfg?.id == CcTile.VOLUME.name) {
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, if (d == Dpad.RIGHT) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER, 0)
                vol = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
                return
            }
        }
        spatialNext(nav, cur, d)?.let { focus = it }
    }

    val unit = 64.dp
    val gap = 8.dp
    val rowH = 54.dp
    val panelW = unit * 4 + gap * 3 + 20.dp

    Column(
        modifier = modifier
            .width(panelW)
            .glassShadow(30.dp)
            .liquidGlass(RoundedCornerShape(30.dp), strong = true)
            .focusRequester(req)
            .onKeyEvent { ev ->
                if (ok.handle(ev, ::onOk, ::onLong)) return@onKeyEvent true
                if (ev.isMenu()) { if (ev.isUp) onLong(); return@onKeyEvent true }
                if (ev.isBack()) {
                    if (ev.isUp) when {
                        adding -> adding = false
                        moving -> moving = false
                        editing -> { editing = false; focus = "bar:EDIT" }
                        else -> onClose()
                    }
                    return@onKeyEvent true
                }
                val d = ev.dpad() ?: return@onKeyEvent false
                if (ev.isDown) onDpad(d)
                true
            }
            .focusable()
            .padding(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().height(40.dp).padding(start = 8.dp)) {
            Text(time, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            val f = focus == "settings" && !adding
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(32.dp).graphicsLayer { scaleX = if (f) 1.12f else 1f; scaleY = if (f) 1.12f else 1f }
                    .clip(CircleShape).background(if (f) Color.White else Color(0x33FFFFFF))
            ) { Icon(Icons.Rounded.Settings, "Settings", tint = if (f) Color(0xFF111111) else Color.White, modifier = Modifier.size(18.dp)) }
            Spacer(Modifier.width(8.dp))
            Avatar(profile, 34.dp)
        }
        Spacer(Modifier.height(8.dp))

        if (adding) {
            Text("Add a tile", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 6.dp, bottom = 6.dp))
            val start = (addIndex - 6).coerceAtLeast(0)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                addable.drop(start).take(9).forEachIndexed { k, t ->
                    val f = start + k == addIndex
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().height(38.dp).clip(RoundedCornerShape(12.dp))
                            .background(if (f) Color.White else Color.Transparent).padding(horizontal = 10.dp)
                    ) {
                        Icon(t.icon, null, tint = if (f) Color(0xFF111111) else Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(t.label, color = if (f) Color(0xFF111111) else Color.White, fontSize = 13.sp, maxLines = 1)
                    }
                }
            }
            Text("OK adds · Back returns", color = Color(0x80FFFFFF), fontSize = 10.sp, modifier = Modifier.padding(6.dp))
            return@Column
        }

        // Tiles, absolutely placed by the packer. Scrolls so the focused tile stays visible.
        val gridH = rowH * gridRows + gap * (gridRows - 1f).coerceAtLeast(0f)
        val focusRect = nav[focus]
        val maxVisible = 6f
        val scrollUnits = if (focusRect != null && focus.startsWith("tile:")) (focusRect.b - maxVisible).coerceAtLeast(0f) else (gridRows - maxVisible).coerceAtLeast(0f).let { if (focus.startsWith("bar:")) it else 0f }
        val scroll by animateFloatAsState(scrollUnits, tween(200), label = "ccScroll")
        Box(
            modifier = Modifier.fillMaxWidth()
                .height(minOf(gridH, rowH * maxVisible + gap * (maxVisible - 1)))
                .clip(RoundedCornerShape(18.dp))
        ) {
            tiles.forEachIndexed { i, cfg ->
                val t = CcTile.of(cfg.id) ?: return@forEachIndexed
                val r = rects[i]
                val x = (unit + gap) * r.x
                val y = (rowH + gap) * r.y
                val w = unit * r.w + gap * (r.w - 1)
                val h = rowH * r.h + gap * (r.h - 1)
                val f = focus == "tile:$i"
                val active = when (t) { CcTile.WIFI -> wifiOn; CcTile.BLUETOOTH -> btOn; CcTile.DARK_MODE -> profile.themeMode != "LIGHT"; CcTile.MUTE -> vol == 0; else -> false }
                val sub = when (t) {
                    CcTile.WIFI -> if (!wifiOn) "Off" else ssid ?: "On"
                    CcTile.BLUETOOTH -> if (!btOn) "Off" else btDevice ?: "On"
                    CcTile.DARK_MODE -> if (active) "On" else "Off"
                    else -> null
                }
                Box(
                    modifier = Modifier
                        .offset(x = x, y = y - (rowH + gap) * scroll)
                        .size(w, h)
                        .graphicsLayer {
                            val s = if (f && moving) 1.08f else if (f) 1.04f else 1f
                            scaleX = s; scaleY = s
                        }
                ) {
                    CcTileView(t, cfg.size, f, active, sub, vol, maxVol, editing, editAction, f && moving)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            barButtons.forEach { b ->
                val f = focus == "bar:$b"
                val selected = editing && ((b == "SIZE" && editAction == "SIZE") || (b == "REMOVE" && editAction == "REMOVE"))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.weight(1f).height(30.dp).clip(RoundedCornerShape(50))
                        .background(if (f) Color.White else if (selected) Color(0x66FFFFFF) else Color(0x29FFFFFF))
                ) {
                    Text(
                        when (b) { "EDIT" -> "Edit Tiles"; "SIZE" -> "Size"; "REMOVE" -> "Remove"; "ADD" -> "+"; "RESET" -> "Reset"; else -> "Done" },
                        color = if (f) Color(0xFF111111) else Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1
                    )
                }
            }
        }
        Text(
            when {
                moving -> "◀ ▶ moves the tile · OK puts it down"
                editing && editAction == "REMOVE" -> "OK removes a tile · hold OK to move"
                editing -> "OK changes size · hold OK to move"
                else -> "OK switches · hold OK on a tile to edit"
            },
            color = Color(0x80FFFFFF), fontSize = 10.sp, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
        )
    }
}

@Composable
private fun CcTileView(
    t: CcTile, size: String, focused: Boolean, active: Boolean, subtitle: String?,
    vol: Int, maxVol: Int, editing: Boolean, editAction: String, lifted: Boolean
) {
    val fg = if (focused) Color(0xFF111111) else Color.White
    val bg = if (focused) Color.White else Color(0x3DFFFFFF)
    val icon = when {
        t == CcTile.WIFI && !active -> Icons.Rounded.WifiOff
        t == CcTile.BLUETOOTH && !active -> Icons.Rounded.BluetoothDisabled
        t == CcTile.MUTE && !active -> Icons.Rounded.VolumeUp
        else -> t.icon
    }
    val label = if (t == CcTile.MUTE) (if (active) "Unmute" else "Mute") else t.label
    val outline = if (lifted) Modifier.border(2.dp, Color(0xFF0A84FF), RoundedCornerShape(50)) else Modifier
    Box(Modifier.fillMaxSize()) {
        when (size) {
            "SMALL" -> Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.align(Alignment.Center).size(52.dp).then(outline).clip(CircleShape)
                    .background(if (active && !focused) Color(0xFF0A84FF) else bg)
            ) { Icon(icon, label, tint = if (active && !focused) Color.White else fg, modifier = Modifier.size(22.dp)) }
            "LARGE" -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxSize().then(if (lifted) Modifier.border(2.dp, Color(0xFF0A84FF), RoundedCornerShape(22.dp)) else Modifier)
                    .clip(RoundedCornerShape(22.dp)).background(bg).padding(8.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(46.dp).clip(CircleShape)
                        .background(if (active) Color(0xFF0A84FF) else if (focused) Color(0x14000000) else Color(0x26FFFFFF))
                ) { Icon(icon, null, tint = if (active) Color.White else fg, modifier = Modifier.size(26.dp)) }
                Spacer(Modifier.height(8.dp))
                Text(label, color = fg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle != null) Text(subtitle, color = if (focused) Color(0x99111111) else Color(0x99FFFFFF), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            "WIDE" -> Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize().then(outline).clip(RoundedCornerShape(50)).background(bg).padding(horizontal = 16.dp)
            ) {
                Icon(if (vol == 0) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp, null, tint = fg, modifier = Modifier.size(18.dp))
                Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(if (focused) Color(0x33111111) else Color(0x4DFFFFFF))) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth((vol.toFloat() / maxVol).coerceIn(0f, 1f)).clip(RoundedCornerShape(3.dp)).background(fg))
                }
                Text("${(vol * 100 / maxVol)}%", color = fg, fontSize = 11.sp)
            }
            else -> Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxSize().then(outline).clip(RoundedCornerShape(50)).background(bg).padding(start = 7.dp, end = 10.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(38.dp).clip(CircleShape)
                        .background(if (active) Color(0xFF0A84FF) else if (focused) Color(0x14000000) else Color(0x26FFFFFF))
                ) { Icon(icon, null, tint = if (active) Color.White else fg, modifier = Modifier.size(20.dp)) }
                Spacer(Modifier.width(7.dp))
                Column {
                    Text(label, color = fg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (subtitle != null) Text(subtitle, color = if (focused) Color(0x99111111) else Color(0x99FFFFFF), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (editing && editAction == "REMOVE" && !t.wideOnly || editing && editAction == "REMOVE" && t.wideOnly) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.align(Alignment.TopStart).size(18.dp).clip(CircleShape).background(Color(0xFFFF453A))
            ) { Icon(Icons.Rounded.Remove, null, tint = Color.White, modifier = Modifier.size(14.dp)) }
        }
    }
}

@Suppress("unused")
private val keepDp: Dp = 0.dp
