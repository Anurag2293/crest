package com.anurag.crest

import android.graphics.Bitmap
import androidx.compose.runtime.mutableStateMapOf
import com.anurag.crest.data.Net
import com.anurag.crest.data.objects
import com.anurag.crest.data.text
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.time.Duration

/**
 * Each team's logo address and color. The logos themselves are downloaded to the phone when shown and are never part of
 * the app, because they belong to the teams.
 */
class Looks(private val net: Net, private val file: File) {
    private val urls = mutableStateMapOf<String, String>()
    private val colors = mutableStateMapOf<String, Long>()
    /** Teams waiting for their Wikipedia article to be looked up. */
    private val articles = LinkedHashMap<String, String>()

    init {
        runCatching {
            val o = JSONObject(file.readText())
            o.getJSONObject("urls").let { u -> u.keys().forEach { urls[it] = u.getString(it) } }
            o.getJSONObject("colors").let { c -> c.keys().forEach { colors[it] = c.getLong(it) } }
        }
        TeamColors.cricketTeams.forEach(::learn)
    }

    /** Addresses the server refused, so those teams show their name instead. */
    private val dead = mutableStateMapOf<String, Unit>()

    fun url(id: String): String? = (urls[id] ?: urls[TeamColors.parent(id)])?.takeIf { it !in dead }
    fun markDead(url: String) { dead[url] = Unit }
    fun color(id: String): Long = known(id) ?: TeamColors.SLATE
    fun hasColor(id: String) = known(id) != null
    private fun known(id: String) = TeamColors.of(id) ?: colors[id]

    fun learn(team: Team) {
        val logo = team.logo ?: return
        // A listed side keeps its Wikipedia logo: the cricket feed only has a flag for countries.
        if (TeamColors.isListed(team.id) && !logo.startsWith("wiki:")) return
        if (logo.startsWith("wiki:")) articles[team.id] = logo.removePrefix("wiki:") else urls[team.id] = logo
    }

    fun learnColor(id: String, color: Long) { colors[id] = color }

    /** One request covers up to fifty teams, and the answer is kept for a month. */
    suspend fun resolve() {
        val wanted = articles.toMap()
        wanted.values.distinct().sorted().chunked(50).forEach { titles ->
            val query = "https://en.wikipedia.org/w/api.php?action=query&format=json&formatversion=2&redirects=1&prop=pageimages" +
                "&piprop=thumbnail&pithumbsize=500&pilicense=any&pilimit=50&titles=" + URLEncoder.encode(titles.joinToString("|"), "UTF-8")
            val found = parse(net.text(query, Duration.ofDays(30)))
            wanted.forEach { (id, title) -> found[title]?.let { urls[id] = it } }
        }
        save()
    }

    fun save() = runCatching {
        file.writeText(JSONObject().put("urls", JSONObject(urls.toMap())).put("colors", JSONObject(colors.toMap())).toString())
    }

    companion object {
        /** Article title, as asked for, to image address. */
        fun parse(json: String): Map<String, String> {
            val q = JSONObject(json).getJSONObject("query")
            val images = q.objects("pages").mapNotNull { p -> p.optJSONObject("thumbnail")?.text("source")?.let { p.getString("title") to it } }.toMap()
            return images + q.objects("redirects").mapNotNull { r -> images[r.getString("to")]?.let { r.getString("from") to it } }
        }

        /** The color of a poster's left edge, so a block painted with it runs into the artwork. */
        fun edge(b: Bitmap): Long {
            var r = 0L; var g = 0L; var bl = 0L
            for (y in 0 until b.height) { val c = b.getPixel(0, y); r += c shr 16 and 255; g += c shr 8 and 255; bl += c and 255 }
            val n = b.height
            return 0xFF000000 or (r / n shl 16) or (g / n shl 8) or (bl / n)
        }

        /** The most common strong color in a logo, or null for a black and white one. */
        fun dominant(b: Bitmap): Long? {
            val buckets = HashMap<Int, LongArray>()
            val hsv = FloatArray(3)
            for (y in 0 until b.height) for (x in 0 until b.width) {
                val c = b.getPixel(x, y)
                if (c ushr 24 < 200) continue
                android.graphics.Color.colorToHSV(c, hsv)
                if (hsv[1] < .35f || hsv[2] < .25f) continue
                val s = buckets.getOrPut((hsv[0] / 20).toInt()) { LongArray(4) }
                s[0]++; s[1] += (c shr 16 and 255).toLong(); s[2] += (c shr 8 and 255).toLong(); s[3] += (c and 255).toLong()
            }
            val top = buckets.values.maxByOrNull { it[0] }?.takeIf { it[0] > b.width * b.height / 50 } ?: return null
            return 0xFF000000 or (top[1] / top[0] shl 16) or (top[2] / top[0] shl 8) or (top[3] / top[0])
        }
    }
}
