package com.micinematic.launcher.ui

import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.micinematic.launcher.data.InstalledTvApp
import com.micinematic.launcher.system.QuickSettingsBridge
import com.micinematic.launcher.system.RamInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Recent Apps like the reference app switcher: big 16:9 cards in a row over the blurred
 * wallpaper, the app's icon and name above each card, a RAM capsule at the top right and
 * "Press ▲ on an app to close it" at the bottom.
 *
 * The list merges Android's Usage Access (last 7 days) with the apps opened from this launcher,
 * so it works even before Usage Access is allowed. Closing frees the app's background memory
 * (Android doesn't let a launcher force-stop apps) and hides it until it is used again.
 */
@Composable
fun RecentAppsScreen(
    installedApps: List<InstalledTvApp>,
    launcherRecents: List<String>,
    closedAt: Map<String, Long>,
    cardSize: String,
    showRam: Boolean,
    quickSettings: QuickSettingsBridge,
    resumeTick: Int,
    onOpenApp: (InstalledTvApp) -> Unit,
    onClosed: (packageName: String?) -> Unit,
    onMessage: (String) -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val scope = rememberCoroutineScope()
    val byPkg = remember(installedApps) { installedApps.associateBy { it.packageName } }
    var hasAccess by remember { mutableStateOf(quickSettings.hasUsageAccess()) }
    var usage by remember { mutableStateOf<List<Pair<String, Long>>?>(null) }
    var ram by remember { mutableStateOf<RamInfo?>(null) }
    var removed by remember { mutableStateOf(setOf<String>()) }

    LaunchedEffect(resumeTick, installedApps.size) {
        hasAccess = quickSettings.hasUsageAccess()
        usage = withContext(Dispatchers.IO) {
            quickSettings.recentApps(byPkg.keys, 20).map { it.packageName to it.lastUsedMs }
        }
    }
    LaunchedEffect(showRam) {
        while (showRam) {
            ram = withContext(Dispatchers.IO) { quickSettings.ramInfo() }
            delay(3000)
        }
    }

    val items = remember(usage, launcherRecents, closedAt, removed, byPkg) {
        val seen = LinkedHashMap<String, Long>()
        usage.orEmpty().forEach { (p, t) -> if (p !in seen) seen[p] = t }
        launcherRecents.forEach { p -> if (p !in seen) seen[p] = 0L }
        seen.entries
            .filter { (p, t) ->
                val c = closedAt[p]
                p !in removed && byPkg.containsKey(p) && (c == null || t > c)
            }
            .mapNotNull { (p, t) -> byPkg[p]?.let { it to t } }
            .take(16)
    }

    val first = remember { FocusRequester() }
    LaunchedEffect(items.isNotEmpty()) { delay(140); runCatching { first.requestFocus() } }

    Box(modifier = Modifier.fillMaxSize()) {
        BlurredWallpaperLayer(dim = Color(0x8C000000))

        Text(
            "Recent Apps", color = Color(0xE6FFFFFF), fontSize = 20.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.TopStart).padding(start = 55.dp, top = 34.dp)
        )
        if (showRam) ram?.let { r ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.align(Alignment.TopEnd).padding(end = 55.dp, top = 28.dp).height(40.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Brush.verticalGradient(listOf(Color(0x38FFFFFF), Color(0x14FFFFFF))))
                    .border(1.dp, Color(0x59FFFFFF), RoundedCornerShape(24.dp))
                    .padding(horizontal = 16.dp)
            ) {
                Text("RAM " + r.label(), color = Color.White, fontSize = 13.sp)
                Spacer(Modifier.width(12.dp))
                val frac = if (r.totalBytes > 0) (r.usedBytes.toFloat() / r.totalBytes).coerceIn(0f, 1f) else 0f
                Box(Modifier.size(90.dp, 6.dp).clip(RoundedCornerShape(2.dp)).background(Color(0x4DFFFFFF))) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(frac).clip(RoundedCornerShape(2.dp)).background(Color.White))
                }
            }
        }

        if (items.isEmpty()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.align(Alignment.Center).widthIn(max = 520.dp)
            ) {
                Text("No recent apps yet", color = Color(0xB3FFFFFF), fontSize = 16.sp)
                if (!hasAccess) {
                    Text(
                        "Apps you open from this launcher show up here. Allow Usage Access to also see apps opened another way.",
                        color = Color(0x99FFFFFF), fontSize = 12.sp, textAlign = TextAlign.Center
                    )
                    PillAction("Allow Usage Access", Modifier.focusRequester(first)) {
                        quickSettings.openUsageAccessSettings().onFailure { onMessage(it.message ?: "") }
                    }
                } else {
                    PillAction("Back to Home", Modifier.focusRequester(first), onClose)
                }
            }
        } else {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val frac = when (cardSize) { "SMALL" -> 0.36f; "LARGE" -> 0.52f; else -> 0.45f }
                val cardW = maxWidth * frac
                val side = (maxWidth - cardW) / 2
                val listState = rememberLazyListState()
                LazyRow(
                    state = listState,
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                    contentPadding = PaddingValues(horizontal = side),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.align(Alignment.Center).fillMaxWidth().padding(top = 20.dp)
                ) {
                    itemsIndexed(items, key = { _, it -> it.first.packageName }) { idx, (app, t) ->
                        RecentCard(
                            app = app,
                            lastUsedMs = t,
                            width = cardW,
                            modifier = if (idx == 0) Modifier.focusRequester(first) else Modifier,
                            onFocused = { scope.launch { runCatching { listState.animateScrollToItem(idx) } } },
                            onOpen = { onOpenApp(app) },
                            onCloseApp = {
                                quickSettings.closeBackgroundApp(app.packageName)
                                removed = removed + app.packageName
                                onClosed(app.packageName)
                                onMessage("${app.displayLabel} closed")
                            }
                        )
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 32.dp)
            ) {
                Text("Press ▲ on an app to close it", color = Color(0x99FFFFFF), fontSize = 13.sp)
                PillAction("Close All", Modifier) {
                    items.forEach { quickSettings.closeBackgroundApp(it.first.packageName) }
                    removed = removed + items.map { it.first.packageName }
                    onClosed(null)
                    onMessage("Closed ${items.size} apps")
                }
            }
        }
    }
}

