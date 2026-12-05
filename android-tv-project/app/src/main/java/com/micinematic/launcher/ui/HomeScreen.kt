package com.micinematic.launcher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.micinematic.launcher.data.FolderRecord
import com.micinematic.launcher.data.InstalledTvApp
import com.micinematic.launcher.data.LauncherProfileConfig
import com.micinematic.launcher.system.WeatherNow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.ui.draw.drawWithContent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/** One cell of a Home row. */
sealed class HomeCell {
    data class App(val app: InstalledTvApp) : HomeCell()
    data class Folder(val folder: FolderRecord, val apps: List<InstalledTvApp>) : HomeCell()
    object Settings : HomeCell()
    object AllApps : HomeCell()

    val key: String
        get() = when (this) {
            is App -> app.packageName
            is Folder -> "folder:" + folder.id
            Settings -> "__settings"
            AllApps -> "__all_apps"
        }
}

enum class HomeRowKind { DOCK, RECENT, APPS }

data class HomeRow(val kind: HomeRowKind, val cells: List<HomeCell>, val title: String? = null)

/** Things in the top bar: the Dynamic Island (left) and the status capsule (right). */
sealed class TopItem {
    object Weather : TopItem()
    object Wallpaper : TopItem()
    object NowPlaying : TopItem()
    data class Shortcut(val app: InstalledTvApp) : TopItem()
    object Search : TopItem()
    object Status : TopItem()
}

/**
 * Where the remote's "cursor" is on Home. Home is one focus target that moves this cursor,
 * so focus can't get lost, jump behind an overlay, or fall into a dead end; the item under it
 * is always drawn zoomed with a white glass outline.
 */
@Stable
class HomeNav {
    /** -1 = top bar (island + status capsule), 0 = dock, then the rows below. */
    var row by mutableIntStateOf(0)
    var col by mutableIntStateOf(0)
    var top by mutableIntStateOf(0)
    var lastDockCol = 0
    /** First visible column of rows that pan sideways. */
    val rowStart = mutableStateMapOf<Int, Int>()
    /** Key of the cell being moved ("Move" in the app menu), or null. */
    var moving by mutableStateOf<String?>(null)
    /** Where each cell is on screen (for placing the app menu next to it). */
    val bounds = HashMap<String, Rect>()

    fun reset() { row = 0; col = 0; rowStart.clear(); moving = null }
}

@Composable
fun rememberClock12(): State<String> {
    val state = remember { mutableStateOf(format12(Date())) }
    LaunchedEffect(Unit) {
        while (true) {
            state.value = format12(Date())
            delay(1000L * (60 - (System.currentTimeMillis() / 1000L % 60)).coerceAtLeast(1))
        }
    }
    return state
}

private fun format12(d: Date): String = SimpleDateFormat("h:mm a", Locale.US).format(d)

