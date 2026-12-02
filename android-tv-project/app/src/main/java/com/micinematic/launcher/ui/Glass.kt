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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.asImageBitmap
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
 *
 * [blurred] is the heavy blur (full-screen backgrounds, Frosted style); [glass] is the light
 * "Liquid Glass" copy (1/8 size, small box blur, slightly desaturated) used behind the dock.
 */
class GlassBackdrop(
    val blurred: ImageBitmap?,
    rootSizeState: androidx.compose.runtime.State<IntSize>? = null,
    val glass: ImageBitmap? = blurred,
    val style: String = "LIQUID"
) {
    private val sizeState = rootSizeState
    val rootSize: IntSize get() = sizeState?.value ?: IntSize.Zero
}

val LocalGlassBackdrop = staticCompositionLocalOf { GlassBackdrop(null) }

private val RimColors = listOf(Color(0x80FFFFFF), Color(0x33FFFFFF), Color(0x14FFFFFF), Color(0x26FFFFFF), Color(0x66FFFFFF))
private val RimStops = floatArrayOf(0f, 0.22f, 0.5f, 0.78f, 1f)

/**
 * "Liquid glass" drawn the way tvOS-style launchers draw it on Android 9/10:
 * blurred wallpaper slice + #47121218 tint + two soft top sheens + a faint bottom shade
 * + a 1.2 dp rim whose brightness runs diagonally (bright top-left, faint middle, brighter
 * bottom-right). [outline] 0.dp hides the rim.
 */
fun Modifier.liquidGlass(
    shape: Shape,
    tint: Color? = null,
    outline: Dp = 1.2.dp,
    strong: Boolean = false
): Modifier = composed {
    val backdrop = LocalGlassBackdrop.current
    val colors = LocalLauncherColors.current
    var origin by remember { mutableStateOf(Offset.Zero) }
    val frosted = backdrop.style == "FROSTED"
    val fill = tint ?: when {
        colors.isLight -> if (strong) colors.glassTintStrong else colors.glassTint
        strong -> Color(0x9E0E1118)
        frosted -> Color(0x5C0E131C)
        else -> Color(0x47121218)
    }
    val base = this
        .onGloballyPositioned { origin = it.positionInRoot() }
        .clip(shape)
        .drawBehind {
            val bmp = if (frosted) backdrop.blurred else (backdrop.glass ?: backdrop.blurred)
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
            drawRect(Brush.verticalGradient(0f to Color(0x33FFFFFF), 0.45f to Color.Transparent, endY = size.height))
            drawRect(Brush.verticalGradient(0f to Color(0x1AFFFFFF), 0.5f to Color.Transparent, endY = size.height))
            drawRect(Brush.verticalGradient(0f to Color.Transparent, 0.6f to Color.Transparent, 1f to Color(0x1A000000), endY = size.height))
        }
    if (outline.value > 0f) {
        base.border(
            width = outline,
            brush = Brush.linearGradient(*Array(RimColors.size) { i -> RimStops[i] to RimColors[i] }),
            shape = shape
        )
    } else base
}

/**
 * Soft two-layer drop shadow under a glass shelf (#99000000 blur 5 dp, y+3; #66000000 blur
 * 18 dp, y+11), rendered once into a bitmap per size, so it costs nothing per frame.
 * Put it before [liquidGlass] in the modifier chain.
 */
fun Modifier.glassShadow(corner: Dp): Modifier = drawWithCache {
    val margin = 30.dp.toPx()
    val scale = 0.5f
    val bw = ((size.width + margin * 2) * scale).toInt().coerceAtLeast(1)
    val bh = ((size.height + margin * 2) * scale).toInt().coerceAtLeast(1)
    val bmp = android.graphics.Bitmap.createBitmap(bw, bh, android.graphics.Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(bmp)
    val r = corner.toPx() * scale
    val m = margin * scale
    val w = size.width * scale
    val h = size.height * scale
    fun layer(color: Int, blurDp: Float, dyDp: Float, spreadDp: Float) {
        val blur = (blurDp.dp.toPx() * scale).coerceAtLeast(0.5f)
        val dy = dyDp.dp.toPx() * scale
        val sp = spreadDp.dp.toPx() * scale
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            maskFilter = android.graphics.BlurMaskFilter(blur, android.graphics.BlurMaskFilter.Blur.NORMAL)
        }
        c.drawRoundRect(android.graphics.RectF(m - sp, m + dy - sp, m + w + sp, m + h + dy + sp), r + sp, r + sp, p)
    }
    layer(0x99000000.toInt(), 5f, 3f, 0f)
    layer(0x66000000, 18f, 11f, 2f)
    val img = bmp.asImageBitmap()
    onDrawBehind {
        drawImage(
            image = img,
            dstOffset = IntOffset(-margin.toInt(), -margin.toInt()),
            dstSize = IntSize((size.width + margin * 2).toInt(), (size.height + margin * 2).toInt()),
            filterQuality = FilterQuality.Low
        )
    }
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
