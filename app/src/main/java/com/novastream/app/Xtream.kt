package com.novastream.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class Src(val name: String, val url: String)

/** الاشتراكات الثلاثة كما وردت في المشروع الأصلي (استخدام شخصي). */
val DEFAULT_SOURCES = listOf(
    Src("اشتراك 1", "http://livetime.ddns.net/get.php?username=C7FuRdWuRh&password=7DuPNtVJR3&type=m3u_plus&output=m3u8"),
    Src("اشتراك 2", "http://line.conex-tivi.cc:80/get.php?username=R6GJ59&password=W1FHJP&type=m3u_plus&output=m3u8"),
    Src("اشتراك 3", "http://neorpahe.top:8080/get.php?username=301777799558&password=9ff344eec8ec&type=m3u_plus&output=m3u8")
)

/** اشتراك Xtream: نستخرج الخادم واسم المستخدم وكلمة المرور من رابط get.php. */
class XSource(val index: Int, val name: String, val rawUrl: String) {
    val base: String
    val user: String
    val pass: String

    init {
        val u = URL(rawUrl)
        base = u.protocol + "://" + u.host + (if (u.port != -1) ":" + u.port else "")
        val q = (u.query ?: "").split("&").mapNotNull {
            val kv = it.split("=", limit = 2)
            if (kv.size == 2) kv[0] to kv[1] else null
        }.toMap()
        user = q["username"].orEmpty()
        pass = q["password"].orEmpty()
    }

    fun api(action: String, extra: String = "") =
        "$base/player_api.php?username=$user&password=$pass&action=$action$extra"

    fun liveUrl(id: String, ext: String = "m3u8") = "$base/live/$user/$pass/$id.$ext"
    fun movieUrl(id: String, ext: String) = "$base/movie/$user/$pass/$id.$ext"
    fun episodeUrl(id: String, ext: String) = "$base/series/$user/$pass/$id.$ext"
}

// ---------- أدوات مساعدة ----------

internal fun httpGet(url: String, readTimeout: Int = 60000): String {
    val c = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15000
        this.readTimeout = readTimeout
        requestMethod = "GET"
        instanceFollowRedirects = true
        setRequestProperty("User-Agent", "NovaStream/1.0")
    }
    try {
        if (c.responseCode !in 200..299) throw IOException("HTTP ${c.responseCode}")
        return c.inputStream.bufferedReader().use { it.readText() }
    } finally {
        c.disconnect()
    }
}

private fun JSONObject.str(k: String): String = if (isNull(k)) "" else optString(k, "")

private fun JSONObject.firstImage(k: String): String {
    val b = opt(k)
    return when {
        b is JSONArray && b.length() > 0 -> b.optString(0)
        b is String -> b
        else -> ""
    }
}

private fun fmtRating(s: String): String {
    val d = s.toDoubleOrNull() ?: return ""
    if (d <= 0.0) return ""
    val v = if (d > 10) d / 10 else d
    return String.format(Locale.US, "%.1f", v)
}

private val yearRe = Regex("(19|20)\\d{2}")
private fun yearOf(vararg parts: String): String {
    for (p in parts) yearRe.find(p)?.let { return it.value }
    return ""
}

private fun normTitle(t: String) = t.lowercase().filter { it.isLetterOrDigit() }

private fun categories(s: XSource, action: String): Map<String, String> = try {
    val arr = JSONArray(httpGet(s.api(action)))
    buildMap {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            put(o.str("category_id"), o.str("category_name"))
        }
    }
} catch (e: Exception) {
    emptyMap()
}

private data class Raw(val m: Media, val added: Long)

/** دمج المصادر: ترتيب بالأحدث، وإزالة تكرار العنوان مع الاحتفاظ بالروابط البديلة. */
private fun merge(lists: List<List<Raw>>): List<Media> {
    val all = lists.flatten().sortedByDescending { it.added }
    val map = LinkedHashMap<String, Media>()
    for (r in all) {
        val k = normTitle(r.m.title).ifEmpty { r.m.key }
        val ex = map[k]
        map[k] = when {
            ex == null -> r.m
            r.m.kind == Kind.SERIES -> ex.copy(alts = ex.alts + r.m.ref)
            else -> ex.copy(alts = ex.alts + listOf(r.m.url) + r.m.alts)
        }
    }
    return map.values.toList()
}

