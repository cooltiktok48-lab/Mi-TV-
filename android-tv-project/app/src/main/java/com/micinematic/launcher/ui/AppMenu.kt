package com.micinematic.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

data class MenuEntry(val id: String, val label: String, val icon: ImageVector, val destructive: Boolean = false)

/**
 * The glass pop-up menu that opens next to a tile when OK is held (or Menu is pressed), like
 * the reference: Open, Move, Add to Favourites, folders, custom icon, App Info, Hide, Disable,
 * Uninstall. Up / Down move, OK picks, Back closes. Focus stays inside until it closes.
 */
@Composable
fun GlassMenu(
    title: String,
    entries: List<MenuEntry>,
    anchor: Rect?,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val ok = remember { OkPressDetector(scope) }
    val req = remember { FocusRequester() }
    var index by remember { mutableIntStateOf(0) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    LaunchedEffect(Unit) { repeat(5) { delay(30); if (runCatching { req.requestFocus() }.isSuccess) return@LaunchedEffect } }
    val density = LocalDensity.current
    val visible = 11
    val first = (index - visible + 1).coerceAtLeast(0).coerceAtMost((entries.size - visible).coerceAtLeast(0))

    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0x40000000))) {
        val screenW = with(density) { maxWidth.toPx() }
        val screenH = with(density) { maxHeight.toPx() }
        val margin = with(density) { 20.dp.toPx() }
        Column(
            modifier = Modifier
                .offset {
                    val a = anchor ?: Rect(screenW / 2f - 80f, screenH / 2f - 60f, screenW / 2f + 80f, screenH / 2f + 60f)
                    val w = size.width.toFloat(); val h = size.height.toFloat()
                    val x = if (a.right + margin + w < screenW - margin) a.right + margin else (a.left - margin - w).coerceAtLeast(margin)
                    val y = (a.top - h * 0.25f).coerceIn(margin, (screenH - h - margin).coerceAtLeast(margin))
                    IntOffset(x.roundToInt(), y.roundToInt())
                }
                .onSizeChanged { size = it }
                .graphicsLayer { alpha = if (size == IntSize.Zero) 0f else 1f }
                .width(270.dp)
                .glassShadow(22.dp)
                .liquidGlass(RoundedCornerShape(22.dp), strong = true)
                .focusRequester(req)
                .onKeyEvent { ev ->
                    if (ok.handle(ev, onClick = { entries.getOrNull(index)?.let { onPick(it.id) } }, onLong = null)) return@onKeyEvent true
                    if (ev.isBack() || ev.isMenu()) { if (ev.isUp) onDismiss(); return@onKeyEvent true }
                    when (ev.dpad()) {
                        Dpad.UP -> { if (ev.isDown) index = (index - 1).coerceAtLeast(0); true }
                        Dpad.DOWN -> { if (ev.isDown) index = (index + 1).coerceAtMost(entries.lastIndex); true }
                        Dpad.LEFT, Dpad.RIGHT -> true
                        null -> false
                    }
                }
                .focusable()
                .padding(8.dp)
        ) {
            Text(title, color = Color(0x99FFFFFF), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 10.dp, top = 4.dp, bottom = 6.dp))
            entries.drop(first).take(visible).forEachIndexed { k, e ->
                val f = first + k == index
                val fg = when {
                    f && e.destructive -> Color(0xFFD70015)
                    f -> Color(0xFF111111)
                    e.destructive -> Color(0xFFFF6961)
                    else -> Color.White
                }
                Row(
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().height(36.dp).clip(RoundedCornerShape(12.dp))
                        .background(if (f) Color.White else Color.Transparent).padding(horizontal = 10.dp)
                ) {
                    Text(e.label, color = fg, fontSize = 13.sp, fontWeight = if (f) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Icon(e.icon, null, tint = fg, modifier = Modifier.size(17.dp))
                }
            }
            if (entries.size > visible) Text("▲ ▼  ${index + 1} of ${entries.size}", color = Color(0x80FFFFFF), fontSize = 10.sp, modifier = Modifier.padding(start = 10.dp, top = 4.dp))
        }
    }
}

/** Menu entries for an app tile. */
fun appMenuEntries(
    isFavourite: Boolean,
    canMove: Boolean,
    folders: List<Pair<String, Boolean>>,
    hasCustomIcon: Boolean
): List<MenuEntry> = buildList {
    add(MenuEntry("open", "Open", Icons.Rounded.PlayArrow))
    if (canMove) add(MenuEntry("move", "Move", Icons.Rounded.OpenWith))
    add(if (isFavourite) MenuEntry("fav", "Remove from Favourites", Icons.Rounded.StarOutline) else MenuEntry("fav", "Add to Favourites", Icons.Rounded.Star))
    folders.forEachIndexed { i, (name, inIt) ->
        add(MenuEntry("folder:$i", if (inIt) "Remove from “$name”" else "Move to “$name”", Icons.Rounded.Folder))
    }
    add(MenuEntry("newfolder", "New Folder…", Icons.Rounded.CreateNewFolder))
    add(MenuEntry("icon", "Choose Custom Icon", Icons.Rounded.Image))
    if (hasCustomIcon) add(MenuEntry("reseticon", "Original Icon", Icons.Rounded.Restore))
    add(MenuEntry("rename", "Rename", Icons.Rounded.Edit))
    add(MenuEntry("info", "App Info", Icons.Rounded.Info))
    add(MenuEntry("hide", "Hide from Home", Icons.Rounded.VisibilityOff))
    add(MenuEntry("disable", "Disable App", Icons.Rounded.Block))
    add(MenuEntry("uninstall", "Uninstall", Icons.Rounded.Delete, destructive = true))
}

fun folderMenuEntries(): List<MenuEntry> = listOf(
    MenuEntry("open", "Open", Icons.Rounded.FolderOpen),
    MenuEntry("move", "Move", Icons.Rounded.OpenWith),
    MenuEntry("renamefolder", "Rename Folder", Icons.Rounded.Edit),
    MenuEntry("deletefolder", "Remove Folder", Icons.Rounded.Delete, destructive = true)
)
