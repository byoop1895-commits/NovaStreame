package com.novastream.app

import org.json.JSONArray
import org.json.JSONObject

enum class Kind { LIVE, MOVIE, SERIES }

data class Media(
    val key: String,
    val kind: Kind,
    val title: String,
    val poster: String = "",
    val backdrop: String = "",
    val rating: String = "",
    val year: String = "",
    val group: String = "",
    val plot: String = "",
    /** رابط التشغيل المباشر (قنوات وأفلام). */
    val url: String = "",
    /** مرجع "رقم_المصدر:المعرّف" لجلب التفاصيل (أفلام ومسلسلات). */
    val ref: String = "",
    /** روابط بديلة (من مصادر أخرى) تُجرَّب إذا فشل الرابط الأول. */
    val alts: List<String> = emptyList()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("key", key); put("kind", kind.name); put("title", title)
        put("poster", poster); put("backdrop", backdrop); put("rating", rating)
        put("year", year); put("group", group); put("plot", plot)
        put("url", url); put("ref", ref); put("alts", JSONArray(alts))
    }

    companion object {
        fun fromJson(o: JSONObject): Media {
            val a = o.optJSONArray("alts")
            val alts = if (a == null) emptyList() else List(a.length()) { a.optString(it) }
            return Media(
                key = o.optString("key"),
                kind = runCatching { Kind.valueOf(o.optString("kind")) }.getOrDefault(Kind.MOVIE),
                title = o.optString("title"),
                poster = o.optString("poster"),
                backdrop = o.optString("backdrop"),
                rating = o.optString("rating"),
                year = o.optString("year"),
                group = o.optString("group"),
                plot = o.optString("plot"),
                url = o.optString("url"),
                ref = o.optString("ref"),
                alts = alts
            )
        }
    }
}

data class Episode(
    val id: String,
    val season: Int,
    val number: Int,
    val title: String,
    val image: String,
    val plot: String,
    val duration: String,
    val url: String
)

data class Details(
    val plot: String = "",
    val backdrop: String = "",
    val genre: String = "",
    val year: String = "",
    val rating: String = "",
    val duration: String = "",
    val cast: String = "",
    val director: String = "",
    val episodes: List<Episode> = emptyList()
)

/** عنصر في سجل المشاهدة (تابع المشاهدة). */
data class Watch(
    val media: Media,
    val playUrl: String,
    val label: String,
    val position: Long,
    val duration: Long,
    val time: Long
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("media", media.toJson()); put("playUrl", playUrl); put("label", label)
        put("position", position); put("duration", duration); put("time", time)
    }

    companion object {
        fun fromJson(o: JSONObject) = Watch(
            media = Media.fromJson(o.getJSONObject("media")),
            playUrl = o.optString("playUrl"),
            label = o.optString("label"),
            position = o.optLong("position"),
            duration = o.optLong("duration"),
            time = o.optLong("time")
        )
    }
}

private val sportsRegex = Regex(
    "(sport|football|soccer|espn|eurosport|dazn|premier league|la liga|champions|ligue 1|serie a|bundesliga|formula|boxing|رياض|كأس|كاس|مباراة|مباريات|دوري|ثمانية|القدم)",
    RegexOption.IGNORE_CASE
)
private val sportsWordRegex = Regex("\\b(ssc|bein|nba|nfl|nhl|mlb|ufc|wwe|f1)\\b", RegexOption.IGNORE_CASE)

/** تصنيف تلقائي للقنوات الرياضية حسب الاسم أو المجموعة. */
fun Media.isSports(): Boolean {
    if (kind != Kind.LIVE) return false
    val s = "$title $group"
    return sportsRegex.containsMatchIn(s) || sportsWordRegex.containsMatchIn(s)
}