// ---------- البث المباشر ----------

private fun liveFromApi(s: XSource): List<Raw> {
    val cats = categories(s, "get_live_categories")
    val arr = JSONArray(httpGet(s.api("get_live_streams")))
    val out = ArrayList<Raw>(arr.length())
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        val id = o.str("stream_id")
        val name = o.str("name").trim()
        if (id.isEmpty() || name.none { it.isLetterOrDigit() }) continue
        out += Raw(
            Media(
                key = "${s.index}:L:$id", kind = Kind.LIVE, title = name,
                poster = o.str("stream_icon"),
                group = cats[o.str("category_id")] ?: "عام",
                url = s.liveUrl(id), ref = "${s.index}:$id",
                alts = listOf(s.liveUrl(id, "ts"))
            ), 0L
        )
    }
    return out
}

private fun liveFromM3u(s: XSource): List<Raw> {
    val body = httpGet(s.rawUrl, 90000)
    val groupRe = Regex("group-title=\"([^\"]*)\"", RegexOption.IGNORE_CASE)
    val logoRe = Regex("tvg-logo=\"([^\"]*)\"", RegexOption.IGNORE_CASE)
    val out = ArrayList<Raw>()
    var name = "Channel"
    var group = "عام"
    var logo = ""
    var n = 0
    body.lineSequence().forEach { raw ->
        val line = raw.trim()
        if (line.startsWith("#EXTINF", true)) {
            name = line.substringAfter(',', "Channel").trim().ifBlank { "Channel" }
            group = groupRe.find(line)?.groupValues?.getOrNull(1)?.ifBlank { "عام" } ?: "عام"
            logo = logoRe.find(line)?.groupValues?.getOrNull(1).orEmpty()
        } else if (line.startsWith("http", true) && !line.contains("/movie/") && !line.contains("/series/")) {
            out += Raw(
                Media(key = "${s.index}:L:m${n++}", kind = Kind.LIVE, title = name, poster = logo, group = group, url = line),
                0L
            )
            name = "Channel"; group = "عام"; logo = ""
        }
    }
    return out
}

suspend fun fetchLive(sources: List<XSource>): List<Media> = coroutineScope {
    val parts = sources.map { s ->
        async(Dispatchers.IO) {
            try {
                liveFromApi(s).ifEmpty { liveFromM3u(s) }
            } catch (e: Exception) {
                try { liveFromM3u(s) } catch (e: Exception) { emptyList() }
            }
        }
    }.awaitAll()
    merge(parts)
}

// ---------- الأفلام ----------

private fun moviesFrom(s: XSource): List<Raw> {
    val cats = categories(s, "get_vod_categories")
    val arr = JSONArray(httpGet(s.api("get_vod_streams"), 120000))
    val out = ArrayList<Raw>(arr.length())
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        val id = o.str("stream_id")
        val name = o.str("name").trim()
        if (id.isEmpty() || name.isEmpty()) continue
        val ext = o.str("container_extension").ifBlank { "mp4" }
        out += Raw(
            Media(
                key = "${s.index}:M:$id", kind = Kind.MOVIE, title = name,
                poster = o.str("stream_icon"),
                rating = fmtRating(o.str("rating")),
                year = yearOf(o.str("year"), name),
                group = cats[o.str("category_id")].orEmpty(),
                url = s.movieUrl(id, ext), ref = "${s.index}:$id"
            ),
            o.str("added").toLongOrNull() ?: 0L
        )
    }
    return out
}

suspend fun fetchMovies(sources: List<XSource>): List<Media> = coroutineScope {
    merge(sources.map { s -> async(Dispatchers.IO) { try { moviesFrom(s) } catch (e: Exception) { emptyList() } } }.awaitAll())
}

// ---------- المسلسلات ----------

