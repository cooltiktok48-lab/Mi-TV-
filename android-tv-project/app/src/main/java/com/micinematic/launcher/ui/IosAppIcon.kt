package com.micinematic.launcher.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.micinematic.launcher.data.IconRepository
import com.micinematic.launcher.data.InstalledTvApp
import com.micinematic.launcher.data.LoadedIcon

val LocalIconRepository = staticCompositionLocalOf<IconRepository?> { null }
/** Package name of the chosen icon pack ("" = apps' own icons). */
val LocalIconPack = compositionLocalOf { "" }

/** iOS-style squircle (continuous-looking rounded square). */
fun squircleShape(size: Dp) = RoundedCornerShape(size * 0.235f)

/** Loads (or reads from cache) the app's icon without blocking the main thread. */
@Composable
fun rememberAppIcon(app: InstalledTvApp): LoadedIcon? {
    val repo = LocalIconRepository.current ?: return null
    val pack = LocalIconPack.current
    val key = "${app.packageName}|${app.activityName}|$pack|${app.customIconFilePath}"
    val icon by produceState(initialValue = repo.peek(app, pack), key) {
        value = repo.load(app, pack)
    }
    return icon
}

/** Just the squircle art: the app icon, or a monogram while it loads / if it has none. */
@Composable
fun AppIconArt(app: InstalledTvApp, size: Dp, modifier: Modifier = Modifier) {
    val icon = rememberAppIcon(app)
    val shape = squircleShape(size)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(Color(app.dominantColorHex).copy(alpha = 0.85f), Color(0xFF1F2937))
                )
            )
    ) {
        if (icon != null) {
            val img = remember(icon) { icon.bitmap.asImageBitmap() }
            Image(
                bitmap = img,
                contentDescription = app.displayLabel,
                contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.High,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = app.displayLabel.take(1).uppercase(),
                color = Color.White,
                fontSize = (size.value * 0.42f).sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/**
 * Home / All Apps icon: squircle, optional thin colored underline, label below.
 * Focus = gentle zoom + white ring + soft glow. OK opens, long-press / Menu opens options.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun IosAppIcon(
    app: InstalledTvApp,
    size: Dp,
    labelMode: String,
    showUnderline: Boolean,
    modifier: Modifier = Modifier,
    onFocused: () -> Unit = {},
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val colors = LocalLauncherColors.current
    val icon = rememberAppIcon(app)
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.14f else 1f, tween(150), label = "iconScale")
    val shape = squircleShape(size)
    val underline = icon?.let { Color(it.accentArgb) } ?: Color(app.dominantColorHex)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .width(size + 16.dp)
            .onPreviewKeyEvent { ev ->
                if (focused && onLongClick != null && ev.type == KeyEventType.KeyUp && ev.key == Key.Menu) {
                    onLongClick(); true
                } else false
            }
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .then(
                    if (focused) Modifier.shadow(18.dp, shape, ambientColor = underline, spotColor = underline)
                    else Modifier
                )
                .then(if (focused) Modifier.border(2.5.dp, Color.White, shape) else Modifier)
                .onFocusChanged {
                    focused = it.isFocused
                    if (it.isFocused) onFocused()
                }
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
        ) {
            AppIconArt(app = app, size = size)
        }
        if (false && showUnderline) {
            Spacer(Modifier.height(if (focused) 9.dp else 6.dp))
            Box(
                modifier = Modifier
                    .width(size * 0.62f)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(underline.copy(alpha = if (focused) 1f else 0.85f))
            )
        }
        if (labelMode != "NEVER") {
            Spacer(Modifier.height(5.dp))
            Text(
                text = if (labelMode == "ALWAYS" || focused) app.displayLabel else "",
                color = colors.text,
                fontSize = 11.sp,
                fontWeight = if (focused) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().height(15.dp)
            )
        }
    }
}
