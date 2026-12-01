package com.micinematic.launcher.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

/** Colors for the dark / light "liquid glass" look. */
@Immutable
data class LauncherColors(
    val isLight: Boolean,
    val glassTint: Color,
    val glassTintStrong: Color,
    val glassEdge: Color,
    val text: Color,
    val subtext: Color,
    val rowFocus: Color,
    val divider: Color,
    val accent: Color,
    val scrim: Color
)

fun launcherColors(themeMode: String, accent: Color): LauncherColors =
    if (themeMode == "LIGHT") {
        LauncherColors(
            isLight = true,
            glassTint = Color(0x8CF5F7FB),
            glassTintStrong = Color(0xC7F2F4F8),
            glassEdge = Color(0x99FFFFFF),
            text = Color(0xFF0B0F17),
            subtext = Color(0xFF4B5563),
            rowFocus = Color(0xFFFFFFFF),
            divider = Color(0x1F0B0F17),
            accent = accent,
            scrim = Color(0x33FFFFFF)
        )
    } else {
        LauncherColors(
            isLight = false,
            glassTint = Color(0x5C0E131C),
            glassTintStrong = Color(0xA60C1018),
            glassEdge = Color(0x59FFFFFF),
            text = Color.White,
            subtext = Color(0xFFB4BCC8),
            rowFocus = Color(0x40FFFFFF),
            divider = Color(0x1FFFFFFF),
            accent = accent,
            scrim = Color(0x66000000)
        )
    }

val LocalLauncherColors = compositionLocalOf { launcherColors("DARK", Color(0xFF38BDF8)) }

/**
 * The pre-blurred, downscaled wallpaper (made once per wallpaper on a background thread).
 * Glass panels draw the slice of it that sits behind them, so there's no per-frame blur at
 * all, which is what made the old frosted panels flicker on Android 9/10.
 */
class GlassBackdrop(val blurred: ImageBitmap?, rootSizeState: androidx.compose.runtime.State<IntSize>? = null) {
    private val sizeState = rootSizeState
    val rootSize: IntSize get() = sizeState?.value ?: IntSize.Zero
}

val LocalGlassBackdrop = staticCompositionLocalOf { GlassBackdrop(null) }

/**
 * Frosted "liquid glass": blurred wallpaper slice + translucent tint + soft top highlight
 * + a thin outline. [outline] 0.dp hides the outline.
 */
fun Modifier.liquidGlass(
    shape: Shape,
    tint: Color? = null,
    outline: Dp = 1.dp,
    strong: Boolean = false
): Modifier = composed {
    val backdrop = LocalGlassBackdrop.current
    val colors = LocalLauncherColors.current
    var origin by remember { mutableStateOf(Offset.Zero) }
    val fill = tint ?: if (strong) colors.glassTintStrong else colors.glassTint
    val base = this
        .onGloballyPositioned { origin = it.positionInRoot() }
        .clip(shape)
        .drawBehind {
            val bmp = backdrop.blurred
            val root = backdrop.rootSize
            if (bmp != null && root.width > 0 && root.height > 0) {
                val sx = bmp.width.toFloat() / root.width
                val sy = bmp.height.toFloat() / root.height
                val left = (origin.x * sx).toInt().coerceIn(0, bmp.width - 1)
                val top = (origin.y * sy).toInt().coerceIn(0, bmp.height - 1)
                val w = (size.width * sx).toInt().coerceIn(1, bmp.width - left)
                val h = (size.height * sy).toInt().coerceIn(1, bmp.height - top)
                drawImage(
                    image = bmp,
                    srcOffset = IntOffset(left, top),
                    srcSize = IntSize(w, h),
                    dstSize = IntSize(size.width.toInt().coerceAtLeast(1), size.height.toInt().coerceAtLeast(1)),
                    filterQuality = FilterQuality.Low
                )
            }
            drawRect(fill)
            drawRect(
                Brush.verticalGradient(
                    0f to Color.White.copy(alpha = if (colors.isLight) 0.20f else 0.10f),
                    0.45f to Color.Transparent
                )
            )
        }
    if (outline.value > 0f) {
        base.border(
            width = outline,
            brush = Brush.linearGradient(
                listOf(colors.glassEdge, colors.glassEdge.copy(alpha = colors.glassEdge.alpha * 0.25f), colors.glassEdge.copy(alpha = colors.glassEdge.alpha * 0.7f))
            ),
            shape = shape
        )
    } else base
}

/** Full-screen blurred wallpaper (for Settings, All Apps, Recents, Control Center). */
@Composable
fun BlurredWallpaperLayer(alpha: Float = 1f, dim: Color = LocalLauncherColors.current.scrim) {
    val backdrop = LocalGlassBackdrop.current
    Box(modifier = Modifier.fillMaxSize().graphicsLayer { this.alpha = alpha }) {
        backdrop.blurred?.let {
            Image(
                bitmap = it,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.Low,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(modifier = Modifier.fillMaxSize().background(dim))
    }
}

/**
 * Focusable wrapper with the shared TV focus look: slight zoom and a crisp white ring.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.tvFocusable(
    shape: Shape = RoundedCornerShape(14.dp),
    focusScale: Float = 1.06f,
    ring: Boolean = true,
    onFocus: (Boolean) -> Unit = {},
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) focusScale else 1f, tween(140), label = "tvFocusScale")
    this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .then(if (ring && focused) Modifier.border(2.5.dp, Color.White, shape) else Modifier)
        .onFocusChanged { focused = it.isFocused; onFocus(it.isFocused) }
        .combinedClickable(onClick = onClick, onLongClick = onLongClick)
}

@Suppress("unused")
private val keepFocusable = Modifier.focusable()