private fun seriesFrom(s: XSource): List<Raw> {
    val cats = categories(s, "get_series_categories")
    val arr = JSONArray(httpGet(s.api("get_series"), 120000))
    val out = ArrayList<Raw>(arr.length())
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        val id = o.str("series_id")
        val name = o.str("name").trim()
        if (id.isEmpty() || name.isEmpty()) continue
        out += Raw(
            Media(
                key = "${s.index}:S:$id", kind = Kind.SERIES, title = name,
                poster = o.str("cover"),
                backdrop = o.firstImage("backdrop_path"),
                rating = fmtRating(o.str("rating")),
                year = yearOf(o.str("year"), o.str("releaseDate"), o.str("release_date"), name),
                group = cats[o.str("category_id")].orEmpty(),
                plot = o.str("plot"),
                ref = "${s.index}:$id"
            ),
            o.str("last_modified").toLongOrNull() ?: 0L
        )
    }
    return out
}

suspend fun fetchSeries(sources: List<XSource>): List<Media> = coroutineScope {
    merge(sources.map { s -> async(Dispatchers.IO) { try { seriesFrom(s) } catch (e: Exception) { emptyList() } } }.awaitAll())
}

// ---------- التفاصيل ----------

private fun vodDetails(s: XSource, id: String): Details {
    val root = JSONObject(httpGet(s.api("get_vod_info", "&vod_id=$id")))
    val info = root.optJSONObject("info") ?: JSONObject()
    return Details(
        plot = info.str("plot").ifBlank { info.str("description") },
        backdrop = info.firstImage("backdrop_path"),
        genre = info.str("genre"),
        year = yearOf(info.str("releasedate"), info.str("release_date")),
        rating = fmtRating(info.str("rating")),
        duration = info.str("duration"),
        cast = info.str("cast").ifBlank { info.str("actors") },
        director = info.str("director")
    )
}

private fun seriesDetails(s: XSource, id: String): Details {
    val root = JSONObject(httpGet(s.api("get_series_info", "&series_id=$id")))
    val info = root.optJSONObject("info") ?: JSONObject()
    val eps = ArrayList<Episode>()

    fun addSeason(seasonKey: Int?, arr: JSONArray) {
        for (i in 0 until arr.length()) {
            val e = arr.optJSONObject(i) ?: continue
            val eid = e.str("id")
            if (eid.isEmpty()) continue
            val ei = e.optJSONObject("info") ?: JSONObject()
            val season = e.str("season").toIntOrNull() ?: seasonKey ?: 1
            val num = e.str("episode_num").toIntOrNull() ?: (i + 1)
            eps += Episode(
                id = eid, season = season, number = num,
                title = e.str("title").ifBlank { "الحلقة $num" },
                image = ei.str("movie_image"), plot = ei.str("plot"), duration = ei.str("duration"),
                url = s.episodeUrl(eid, e.str("container_extension").ifBlank { "mp4" })
            )
        }
    }

    when (val raw = root.opt("episodes")) {
        is JSONObject -> raw.keys().forEach { k -> raw.optJSONArray(k)?.let { addSeason(k.toIntOrNull(), it) } }
        is JSONArray -> for (i in 0 until raw.length()) raw.optJSONArray(i)?.let { addSeason(null, it) }
        else -> {}
    }
    eps.sortWith(compareBy({ it.season }, { it.number }))

    return Details(
        plot = info.str("plot"),
        backdrop = info.firstImage("backdrop_path"),
        genre = info.str("genre"),
        year = yearOf(info.str("releaseDate"), info.str("release_date")),
        rating = fmtRating(info.str("rating")),
        cast = info.str("cast"),
        director = info.str("director"),
        episodes = eps
    )
}

suspend fun fetchDetails(sources: List<XSource>, m: Media): Details? = withContext(Dispatchers.IO) {
    val refs = listOf(m.ref) + if (m.kind == Kind.SERIES) m.alts else emptyList()
    for (r in refs) {
        val parts = r.split(":", limit = 2)
        val src = sources.getOrNull(parts.getOrNull(0)?.toIntOrNull() ?: -1) ?: continue
        val id = parts.getOrNull(1) ?: continue
        val d = try {
            if (m.kind == Kind.SERIES) seriesDetails(src, id) else vodDetails(src, id)
        } catch (e: Exception) {
            null
        }
        if (d != null && (m.kind != Kind.SERIES || d.episodes.isNotEmpty())) return@withContext d
    }
    null
}