@Composable
private fun PillAction(label: String, modifier: Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .onFocusChanged { focused = it.isFocused }
            .clip(RoundedCornerShape(50))
            .background(if (focused) Color.White else Color(0x33FFFFFF))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 8.dp)
    ) { Text(label, color = if (focused) Color(0xFF111111) else Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
private fun RecentCard(
    app: InstalledTvApp,
    lastUsedMs: Long,
    width: Dp,
    modifier: Modifier,
    onFocused: () -> Unit,
    onOpen: () -> Unit,
    onCloseApp: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val t by animateFloatAsState(if (focused) 1f else 0f, tween(260, easing = LinearOutSlowInEasing), label = "recentFocus")
    val fly = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val shape = RoundedCornerShape(22.dp)
    val height = width * (9f / 16f)
    val tile = rememberAppTile(app)
    val accent = tile?.let { Color(it.accentArgb) } ?: Color(app.dominantColorHex)

    Column(
        modifier = modifier
            .width(width)
            .graphicsLayer {
                val s = 0.97f + 0.03f * t
                scaleX = s; scaleY = s
                alpha = (0.45f + 0.55f * t) * (1f - fly.value)
                translationY = -size.height * 1.6f * fly.value
            }
            .onPreviewKeyEvent { ev ->
                if (focused && ev.type == KeyEventType.KeyDown && (ev.key == Key.DirectionUp || ev.key == Key.Menu)) {
                    scope.launch {
                        fly.animateTo(1f, tween(300, easing = LinearOutSlowInEasing))
                        onCloseApp()
                    }
                    true
                } else false
            }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(start = 6.dp, bottom = 10.dp)
        ) {
            AppTileArt(app, 34.dp, 5.dp)
            Text(app.displayLabel, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (lastUsedMs > 0L) {
                Text(
                    DateUtils.getRelativeTimeSpanString(lastUsedMs, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString(),
                    color = Color(0x99FFFFFF), fontSize = 11.sp, maxLines = 1
                )
            }
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(width, height)
                .graphicsLayer { shadowElevation = (8f + 16f * t) * density; this.shape = shape; clip = false }
                .clip(shape)
                .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.95f), Color(0xFF1C1C1E))))
                .border(if (focused) 2.dp else 1.dp, if (focused) Color.White else Color(0x40FFFFFF), shape)
                .onFocusChanged { focused = it.isFocused; if (it.isFocused) onFocused() }
                .clickable(onClick = onOpen)
        ) {
            AppTileArt(app, width * 0.42f, width * 0.04f)
        }
    }
}
