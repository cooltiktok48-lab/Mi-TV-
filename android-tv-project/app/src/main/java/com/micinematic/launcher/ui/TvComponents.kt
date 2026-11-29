package com.micinematic.launcher.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.micinematic.launcher.data.AppDiscoveryRepository
import com.micinematic.launcher.data.DeviceImageItem
import com.micinematic.launcher.data.DynamicClockConfig
import com.micinematic.launcher.data.FolderRecord
import com.micinematic.launcher.data.InstalledTvApp
import java.io.File

@Composable
fun TvGlassButton(
    label: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    accentColor: Color = Color(0xFF3B82F6),
    danger: Boolean = false,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.04f else 1f,
        animationSpec = tween(160),
        label = "btnScale"
    )
    val bgColor = when {
        focused && danger -> Color(0xFFDC2626)
        focused -> accentColor
        danger -> Color(0x38DC2626)
        selected -> accentColor.copy(alpha = 0.36f)
        else -> Color(0x4D0D1526)
    }
    val borderColor = when {
        focused -> Color.White
        selected -> accentColor.copy(alpha = 0.8f)
        else -> Color(0x2EFFFFFF)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .border(if (focused) 2.dp else 1.dp, borderColor, RoundedCornerShape(14.dp))
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp)
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = if (focused || selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun TvToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accentColor: Color,
    onToggle: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (focused) Color(0x333B82F6) else Color(0x420A101E))
            .border(if (focused) 2.dp else 1.dp, if (focused) Color.White else Color(0x1FFFFFFF), RoundedCornerShape(16.dp))
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onToggle)
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
            Text(text = title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            if (subtitle.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(text = subtitle, color = Color(0xB3CBD5E1), fontSize = 12.sp)
            }
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(if (checked) accentColor else Color(0x2EFFFFFF))
                .padding(horizontal = 14.dp, vertical = 6.dp)
        ) {
            Text(
                text = if (checked) "ON" else "OFF",
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun TvStepperRow(
    title: String,
    valueText: String,
    accentColor: Color,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x420A101E))
            .border(1.dp, Color(0x1FFFFFFF), RoundedCornerShape(16.dp))
            .padding(horizontal = 18.dp, vertical = 12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(text = valueText, color = Color(0xFF93C5FD), fontSize = 12.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TvGlassButton(label = " - ", accentColor = accentColor, onClick = onDecrease)
            TvGlassButton(label = " + ", accentColor = accentColor, onClick = onIncrease)
        }
    }
}