@Composable
fun HomeScreen(
    profile: LauncherProfileConfig,
    rows: List<HomeRow>,
    islandApps: List<InstalledTvApp>,
    nav: HomeNav,
    interactive: Boolean,
    focusTick: Int,
    wifiConnected: Boolean,
    btOn: Boolean,
    weather: WeatherNow?,
    nowPlaying: NowPlaying?,
    toast: String?,
    kidsMode: Boolean,
    onActivate: (HomeCell) -> Unit,
    onCellMenu: (HomeCell, Rect?) -> Unit,
    onMoveCell: (row: HomeRowKind, key: String, delta: Int) -> Unit,
    onLaunchShortcut: (InstalledTvApp) -> Unit,
    onOpenControlCenter: () -> Unit,
    onOpenWeather: () -> Unit,
    onNewWallpaper: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenPlayer: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val req = remember { FocusRequester() }
    val ok = remember { OkPressDetector(scope) }
    val interactiveState = rememberUpdatedState(interactive)
    LaunchedEffect(interactive, focusTick) {
        if (interactive) {
            ok.reset()
            repeat(5) { delay(40); if (runCatching { req.requestFocus() }.isSuccess) return@LaunchedEffect }
        }
    }

    val cols = profile.appsPerRow.coerceIn(4, 8)
    val topItems = remember(profile.islandVisible, profile.islandShowWeather, weather != null, nowPlaying != null, islandApps, kidsMode, profile.statusBarVisible) {
        buildList {
            if (profile.islandVisible && !kidsMode) {
                if (profile.islandShowWeather) add(TopItem.Weather)
                add(TopItem.Wallpaper)
                if (nowPlaying != null) add(TopItem.NowPlaying)
                islandApps.take(3).forEach { add(TopItem.Shortcut(it)) }
                add(TopItem.Search)
            }
            if (profile.statusBarVisible || isEmpty()) add(TopItem.Status)
        }
    }
    // Keep the cursor inside what exists (rows change when apps are added or hidden).
    LaunchedEffect(rows, topItems) {
        if (rows.isEmpty()) nav.row = -1
        if (nav.row >= rows.size) nav.row = rows.lastIndex.coerceAtLeast(-1)
        if (nav.row >= 0) nav.col = nav.col.coerceIn(0, (rows[nav.row].cells.size - 1).coerceAtLeast(0))
        nav.top = nav.top.coerceIn(0, (topItems.size - 1).coerceAtLeast(0))
    }

    fun visibleCols(r: Int) = cols
    fun keepVisible(r: Int) {
        if (r < 0) return
        val start = nav.rowStart[r] ?: 0
        val c = nav.col
        val n = visibleCols(r)
        nav.rowStart[r] = when {
            c < start -> c
            c >= start + n -> c - n + 1
            else -> start
        }
    }

    fun moveTo(r: Int) {
        val from = nav.row
        if (r == -1) {
            if (from == 0) nav.lastDockCol = nav.col
            // Up always lands on the Dynamic Island (its first item); Right reaches the status capsule.
            nav.top = 0
            nav.row = -1
            return
        }
        val target = rows[r]
        val visual = if (from >= 0) nav.col - (nav.rowStart[from] ?: 0) else if (r == 0) nav.lastDockCol - (nav.rowStart[0] ?: 0) else 0
        if (from == 0) nav.lastDockCol = nav.col
        nav.row = r
        nav.col = ((nav.rowStart[r] ?: 0) + visual).coerceIn(0, (target.cells.size - 1).coerceAtLeast(0))
        keepVisible(r)
    }

    fun activateTop() {
        when (val t = topItems.getOrNull(nav.top)) {
            TopItem.Weather -> onOpenWeather()
            TopItem.Wallpaper -> onNewWallpaper()
            TopItem.NowPlaying -> onOpenPlayer()
            is TopItem.Shortcut -> onLaunchShortcut(t.app)
            TopItem.Search -> onOpenSearch()
            TopItem.Status -> onOpenControlCenter()
            null -> Unit
        }
    }

    fun currentCell(): HomeCell? = rows.getOrNull(nav.row)?.cells?.getOrNull(nav.col)

    fun onKey(ev: androidx.compose.ui.input.key.KeyEvent): Boolean {
        // Rows can change under the cursor (an app was hidden or uninstalled): stay inside them.
        if (rows.isEmpty()) nav.row = -1
        if (nav.row >= rows.size) nav.row = rows.lastIndex
        if (nav.row >= 0) nav.col = nav.col.coerceIn(0, (rows[nav.row].cells.size - 1).coerceAtLeast(0))
        if (topItems.isNotEmpty()) nav.top = nav.top.coerceIn(0, topItems.lastIndex)
        if (ok.handle(ev,
                onClick = {
                    if (nav.moving != null) { nav.moving = null; return@handle }
                    if (nav.row == -1) activateTop() else currentCell()?.let(onActivate)
                },
                onLong = {
                    if (nav.row >= 0 && nav.moving == null && !kidsMode) currentCell()?.let { onCellMenu(it, nav.bounds[it.key]) }
                }
            )) return true
        if (ev.isMenu()) {
            if (ev.isDown && ev.nativeKeyEvent.repeatCount == 0 && nav.row >= 0 && !kidsMode) currentCell()?.let { onCellMenu(it, nav.bounds[it.key]) }
            return true
        }
        if (ev.isBack()) {
            if (ev.isDown && ev.nativeKeyEvent.repeatCount == 0) {
                when {
                    nav.moving != null -> nav.moving = null
                    nav.row != 0 || nav.col != 0 -> { nav.row = 0; nav.col = 0; nav.rowStart[0] = 0 }
                }
            }
            return true
        }
        val d = ev.dpad() ?: return false
        if (!ev.isDown) return true
        val moving = nav.moving
        if (moving != null && nav.row >= 0) {
            val row = rows[nav.row]
            when (d) {
                Dpad.LEFT -> if (nav.col > 0) { onMoveCell(row.kind, moving, -1); nav.col--; keepVisible(nav.row) }
                Dpad.RIGHT -> if (nav.col < row.cells.lastIndex) { onMoveCell(row.kind, moving, 1); nav.col++; keepVisible(nav.row) }
                else -> Unit
            }
            return true
        }
        if (nav.row == -1) {
            when (d) {
                Dpad.LEFT -> nav.top = (nav.top - 1).coerceAtLeast(0)
                Dpad.RIGHT -> nav.top = (nav.top + 1).coerceAtMost(topItems.lastIndex)
                Dpad.DOWN -> if (rows.isNotEmpty()) moveTo(0)
                Dpad.UP -> Unit
            }
            return true
        }
        val row = rows[nav.row]
        when (d) {
            Dpad.LEFT -> if (nav.col > 0) { nav.col--; keepVisible(nav.row) }
            Dpad.RIGHT -> if (nav.col < row.cells.lastIndex) { nav.col++; keepVisible(nav.row) }
            Dpad.UP -> if (nav.row == 0) { if (topItems.isNotEmpty()) moveTo(-1) } else moveTo(nav.row - 1)
            Dpad.DOWN -> if (nav.row < rows.lastIndex) moveTo(nav.row + 1)
        }
        return true
    }

    // While Home is the active layer, MainActivity hands it every remote key directly.
    val keyHandler = rememberUpdatedState<(androidx.compose.ui.input.key.KeyEvent) -> Boolean> { onKey(it) }
    DisposableEffect(interactive) {
        val h: (androidx.compose.ui.input.key.KeyEvent) -> Boolean = { keyHandler.value(it) }
        if (interactive) { ok.reset(); RemoteKeys.homeHandler = h }
        onDispose { if (RemoteKeys.homeHandler === h) RemoteKeys.homeHandler = null }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .focusRequester(req)
            .onKeyEvent { onKey(it) }
            .focusProperties { canFocus = interactive }
            .focusable()
    ) {
        val density = LocalDensity.current
        val sidePad = 44.dp
        val hGap = 18.dp
        val shelfPadH = 16.dp
        val usable = maxWidth - sidePad * 2 - shelfPadH * 2
        val tileW: Dp = minOf(profile.tileWidthDp.coerceIn(100, 240).dp, (usable - hGap * (cols - 1)) / cols)
        val tileH = tileW * 0.6f
        val corner = tileCorner(profile.tileCornerIndex, tileW)
        val blockW = tileW * cols + hGap * (cols - 1)
        val labelH = if (profile.homeLabelMode == "NEVER") 6.dp else 22.dp
        val underlineH = 0.dp
        val shelfPadV = 14.dp
        val dockGlassH = shelfPadV * 2 + tileH + underlineH
        val dockRowH = dockGlassH + labelH
        val captionH = 20.dp
        val rowGap = profile.rowGapDp.coerceIn(0, 60).dp
        val widgetsShown = profile.showWidgets && !kidsMode && hasAnyWidget(profile, weather, nowPlaying)
        val widgetsH = if (widgetsShown) 106.dp else 0.dp

        // Row tops inside the content column.
        val rowTops = remember(rows.map { it.kind to (it.title != null) }, tileW, rowGap, widgetsShown, labelH, underlineH) {
            var y = widgetsH
            rows.mapIndexed { i, r ->
                val top = y
                y += if (i == 0 && r.kind == HomeRowKind.DOCK) dockRowH + rowGap
                else (if (r.title != null) captionH else 0.dp) + tileH + labelH + rowGap
                top
            }
        }
        val bottomPad = 26.dp
        val restTop = maxHeight - bottomPad - widgetsH - (if (rows.firstOrNull()?.kind == HomeRowKind.DOCK) dockRowH else tileH + labelH)
        val anchor = maxHeight * 0.42f
        val scrollPx = remember { Animatable(0f) }
        // Pans the rows so the focused one sits a little above the middle (the dock rests at the
        // bottom). Read through snapshotFlow so moving the cursor never recomposes Home.
        LaunchedEffect(rowTops, restTop, anchor) {
            // collectLatest: a new press cancels the running pan instead of queueing behind it.
            snapshotFlow { nav.row }.collectLatest { r ->
                val target = if (r <= 0 || r >= rows.size) 0.dp else
                    (restTop + rowTops[r] + (if (rows[r].title != null) captionH else 0.dp) - anchor).coerceAtLeast(0.dp)
                scrollPx.animateTo(with(density) { target.toPx() }, tween(340, easing = FastOutSlowInEasing))
            }
        }
        val restTopPx = with(density) { restTop.toPx() }
        val fadeStartPx = with(density) { 70.dp.toPx() }
        val fadeLenPx = with(density) { 110.dp.toPx() }
        val labelMode = profile.homeLabelMode

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(0, (restTopPx - scrollPx.value).roundToInt()) }
        ) {
            if (widgetsShown) {
                Box(
                    Modifier.height(widgetsH).graphicsLayer {
                        val yTop = restTopPx - scrollPx.value
                        alpha = ((yTop - fadeStartPx) / fadeLenPx).coerceIn(0f, 1f)
                    }
                ) { WidgetRow(profile, weather, nowPlaying, Modifier.width(blockW + shelfPadH * 2)) }
            }
            rows.forEachIndexed { r, row ->
                val rowTopPx = with(density) { rowTops[r].toPx() }
                val rowMod = Modifier.graphicsLayer {
                    val y = restTopPx - scrollPx.value + rowTopPx
                    alpha = ((y + 30f - fadeStartPx) / fadeLenPx).coerceIn(0f, 1f)
                }
                if (r == 0 && row.kind == HomeRowKind.DOCK) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = rowMod.height(dockRowH + rowGap)) {
                        Box(
                            modifier = Modifier
                                .glassShadow(corner + 12.dp)
                                .liquidGlass(
                                    RoundedCornerShape(corner + 12.dp),
                                    outline = if (profile.dockOutline) listOf(1.2.dp, 1.6.dp, 2.4.dp)[profile.outlineWidthIndex.coerceIn(0, 2)] else 0.dp
                                )
                                .width(blockW + shelfPadH * 2)
                                .height(dockGlassH)
                        ) {
                            TileRow(
                                r, row, nav, interactiveState, tileW, tileH, corner, hGap, "NEVER",
                                underline = false, dock = true,
                                modifier = Modifier.padding(horizontal = shelfPadH, vertical = shelfPadV)
                            )
                        }
                        if (labelMode != "NEVER") DockLabel(row, nav, interactiveState, tileW, hGap, blockW, labelMode)
                    }
                } else {
                    Column(modifier = rowMod.width(blockW).height((if (row.title != null) captionH else 0.dp) + tileH + labelH + rowGap)) {
                        if (row.title != null) {
                            Text(
                                row.title, color = Color(0xB3FFFFFF), fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                                style = TextStyle(shadow = Shadow(Color(0x99000000), Offset(0f, 1f), 6f)),
                                modifier = Modifier.height(captionH).padding(start = 2.dp)
                            )
                        }
                        TileRow(r, row, nav, interactiveState, tileW, tileH, corner, hGap, labelMode, underline = false, dock = false, modifier = Modifier)
                    }
                }
            }
        }

        // ---------------------------------------------------------------- top bar
        TopBar(
            profile = profile,
            items = topItems,
            nav = nav,
            interactive = interactiveState,
            wifiConnected = wifiConnected,
            btOn = btOn,
            weather = weather,
            nowPlaying = nowPlaying
        )

        if (nav.moving != null) {
            Text(
                "◀ ▶ moves the app · OK or Back puts it down",
                color = Color.White, fontSize = 12.sp,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 74.dp)
                    .liquidGlass(RoundedCornerShape(14.dp), strong = true).padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }

        toast?.let {
            Text(
                it, color = Color.White, fontSize = 12.sp, textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 74.dp).widthIn(max = 640.dp)
                    .liquidGlass(RoundedCornerShape(14.dp), strong = true)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun TileRow(
    r: Int,
    row: HomeRow,
    nav: HomeNav,
    interactive: State<Boolean>,
    tileW: Dp,
    tileH: Dp,
    corner: Dp,
    hGap: Dp,
    labelMode: String,
    underline: Boolean,
    dock: Boolean,
    modifier: Modifier
) {
    val density = LocalDensity.current
    val start = nav.rowStart[r] ?: 0
    val pan by animateFloatAsState(with(density) { ((tileW + hGap) * start).toPx() }, tween(300, easing = FastOutSlowInEasing), label = "rowPan")
    Box(modifier = modifier) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(hGap),
            modifier = Modifier
                .wrapContentWidth(Alignment.Start, unbounded = true)
                .offset { IntOffset(-pan.roundToInt(), 0) }
        ) {
            row.cells.forEachIndexed { c, cell ->
                key(cell.key) {
                    val focused by remember(r, c) { derivedStateOf { interactive.value && nav.row == r && nav.col == c } }
                    val movingThis by remember(cell.key) { derivedStateOf { nav.moving == cell.key } }
                    HomeTile(
                        cell = cell, width = tileW, height = tileH, corner = corner,
                        focused = focused, moving = movingThis, labelMode = labelMode, underline = underline,
                        modifier = Modifier.onGloballyPositioned { nav.bounds[cell.key] = it.boundsInRoot() }
                    )
                }
            }
        }
    }
}

