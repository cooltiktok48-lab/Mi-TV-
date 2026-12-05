package com.micinematic.launcher.data

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.File
import java.io.FileOutputStream

/** A rendered, square, full-bleed app icon plus the color used for its dock underline. */
class LoadedIcon(val bitmap: Bitmap, val accentArgb: Int)

data class IconPackInfo(val packageName: String, val label: String)

/**
 * Loads app icons off the main thread, renders them once as full-bleed squares (the UI clips
 * them to a squircle), and caches them in memory and on disk so Home opens fast.
 *
 * Icon packs: any app that answers the standard ADW / Nova theme intents
 * ("org.adw.launcher.THEMES", "com.novalauncher.THEME") and ships an appfilter.xml mapping
 * ComponentInfo{package/activity} to a drawable. Apps the pack doesn't cover keep their own icon.
 */
class IconRepository(private val context: Context) {

    private val pm: PackageManager = context.packageManager
    private val memory = object : LruCache<String, LoadedIcon>(16 * 1024 * 1024) {
        override fun sizeOf(key: String, value: LoadedIcon): Int = value.bitmap.byteCount
    }
    private val diskDir = File(context.cacheDir, "icon_cache_v3").apply { mkdirs() }
    private val packMutex = Mutex()
    private var loadedPackName: String? = null
    private var packResources: Resources? = null
    private var packFilter: Map<String, String> = emptyMap()

    fun peek(app: InstalledTvApp, packPkg: String): LoadedIcon? = memory.get(memoryKey(app, packPkg))

    suspend fun load(app: InstalledTvApp, packPkg: String): LoadedIcon? = withContext(Dispatchers.IO) {
        val mKey = memoryKey(app, packPkg)
        memory.get(mKey)?.let { return@withContext it }
        val result = runCatching { loadUncached(app, packPkg) }.getOrNull()
        if (result != null) memory.put(mKey, result)
        result
    }

    fun clearMemory() { memory.evictAll(); tileMemory.evictAll() }

    private fun memoryKey(app: InstalledTvApp, packPkg: String): String {
        val custom = app.customIconFilePath?.let { File(it).lastModified() } ?: 0L
        return "${app.packageName}/${app.activityName}|$packPkg|$custom"
    }