@Composable
fun SmartDynamicIslandStatusPill(
    mediaPlaying: Boolean,
    mediaTitle: String,
    mediaArtist: String,
    activeProfileName: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val statusText = if (mediaPlaying && mediaTitle.isNotBlank()) {
        "♪ $mediaTitle · ${mediaArtist.ifBlank { "Now Playing" }}"
    } else {
        "Wi-Fi Ready · $activeProfileName"
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xD9070B14),
                        Color(0xEB0E1629),
                        Color(0xD9070B14)
                    )
                )
            )
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) Color.White else accentColor.copy(alpha = 0.45f),
                shape = RoundedCornerShape(999.dp)
            )
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(if (mediaPlaying) accentColor else Color(0xFF34D399))
            )
            AnimatedContent(
                targetState = statusText,
                transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(180)) },
                label = "islandStatus"
            ) { txt ->
                Text(
                    text = txt,
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun DynamicIslandClockPill(
    formattedTime: String,
    config: DynamicClockConfig,
    accentColor: Color,
    parallaxX: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val corner = config.cornerRadiusDp.dp
    val shiftX = if (config.depthCoupled) parallaxX * -0.45f else 0f
    val isDepthStyle = config.style == "IPHONE_DEPTH"
    val resolvedWeight = when (config.fontWeightStyle) {
        "ULTRA_THIN" -> FontWeight.Thin
        "MEDIUM" -> FontWeight.Medium
        "BOLD" -> FontWeight.Bold
        else -> FontWeight.Light
    }

    if (isDepthStyle) {
        val parts = formattedTime.split(" ")
        val timeDigits = parts.firstOrNull() ?: formattedTime
        val amPm = parts.getOrNull(1).orEmpty()

        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .graphicsLayer {
                    translationX = shiftX
                    scaleX = if (focused) 1.04f else 1f
                    scaleY = if (focused) 1.04f else 1f
                }
                .clip(RoundedCornerShape(corner))
                .background(
                    if (focused) Color(0x38070B14)
                    else if (config.glowAlpha > 0.08f) accentColor.copy(alpha = (config.glowAlpha * 0.14f).coerceIn(0f, 0.22f))
                    else Color.Transparent
                )
                .then(
                    if (focused || config.borderAlpha > 0.02f) {
                        Modifier.border(
                            width = if (focused) 2.dp else 1.dp,
                            color = if (focused) Color.White else Color.White.copy(alpha = config.borderAlpha),
                            shape = RoundedCornerShape(corner)
                        )
                    } else Modifier
                )
                .onFocusChanged { focused = it.isFocused }
                .focusable()
                .clickable(onClick = onClick)
                .padding(horizontal = 24.dp, vertical = 8.dp)
        ) {
            AnimatedContent(
                targetState = timeDigits to amPm,
                transitionSpec = {
                    when (config.animationStyle) {
                        "SLIDE" -> (slideInVertically { it / 2 } + fadeIn(tween(260))) togetherWith
                            (slideOutVertically { -it / 2 } + fadeOut(tween(200)))
                        "CRISP" -> fadeIn(tween(80)) togetherWith fadeOut(tween(60))
                        else -> fadeIn(tween(320)) togetherWith fadeOut(tween(220))
                    }
                },
                label = "depthClockDigits"
            ) { (digits, meridiem) ->
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = digits,
                        color = Color.White.copy(alpha = (0.58f + config.glassAlpha * 0.35f).coerceIn(0.45f, 0.94f)),
                        fontSize = (74f * config.sizeScale).sp,
                        fontWeight = resolvedWeight,
                        letterSpacing = 2.sp
                    )
                    if (meridiem.isNotBlank()) {
                        Text(
                            text = meridiem,
                            color = accentColor.copy(alpha = 0.88f),
                            fontSize = (20f * config.sizeScale).sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(bottom = (12f * config.sizeScale).dp)
                        )
                    }
                }
            }
        }
    } else {
        Box(
            modifier = modifier
                .graphicsLayer {
                    translationX = shiftX
                    scaleX = if (focused) 1.05f else 1f
                    scaleY = if (focused) 1.05f else 1f
                }
                .clip(RoundedCornerShape(corner))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF121A2E).copy(alpha = (config.glassAlpha + 0.14f).coerceIn(0.18f, 0.92f)),
                            Color(0xFF070B14).copy(alpha = (config.glassAlpha + 0.08f).coerceIn(0.14f, 0.9f))
                        )
                    )
                )
                .then(
                    if (focused || config.borderAlpha > 0.02f) {
                        Modifier.border(
                            width = if (focused) 2.dp else 1.dp,
                            color = if (focused) Color.White else Color.White.copy(alpha = config.borderAlpha.coerceIn(0.08f, 0.5f)),
                            shape = RoundedCornerShape(corner)
                        )
                    } else Modifier
                )
                .onFocusChanged { focused = it.isFocused }
                .focusable()
                .clickable(onClick = onClick)
                .padding(
                    horizontal = (22f * config.sizeScale).dp,
                    vertical = (10f * config.sizeScale).dp
                )
        ) {
            AnimatedContent(
                targetState = formattedTime,
                transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(200)) },
                label = "clockText"
            ) { timeStr ->
                Text(
                    text = timeStr,
                    color = Color.White,
                    fontSize = (21f * config.sizeScale).sp,
                    fontWeight = resolvedWeight,
                    letterSpacing = 1.sp
                )
            }
        }
    }
}

/**
 * Curated Apple tvOS glass color themes for per-app customization.
 */
fun resolveTvOsPresetColors(presetKey: String, autoBrandHex: Long): Pair<Color, Color> {
    val theme = presetKey.substringBefore(":", "AUTO")
    return when (theme) {
        "OBSIDIAN" -> Color(0xFF1E293B) to Color(0xFF090D16)
        "CRIMSON" -> Color(0xFFDC2626) to Color(0xFF450A0A)
        "GOLD" -> Color(0xFFD97706) to Color(0xFF451A03)
        "SAPPHIRE" -> Color(0xFF2563EB) to Color(0xFF0F172A)
        "EMERALD" -> Color(0xFF10B981) to Color(0xFF064E3B)
        "VIOLET" -> Color(0xFF7C3AED) to Color(0xFF2E1065)
        "ROSE" -> Color(0xFFDB2777) to Color(0xFF500724)
        else -> {
            val top = Color(autoBrandHex)
            val bottom = Color(
                red = (top.red * 0.35f).coerceIn(0.04f, 1f),
                green = (top.green * 0.35f).coerceIn(0.04f, 1f),
                blue = (top.blue * 0.42f).coerceIn(0.06f, 1f),
                alpha = 1f
            )
            top to bottom
        }
    }
}