/** A 5:3 tile with the tvOS-style focus: zoom, lift, white glass outline and glow, name below. */
@Composable
private fun HomeTile(
    cell: HomeCell,
    width: Dp,
    height: Dp,
    corner: Dp,
    focused: Boolean,
    moving: Boolean,
    labelMode: String,
    underline: Boolean,
    modifier: Modifier
) {
    // Read only inside graphicsLayer/draw lambdas, so the focus animation never recomposes the tile.
    val tState = animateFloatAsState(if (focused) 1f else 0f, tween(if (focused) 200 else 240, easing = LinearOutSlowInEasing), label = "tileFocus")
    val shape = RoundedCornerShape(corner)
    val label = cellLabel(cell)
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier.width(width)) {
        Box(
            modifier = Modifier
                .size(width, height)
                .graphicsLayer {
                    val t = tState.value
                    val s = 1f + (if (moving) 0.16f else 0.12f) * t
                    scaleX = s; scaleY = s
                    translationY = -4.dp.toPx() * t
                    shadowElevation = 20.dp.toPx() * t
                    this.shape = shape
                    clip = false
                }
                .drawBehind {
                    val t = tState.value
                    if (t > 0.01f) {
                        // Soft white glow just outside the tile.
                        val grow = 5.dp.toPx()
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.28f * t),
                            topLeft = Offset(-grow, -grow),
                            size = Size(size.width + grow * 2, size.height + grow * 2),
                            cornerRadius = CornerRadius(corner.toPx() + grow),
                            style = Stroke(width = grow)
                        )
                    }
                }
        ) {
            Box(Modifier.fillMaxSize().clip(shape).drawWithContent {
                drawContent()
                val t = tState.value
                if (t > 0.01f) drawRect(
                    Brush.radialGradient(
                        listOf(Color.White.copy(alpha = 0.30f * t), Color.Transparent),
                        center = Offset(0f, 0f), radius = size.width
                    )
                )
            }) {
                when (cell) {
                    is HomeCell.App -> AppTileArt(cell.app, width, corner)
                    is HomeCell.Folder -> FolderArt(cell, width)
                    HomeCell.Settings -> SymbolArt(Icons.Rounded.Settings, listOf(Color(0xFF8E8E93), Color(0xFF3A3A3C)), width)
                    HomeCell.AllApps -> SymbolArt(Icons.Rounded.Apps, listOf(Color(0xFF6B7280), Color(0xFF374151)), width)
                }
            }
            Box(
                Modifier.fillMaxSize().border(
                    width = if (focused) 2.5.dp else 1.dp,
                    brush = if (moving) Brush.linearGradient(listOf(Color(0xFF0A84FF), Color(0xFF64D2FF)))
                    else if (focused) Brush.linearGradient(listOf(Color.White, Color(0xE6FFFFFF), Color(0xB3FFFFFF), Color.White))
                    else Brush.linearGradient(listOf(Color(0x59FFFFFF), Color(0x14FFFFFF), Color(0x33FFFFFF))),
                    shape = shape
                )
            )
        }
        if (labelMode != "NEVER") {
            val show = labelMode == "ALWAYS" || focused
            val la by animateFloatAsState(if (show) 1f else 0f, tween(180), label = "tileLabel")
            Text(
                label,
                style = TextStyle(shadow = Shadow(Color(0xCC000000), Offset(0f, 1f), 8f)),
                color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(top = 9.dp)
                    .width(width + 24.dp)
                    .graphicsLayer { alpha = la; translationY = -5.dp.toPx() * (1f - la) }
            )
        }
    }
}

