package com.micinematic.launcher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.micinematic.launcher.data.InstalledTvApp
import com.micinematic.launcher.data.LoadedIcon

/** TVOS (icon on its own colour) or BANNER (the app's TV banner). */
val LocalTileStyle = compositionLocalOf { "TVOS" }

/** Corner radius for the "Icon Corner Radius" setting, scaled with the tile width. */
fun tileCorner(index: Int, width: Dp): Dp {
    val h = width * 0.6f
    return when (index.coerceIn(0, 4)) {
        0 -> width * (4f / 154f)
        1 -> width * (10f / 154f)
        2 -> width * (16f / 154f)
        3 -> width * (24f / 154f)
        else -> h / 2
    }
}

@Composable
fun rememberAppTile(app: InstalledTvApp): LoadedIcon? {
    val repo = LocalIconRepository.current ?: return null
    val pack = LocalIconPack.current
    val style = LocalTileStyle.current
    val key = "${app.packageName}|${app.activityName}|$pack|$style|${app.customIconFilePath}"
    val tile by produceState(initialValue = repo.peekTile(app, pack, style), key) {
        value = repo.loadTile(app, pack, style)
    }
    return tile
}

/** The 5:3 tile picture alone (used by Home, folders, previews, Recent Apps). */
@Composable
fun AppTileArt(app: InstalledTvApp, width: Dp, corner: Dp, modifier: Modifier = Modifier) {
    val tile = rememberAppTile(app)
    val shape = RoundedCornerShape(corner)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(width, width * 0.6f)
            .clip(shape)
            .background(Color(0xFF2C2C2E))
    ) {
        if (tile != null) {
            val img = remember(tile) { tile.bitmap.asImageBitmap() }
            Image(
                bitmap = img,
                contentDescription = app.displayLabel,
                contentScale = ContentScale.FillBounds,
                filterQuality = FilterQuality.Medium,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                app.displayLabel.take(1).uppercase(),
                color = Color.White.copy(alpha = 0.85f),
                fontSize = (width.value * 0.2f).sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

private val TileRim = listOf(Color(0x66FFFFFF), Color(0x1FFFFFFF), Color(0x0DFFFFFF), Color(0x1AFFFFFF), Color(0x33FFFFFF))
private val TileRimFocused = listOf(Color(0xFFFFFFFF), Color(0xEEFFFFFF), Color(0xCCFFFFFF), Color(0xE6FFFFFF), Color(0xFFFFFFFF))

/**
 * A focusable 5:3 tile with the tvOS focus look: lift + zoom, soft shadow, a light sweep across
 * the tile, a corner highlight and a brighter rim; the name fades in underneath.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TvTileFrame(
    width: Dp,
    corner: Dp,
    label: String,
    labelMode: String,
    underline: Color?,
    animations: Boolean,
    modifier: Modifier = Modifier,
    onFocused: () -> Unit = {},
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
    art: @Composable () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val focusT by animateFloatAsState(
        targetValue = if (focused) 1f else 0f,
        animationSpec = tween(if (focused) 260 else 300, easing = LinearOutSlowInEasing),
        label = "tileFocus"
    )
    val sweep = remember { Animatable(0f) }
    LaunchedEffect(focused) {
        if (focused && animations) {
            sweep.snapTo(0f)
            sweep.animateTo(1f, tween(750, easing = FastOutSlowInEasing))
        }
    }
    val height = width * 0.6f
    val shape = RoundedCornerShape(corner)
    val zoom = if (animations) 0.12f else 0.06f
    val showLabel = labelMode == "ALWAYS" || (labelMode != "NEVER" && focused)
    val labelAlpha by animateFloatAsState(if (showLabel) 1f else 0f, tween(200), label = "tileLabel")

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .width(width)
            .onPreviewKeyEvent { ev ->
                if (focused && onLongClick != null && ev.type == KeyEventType.KeyUp && ev.key == Key.Menu) {
                    onLongClick(); true
                } else false
            }
    ) {
        Box(
            modifier = Modifier
                .size(width, height)
                .graphicsLayer {
                    val s = 1f + zoom * focusT
                    scaleX = s; scaleY = s
                    translationY = -3.dp.toPx() * focusT
                    shadowElevation = 18.dp.toPx() * focusT
                    this.shape = shape
                    clip = false
                }
                .onFocusChanged {
                    focused = it.isFocused
                    if (it.isFocused) onFocused()
                }
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .drawWithContent {
                        drawContent()
                        if (focusT > 0.01f) {
                            // Corner highlight (top-left glow).
                            drawRect(
                                Brush.radialGradient(
                                    listOf(Color.White.copy(alpha = 0.32f * focusT), Color.Transparent),
                                    center = Offset(size.width * 0.3f, -size.height * 0.25f),
                                    radius = size.width * 0.9f
                                )
                            )
                        }
                        val p = sweep.value
                        if (focused && p > 0f && p < 1f) {
                            val bar = 72.dp.toPx()
                            val x = -bar + (size.width + bar * 2) * p
                            rotate(18f, pivot = Offset(x, size.height / 2)) {
                                drawRect(
                                    Brush.horizontalGradient(
                                        listOf(Color.Transparent, Color(0x33FFFFFF), Color.Transparent),
                                        startX = x - bar / 2, endX = x + bar / 2
                                    ),
                                    topLeft = Offset(x - bar / 2, -size.height),
                                    size = androidx.compose.ui.geometry.Size(bar, size.height * 3)
                                )
                            }
                        }
                    }
            ) { art() }
            Box(
                Modifier.fillMaxSize().border(
                    width = if (focused) 2.5.dp else 1.dp,
                    brush = Brush.linearGradient(if (focused) TileRimFocused else TileRim),
                    shape = shape
                )
            )
        }
        if (underline != null) {
            Spacer(Modifier.height(7.dp))
            Box(
                Modifier.width(width * 0.42f).height(4.dp).clip(RoundedCornerShape(2.dp))
                    .background(underline.copy(alpha = if (focused) 1f else 0.85f))
            )
        }
        if (labelMode != "NEVER") {
            Text(
                label,
                style = TextStyle(shadow = Shadow(Color(0xB3000000), Offset(0f, 1f), 8f)),
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(top = if (underline != null) 3.dp else 8.dp)
                    .width(width + 20.dp)
                    .height(16.dp)
                    .graphicsLayer {
                        alpha = labelAlpha
                        translationY = -6.dp.toPx() * (1f - labelAlpha)
                    }
            )
        }
    }
}

/** App tile: TvTileFrame + the app's 5:3 art. */
@Composable
fun TvAppTile(
    app: InstalledTvApp,
    width: Dp,
    corner: Dp,
    labelMode: String,
    showUnderline: Boolean,
    animations: Boolean,
    modifier: Modifier = Modifier,
    onFocused: () -> Unit = {},
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val tile = rememberAppTile(app)
    val accent = tile?.let { Color(it.accentArgb) } ?: Color(app.dominantColorHex)
    TvTileFrame(
        width = width,
        corner = corner,
        label = app.displayLabel,
        labelMode = labelMode,
        underline = if (showUnderline) accent else null,
        animations = animations,
        modifier = modifier,
        onFocused = onFocused,
        onLongClick = onLongClick,
        onClick = onClick
    ) { AppTileArt(app, width, corner) }
}

/** Folder tile: a frosted tile with up to six of its apps in a 3×2 grid. */
@Composable
fun TvFolderTile(
    name: String,
    apps: List<InstalledTvApp>,
    width: Dp,
    corner: Dp,
    labelMode: String,
    animations: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    TvTileFrame(
        width = width,
        corner = corner,
        label = name,
        labelMode = if (labelMode == "NEVER") "FOCUSED" else labelMode,
        underline = null,
        animations = animations,
        modifier = modifier,
        onClick = onClick
    ) {
        val gap = width * (6f / 154f)
        val mini = (width * (114f / 154f) - gap * 2) / 3
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color(0x59FFFFFF), Color(0x26FFFFFF)))
            )
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                apps.take(6).chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                        row.forEach { AppTileArt(it, mini, mini * 0.14f) }
                        repeat(3 - row.size) { Spacer(Modifier.size(mini, mini * 0.6f)) }
                    }
                }
                if (apps.isEmpty()) {
                    Text(name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

/** "All Apps" tile used at the end of the dock. */
@Composable
fun TvAllAppsTile(
    width: Dp,
    corner: Dp,
    labelMode: String,
    showUnderline: Boolean,
    animations: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    TvTileFrame(
        width = width, corner = corner, label = "All Apps", labelMode = labelMode,
        underline = if (showUnderline) Color(0xB3FFFFFF) else null,
        animations = animations, modifier = modifier, onClick = onClick
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF6B7280), Color(0xFF374151))))
        ) { Icon(Icons.Rounded.Apps, "All Apps", tint = Color.White, modifier = Modifier.size(width * 0.22f)) }
    }
}