/**
 * Apple TV (tvOS) App Icon Card with 3D parallax focus elevation, widescreen 16:10 or continuous
 * squircle proportion, full-bleed banner or layered 3D emblem, glossy top specular reflection,
 * and long-press OK / Customize support.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppTileCard(
    app: InstalledTvApp,
    appRepo: AppDiscoveryRepository,
    iconSizeDp: Int,
    showLabel: Boolean,
    selectedOnlyLabels: Boolean = false,
    iconShapeStyle: String = "TVOS_WIDE",
    tvOsGlossSheen: Boolean = true,
    customPreset: String? = null,
    accentColor: Color,
    isFavorite: Boolean = false,
    onFocused: () -> Unit = {},
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.11f else 1f,
        animationSpec = tween(175),
        label = "tvOsScale"
    )
    val emblemScale by animateFloatAsState(
        targetValue = if (focused) 1.08f else 1f,
        animationSpec = tween(190),
        label = "tvOsEmblemScale"
    )
    val liftY by animateFloatAsState(
        targetValue = if (focused) -7f else 0f,
        animationSpec = tween(175),
        label = "tvOsLift"
    )

    val bannerBitmap = remember(app.packageName, app.bannerDrawable) {
        app.bannerDrawable?.let { runCatching { appRepo.drawableToBitmap(it).asImageBitmap() }.getOrNull() }
    }
    val iconBitmap = remember(app.packageName, app.iconDrawable) {
        app.iconDrawable?.let { runCatching { appRepo.drawableToBitmap(it).asImageBitmap() }.getOrNull() }
    }

    val presetStr = customPreset.orEmpty()
    val fitMode = presetStr.substringAfter(":", "AUTO")
    val (gradTop, gradBottom) = remember(presetStr, app.dominantColorHex) {
        resolveTvOsPresetColors(presetStr, app.dominantColorHex)
    }

    val isWide = iconShapeStyle == "TVOS_WIDE"
    val isSquircle = iconShapeStyle == "TVOS_SQUIRCLE"
    val cardWidth: Dp = when {
        isWide -> (iconSizeDp * 1.62f).dp
        isSquircle -> (iconSizeDp * 1.14f).dp
        else -> (iconSizeDp * 1.25f).dp
    }
    val cardHeight: Dp = when {
        isWide -> iconSizeDp.dp
        isSquircle -> (iconSizeDp * 1.14f).dp
        else -> iconSizeDp.dp
    }
    val cornerRadius: Dp = when {
        isWide -> 20.dp
        isSquircle -> (iconSizeDp * 0.30f).dp
        else -> 18.dp
    }
    val labelVisible = showLabel && (!selectedOnlyLabels || focused)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(cardWidth + 8.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationY = liftY
            }
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .focusable()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(vertical = 4.dp)
    ) {
        // Apple tvOS Layered Glass Icon Card
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .width(cardWidth)
                .height(cardHeight)
                .clip(RoundedCornerShape(cornerRadius))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(gradTop, gradBottom)
                    )
                )
                .border(
                    width = if (focused) 2.5.dp else 1.dp,
                    brush = Brush.verticalGradient(
                        colors = if (focused) {
                            listOf(Color.White, accentColor.copy(alpha = 0.9f))
                        } else {
                            listOf(Color.White.copy(alpha = 0.34f), Color.White.copy(alpha = 0.08f))
                        }
                    ),
                    shape = RoundedCornerShape(cornerRadius)
                )
        ) {
            // Subtle inner ambient radial highlight
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (focused) 0.22f else 0.10f),
                                Color.Transparent
                            )
                        )
                    )
            )

            // Icon / Banner Content Layer
            val hasCustomFile = app.customIconFilePath != null && File(app.customIconFilePath).exists()
            when {
                hasCustomFile -> {
                    AsyncImage(
                        model = File(app.customIconFilePath!!),
                        contentDescription = app.displayLabel,
                        contentScale = if (fitMode == "EMBLEM") ContentScale.Fit else ContentScale.Crop,
                        modifier = if (fitMode == "EMBLEM") {
                            Modifier
                                .size((cardHeight.value * 0.68f).dp)
                                .graphicsLayer {
                                    scaleX = emblemScale
                                    scaleY = emblemScale
                                }
                        } else {
                            Modifier.fillMaxSize()
                        }
                    )
                }
                fitMode == "MONOGRAM" -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 10.dp)
                            .graphicsLayer {
                                scaleX = emblemScale
                                scaleY = emblemScale
                            }
                    ) {
                        Text(
                            text = app.displayLabel.take(2).uppercase(),
                            color = Color.White,
                            fontSize = (cardHeight.value * 0.34f).sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.5.sp
                        )
                        if (isWide) {
                            Text(
                                text = app.displayLabel,
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                fitMode == "COVER" && (bannerBitmap != null || iconBitmap != null) -> {
                    Image(
                        bitmap = (bannerBitmap ?: iconBitmap)!!,
                        contentDescription = app.displayLabel,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                isWide && fitMode == "AUTO" && bannerBitmap != null -> {
                    Image(
                        bitmap = bannerBitmap,
                        contentDescription = app.displayLabel,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                iconBitmap != null -> {
                    // Apple tvOS Elevated 3D Emblem over ambient brand glass backdrop
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 10.dp)
                            .graphicsLayer {
                                scaleX = emblemScale
                                scaleY = emblemScale
                            }
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size((cardHeight.value * 0.66f).dp)
                                .clip(RoundedCornerShape((cardHeight.value * 0.18f).dp))
                                .background(Color.Black.copy(alpha = 0.18f))
                                .border(
                                    0.8.dp,
                                    Color.White.copy(alpha = 0.24f),
                                    RoundedCornerShape((cardHeight.value * 0.18f).dp)
                                )
                                .padding(4.dp)
                        ) {
                            Image(
                                bitmap = iconBitmap,
                                contentDescription = app.displayLabel,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
                else -> {
                    Text(
                        text = app.displayLabel.take(2).uppercase(),
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Apple tvOS Glossy Top-Edge Specular Glass Reflection Sheen
            if (tvOsGlossSheen) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height((cardHeight.value * 0.44f).dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = if (focused) 0.26f else 0.14f),
                                    Color.White.copy(alpha = 0.03f),
                                    Color.Transparent
                                )
                            )
                        )
                )
            }

            // Favorite Star Indicator Badge in Top-Right Corner when pinned
            if (isFavorite) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(Color(0x9905070C))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text("★", color = accentColor, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Focused tvOS Ambient Drop Aura Line + Label
        if (focused) {
            Spacer(modifier = Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .width((cardWidth.value * 0.55f).dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(accentColor)
            )
        }

        if (labelVisible) {
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = app.displayLabel,
                color = if (focused) Color.White else Color(0xD9E2E8F0),
                fontSize = 12.sp,
                fontWeight = if (focused) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Complete Apple tvOS App Icon & Tile Customization Studio.
 * Allows customizing any app's icon from Local TV Storage OR built-in tvOS Glass Theme Presets,
 * changing icon fit mode (Auto Banner/Emblem, 3D Emblem, Full-Bleed Cover, Cinema Monogram),
 * renaming the app, pinning/reordering Favorites, assigning folders, or hiding the app.
 */