/** Name of the focused dock app, under the glass (the dock clips everything inside it). */
@Composable
private fun DockLabel(row: HomeRow, nav: HomeNav, interactive: State<Boolean>, tileW: Dp, hGap: Dp, blockW: Dp, labelMode: String) {
    val focusedCol = if (interactive.value && nav.row == 0) nav.col else -1
    val start = nav.rowStart[0] ?: 0
    Box(Modifier.width(blockW).height(22.dp)) {
        if (labelMode == "ALWAYS") {
            row.cells.forEachIndexed { c, cell ->
                val x = (tileW + hGap) * (c - start)
                if (c - start in 0 until 12) Text(
                    cellLabel(cell), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                    style = TextStyle(shadow = Shadow(Color(0xCC000000), Offset(0f, 1f), 8f)),
                    modifier = Modifier.offset(x = x).width(tileW).padding(top = 4.dp)
                )
            }
        } else if (focusedCol >= 0) {
            val cell = row.cells.getOrNull(focusedCol)
            if (cell != null) {
                val x = (tileW + hGap) * (focusedCol - start) - 12.dp
                Text(
                    cellLabel(cell), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                    style = TextStyle(shadow = Shadow(Color(0xCC000000), Offset(0f, 1f), 8f)),
                    modifier = Modifier.offset(x = x).width(tileW + 24.dp).padding(top = 4.dp)
                )
            }
        }
    }
}