    private suspend fun loadUncached(app: InstalledTvApp, packPkg: String): LoadedIcon? {
        // 1) The user's own custom image always wins.
        app.customIconFilePath?.let { path ->
            val f = File(path)
            if (f.exists()) {
                val src = BitmapFactory.decodeFile(path)
                if (src != null) {
                    val sq = centerCropSquare(src, SIZE)
                    return LoadedIcon(sq, dominantColor(sq, app.dominantColorHex.toInt()))
                }
            }
        }

        val versionStamp = runCatching {
            pm.getPackageInfo(app.packageName, 0).lastUpdateTime
        }.getOrDefault(0L)
        val diskFile = File(
            diskDir,
            "${(app.packageName + "/" + app.activityName + "|" + packPkg + "|" + versionStamp).hashCode()}.png"
        )
        if (diskFile.exists()) {
            val cached = BitmapFactory.decodeFile(diskFile.absolutePath)
            if (cached != null) return LoadedIcon(cached, dominantColor(cached, app.dominantColorHex.toInt()))
        }

        // 2) Icon pack drawable, if a pack is chosen and covers this app.
        var rendered: Bitmap? = null
        if (packPkg.isNotBlank()) {
            val d = packDrawable(packPkg, app)
            if (d != null) rendered = renderFullBleed(d)
        }

        // 3) The app's own icon (adaptive icons fill the squircle edge to edge).
        if (rendered == null) {
            val component = android.content.ComponentName(app.packageName, app.activityName)
            val icon: Drawable? = hiResIcon(app.packageName, component)
                ?: runCatching { pm.getActivityIcon(component) }.getOrNull()
                ?: runCatching { pm.getApplicationIcon(app.packageName) }.getOrNull()
            val banner: Drawable? = if (icon == null) {
                runCatching { pm.getActivityBanner(component) ?: pm.getApplicationBanner(app.packageName) }.getOrNull()
            } else null
            rendered = when {
                icon is AdaptiveIconDrawable -> renderAdaptive(icon)
                icon != null -> renderLegacyOnTile(icon, app.dominantColorHex.toInt())
                banner != null -> renderLegacyOnTile(banner, app.dominantColorHex.toInt(), insetFraction = 0.06f)
                else -> null
            }
        }
        val bmp = rendered ?: return null
        runCatching { FileOutputStream(diskFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        return LoadedIcon(bmp, dominantColor(bmp, app.dominantColorHex.toInt()))
    }

    // ---------------------------------------------------------------- 5:3 tvOS tiles

    private val tileMemory = object : LruCache<String, LoadedIcon>(40 * 1024 * 1024) {
        override fun sizeOf(key: String, value: LoadedIcon): Int = value.bitmap.byteCount
    }
    private val tileDiskDir = File(context.cacheDir, "tile_cache_v3").apply { mkdirs() }

    private fun tileKey(app: InstalledTvApp, packPkg: String, style: String): String {
        val custom = app.customIconFilePath?.let { File(it).lastModified() } ?: 0L
        return "${app.packageName}/${app.activityName}|$packPkg|$style|$custom"
    }

    fun peekTile(app: InstalledTvApp, packPkg: String, style: String): LoadedIcon? =
        tileMemory.get(tileKey(app, packPkg, style))

    /**
     * A 5:3 tile like the Apple TV / tvOS launcher: either the app's own TV banner (BANNER)
     * or its icon centred on a tile in the icon's own colours (TVOS). Rendered once, cached.
     */
    suspend fun loadTile(app: InstalledTvApp, packPkg: String, style: String): LoadedIcon? = withContext(Dispatchers.IO) {
        val key = tileKey(app, packPkg, style)
        tileMemory.get(key)?.let { return@withContext it }
        val result = runCatching { renderTileCached(app, packPkg, style, key) }.getOrNull()
        if (result != null) tileMemory.put(key, result)
        result
    }

    private suspend fun renderTileCached(app: InstalledTvApp, packPkg: String, style: String, key: String): LoadedIcon? {
        val versionStamp = runCatching { pm.getPackageInfo(app.packageName, 0).lastUpdateTime }.getOrDefault(0L)
        val disk = File(tileDiskDir, "${(key + "|" + versionStamp).hashCode()}.png")
        if (disk.exists()) {
            BitmapFactory.decodeFile(disk.absolutePath)?.let { return LoadedIcon(it, edgeAccent(it, app)) }
        }
        val bmp = renderTile(app, packPkg, style) ?: return null
        runCatching { FileOutputStream(disk).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        return LoadedIcon(bmp, edgeAccent(bmp, app))
    }

    private fun edgeAccent(b: Bitmap, app: InstalledTvApp): Int = dominantColor(b, app.dominantColorHex.toInt())

    /**
     * Apple-TV-4K-style 5:3 tile, made on the TV from the app's own art:
     *  - the user's custom picture, if they chose one;
     *  - the app's TV banner when it is a real full-colour banner (or always, with "Original");
     *  - otherwise the app's logo centred on a background made from the logo's own colours
     *    (Palette), with a soft top gloss. Corners are rounded by the UI.
     */
    private suspend fun renderTile(app: InstalledTvApp, packPkg: String, style: String): Bitmap? {
        val out = Bitmap.createBitmap(TILE_W, TILE_H, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val smooth = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
        app.customIconFilePath?.let { path ->
            val src = BitmapFactory.decodeFile(path)
            if (src != null) {
                drawFit(c, src, cover = kotlin.math.abs(src.width.toFloat() / src.height - TILE_W.toFloat() / TILE_H) < 0.25f)
                return out
            }
        }
        val component = android.content.ComponentName(app.packageName, app.activityName)

        // 1) The app's own TV banner, at full (xxxhdpi) resolution, whenever it has one.
        val banner = if (packPkg.isBlank()) hiResBanner(app.packageName, component) else null
        if (banner != null && banner.intrinsicWidth > 0 && banner.intrinsicHeight > 0) {
            val iw = banner.intrinsicWidth; val ih = banner.intrinsicHeight
            val probe = renderDrawable(banner, 160, 90)
            val opaque = isMostlyOpaqueEdges(probe)
            if (opaque) {
                c.drawColor(edgeColor(probe) ?: dominantColor(probe, app.dominantColorHex.toInt()))
                // Cover-crop the 16:9 banner to 5:3 so it fills the tile edge to edge.
                val scale = maxOf(TILE_W.toFloat() / iw, TILE_H.toFloat() / ih)
                val dw = (iw * scale).toInt(); val dh = (ih * scale).toInt()
                banner.setBounds((TILE_W - dw) / 2, (TILE_H - dh) / 2, (TILE_W + dw) / 2, (TILE_H + dh) / 2)
            } else {
                // Transparent logo banner: put it on a clean gradient in its own colours.
                paintGradient(c, paletteColor(probe, app.dominantColorHex.toInt()))
                val scale = minOf(TILE_W * 0.86f / iw, TILE_H * 0.86f / ih)
                val dw = (iw * scale).toInt(); val dh = (ih * scale).toInt()
                banner.setBounds((TILE_W - dw) / 2, (TILE_H - dh) / 2, (TILE_W + dw) / 2, (TILE_H + dh) / 2)
            }
            banner.draw(c)
            return out
        }

        // 2) Icon pack or the app's own icon, loaded at xxxhdpi so it's sharp at TV size.
        val packD = if (packPkg.isNotBlank()) packDrawable(packPkg, app) else null
        val icon: Drawable = packD ?: hiResIcon(app.packageName, component)
            ?: runCatching { pm.getActivityIcon(component) }.getOrNull()
            ?: runCatching { pm.getApplicationIcon(app.packageName) }.getOrNull()
            ?: return null

        if (icon is AdaptiveIconDrawable) {
            // Adaptive icon: foreground logo centred over its own background layer.
            val bgLayer = icon.background
            val bgProbe = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
            if (bgLayer != null) { bgLayer.setBounds(-16, -16, 80, 80); bgLayer.draw(Canvas(bgProbe)) } else bgProbe.eraseColor(android.graphics.Color.WHITE)
            val flat = edgeColor(bgProbe)
            if (flat != null) {
                paintGradient(c, flat)
            } else if (bgLayer != null) {
                val side = (TILE_W * 1.1f).toInt()
                bgLayer.setBounds((TILE_W - side) / 2, (TILE_H - side) / 2, (TILE_W + side) / 2, (TILE_H + side) / 2)
                bgLayer.draw(c)
            } else paintGradient(c, android.graphics.Color.WHITE)
            icon.foreground?.let { fg ->
                // The visible 72dp of the 108dp layer fills ~62% of the tile height.
                val side = (TILE_H * 0.62f * 1.5f).toInt()
                fg.setBounds((TILE_W - side) / 2, (TILE_H - side) / 2, (TILE_W + side) / 2, (TILE_H + side) / 2)
                fg.draw(c)
            }
            return out
        }

        // Legacy icon: rendered once at a large size, then drawn crisp and centred on a clean
        // gradient in its own colour (no gloss, no shadow).
        val glyph = renderDrawable(icon, ICON_GLYPH, ICON_GLYPH)
        val opaque = isMostlyOpaqueEdges(glyph)
        val edge = if (opaque) edgeColor(glyph) else null
        if (edge != null) {
            paintGradient(c, edge)
            val side = TILE_H * 0.84f
            val l = (TILE_W - side) / 2f; val t = (TILE_H - side) / 2f
            c.drawBitmap(glyph, null, RectF(l, t, l + side, t + side), smooth)
        } else {
            paintGradient(c, paletteColor(glyph, app.dominantColorHex.toInt()))
            val side = TILE_H * 0.62f
            val l = (TILE_W - side) / 2f; val t = (TILE_H - side) / 2f
            val dst = RectF(l, t, l + side, t + side)
            if (opaque) {
                val save = c.save()
                c.clipPath(android.graphics.Path().apply { addRoundRect(dst, side * 0.22f, side * 0.22f, android.graphics.Path.Direction.CW) })
                c.drawBitmap(glyph, null, dst, smooth)
                c.restoreToCount(save)
            } else {
                c.drawBitmap(glyph, null, dst, smooth)
            }
        }
        return out
    }

    /** The launcher icon at xxxhdpi (adaptive icons keep both layers), or null. */
    private fun hiResIcon(pkg: String, component: android.content.ComponentName): Drawable? = runCatching {
        val ai = pm.getActivityInfo(component, 0)
        val id = ai.iconResource.takeIf { it != 0 } ?: ai.applicationInfo.icon
        if (id == 0) return null
        pm.getResourcesForApplication(ai.applicationInfo).getDrawableForDensity(id, android.util.DisplayMetrics.DENSITY_XXXHIGH, null)
    }.getOrNull()

    /** The TV banner at xxxhdpi (activity's, else the app's), or null when the app has none. */
    private fun hiResBanner(pkg: String, component: android.content.ComponentName): Drawable? = runCatching {
        val ai = pm.getActivityInfo(component, 0)
        val id = ai.banner.takeIf { it != 0 } ?: ai.applicationInfo.banner
        if (id == 0) return null
        pm.getResourcesForApplication(ai.applicationInfo).getDrawableForDensity(id, android.util.DisplayMetrics.DENSITY_XXXHIGH, null)
    }.getOrNull() ?: runCatching { pm.getActivityBanner(component) ?: pm.getApplicationBanner(pkg) }.getOrNull()

    /** A banner is "good" when it's a wide, mostly opaque, real-resolution picture. */
    private fun isGoodBanner(d: Drawable, rendered: Bitmap): Boolean {
        val iw = d.intrinsicWidth; val ih = d.intrinsicHeight
        if (iw <= 0 || ih <= 0) return false
        val aspect = iw.toFloat() / ih
        if (aspect < 1.45f || aspect > 2.1f || iw < 200) return false
        val small = Bitmap.createScaledBitmap(rendered, 32, 19, true)
        var opaque = 0
        for (y in 0 until 19) for (x in 0 until 32) if ((small.getPixel(x, y) ushr 24) > 220) opaque++
        return opaque > 32 * 19 * 0.9
    }

    /** The colour of a flat background (corners and edges all the same), or null. */
    private fun edgeColor(b: Bitmap): Int? {
        val pts = listOf(
            3 to 3, b.width / 2 to 2, b.width - 4 to 3, 2 to b.height / 2, b.width - 3 to b.height / 2,
            3 to b.height - 4, b.width / 2 to b.height - 3, b.width - 4 to b.height - 4
        )
        val cols = pts.map { (x, y) -> b.getPixel(x.coerceIn(0, b.width - 1), y.coerceIn(0, b.height - 1)) }
        if (cols.any { (it ushr 24) < 230 }) return null
        val r = cols.map { (it shr 16) and 0xFF }; val g = cols.map { (it shr 8) and 0xFF }; val bl = cols.map { it and 0xFF }
        val spread = (r.max() - r.min()) + (g.max() - g.min()) + (bl.max() - bl.min())
        if (spread > 36) return null
        return (0xFF shl 24) or (r.average().toInt() shl 16) or (g.average().toInt() shl 8) or bl.average().toInt()
    }

    private fun isFlat(b: Bitmap): Int? = edgeColor(b)

    /** Background colour from the logo's own palette: vibrant, then dominant. */
    private fun paletteColor(glyph: Bitmap, fallback: Int): Int {
        val pal = runCatching { androidx.palette.graphics.Palette.from(glyph).maximumColorCount(16).generate() }.getOrNull()
        val sw = pal?.vibrantSwatch ?: pal?.darkVibrantSwatch ?: pal?.dominantSwatch ?: pal?.mutedSwatch
        return sw?.rgb?.let { it or (0xFF shl 24) } ?: (dominantColor(glyph, fallback))
    }

    /** Vertical gradient around one colour: a touch lighter at the top, deeper at the bottom. */
    private fun paintGradient(c: Canvas, color: Int) {
        val top = blend(color, android.graphics.Color.WHITE, 0.10f)
        val bottom = blend(color, android.graphics.Color.BLACK, 0.22f)
        c.drawRect(0f, 0f, TILE_W.toFloat(), TILE_H.toFloat(), Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
            shader = LinearGradient(0f, 0f, 0f, TILE_H.toFloat(), top, bottom, Shader.TileMode.CLAMP)
        })
    }

    /** Subtle glass gloss over the top of the tile. */
    private fun drawGloss(c: Canvas, strength: Float) {
        val a = (0x2E * strength).toInt()
        c.drawRect(0f, 0f, TILE_W.toFloat(), TILE_H * 0.5f, Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
            shader = LinearGradient(0f, 0f, 0f, TILE_H * 0.5f, (a shl 24) or 0xFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)
        })
        c.drawRect(0f, TILE_H * 0.7f, TILE_W.toFloat(), TILE_H.toFloat(), Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
            shader = LinearGradient(0f, TILE_H * 0.7f, 0f, TILE_H.toFloat(), 0x00000000, ((0x18 * strength).toInt() shl 24), Shader.TileMode.CLAMP)
        })
    }

    private fun renderDrawable(d: Drawable, w: Int, h: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val iw = d.intrinsicWidth.takeIf { it > 0 } ?: w
        val ih = d.intrinsicHeight.takeIf { it > 0 } ?: h
        val scale = minOf(w.toFloat() / iw, h.toFloat() / ih)
        val dw = (iw * scale).toInt()
        val dh = (ih * scale).toInt()
        d.setBounds((w - dw) / 2, (h - dh) / 2, (w - dw) / 2 + dw, (h - dh) / 2 + dh)
        d.draw(c)
        return bmp
    }

    private fun drawFit(c: Canvas, src: Bitmap, cover: Boolean) {
        val sw = src.width.toFloat(); val sh = src.height.toFloat()
        val scale = if (cover) maxOf(TILE_W / sw, TILE_H / sh) else minOf(TILE_W / sw, TILE_H / sh)
        val dw = sw * scale; val dh = sh * scale
        if (!cover) c.drawColor(dominantColor(src, 0xFF2C2C2E.toInt()))
        c.drawBitmap(src, null, RectF((TILE_W - dw) / 2f, (TILE_H - dh) / 2f, (TILE_W + dw) / 2f, (TILE_H + dh) / 2f), Paint(Paint.FILTER_BITMAP_FLAG))
    }

    fun clearTiles() = tileMemory.evictAll()

    /** Forgets every rendered icon and tile (memory and disk); they are made again on demand. */
    fun clearAll() {
        memory.evictAll(); tileMemory.evictAll()
        runCatching { diskDir.listFiles()?.forEach { it.delete() } }
        runCatching { tileDiskDir.listFiles()?.forEach { it.delete() } }
    }

    // ---------------------------------------------------------------- icon packs

    fun installedIconPacks(): List<IconPackInfo> {
        val found = linkedMapOf<String, IconPackInfo>()
        for (action in listOf("org.adw.launcher.THEMES", "com.novalauncher.THEME", "com.gau.go.launcherex.theme")) {
            @Suppress("DEPRECATION")
            val list = runCatching { pm.queryIntentActivities(Intent(action), PackageManager.GET_META_DATA) }
                .getOrDefault(emptyList())
            for (ri in list) {
                val pkg = ri.activityInfo.packageName
                if (pkg !in found) {
                    found[pkg] = IconPackInfo(pkg, runCatching { ri.loadLabel(pm).toString() }.getOrDefault(pkg))
                }
            }
        }
        return found.values.sortedBy { it.label.lowercase() }
    }

    private suspend fun ensurePack(packPkg: String) = packMutex.withLock {
        if (loadedPackName == packPkg) return@withLock
        packResources = runCatching { pm.getResourcesForApplication(packPkg) }.getOrNull()
        packFilter = packResources?.let { parseAppFilter(packPkg, it) } ?: emptyMap()
        loadedPackName = packPkg
    }

    @SuppressLint("DiscouragedApi")
    private fun parseAppFilter(packPkg: String, res: Resources): Map<String, String> {
        val map = HashMap<String, String>()
        fun consume(parser: XmlPullParser) {
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && parser.name == "item") {
                    val comp = parser.getAttributeValue(null, "component")
                    val draw = parser.getAttributeValue(null, "drawable")
                    if (comp != null && draw != null && comp.startsWith("ComponentInfo{")) {
                        val inner = comp.removePrefix("ComponentInfo{").removeSuffix("}")
                        map.putIfAbsent(inner, draw)
                    }
                }
                event = parser.next()
            }
        }
        val xmlId = res.getIdentifier("appfilter", "xml", packPkg)
        if (xmlId != 0) {
            runCatching {
                val xml = res.getXml(xmlId)
                try { consume(xml) } finally { xml.close() }
            }
        }
        if (map.isEmpty()) {
            runCatching {
                res.assets.open("appfilter.xml").use { stream ->
                    val parser = XmlPullParserFactory.newInstance().newPullParser()
                    parser.setInput(stream, "UTF-8")
                    consume(parser)
                }
            }
        }
        return map
    }

    @SuppressLint("DiscouragedApi", "UseCompatLoadingForDrawables")
    private suspend fun packDrawable(packPkg: String, app: InstalledTvApp): Drawable? {
        ensurePack(packPkg)
        val res = packResources ?: return null
        val full = "${app.packageName}/${app.activityName}"
        val shortName = if (app.activityName.startsWith(app.packageName)) {
            "${app.packageName}/${app.activityName.removePrefix(app.packageName)}"
        } else null
        val name = packFilter[full]
            ?: shortName?.let { packFilter[it] }
            ?: packFilter.entries.firstOrNull { it.key.startsWith(app.packageName + "/") }?.value
            ?: return null
        val id = res.getIdentifier(name, "drawable", packPkg).takeIf { it != 0 }
            ?: res.getIdentifier(name, "mipmap", packPkg).takeIf { it != 0 }
            ?: return null
        return runCatching { res.getDrawableForDensity(id, android.util.DisplayMetrics.DENSITY_XXHIGH, null) }
            .getOrNull() ?: runCatching { res.getDrawable(id, null) }.getOrNull()
    }

    // ---------------------------------------------------------------- rendering

    private fun renderFullBleed(d: Drawable): Bitmap {
        if (d is AdaptiveIconDrawable) return renderAdaptive(d)
        val bmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        d.setBounds(0, 0, SIZE, SIZE)
        d.draw(c)
        return bmp
    }

    /** Draws both adaptive layers without the system mask so the squircle clip shows the full art. */
    private fun renderAdaptive(d: AdaptiveIconDrawable): Bitmap {
        val bmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        // Layers are 108dp with the visible 72dp in the middle: grow bounds by 1/4 on each side.
        val pad = SIZE / 4
        val bounds = Rect(-pad, -pad, SIZE + pad, SIZE + pad)
        d.background?.let { it.bounds = bounds; it.draw(c) } ?: c.drawColor(android.graphics.Color.WHITE)
        d.foreground?.let { it.bounds = bounds; it.draw(c) }
        return bmp
    }

    /** Older square / transparent icons: centered on a soft tile in the app's own color. */
    private fun renderLegacyOnTile(d: Drawable, fallbackArgb: Int, insetFraction: Float = 0.16f): Bitmap {
        val tmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        Canvas(tmp).also { tc ->
            val w = d.intrinsicWidth.takeIf { it > 0 } ?: SIZE
            val h = d.intrinsicHeight.takeIf { it > 0 } ?: SIZE
            val inner = SIZE * (1f - insetFraction * 2f)
            val scale = minOf(inner / w, inner / h)
            val dw = (w * scale).toInt()
            val dh = (h * scale).toInt()
            val l = (SIZE - dw) / 2
            val t = (SIZE - dh) / 2
            d.setBounds(l, t, l + dw, t + dh)
            d.draw(tc)
        }
        // Opaque icons (no transparent corners) are already a tile: use them as they are.
        if (isMostlyOpaqueEdges(tmp) && insetFraction < 0.1f) return tmp
        val accent = dominantColor(tmp, fallbackArgb)
        val out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val top = blend(accent, android.graphics.Color.WHITE, 0.18f)
        val bottom = blend(accent, android.graphics.Color.BLACK, 0.35f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 0f, SIZE.toFloat(), top, bottom, Shader.TileMode.CLAMP)
        }
        c.drawRect(RectF(0f, 0f, SIZE.toFloat(), SIZE.toFloat()), p)
        c.drawBitmap(tmp, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
        return out
    }

    private fun isMostlyOpaqueEdges(b: Bitmap): Boolean {
        val pts = listOf(2 to 2, b.width - 3 to 2, 2 to b.height - 3, b.width - 3 to b.height - 3)
        return pts.all { (x, y) -> (b.getPixel(x, y) ushr 24) > 200 }
    }

    private fun centerCropSquare(src: Bitmap, size: Int): Bitmap {
        val side = minOf(src.width, src.height)
        val x = (src.width - side) / 2
        val y = (src.height - side) / 2
        val cropped = Bitmap.createBitmap(src, x, y, side, side)
        return Bitmap.createScaledBitmap(cropped, size, size, true)
    }

    companion object {
        // Sized for a 1080p panel at the tile's focused zoom, so nothing is upscaled.
        const val SIZE = 256
        const val TILE_W = 600
        const val TILE_H = 360
        private const val ICON_GLYPH = 384

        fun blend(a: Int, b: Int, t: Float): Int {
            val ar = (a shr 16) and 0xFF; val ag = (a shr 8) and 0xFF; val ab = a and 0xFF
            val br = (b shr 16) and 0xFF; val bg = (b shr 8) and 0xFF; val bb = b and 0xFF
            val r = (ar + (br - ar) * t).toInt(); val g = (ag + (bg - ag) * t).toInt(); val bl = (ab + (bb - ab) * t).toInt()
            return (0xFF shl 24) or (r shl 16) or (g shl 8) or bl
        }

        /** Most vivid average color of the icon, for its underline. */
        fun dominantColor(b: Bitmap, fallback: Int): Int {
            val small = Bitmap.createScaledBitmap(b, 16, 16, true)
            var rs = 0.0; var gs = 0.0; var bs = 0.0; var ws = 0.0
            for (y in 0 until 16) for (x in 0 until 16) {
                val px = small.getPixel(x, y)
                val a = (px ushr 24) and 0xFF
                if (a < 128) continue
                val r = (px shr 16) and 0xFF; val g = (px shr 8) and 0xFF; val bl = px and 0xFF
                val max = maxOf(r, g, bl); val min = minOf(r, g, bl)
                val sat = if (max == 0) 0.0 else (max - min).toDouble() / max
                val w = 0.05 + sat * sat * (max / 255.0)
                rs += r * w; gs += g * w; bs += bl * w; ws += w
            }
            if (small != b) small.recycle()
            if (ws <= 0.0) return fallback or (0xFF shl 24)
            var r = (rs / ws).toInt(); var g = (gs / ws).toInt(); var bl = (bs / ws).toInt()
            // Keep underlines readable on glass: lift very dark colors.
            val lum = 0.299 * r + 0.587 * g + 0.114 * bl
            if (lum < 70) {
                val k = 70.0 / maxOf(lum, 1.0)
                r = (r * k).toInt().coerceAtMost(255); g = (g * k).toInt().coerceAtMost(255); bl = (bl * k).toInt().coerceAtMost(255)
            }
            return (0xFF shl 24) or (r shl 16) or (g shl 8) or bl
        }
    }
}