@Composable
fun TvAppCustomizationDialog(
    app: InstalledTvApp,
    appRepo: AppDiscoveryRepository,
    iconSizeDp: Int,
    iconShapeStyle: String,
    tvOsGlossSheen: Boolean,
    currentPreset: String?,
    isFavorite: Boolean,
    isHidden: Boolean,
    folders: List<FolderRecord>,
    accentColor: Color,
    onLaunchApp: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMoveFavorite: (Int) -> Unit,
    onPickLocalCustomIcon: () -> Unit,
    onOpenSystemIconPicker: () -> Unit,
    onSelectIconPreset: (String) -> Unit,
    onRestoreDefaultIcon: () -> Unit,
    onRenameApp: () -> Unit,
    onToggleHidden: () -> Unit,
    onToggleFolder: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val activeTheme = currentPreset?.substringBefore(":", "AUTO") ?: "AUTO"
    val activeFit = currentPreset?.substringAfter(":", "AUTO") ?: "AUTO"

    val themes = remember {
        listOf(
            "AUTO" to "Auto Brand",
            "OBSIDIAN" to "Apple TV Obsidian",
            "CRIMSON" to "Cinema Crimson",
            "GOLD" to "Royal Gold",
            "SAPPHIRE" to "Sapphire Pulse",
            "EMERALD" to "Emerald Matrix",
            "VIOLET" to "Cyber Violet",
            "ROSE" to "Sunset Rose"
        )
    }
    val fitModes = remember {
        listOf(
            "AUTO" to "Auto tvOS Banner/Emblem",
            "EMBLEM" to "3D tvOS Glass Emblem",
            "COVER" to "Full-Bleed Cover Crop",
            "MONOGRAM" to "Cinema Monogram Badge"
        )
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xE605070C))
            .padding(28.dp)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .widthIn(max = 820.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(Color(0xF80B101B))
                .border(1.dp, accentColor.copy(alpha = 0.5f), RoundedCornerShape(26.dp))
                .padding(24.dp)
        ) {
            // Header with Live Apple tvOS Icon Preview
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    AppTileCard(
                        app = app,
                        appRepo = appRepo,
                        iconSizeDp = iconSizeDp.coerceIn(56, 72),
                        showLabel = false,
                        iconShapeStyle = iconShapeStyle,
                        tvOsGlossSheen = tvOsGlossSheen,
                        customPreset = currentPreset,
                        accentColor = accentColor,
                        isFavorite = isFavorite,
                        onClick = onLaunchApp
                    )
                    Column {
                        Text(
                            text = "tvOS Icon Studio · ${app.displayLabel}",
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = app.packageName,
                            color = Color(0x99CBD5E1),
                            fontSize = 12.sp
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TvGlassButton("Launch App", selected = true, accentColor = accentColor, onClick = onLaunchApp)
                    TvGlassButton("Done", accentColor = accentColor, onClick = onDismiss)
                }
            }

            // 1. Custom Image From TV Storage / USB or Restore
            Text("1. Custom Icon Image (Local TV Storage / USB or System Picker):", color = Color(0xCCFFFFFF), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TvGlassButton("Browse TV Gallery Image", selected = true, accentColor = accentColor, onClick = onPickLocalCustomIcon)
                TvGlassButton("System File Picker", accentColor = accentColor, onClick = onOpenSystemIconPicker)
                if (app.customIconFilePath != null || currentPreset != null) {
                    TvGlassButton("Restore Default Icon", danger = true, accentColor = accentColor, onClick = onRestoreDefaultIcon)
                }
            }

            // 2. Built-in Apple tvOS Glass Theme Backdrop Presets
            Text("2. Apple tvOS Glass Backdrop Theme:", color = Color(0xCCFFFFFF), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(themes, key = { it.first }) { (themeCode, label) ->
                    val (swatchColor, _) = resolveTvOsPresetColors("$themeCode:$activeFit", app.dominantColorHex)
                    TvGlassButton(
                        label = label,
                        selected = activeTheme == themeCode,
                        accentColor = swatchColor
                    ) {
                        onSelectIconPreset("$themeCode:$activeFit")
                    }
                }
            }

            // 3. Apple tvOS Icon Layout / Fit Style
            Text("3. tvOS Icon Layout Mode:", color = Color(0xCCFFFFFF), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(fitModes, key = { it.first }) { (fitCode, label) ->
                    TvGlassButton(
                        label = label,
                        selected = activeFit == fitCode,
                        accentColor = accentColor
                    ) {
                        onSelectIconPreset("$activeTheme:$fitCode")
                    }
                }
            }

            // 4. Favorites Dock Order, Rename & Visibility
            Text("4. Home Dock, Label & Visibility:", color = Color(0xCCFFFFFF), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TvGlassButton(
                    label = if (isFavorite) "★ Unpin Favorite" else "☆ Pin to Home Dock",
                    selected = isFavorite,
                    accentColor = accentColor,
                    onClick = onToggleFavorite
                )
                if (isFavorite) {
                    TvGlassButton("← Move Left", accentColor = accentColor) { onMoveFavorite(-1) }
                    TvGlassButton("Move Right →", accentColor = accentColor) { onMoveFavorite(1) }
                }
                TvGlassButton("Rename App", accentColor = accentColor, onClick = onRenameApp)
                TvGlassButton(
                    label = if (isHidden) "Unhide App" else "Hide App",
                    danger = !isHidden,
                    accentColor = accentColor,
                    onClick = onToggleHidden
                )
            }

            if (folders.isNotEmpty()) {
                Text("5. Assign to App Folders:", color = Color(0xCCFFFFFF), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(folders, key = { it.id }) { folder ->
                        val inFolder = app.packageName in folder.packages
                        TvGlassButton(
                            label = "${if (inFolder) "✓ " else "+ "}${folder.name}",
                            selected = inFolder,
                            accentColor = accentColor
                        ) {
                            onToggleFolder(folder.id)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TvOnScreenKeyboardDialog(
    title: String,
    initialValue: String,
    placeholder: String,
    accentColor: Color,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by remember { mutableStateOf(initialValue) }
    val keys = remember {
        listOf(
            "A", "B", "C", "D", "E", "F", "G", "H", "I", "J",
            "K", "L", "M", "N", "O", "P", "Q", "R", "S", "T",
            "U", "V", "W", "X", "Y", "Z", "0", "1", "2", "3",
            "4", "5", "6", "7", "8", "9"
        )
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD905070C))
            .padding(36.dp)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xF50B101B))
                .border(1.dp, Color(0x2EFFFFFF), RoundedCornerShape(24.dp))
                .padding(24.dp)
        ) {
            Text(text = title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF05070C))
                    .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(14.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Text(
                    text = text.ifEmpty { placeholder },
                    color = if (text.isEmpty()) Color(0x80CBD5E1) else Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(10),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.height(190.dp)
            ) {
                items(keys) { key ->
                    TvGlassButton(label = key, accentColor = accentColor) {
                        text += if (text.isEmpty() || text.endsWith(" ")) key else key.lowercase()
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                TvGlassButton(label = "Space", accentColor = accentColor, modifier = Modifier.weight(1f)) {
                    text += " "
                }
                TvGlassButton(label = "Backspace", accentColor = accentColor) {
                    if (text.isNotEmpty()) text = text.dropLast(1)
                }
                TvGlassButton(label = "Clear", accentColor = accentColor) {
                    text = ""
                }
                TvGlassButton(label = "Cancel", accentColor = accentColor, onClick = onDismiss)
                TvGlassButton(label = "Save", selected = true, accentColor = accentColor) {
                    onConfirm(text.trim())
                }
            }
        }
    }
}

@Composable
fun LocalImagePickerDialog(
    title: String,
    hasPermission: Boolean,
    images: List<DeviceImageItem>,
    accentColor: Color,
    onRequestPermission: () -> Unit,
    onRefreshScan: () -> Unit,
    onOpenSystemPicker: () -> Unit,
    onSelectImage: (DeviceImageItem) -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xE005070C))
            .padding(32.dp)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xF50B101B))
                .border(1.dp, Color(0x2EFFFFFF), RoundedCornerShape(24.dp))
                .padding(24.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Text(text = title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "Choose any photo stored locally on your Mi TV or USB drive (never uploaded).",
                        color = Color(0xB3CBD5E1),
                        fontSize = 12.sp
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TvGlassButton(label = "System Picker", accentColor = accentColor, onClick = onOpenSystemPicker)
                    TvGlassButton(label = "Refresh", accentColor = accentColor, onClick = onRefreshScan)
                    TvGlassButton(label = "Close", accentColor = accentColor, onClick = onDismiss)
                }
            }

            if (!hasPermission) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0x331E3A8A))
                        .padding(20.dp)
                ) {
                    Text(
                        text = "Local Storage Permission Needed",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Grant storage access so Mi Cinematic Launcher can browse images in Pictures, Download, DCIM, or USB drives directly with your TV remote.",
                        color = Color(0xD9E2E8F0),
                        fontSize = 13.sp
                    )
                    TvGlassButton(
                        label = "Grant Storage Permission",
                        selected = true,
                        accentColor = accentColor,
                        onClick = onRequestPermission
                    )
                }
            } else if (images.isEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Text(
                        text = "No local images found on TV storage yet. Copy JPG/PNG photos into Pictures or Download, or try System Picker.",
                        color = Color(0xB3CBD5E1),
                        fontSize = 14.sp
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(images, key = { it.id }) { img ->
                        var focused by remember { mutableStateOf(false) }
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFF0E1525))
                                .border(
                                    if (focused) 2.dp else 1.dp,
                                    if (focused) Color.White else Color(0x26FFFFFF),
                                    RoundedCornerShape(16.dp)
                                )
                                .onFocusChanged { focused = it.isFocused }
                                .focusable()
                                .clickable { onSelectImage(img) }
                        ) {
                            AsyncImage(
                                model = img.uri,
                                contentDescription = img.displayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(110.dp)
                            )
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = img.displayName,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = img.folderName,
                                    color = Color(0x99CBD5E1),
                                    fontSize = 11.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