fun cellLabel(cell: HomeCell): String = when (cell) {
    is HomeCell.App -> cell.app.displayLabel
    is HomeCell.Folder -> cell.folder.name
    HomeCell.Settings -> "Launcher Settings"
    HomeCell.AllApps -> "All Apps"
}

@Composable
private fun SymbolArt(icon: ImageVector, colors: List<Color>, width: Dp) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(colors))) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(width * 0.24f))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0x2EFFFFFF), 0.5f to Color.Transparent)))
    }
}

@Composable
private fun FolderArt(cell: HomeCell.Folder, width: Dp) {
    val gap = width * (6f / 154f)
    val mini = (width * (114f / 154f) - gap * 2) / 3
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x66FFFFFF), Color(0x33FFFFFF))))
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            cell.apps.take(6).chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    row.forEach { AppTileArt(it, mini, mini * 0.14f) }
                    repeat(3 - row.size) { Spacer(Modifier.size(mini, mini * 0.6f)) }
                }
            }
            if (cell.apps.isEmpty()) Text(cell.folder.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

// -------------------------------------------------------------------- top bar

@Composable
private fun BoxWithConstraintsScope.TopBar(
    profile: LauncherProfileConfig,
    items: List<TopItem>,
    nav: HomeNav,
    interactive: State<Boolean>,
    wifiConnected: Boolean,
    btOn: Boolean,
    weather: WeatherNow?,
    nowPlaying: NowPlaying?
) {
    val s = profile.statusBarScale.coerceIn(0.8f, 1.3f)
    val island = items.filter { it !is TopItem.Status }
    fun isFocused(i: Int) = interactive.value && nav.row == -1 && nav.top == i
    if (island.isNotEmpty()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy((3 * s).dp),
            modifier = Modifier.align(Alignment.TopStart).padding(top = 22.dp, start = 44.dp)
                .height((36 * s).dp)
                .glassShadow((18 * s).dp)
                .liquidGlass(RoundedCornerShape(50))
                .border(
                    width = if (interactive.value && nav.row == -1 && nav.top < island.size) 2.dp else 1.dp,
                    color = if (interactive.value && nav.row == -1 && nav.top < island.size) Color.White else Color(0x33FFFFFF),
                    shape = RoundedCornerShape(50)
                )
                .padding(horizontal = (4 * s).dp)
        ) {
            island.forEachIndexed { i, item ->
                val f = isFocused(i)
                val shape = RoundedCornerShape(50)
                val fg = if (f) Color(0xFF111111) else Color.White
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy((5 * s).dp),
                    modifier = Modifier.height((28 * s).dp)
                        .graphicsLayer { val k = if (f) 1.08f else 1f; scaleX = k; scaleY = k }
                        .clip(shape).background(if (f) Color.White else Color.Transparent)
                        .padding(horizontal = (if (item is TopItem.Shortcut) 2 else 8).let { (it * s).dp })
                ) {
                    when (item) {
                        TopItem.Weather -> {
                            if (weather != null) {
                                Icon(weatherIcon(weather.code, weather.isDay), null, tint = fg, modifier = Modifier.size((16 * s).dp))
                                Text(weather.temp(profile.weatherFahrenheit), color = fg, fontSize = (13 * s).sp, fontWeight = FontWeight.SemiBold)
                                Text(weather.summary, color = if (f) Color(0x99111111) else Color(0xB3FFFFFF), fontSize = (11 * s).sp, maxLines = 1)
                            } else {
                                Icon(Icons.Rounded.WbSunny, null, tint = fg, modifier = Modifier.size((16 * s).dp))
                                Text("Weather", color = fg, fontSize = (12 * s).sp)
                            }
                        }
                        TopItem.Wallpaper -> Icon(Icons.Rounded.Wallpaper, "New wallpaper", tint = fg, modifier = Modifier.size((17 * s).dp))
                        TopItem.NowPlaying -> nowPlaying?.let { np ->
                            TrackArtwork(np.artwork, (20 * s).dp, (5 * s).dp)
                            Text(np.title, color = fg, fontSize = (11 * s).sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 140.dp))
                            Icon(if (np.isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.Pause, null, tint = fg, modifier = Modifier.size((14 * s).dp))
                        }
                        is TopItem.Shortcut -> AppIconArt(item.app, (24 * s).dp, Modifier.clip(CircleShape))
                        TopItem.Search -> Icon(Icons.Rounded.Search, "Search", tint = fg, modifier = Modifier.size((17 * s).dp))
                        TopItem.Status -> Unit
                    }
                }
            }
        }
    }
    val statusIndex = items.indexOfFirst { it is TopItem.Status }
    if (statusIndex >= 0) {
        val f = isFocused(statusIndex)
        val time by rememberClock12()
        val fg = if (f) Color(0xFF111111) else Color.White
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy((8 * s).dp),
            modifier = Modifier.align(Alignment.TopEnd).padding(top = 22.dp, end = 30.dp)
                .height((36 * s).dp)
                .graphicsLayer { val k = if (f) 1.06f else 1f; scaleX = k; scaleY = k }
                .then(if (f) Modifier.clip(RoundedCornerShape(50)).background(Color.White) else if (profile.statusStyle == "MINIMAL") Modifier else Modifier.glassShadow((18 * s).dp).liquidGlass(RoundedCornerShape(50)))
                .padding(horizontal = (12 * s).dp)
        ) {
            if (profile.clock.visible) Text(time, color = fg, fontSize = (13 * s).sp, fontWeight = FontWeight.SemiBold)
            if (profile.statusShowWeather && weather != null && !(profile.islandVisible && profile.islandShowWeather)) {
                Icon(weatherIcon(weather.code, weather.isDay), null, tint = fg, modifier = Modifier.size((15 * s).dp))
                Text(weather.temp(profile.weatherFahrenheit), color = fg, fontSize = (13 * s).sp)
            }
            if (profile.statusShowWifi) Icon(if (wifiConnected) Icons.Rounded.Wifi else Icons.Rounded.WifiOff, null, tint = fg, modifier = Modifier.size((15 * s).dp))
            if (profile.statusShowBluetooth && btOn) Icon(Icons.Rounded.Bluetooth, null, tint = fg, modifier = Modifier.size((15 * s).dp))
            if (profile.statusShowSettings) Icon(Icons.Rounded.Tune, "Control Center", tint = fg, modifier = Modifier.size((15 * s).dp))
            if (profile.statusShowAvatar) Avatar(profile, (24 * s).dp)
        }
    }
}

// -------------------------------------------------------------------- widgets above the dock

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
fun Avatar(profile: LauncherProfileConfig, size: Dp) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(size).clip(CircleShape)
            .background(Brush.linearGradient(listOf(Color(0xFF64D2FF), Color(0xFF0A84FF))))
    ) {
        if (profile.avatarEmoji.isNotBlank()) Text(profile.avatarEmoji, fontSize = (size.value * 0.55f).sp)
        else Text(profile.name.take(1).uppercase(), color = Color.White, fontSize = (size.value * 0.48f).sp, fontWeight = FontWeight.Bold)
    }
}

