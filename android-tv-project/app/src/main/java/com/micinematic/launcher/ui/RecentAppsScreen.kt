package com.micinematic.launcher.ui

import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.micinematic.launcher.data.InstalledTvApp
import com.micinematic.launcher.system.QuickSettingsBridge
import com.micinematic.launcher.system.RamInfo
import com.micinematic.launcher.system.RecentAppEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * iPhone-style app switcher: big cards in a row over the blurred wallpaper.
 * Data comes from Android's Usage Access (the user grants it once). "Close" frees the app's
 * background memory (killBackgroundProcesses); Android doesn't allow a launcher to force-stop apps.
 */
@Composable
fun RecentAppsScreen(
    installedApps: List<InstalledTvApp>,
    quickSettings: QuickSettingsBridge,
    resumeTick: Int,
    onOpenApp: (InstalledTvApp) -> Unit,
    onMessage: (String) -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val colors = LocalLauncherColors.current
    val byPkg = remember(installedApps) { installedApps.associateBy { it.packageName } }
    var hasAccess by remember { mutableStateOf(quickSettings.hasUsageAccess()) }
    var recents by remember { mutableStateOf<List<RecentAppEntry>?>(null) }
    var ram by remember { mutableStateOf<RamInfo?>(null) }
    var closed by remember { mutableStateOf(setOf<String>()) }
    var menuFor by remember { mutableStateOf<InstalledTvApp?>(null) }

    LaunchedEffect(resumeTick, installedApps.size) {
        hasAccess = quickSettings.hasUsageAccess()
        recents = withContext(Dispatchers.IO) { quickSettings.recentApps(byPkg.keys, 12) }
    }
    LaunchedEffect(Unit) {
        while (true) {
            ram = withContext(Dispatchers.IO) { quickSettings.ramInfo() }
            delay(3000)
        }
    }

    val visible = recents.orEmpty().filter { it.packageName !in closed }.mapNotNull { e -> byPkg[e.packageName]?.let { it to e } }
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(visible.isNotEmpty(), hasAccess) { delay(150); runCatching { firstFocus.requestFocus() } }

    Box(modifier = Modifier.fillMaxSize()) {
        BlurredWallpaperLayer()

        Text(
            "Recent Apps", color = colors.text, fontSize = 22.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.TopStart).padding(start = 48.dp, top = 30.dp)
        )
        ram?.let { r ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.align(Alignment.TopEnd).padding(end = 48.dp, top = 30.dp)
                    .liquidGlass(RoundedCornerShape(50)).padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
                Icon(Icons.Rounded.Memory, null, tint = colors.text, modifier = Modifier.size(16.dp))
                Text(r.label(), color = colors.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        when {
            !hasAccess -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.align(Alignment.Center).widthIn(max = 520.dp)
                    .liquidGlass(RoundedCornerShape(26.dp), strong = true).padding(24.dp)
            ) {
                Text("Allow Usage Access", color = colors.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Android only tells a launcher which apps you used recently after you turn on Usage Access for MI CINEMATIC LAUNCHER. Nothing leaves your TV.",
                    color = colors.subtext, fontSize = 13.sp, textAlign = TextAlign.Center
                )
                Box(
                    modifier = Modifier.focusRequester(firstFocus)
                        .tvFocusable(shape = RoundedCornerShape(14.dp)) {
                            quickSettings.openUsageAccessSettings().onFailure { onMessage(it.message ?: "") }
                        }
                        .clip(RoundedCornerShape(14.dp)).background(colors.accent)
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                ) { Text("Open Usage Access", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
            }
            recents == null -> Unit
            visible.isEmpty() -> Text(
                "No recent apps yet. Apps you open will show up here.",
                color = colors.subtext, fontSize = 15.sp, modifier = Modifier.align(Alignment.Center)
            )
            else -> LazyRow(
                horizontalArrangement = Arrangement.spacedBy(28.dp),
                contentPadding = PaddingValues(horizontal = 64.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.align(Alignment.Center).fillMaxWidth()
            ) {
                itemsIndexed(visible, key = { _, it -> it.first.packageName }) { idx, (app, entry) ->
                    RecentCard(
                        app = app,
                        lastUsedMs = entry.lastUsedMs,
                        modifier = if (idx == 0) Modifier.focusRequester(firstFocus) else Modifier,
                        onOpen = { onOpenApp(app) },
                        onMenu = { menuFor = app }
                    )
                }
            }
        }

        Text(
            "OK opens · hold OK or press Menu to Close (frees its background memory; Android doesn't let launchers force-stop apps)",
            color = colors.subtext, fontSize = 11.sp, textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp, start = 48.dp, end = 48.dp)
        )

        menuFor?.let { app ->
            RecentActionSheet(
                app = app,
                onOpen = { menuFor = null; onOpenApp(app) },
                onCloseApp = {
                    quickSettings.closeBackgroundApp(app.packageName)
                        .onSuccess { closed = closed + app.packageName; onMessage("Freed ${app.displayLabel}'s background memory") }
                        .onFailure { onMessage(it.message ?: "Couldn't close ${app.displayLabel}") }
                    menuFor = null
                },
                onDismiss = { menuFor = null }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RecentCard(
    app: InstalledTvApp,
    lastUsedMs: Long,
    modifier: Modifier,
    onOpen: () -> Unit,
    onMenu: () -> Unit
) {
    val colors = LocalLauncherColors.current
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.07f else 0.96f, tween(160), label = "recentScale")
    val shape = RoundedCornerShape(30.dp)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .onPreviewKeyEvent { ev ->
                if (focused && ev.type == KeyEventType.KeyUp && ev.key == Key.Menu) { onMenu(); true } else false
            }
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .size(width = 230.dp, height = 300.dp)
                .liquidGlass(shape, strong = focused)
                .then(if (focused) Modifier.border(2.5.dp, Color.White, shape) else Modifier)
                .onFocusChanged { focused = it.isFocused }
                .combinedClickable(onClick = onOpen, onLongClick = onMenu)
                .padding(16.dp)
        ) {
            AppIconArt(app = app, size = 110.dp)
            Spacer(Modifier.height(18.dp))
            Text(
                app.displayLabel, color = colors.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text(
                DateUtils.getRelativeTimeSpanString(lastUsedMs, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString(),
                color = colors.subtext, fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun RecentActionSheet(
    app: InstalledTvApp,
    onOpen: () -> Unit,
    onCloseApp: () -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    val colors = LocalLauncherColors.current
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(80); runCatching { first.requestFocus() } }
    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().background(Color(0x66000000))) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.width(320.dp).liquidGlass(RoundedCornerShape(24.dp), strong = true).padding(16.dp)
        ) {
            Text(app.displayLabel, color = colors.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            SheetButton("Open", Modifier.focusRequester(first), onOpen)
            SheetButton("Close (free background memory)", Modifier, onCloseApp, danger = true)
            SheetButton("Cancel", Modifier, onDismiss)
        }
    }
}

@Composable
internal fun SheetButton(label: String, modifier: Modifier, onClick: () -> Unit, danger: Boolean = false) {
    val colors = LocalLauncherColors.current
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier.fillMaxWidth()
            .tvFocusable(shape = shape, focusScale = 1.02f, onClick = onClick)
            .clip(shape).background(colors.glassTint).padding(horizontal = 14.dp, vertical = 11.dp)
    ) {
        Text(label, color = if (danger) Color(0xFFFF453A) else colors.text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}
