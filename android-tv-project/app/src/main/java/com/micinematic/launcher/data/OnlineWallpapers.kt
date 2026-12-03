package com.micinematic.launcher.data

import android.content.Context
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Picture sources that work without an account or API key. Each one is a real public API.
 * Pinterest and Google trending images have no keyless API, so they are not offered.
 */
enum class OnlineSource(val label: String, val usesTopic: Boolean, val note: String) {
    WALLHAVEN("Wallhaven", true, "Safe-for-work 16:9 wallpapers from wallhaven.cc. With a topic it searches it; without one it picks from the month's top list."),
    COMMONS("Wikimedia Commons", true, "Free photos from Wikimedia Commons that match your topic (landscape photos without one)."),
    OPENVERSE("Openverse", true, "Openly licensed photos from Openverse (WordPress), wide and large only."),
    BING("Bing Daily", false, "Bing's picture of the day (and the past week), in 4K or 1920x1080."),
    WIKI_POTD("Wikimedia Picture of the Day", false, "Wikimedia's picture of the day from the last month (landscape ones only)."),
    MET("The Met Museum", true, "Public-domain paintings and photos from The Metropolitan Museum of Art (landscape ones only)."),
    NASA("NASA Images", true, "Space and Earth pictures from NASA's image library.");

    companion object {
        fun of(name: String): OnlineSource = entries.firstOrNull { it.name == name } ?: WALLHAVEN
    }
}

private data class Candidate(val url: String, val title: String, val width: Int = 0, val height: Int = 0)

/**
 * Finds and downloads a new wallpaper from an online source, at 1920x1080 or more, into the
 * launcher's private folder. Remembers recent pictures so a refresh shows something new.
 */
class OnlineWallpaperRepository(private val context: Context) {

    private val dir = File(context.filesDir, "online_wallpapers").apply { mkdirs() }
    private val prefs = context.getSharedPreferences("online_wallpapers", Context.MODE_PRIVATE)

    suspend fun fetchNext(source: OnlineSource, topic: String, prefer4k: Boolean): Result<LocalWallpaperEntry> =
        withContext(Dispatchers.IO) {
            runCatching {
                val t = topic.trim()
                val seen = (prefs.getString("seen", "") ?: "").split('\n').filter { it.isNotBlank() }.toMutableList()
                var lastError: Throwable? = null
                repeat(3) { attempt ->
                    val list = runCatching { candidates(source, t, prefer4k, attempt) }.onFailure { lastError = it }.getOrDefault(emptyList())
                    val good = list.filter { it.url !in seen }
                        .filter { (it.width == 0 || it.width >= 1920) && (it.height == 0 || it.height >= 1000) && (it.width == 0 || it.height == 0 || it.width >= it.height * 1.25) }
                        .shuffled()
                    for (c in good.take(5)) {
                        val file = runCatching { download(c.url) }.onFailure { lastError = it }.getOrNull() ?: continue
                        val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeFile(file.absolutePath, b)
                        if (b.outWidth < 1600 || b.outHeight < 900 || b.outWidth < b.outHeight * 1.25) {
                            file.delete(); seen += c.url; continue
                        }
                        seen += c.url
                        prefs.edit().putString("seen", seen.takeLast(80).joinToString("\n")).apply()
                        val label = c.title.ifBlank { source.label }.take(80)
                        return@runCatching LocalWallpaperEntry(
                            id = "online_" + file.nameWithoutExtension,
                            uriString = "file://" + file.absolutePath,
                            title = if (t.isNotBlank() && source.usesTopic) "$label · $t" else label,
                            collection = WallpaperCollection.ONLINE,
                            accentHex = 0xFF38BDF8L,
                            clockAnchor = "AUTO"
                        )
                    }
                }
                throw IllegalStateException(
                    if (lastError != null) "Couldn't reach ${source.label}. Check the internet connection."
                    else "${source.label} has no new full-HD pictures for “${t.ifBlank { "this source" }}”. Try another topic or source."
                )
            }
        }

    /** Deletes downloaded pictures that are no longer in the wallpaper list. */
    fun prune(keepUris: Set<String>) {
        runCatching {
            dir.listFiles()?.forEach { f -> if ("file://" + f.absolutePath !in keepUris) f.delete() }
        }
    }

    fun clearAll() { runCatching { dir.listFiles()?.forEach { it.delete() } }; prefs.edit().clear().apply() }

    fun sizeBytes(): Long = dir.listFiles()?.sumOf { it.length() } ?: 0L

