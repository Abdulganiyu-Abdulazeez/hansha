package app.hansha

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.random.Random

/**
 * Open content sources. None need an API key.
 *  - Bible:  bible-api.com (World English Bible, public domain)
 *  - Qur'an: api.alquran.cloud (Uthmani Arabic + Saheeh International English)
 *  - Quotes: Quotable (~2,100 quotes), ZenQuotes, DummyJSON (~1,450 quotes)
 *  - Adages: Supabase `adages` table when configured, plus a bundled offline set
 * Every call is blocking: run it off the main thread.
 */
object Sources {

    private const val BIBLE_COUNT = 10
    private const val QURAN_COUNT = 10
    private const val QURAN_AYAHS = 6236

    fun fetch(kinds: Set<Kind>): List<Reflection> {
        val out = mutableListOf<Reflection>()
        if (Kind.BIBLE in kinds) out += safe { bible() }
        if (Kind.QURAN in kinds) out += safe { quran() }
        if (Kind.QUOTE in kinds) out += safe { quotes() }
        if (Kind.ADAGE in kinds) out += safe { adages() }
        return interleave(out.distinctBy { it.text })
    }

    private fun bible(): List<Reflection> = (1..BIBLE_COUNT).mapNotNull {
        runCatching {
            val v = getJson("https://bible-api.com/data/web/random").getJSONObject("random_verse")
            Reflection(
                Kind.BIBLE,
                v.getString("text").trim().replace(Regex("\\s+"), " "),
                "${v.getString("book")} ${v.getInt("chapter")}:${v.getInt("verse")}",
            )
        }.getOrNull()
    }

    private fun quran(): List<Reflection> = (1..QURAN_COUNT).mapNotNull {
        runCatching {
            val n = Random.nextInt(1, QURAN_AYAHS + 1)
            val data = getJson("https://api.alquran.cloud/v1/ayah/$n/editions/quran-uthmani,en.sahih")
                .getJSONArray("data")
            val arabic = data.getJSONObject(0)
            val english = data.getJSONObject(1)
            val surah = english.getJSONObject("surah")
            Reflection(
                Kind.QURAN,
                english.getString("text").trim(),
                "${surah.getString("englishName")} ${surah.getInt("number")}:${english.getInt("numberInSurah")}",
                original = arabic.getString("text").trim(),
            )
        }.getOrNull()
    }

    private fun quotes(): List<Reflection> {
        val out = mutableListOf<Reflection>()
        // Quotable mirror: 25 quotes from a random page of ~84.
        runCatching {
            val arr = getJson("https://api.quotable.kurokeita.dev/api/quotes?limit=25&page=${Random.nextInt(0, 84)}")
                .getJSONArray("data")
            for (i in 0 until arr.length()) {
                val q = arr.getJSONObject(i)
                out += Reflection(Kind.QUOTE, q.getString("content"), q.getJSONObject("author").getString("name"))
            }
        }
        // ZenQuotes: 50 random quotes per call (rate limited to a few calls per 30s).
        runCatching {
            val arr = JSONArray(get("https://zenquotes.io/api/quotes"))
            for (i in 0 until minOf(arr.length(), 15)) {
                val q = arr.getJSONObject(i)
                if (q.optString("a") != "zenquotes.io") out += Reflection(Kind.QUOTE, q.getString("q"), q.getString("a"))
            }
        }
        // DummyJSON as the fallback.
        if (out.size < 10) runCatching {
            val arr = JSONArray(get("https://dummyjson.com/quotes/random/15"))
            for (i in 0 until arr.length()) {
                val q = arr.getJSONObject(i)
                out += Reflection(Kind.QUOTE, q.getString("quote"), q.getString("author"))
            }
        }
        return out.filter { it.text.length <= 280 }.shuffled().take(20)
    }

    private fun adages(): List<Reflection> {
        val online = runCatching {
            if (BuildConfig.SUPABASE_URL.isBlank()) return@runCatching emptyList()
            val arr = JSONArray(
                get(
                    "${BuildConfig.SUPABASE_URL}/rest/v1/adages?select=text,origin&limit=200",
                    mapOf("apikey" to BuildConfig.SUPABASE_KEY, "Authorization" to "Bearer ${BuildConfig.SUPABASE_KEY}"),
                )
            )
            (0 until arr.length()).map {
                val a = arr.getJSONObject(it)
                Reflection(Kind.ADAGE, a.getString("text"), a.optString("origin", "Proverb"))
            }
        }.getOrDefault(emptyList())
        return (online + Adages.ALL).distinctBy { it.text }.shuffled().take(20)
    }

    /** Round-robin across kinds so consecutive cards differ. */
    private fun interleave(items: List<Reflection>): List<Reflection> {
        val queues = items.shuffled().groupBy { it.kind }.values.map { ArrayDeque(it) }
        val out = mutableListOf<Reflection>()
        while (queues.any { it.isNotEmpty() }) queues.forEach { q -> q.removeFirstOrNull()?.let(out::add) }
        return out
    }

    private inline fun safe(block: () -> List<Reflection>) = runCatching(block).getOrDefault(emptyList())

    private fun getJson(url: String) = JSONObject(get(url))

    private fun get(url: String, headers: Map<String, String> = emptyMap()): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 15_000
        c.setRequestProperty("User-Agent", "HanshaApp/1.0")
        c.setRequestProperty("Accept", "application/json")
        headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
        try {
            if (c.responseCode !in 200..299) error("HTTP ${c.responseCode} for $url")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }
}