    // ------------------------------------------------------------------ sources

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun candidates(source: OnlineSource, topic: String, prefer4k: Boolean, attempt: Int): List<Candidate> = when (source) {
        OnlineSource.WALLHAVEN -> {
            val url = if (topic.isBlank())
                "https://wallhaven.cc/api/v1/search?categories=110&purity=100&atleast=1920x1080&ratios=16x9&sorting=toplist&topRange=1M&page=${1 + (attempt + (0..3).random()) % 5}"
            else
                "https://wallhaven.cc/api/v1/search?q=${enc(topic)}&categories=111&purity=100&atleast=1920x1080&sorting=random&seed=${randomSeed()}"
            val arr = JSONObject(get(url)).optJSONArray("data")
            (0 until (arr?.length() ?: 0)).map { i ->
                val o = arr!!.getJSONObject(i)
                Candidate(o.getString("path"), "Wallhaven", o.optInt("dimension_x"), o.optInt("dimension_y"))
            }
        }
        OnlineSource.COMMONS -> {
            val q = topic.ifBlank { "landscape scenery" } + " filetype:bitmap"
            val url = "https://commons.wikimedia.org/w/api.php?action=query&format=json&generator=search" +
                "&gsrsearch=${enc(q)}&gsrnamespace=6&gsrlimit=40&gsroffset=${(0..3).random() * 40 * (if (attempt > 0) 0 else 1)}" +
                "&prop=imageinfo&iiprop=url%7Csize%7Cmime&iiurlwidth=${if (prefer4k) 3840 else 2560}"
            val pages = JSONObject(get(url)).optJSONObject("query")?.optJSONObject("pages")
            pages?.keys()?.asSequence()?.mapNotNull { k ->
                val pg = pages!!.getJSONObject(k)
                val ii = pg.optJSONArray("imageinfo")?.optJSONObject(0) ?: return@mapNotNull null
                val mime = ii.optString("mime")
                if (mime != "image/jpeg" && mime != "image/png") return@mapNotNull null
                val w = ii.optInt("width"); val h = ii.optInt("height")
                val src = if (w > 3840) ii.optString("thumburl").ifBlank { ii.optString("url") } else ii.optString("url")
                val tw = if (w > 3840) ii.optInt("thumbwidth", w) else w
                val th = if (w > 3840) ii.optInt("thumbheight", h) else h
                Candidate(src, pg.optString("title").removePrefix("File:").substringBeforeLast('.'), tw, th)
            }?.toList() ?: emptyList()
        }
        OnlineSource.OPENVERSE -> {
            val q = topic.ifBlank { "landscape" }
            val url = "https://api.openverse.org/v1/images/?q=${enc(q)}&aspect_ratio=wide&size=large&page_size=20&page=${1 + (attempt + (0..2).random()) % 3}"
            val arr = JSONObject(get(url)).optJSONArray("results")
            (0 until (arr?.length() ?: 0)).map { i ->
                val o = arr!!.getJSONObject(i)
                Candidate(o.getString("url"), o.optString("title"), o.optInt("width"), o.optInt("height"))
            }
        }
        OnlineSource.BING -> {
            val arr = JSONObject(get("https://www.bing.com/HPImageArchive.aspx?format=js&idx=0&n=8&mkt=en-IN")).optJSONArray("images")
            (0 until (arr?.length() ?: 0)).map { i ->
                val o = arr!!.getJSONObject(i)
                val base = "https://www.bing.com" + o.getString("urlbase")
                Candidate(if (prefer4k) base + "_UHD.jpg" else base + "_1920x1080.jpg", o.optString("copyright").substringBefore(" ("), 0, 0)
            }
        }
        OnlineSource.WIKI_POTD -> {
            val fmt = SimpleDateFormat("yyyy/MM/dd", Locale.US)
            (0 until 6).mapNotNull {
                val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -(0..30).random()) }
                runCatching {
                    val o = JSONObject(get("https://api.wikimedia.org/feed/v1/wikipedia/en/featured/${fmt.format(cal.time)}"))
                    val img = o.getJSONObject("image")
                    val full = img.getJSONObject("image")
                    val w = full.optInt("width"); val h = full.optInt("height")
                    val src = full.getString("source").substringBefore('?')
                    val url = if (w > 3840) commonsThumb(src, 3840) else src
                    val tw = if (w > 3840) 3840 else w
                    val th = if (w > 3840) (h * 3840L / w).toInt() else h
                    Candidate(url, img.optString("title").removePrefix("File:").substringBeforeLast('.'), tw, th)
                }.getOrNull()
            }
        }
        OnlineSource.MET -> {
            val q = topic.ifBlank { "landscape" }
            val ids = JSONObject(get("https://collectionapi.metmuseum.org/public/collection/v1.1/search?hasImages=true&q=${enc(q)}"))
                .optJSONArray("objectIDs")
            val all = (0 until (ids?.length() ?: 0)).map { ids!!.getInt(it) }
            all.shuffled().take(8).mapNotNull { id ->
                runCatching {
                    val o = JSONObject(get("https://collectionapi.metmuseum.org/public/collection/v1/objects/$id"))
                    val img = o.optString("primaryImage")
                    if (img.isBlank() || !o.optBoolean("isPublicDomain")) null else Candidate(img, o.optString("title"))
                }.getOrNull()
            }
        }
        OnlineSource.NASA -> {
            val q = topic.ifBlank { "nebula" }
            val items = JSONObject(get("https://images-api.nasa.gov/search?q=${enc(q)}&media_type=image&page=${1 + attempt}"))
                .getJSONObject("collection").optJSONArray("items")
            (0 until (items?.length() ?: 0)).mapNotNull { i ->
                val it = items!!.getJSONObject(i)
                val href = it.optJSONArray("links")?.optJSONObject(0)?.optString("href") ?: return@mapNotNull null
                val title = it.optJSONArray("data")?.optJSONObject(0)?.optString("title") ?: "NASA"
                val orig = href.replace(Regex("~(thumb|medium|small|large)\\.jpg$"), "~orig.jpg")
                Candidate(orig, title)
            }
        }
    }

    private fun randomSeed(): String = (1..6).map { "abcdefghijkmnpqrstuvwxyz23456789".random() }.joinToString("")

    /** upload.wikimedia.org/.../commons/a/ab/Name.jpg -> .../commons/thumb/a/ab/Name.jpg/3840px-Name.jpg */
    private fun commonsThumb(src: String, width: Int): String {
        val marker = "/wikipedia/commons/"
        val i = src.indexOf(marker)
        if (i < 0) return src
        val rest = src.substring(i + marker.length)
        val name = rest.substringAfterLast('/')
        return src.substring(0, i) + marker + "thumb/" + rest + "/${width}px-" + name
    }

    private fun get(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 10000
        conn.readTimeout = 15000
        conn.setRequestProperty("User-Agent", UA)
        conn.setRequestProperty("Accept", "application/json")
        try {
            if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally { conn.disconnect() }
    }

    private fun download(url: String): File {
        val name = MessageDigest.getInstance("SHA-1").digest(url.toByteArray()).joinToString("") { "%02x".format(it) }.take(20)
        val ext = if (url.substringBefore('?').lowercase().endsWith(".png")) "png" else "jpg"
        val out = File(dir, "$name.$ext")
        if (out.exists() && out.length() > 0) return out
        val tmp = File(dir, "$name.part")
        var conn = URL(url).openConnection() as HttpURLConnection
        var hops = 0
        while (true) {
            conn.instanceFollowRedirects = true
            conn.connectTimeout = 10000
            conn.readTimeout = 30000
            conn.setRequestProperty("User-Agent", UA)
            val code = conn.responseCode
            if (code in 300..399 && hops < 4) {
                val loc = conn.getHeaderField("Location") ?: error("Bad redirect")
                conn.disconnect()
                conn = URL(URL(url), loc).openConnection() as HttpURLConnection
                hops++
                continue
            }
            if (code !in 200..299) { conn.disconnect(); error("HTTP $code") }
            break
        }
        try {
            val len = conn.contentLengthLong
            if (len > MAX_BYTES) error("Picture too large")
            conn.inputStream.use { input ->
                tmp.outputStream().use { o ->
                    val buf = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        total += n
                        if (total > MAX_BYTES) error("Picture too large")
                        o.write(buf, 0, n)
                    }
                }
            }
        } catch (t: Throwable) {
            tmp.delete(); throw t
        } finally { conn.disconnect() }
        if (!tmp.renameTo(out)) { tmp.copyTo(out, overwrite = true); tmp.delete() }
        return out
    }

    companion object {
        private const val UA = "MiCinematicLauncher/4.6 (Android TV; github.com/cooltiktok48-lab/Mi-TV-)"
        private const val MAX_BYTES = 40L * 1024 * 1024
    }
}
